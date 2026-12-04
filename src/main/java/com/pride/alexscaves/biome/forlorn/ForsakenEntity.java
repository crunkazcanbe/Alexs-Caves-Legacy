package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

/**
 * The Forsaken: Forlorn Hollows boss, born when underzealots sacrifice a vesper under a dark cloud. A blind six-limbed
 * horror: runs, leaps across the canyon, slashes, smashes the ground, grabs and chews prey, screeches sonic booms down a
 * line and blasts all around; heals in darkness below half health. Port of ForsakenEntity + ForsakenAttackGoal.
 */
public class ForsakenEntity extends ForlornMob {
    private static final DataParameter<Boolean> RUNNING = EntityDataManager.createKey(ForsakenEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> LEAPING = EntityDataManager.createKey(ForsakenEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> SONAR_ID = EntityDataManager.createKey(ForsakenEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HELD_MOB_ID = EntityDataManager.createKey(ForsakenEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> DARKNESS_TIME = EntityDataManager.createKey(ForsakenEntity.class, DataSerializers.VARINT);
    public static final Animation ANIMATION_SUMMON = Animation.create(50);
    public static final Animation ANIMATION_PREPARE_JUMP = Animation.create(15);
    public static final Animation ANIMATION_BITE = Animation.create(15);
    public static final Animation ANIMATION_LEFT_SLASH = Animation.create(33);
    public static final Animation ANIMATION_RIGHT_SLASH = Animation.create(33);
    public static final Animation ANIMATION_GROUND_SMASH = Animation.create(30);
    public static final Animation ANIMATION_SONIC_ATTACK = Animation.create(35);
    public static final Animation ANIMATION_SONIC_BLAST = Animation.create(45);
    public static final Animation ANIMATION_LEFT_PICKUP = Animation.create(48);
    public static final Animation ANIMATION_RIGHT_PICKUP = Animation.create(48);
    public final LegSolver.Quadruped legSolver = new LegSolver.Quadruped(-0.4F, 1.4F, 1F, 0.75F, 1);
    private final BossInfoServer bossInfo = (BossInfoServer) new BossInfoServer(getDisplayName(), BossInfo.Color.RED, BossInfo.Overlay.PROGRESS).setDarkenSky(true);
    private float runProgress, prevRunProgress, leapProgress, prevLeapProgress, leapPitch, prevLeapPitch;
    private float raiseLeft, prevRaiseLeft, raiseRight, prevRaiseRight, darkness, prevDarkness;
    public float screenShake, prevScreenShake;
    private boolean hasRunningAttributes;
    private int destroyBlocksTick = 10;
    // ForsakenAttackGoal state
    private BlockPos jumpTarget;
    private boolean jumpEnqueued, sonicEnqueued, sonicCharge, jumpDone;
    private int navCheck, sonicDamageIn;

    public ForsakenEntity(World w) { super(w, "forsaken"); setSize(3F, 3.5F); experienceValue = 50; stepHeight = 0.6F; isImmuneToFire = false; }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(RUNNING, false); dataManager.register(LEAPING, false);
        dataManager.register(SONAR_ID, -1); dataManager.register(HELD_MOB_ID, -1); dataManager.register(DARKNESS_TIME, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(250);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(64);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1D, 0.005F) { @Override public boolean shouldExecute() { return getAttackTarget() == null && getAnimation() == NO_ANIMATION && !isLeaping() && super.shouldExecute(); } });
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 8F));
        tasks.addTask(4, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false, ForsakenEntity.class));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true, false));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityLiving.class, 120, false, true,
                m -> !(m instanceof UnderzealotEntity || m instanceof WatcherEntity || m instanceof ForsakenEntity || m instanceof VesperEntity || m instanceof GloomothEntity)));
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SUMMON, ANIMATION_PREPARE_JUMP, ANIMATION_BITE, ANIMATION_LEFT_SLASH, ANIMATION_RIGHT_SLASH, ANIMATION_GROUND_SMASH, ANIMATION_SONIC_ATTACK, ANIMATION_SONIC_BLAST, ANIMATION_LEFT_PICKUP, ANIMATION_RIGHT_PICKUP}; }

    /** Just risen from the sacrifice: play the summon animation with the darkness peeling off. */
    public void summoned() {
        playSound(ACSounds.get("forsaken_spawn"), 8F, 1F);
        AnimationHandler.INSTANCE.sendAnimationMessage(this, ANIMATION_SUMMON);
    }

    public boolean isRunning() { return dataManager.get(RUNNING); }
    public boolean isLeaping() { return dataManager.get(LEAPING); }
    public float getRunProgress(float pt) { return (prevRunProgress + (runProgress - prevRunProgress) * pt) * 0.2F; }
    public float getLeapProgress(float pt) { return (prevLeapProgress + (leapProgress - prevLeapProgress) * pt) * 0.2F; }
    public float getLeapPitch(float pt) { return prevLeapPitch + (leapPitch - prevLeapPitch) * pt; }
    public float getRaisedLeftArmAmount(float pt) { return (prevRaiseLeft + (raiseLeft - prevRaiseLeft) * pt) * 0.1F; }
    public float getRaisedRightArmAmount(float pt) { return (prevRaiseRight + (raiseRight - prevRaiseRight) * pt) * 0.1F; }
    public float getScreenShakeAmount(float pt) { return prevScreenShake + (screenShake - prevScreenShake) * pt; }
    public Entity getHeldMob() { int id = dataManager.get(HELD_MOB_ID); return id < 0 ? null : world.getEntityByID(id); }
    public Entity getSonarTarget() { int id = dataManager.get(SONAR_ID); return id < 0 ? null : world.getEntityByID(id); }

    public float getDarknessAmount(float pt) {
        float anim = getAnimation() == ANIMATION_SUMMON ? 1F - (getAnimationTick() + pt) / ANIMATION_SUMMON.getDuration() : 0F;
        return Math.max((prevDarkness + (darkness - prevDarkness) * pt) * 0.2F, anim);
    }

    private boolean raisingArm(boolean left) {
        Animation a = getAnimation();
        if (a != NO_ANIMATION && getAnimationTick() > a.getDuration() - 5) return false;
        if (left && (a == ANIMATION_LEFT_PICKUP || a == ANIMATION_LEFT_SLASH)) return true;
        if (!left && (a == ANIMATION_RIGHT_PICKUP || a == ANIMATION_RIGHT_SLASH)) return true;
        return a == ANIMATION_SUMMON || a == ANIMATION_GROUND_SMASH;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevRunProgress = runProgress; prevLeapProgress = leapProgress; prevRaiseLeft = raiseLeft; prevRaiseRight = raiseRight;
        prevDarkness = darkness; prevLeapPitch = leapPitch; prevScreenShake = screenShake;
        renderYawOffset = approachDegrees(prevRenderYawOffset, renderYawOffset, 10);
        runProgress = MathHelper.clamp(runProgress + (isRunning() ? 1 : -1), 0, 5);
        leapProgress = MathHelper.clamp(leapProgress + (isLeaping() ? 1 : -1), 0, 5);
        darkness = MathHelper.clamp(darkness + (dataManager.get(DARKNESS_TIME) > 0 ? 1 : -1), 0, 5);
        raiseLeft = MathHelper.clamp(raiseLeft + (raisingArm(true) ? 1 : -1), 0, 10);
        raiseRight = MathHelper.clamp(raiseRight + (raisingArm(false) ? 1 : -1), 0, 10);
        if (screenShake > 0) screenShake = Math.max(0, screenShake - 0.34F);
        if (isLeaping()) {
            if (onGround && leapProgress >= 5F && !world.isRemote) dataManager.set(LEAPING, false);
            float p = (float) -(MathHelper.atan2(motionY, Math.sqrt(motionX * motionX + motionZ * motionZ)) * 180 / Math.PI);
            leapPitch = approachDegrees(leapPitch, p, 5);
        } else {
            leapPitch = approachDegrees(leapPitch, 0, 5);
            if (getAnimation() == ANIMATION_PREPARE_JUMP && onGround && !world.isRemote && getAnimationTick() >= 8 && getAnimationTick() <= 10) {
                dataManager.set(LEAPING, true);
                playSound(ACSounds.get("forsaken_leap"), getSoundVolume(), getSoundPitch());
                launchAtJumpTarget();
            }
        }
        if (isRunning() != hasRunningAttributes) {
            hasRunningAttributes = isRunning();
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(hasRunningAttributes ? 0.45 : 0.25);
            stepHeight = hasRunningAttributes ? 1.1F : 0.6F;
        }
        legSolver.update(this, renderYawOffset, 1F);
        if (world.isRemote) tickClientFx();
        else tickServer();
        Entity held = getHeldMob();
        if (held != null && held.isEntityAlive() && held.getDistance(this) < 10) {
            held.fallDistance = 0;
            if ((getAnimation() == ANIMATION_RIGHT_PICKUP || getAnimation() == ANIMATION_LEFT_PICKUP) && getAnimationTick() >= 10 && getAnimationTick() <= 38) {
                Vec3d grab = pickupPos();
                held.motionX = (grab.x - held.posX) * 0.33; held.motionY = (grab.y - held.posY) * 0.33; held.motionZ = (grab.z - held.posZ) * 0.33;
                held.velocityChanged = true;
            }
        }
    }

    private void tickClientFx() {
        if (rand.nextInt(6) == 0) ForlornParticles.spit(world, posX, posY + 0.5, posZ, this);
        if (darkness > 0) {
            if (rand.nextBoolean()) ForlornParticles.magic(world, posX + (rand.nextFloat() - 0.5) * width, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * width);
            else world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX + (rand.nextFloat() - 0.5) * width, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * width, 0, 0, 0);
        }
        int t = getAnimationTick();
        if (getAnimation() == ANIMATION_SONIC_ATTACK && t > 10 && t < 30) {
            if (t % 4 == 0) ForlornParticles.sonar(world, this, false);
            screenShake = 1F;
        }
        if (getAnimation() == ANIMATION_SONIC_BLAST && t > 10 && t < 30) {
            if (t % 4 == 0) ForlornParticles.sonar(world, this, true);
            screenShake = 1F;
        }
        if (getAnimation() == ANIMATION_GROUND_SMASH) {
            if (t >= 10 && t <= 15) screenShake = 1F;
            if (t == 12) {
                Vec3d smash = getPositionVector().add(new Vec3d(0, 0, 3.5).rotateYaw((float) -Math.toRadians(renderYawOffset)));
                int n = 20 + rand.nextInt(12);
                for (int i = 0; i < n; i++) {
                    float ang = (float) Math.toRadians(renderYawOffset + i / (float) n * 360F);
                    double ex = 1.4 * MathHelper.sin((float) Math.PI + ang), ez = 1.4 * MathHelper.cos(ang);
                    BlockPos g = new BlockPos(smash.x + ex, smash.y + 2, smash.z + ez);
                    for (int k = 0; k < 6 && world.isAirBlock(g); k++) g = g.down();
                    IBlockState gs = world.getBlockState(g);
                    if (gs.getMaterial().isSolid())
                        world.spawnParticle(EnumParticleTypes.BLOCK_DUST, smash.x + ex, g.getY() + 1.2, smash.z + ez, (rand.nextFloat() - 0.5) * 0.7, rand.nextFloat() * 0.7 + 1.0, (rand.nextFloat() - 0.5) * 0.7, Block.getStateId(gs));
                }
            }
        }
    }

    private void tickServer() {
        EntityLivingBase target = getAttackTarget();
        boolean picking = getAnimation() == ANIMATION_RIGHT_PICKUP || getAnimation() == ANIMATION_LEFT_PICKUP;
        if (target != null && target.isEntityAlive() && target.getDistance(this) < 10 && canEntityBeSeen(target) && picking) {
            if (dataManager.get(HELD_MOB_ID) == -1) playSound(ACSounds.get("forsaken_grab"), getSoundVolume(), getSoundPitch());
            dataManager.set(HELD_MOB_ID, target.getEntityId());
        } else if (dataManager.get(HELD_MOB_ID) != -1) dataManager.set(HELD_MOB_ID, -1);
        if (getHealth() < getMaxHealth() * 0.5F) {
            BlockPos up = new BlockPos(this).up();
            int light = Math.max(world.getLightFor(EnumSkyBlock.BLOCK, up), world.getLightFor(EnumSkyBlock.SKY, up) - world.getSkylightSubtracted());
            if (light <= 4) dataManager.set(DARKNESS_TIME, 30);
            else if (dataManager.get(DARKNESS_TIME) > 0) dataManager.set(DARKNESS_TIME, dataManager.get(DARKNESS_TIME) - 1);
            if (dataManager.get(DARKNESS_TIME) > 0 && ticksExisted % 30 == 0) heal(1);
        } else dataManager.set(DARKNESS_TIME, 0);
        // dig out when stuck in a wall
        if (isEntityInsideOpaqueBlock() && --destroyBlocksTick <= 0 && world.getGameRules().getBoolean("mobGriefing")) {
            destroyBlocksTick = 20;
            BlockPos base = new BlockPos(this);
            boolean any = false;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 3; y++) {
                BlockPos p = base.add(x, y, z);
                IBlockState s = world.getBlockState(p);
                if (!world.isAirBlock(p) && s.getBlockHardness(world, p) >= 0 && s.getBlock() != Blocks.BEDROCK && s.getBlock().canEntityDestroy(s, world, p, this)) any |= world.destroyBlock(p, true);
            }
            if (any) world.playEvent(1022, base, 0);
        }
        tickAttackGoal();
        if (target == null && onGround && getAnimation() == NO_ANIMATION && rand.nextInt(140) == 0) { // ForsakenRandomlyJumpGoal
            BlockPos p = new BlockPos(this).add(rand.nextInt(50) - 25, 0, rand.nextInt(50) - 25);
            p = groundAt(p);
            if (p != null) { jumpTarget = p; faceTowards(p); tryAnimation(ANIMATION_PREPARE_JUMP); }
        }
        bossInfo.setPercent(getHealth() / getMaxHealth());
    }

    private BlockPos groundAt(BlockPos p) {
        for (int k = 0; k < 10 && !world.isAirBlock(p); k++) p = p.up();
        for (int k = 0; k < 20 && world.isAirBlock(p.down()); k++) p = p.down();
        if (!world.isAirBlock(p) || !world.getBlockState(p.down()).isFullCube()) return null;
        AxisAlignedBB box = getEntityBoundingBox().offset(p.getX() + 0.5 - posX, p.getY() - posY, p.getZ() + 0.5 - posZ);
        return world.getCollisionBoxes(this, box).isEmpty() ? p : null;
    }

    private void faceTowards(BlockPos p) {
        float yaw = (float) (MathHelper.atan2(p.getZ() + 0.5 - posZ, p.getX() + 0.5 - posX) * 180 / Math.PI) - 90F;
        rotationYaw = rotationYawHead = renderYawOffset = yaw;
    }

    private void launchAtJumpTarget() {
        if (jumpTarget == null) return;
        Vec3d v = new Vec3d(jumpTarget.getX() + 0.5 - posX, 0, jumpTarget.getZ() + 0.5 - posZ);
        if (v.lengthVector() > 100) v = v.normalize().scale(100);
        v = v.scale(0.155).add(new Vec3d(motionX, motionY, motionZ).scale(0.2));
        motionX = v.x; motionY = 0.2 + v.lengthVector() * 0.3; motionZ = v.z;
        isAirBorne = true;
        jumpTarget = null; jumpEnqueued = false;
    }

    // ------------------------------------------------------------------ ForsakenAttackGoal
    private void tickAttackGoal() {
        EntityLivingBase target = getAttackTarget();
        if (target == null || !target.isEntityAlive()) { dataManager.set(RUNNING, false); jumpEnqueued = false; sonicEnqueued = false; return; }
        double distance = getDistance(target);
        double attackDistance = width + target.width;
        boolean pursue = getAnimation() != ANIMATION_LEFT_PICKUP && getAnimation() != ANIMATION_RIGHT_PICKUP && getAnimation() != ANIMATION_SUMMON && !isLeaping();
        if (sonicDamageIn > 0 && --sonicDamageIn == 0 && canEntityBeSeen(target)) {
            target.attackEntityFrom(sonicDamage(), sonicDamageAgainst(target));
            knockBackAngle(target, 1F, 0F);
        }
        if (sonicEnqueued && canEntityBeSeen(target) && distance < 200) {
            getLookHelper().setLookPositionWithEntity(target, 30, 30);
            faceTowards(new BlockPos(target));
            dataManager.set(SONAR_ID, target.getEntityId());
            getNavigator().clearPath();
            if (getAnimation() == NO_ANIMATION) {
                if (distance > 10 || rand.nextFloat() < 0.4F) { tryAnimation(ANIMATION_SONIC_ATTACK); playSound(ACSounds.get("forsaken_screech"), getSoundVolume(), getSoundPitch()); }
                else { tryAnimation(ANIMATION_SONIC_BLAST); playSound(ACSounds.get("forsaken_aoe"), getSoundVolume(), getSoundPitch()); }
            }
            int t = getAnimationTick();
            if (getAnimation() == ANIMATION_SONIC_ATTACK) {
                pursue = false;
                if (t >= 10 && t <= 30 && sonicDamageIn <= 0) sonicDamageIn = (int) Math.ceil(distance * 0.2F);
                if (t > 30) sonicEnqueued = false;
            }
            if (getAnimation() == ANIMATION_SONIC_BLAST) {
                pursue = false;
                if (t >= 10 && t <= 30 && t % 5 == 0) {
                    for (EntityLivingBase l : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(16, 8, 16))) {
                        if (l != this && !isOnSameTeam(l) && l.getDistance(this) <= 14F && !(l instanceof ForsakenEntity))
                            l.attackEntityFrom(sonicDamage(), (float) Math.ceil(sonicDamageAgainst(target) * 0.65F));
                    }
                }
                if (t > 40) sonicEnqueued = false;
            }
        } else if (jumpEnqueued) {
            if (jumpTarget == null) jumpTarget = findJumpTarget(target, distance > 20);
            if (jumpTarget != null) {
                pursue = false;
                if (onGround && !isLeaping()) { faceTowards(jumpTarget); tryAnimation(ANIMATION_PREPARE_JUMP); }
            } else jumpEnqueued = false;
        }
        if (pursue) {
            getLookHelper().setLookPositionWithEntity(target, 30, 30);
            getNavigator().tryMoveToEntityLiving(target, 1.0);
            if (distance < attackDistance + 1 && getAnimation() == NO_ANIMATION) {
                float r = rand.nextFloat();
                if (r < 0.25F && target.width < 2F) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_PICKUP : ANIMATION_RIGHT_PICKUP);
                else if (r < 0.5F) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_SLASH : ANIMATION_RIGHT_SLASH);
                else if (r < 0.75F) tryAnimation(ANIMATION_GROUND_SMASH);
                else { tryAnimation(ANIMATION_BITE); playSound(ACSounds.get("forsaken_bite"), 1F, 1F); }
            }
        } else if (!isLeaping()) getNavigator().clearPath();
        if ((distance > 20 && rand.nextFloat() < 0.01F || sonicCharge) && !sonicEnqueued) { sonicEnqueued = true; sonicCharge = false; }
        if (distance > 30 && rand.nextFloat() < 0.05F && !jumpEnqueued) { jumpTarget = null; jumpEnqueued = true; }
        dataManager.set(RUNNING, distance < 64 && distance > attackDistance && pursue);
        Animation a = getAnimation();
        int t = getAnimationTick();
        if ((a == ANIMATION_RIGHT_PICKUP || a == ANIMATION_LEFT_PICKUP) && dataManager.get(HELD_MOB_ID) == target.getEntityId() && t >= 30) dealDamage(target, 1.2F, 5);
        if ((a == ANIMATION_RIGHT_SLASH || a == ANIMATION_LEFT_SLASH) && t >= 15 && t <= 18) {
            float kb = 0.5F;
            if (dealDamage(target, 0.8F, 2)) { kb = 3F; playSound(ACSounds.get("forsaken_grab"), 1F, 1F); }
            knockBackAngle(target, kb, a == ANIMATION_RIGHT_SLASH ? -90F : 90F);
        }
        if (a == ANIMATION_GROUND_SMASH && t >= 10 && t <= 15) {
            Vec3d smash = getPositionVector().add(new Vec3d(0, 0, 3.5).rotateYaw((float) -Math.toRadians(renderYawOffset)));
            for (EntityLivingBase l : world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(smash.x - 4, smash.y - 2, smash.z - 4, smash.x + 4, smash.y + 3, smash.z + 4))) {
                if (l != this && !isOnSameTeam(l) && l.getDistanceSq(smash.x, smash.y, smash.z) <= 16 && !(l instanceof ForsakenEntity) && dealDamage(l, 0.8F, 3) && l.onGround) { l.motionY += 0.5; l.velocityChanged = true; }
            }
        }
        if (a == ANIMATION_BITE && t >= 5 && t <= 8 && dealDamage(target, 1F, 1)) knockBackAngle(target, 0.5F, 0F);
        if (navCheck-- < 0 && onGround) {
            navCheck = 20 + rand.nextInt(40);
            if (getNavigator().getPathToEntityLiving(target) == null) { jumpTarget = null; jumpEnqueued = true; }
        }
    }

    private boolean dealDamage(EntityLivingBase t, double mul, float extra) {
        if (canEntityBeSeen(t) && getDistance(t) < width + t.width + extra) {
            boolean b = t.attackEntityFrom(DamageSource.causeMobDamage(this), (float) (mul * getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()));
            if (rand.nextInt(2) == 0) { jumpTarget = null; jumpEnqueued = true; }
            if (!sonicEnqueued && rand.nextInt(5) == 0) sonicEnqueued = true;
            return b;
        }
        return false;
    }

    private void knockBackAngle(EntityLivingBase t, double strength, float angle) {
        float yaw = renderYawOffset + angle;
        t.knockBack(this, (float) strength, MathHelper.sin(yaw * ((float) Math.PI / 180F)), -MathHelper.cos(yaw * ((float) Math.PI / 180F)));
        if (t instanceof EntityPlayerMP) ((EntityPlayerMP) t).connection.sendPacket(new net.minecraft.network.play.server.SPacketEntityVelocity(t));
    }

    private BlockPos findJumpTarget(EntityLivingBase t, boolean far) {
        int r = far ? rand.nextInt(2) + 4 : rand.nextInt(10) + 15;
        double a = Math.PI * 2 * rand.nextFloat();
        return groundAt(new BlockPos(t.posX + Math.sin(a) * r, t.posY, t.posZ + Math.cos(a) * r));
    }

    private DamageSource sonicDamage() { return new net.minecraft.util.EntityDamageSource("sonic_boom", this).setDamageBypassesArmor().setMagicDamage(); }
    private float sonicDamageAgainst(EntityLivingBase t) { return t instanceof EntityGolem ? 45F : 4F; }

    private Vec3d pickupPos() {
        float side = getAnimation() == ANIMATION_LEFT_PICKUP ? 1 : -1;
        int t = getAnimationTick();
        Vec3d hand = t <= 10 ? new Vec3d(0, 0, 4) : t <= 15 ? new Vec3d(0, 1, 3.7) : t <= 25 ? new Vec3d(side * 2.75, 4.65, 1.9) : new Vec3d(side * 1.2, 3.15, 2.4);
        return getPositionVector().add(hand.rotateYaw(-renderYawOffset * ((float) Math.PI / 180F)));
    }

    @Override
    public boolean attackEntityFrom(DamageSource s, float f) {
        if ("sonic_boom".equals(s.getDamageType()) && s.getTrueSource() != this) { sonicCharge = true; return false; }
        if (s.getTrueSource() instanceof EntityGolem) f *= 0.5F;
        return super.attackEntityFrom(s, f);
    }

    @Override public void addTrackingPlayer(EntityPlayerMP p) { super.addTrackingPlayer(p); bossInfo.addPlayer(p); }
    @Override public void removeTrackingPlayer(EntityPlayerMP p) { super.removeTrackingPlayer(p); bossInfo.removePlayer(p); }
    @Override public boolean isNonBoss() { return false; }
    @Override public void fall(float d, float m) {}
    @Override protected boolean canDespawn() { return false; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected void playStepSound(BlockPos p, Block b) { playSound(ACSounds.get("forsaken_step"), 1F, 1F); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("forsaken_idle"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(ForlornItems.PURE_DARKNESS, 7 + rand.nextInt(6)); }
    @Override public void setCustomNameTag(String n) { super.setCustomNameTag(n); bossInfo.setName(getDisplayName()); }
}
