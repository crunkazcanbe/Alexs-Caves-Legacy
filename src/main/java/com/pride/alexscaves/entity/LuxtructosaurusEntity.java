package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.client.ACParticles;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.VoronoiGenerator;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Luxtructosaurus: the Primordial Caves boss, a molten sauropod (LuxtructosaurusEntity + LuxtructosaurusMeleeGoal).
 * Stomps (enraged: fissure rings of primal magma), kicks, tail whips, leaps at targets it can't path to, breathes a
 * stream of tephra flame, and roars to rain tephra volcanic bombs. Roaring enrages it (glowing cracks) for a while;
 * below 25% health it stays enraged. On death it stands, staggers through its epic death animation and crumbles
 * into drifting ash, flinging its glowing loot. Summon: Ominous Catalyst on a Volcanic Core.
 */
public class LuxtructosaurusEntity extends SauropodBaseEntity {
    private static final DataParameter<Boolean> ENRAGED = EntityDataManager.createKey(LuxtructosaurusEntity.class, DataSerializers.BOOLEAN);
    private static final VoronoiGenerator FISSURES = new VoronoiGenerator(0);
    private final BossInfoServer bossInfo = (BossInfoServer) new BossInfoServer(getDisplayName(), BossInfo.Color.RED, BossInfo.Overlay.PROGRESS).setDarkenSky(true);
    private float enragedProgress, prevEnragedProgress;
    public int enragedFor;
    private int reducedDamageTicks, postStompTicks;
    private boolean stompMakesFissures, prevOnGround, droppedLoot;
    private BlockPos lastStompPos;
    public Vec3d jumpTarget;

    public LuxtructosaurusEntity(World w) {
        super(w);
        setSize(6.0F, 8.5F);
        isImmuneToFire = true;
        experienceValue = 150;
        FISSURES.setOffsetAmount(1.0D);
    }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(ENRAGED, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.325 * 0.75);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(600);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(20);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(12);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(128);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new MeleeGoal());
        tasks.addTask(2, new EntityAIWanderAvoidWater(this, 1.0D, 0.001F));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 30.0F));
        tasks.addTask(4, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, false));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, DinosaurEntity.class, 200, false, false, d -> !(d instanceof LuxtructosaurusEntity)));
    }

    // ------------------------------------------------------------------ AI
    /** LuxtructosaurusMeleeGoal. */
    private class MeleeGoal extends EntityAIBase {
        int navCheck, flamesCooldown, roarCooldown, jumpCooldown;
        MeleeGoal() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void startExecuting() { navCheck = flamesCooldown = roarCooldown = 0; }

        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t != null && t.isEntityAlive()) {
                double dist = getDistance(t);
                double attackDist = width + t.width;
                boolean far = false;
                Animation a = getAnimation();
                if (a == ANIMATION_SPEW_FLAMES || a == ANIMATION_LEFT_KICK || a == ANIMATION_RIGHT_KICK || a == ANIMATION_LEFT_WHIP || a == ANIMATION_RIGHT_WHIP) {
                    float yaw = (float) (MathHelper.atan2(t.posZ - posZ, t.posX - posX) * 180 / Math.PI) - 90F;
                    renderYawOffset = com.pride.alexscaves.world.ACMath.approachDegrees(renderYawOffset, yaw, 15);
                    prevRenderYawOffset = renderYawOffset;
                    rotationYaw = renderYawOffset;
                    getLookHelper().setLookPosition(t.posX, t.posY + t.getEyeHeight(), t.posZ, 30, 30);
                }
                if (dist > attackDist && a != ANIMATION_JUMP) getNavigator().tryMoveToEntityLiving(t, 1.0D);
                if (getAnimation() == NO_ANIMATION) {
                    if (dist < attackDist + 4.0D) {
                        float r = rand.nextFloat();
                        if (r < 0.33F && onGround) { tryAnimation(ANIMATION_STOMP); playSound(ACSounds.get("luxtructosaurus_attack_stomp"), 3F, getSoundPitch()); }
                        else if (r < 0.66F && dist < attackDist + 1.0D) { playSound(ACSounds.get("luxtructosaurus_kick"), 3F, getSoundPitch()); tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_KICK : ANIMATION_RIGHT_KICK); }
                        else { playSound(ACSounds.get("luxtructosaurus_tail"), 3F, getSoundPitch()); tryAnimation(rand.nextBoolean() ? ANIMATION_RIGHT_WHIP : ANIMATION_LEFT_WHIP); }
                    } else {
                        far = true;
                        if (isEnraged() && flamesCooldown == 0) { flamesCooldown = 200 + rand.nextInt(300); tryAnimation(ANIMATION_SPEW_FLAMES); }
                    }
                    int roarChance = (far ? 90 : 150) + (isEnraged() ? 200 : 0);
                    if (getAnimation() == NO_ANIMATION && (roarCooldown == 0 && rand.nextInt(roarChance) == 0 || !isEnraged() && getHealth() < getMaxHealth() * 0.25F)) {
                        roarCooldown = 100 + rand.nextInt(200);
                        tryAnimation(ANIMATION_ROAR);
                        enragedFor = 500 + rand.nextInt(200);
                        setEnraged(true);
                    }
                }
                if (jumpCooldown <= 0 && navCheck-- < 0 && (onGround || isInLava())) {
                    navCheck = 20 + rand.nextInt(40);
                    if (!canReach(t) && getAnimation() == NO_ANIMATION) {
                        tryAnimation(ANIMATION_JUMP);
                        playSound(ACSounds.get("luxtructosaurus_jump"), 5F, getSoundPitch());
                        jumpTarget = t.getPositionVector();
                        jumpCooldown = 100 + rand.nextInt(200);
                    }
                }
            }
            if (flamesCooldown > 0) flamesCooldown--;
            if (roarCooldown > 0) roarCooldown--;
            if (jumpCooldown > 0) jumpCooldown--;
        }

        private boolean canReach(EntityLivingBase t) {
            if (t.getDistance(LuxtructosaurusEntity.this) > 50) return false;
            Path p = getNavigator().getPathToEntityLiving(t);
            if (p == null) return false;
            PathPoint end = p.getFinalPathPoint();
            if (end == null) return false;
            int i = end.x - MathHelper.floor(t.posX), j = end.y - MathHelper.floor(t.posY), k = end.z - MathHelper.floor(t.posZ);
            return i * i + j * j + k * k <= 3;
        }
    }

    // ------------------------------------------------------------------ tick
    @Override
    public void onUpdate() {
        super.onUpdate();
        prevEnragedProgress = enragedProgress;
        if (isEnraged() && enragedProgress < 20F) enragedProgress++;
        if (!isEnraged() && enragedProgress > 0F) enragedProgress--;
        if (world.isRemote) clientEffects();
        else serverTick();
        if (isEntityAlive()) {
            if (ticksExisted % 60 == 0 && getAnimation() != ANIMATION_ROAR) {
                if (world.isRemote) snortParticles();
                playSound(ACSounds.get("luxtructosaurus_snort"), getSoundVolume(), getSoundPitch());
            }
            if (getAnimation() == ANIMATION_ROAR && getAnimationTick() == 2) playSound(ACSounds.get("luxtructosaurus_roar"), 5F, getSoundPitch());
            if (getAnimation() == ANIMATION_SPEW_FLAMES && getAnimationTick() == 10) playSound(ACSounds.get("luxtructosaurus_breathe"), 5F, getSoundPitch());
            if (getAnimation() == ANIMATION_STOMP && getAnimationTick() == 30) screenShake = Math.max(screenShake, 4F);
        }
        prevOnGround = onGround;
    }

    private void serverTick() {
        bossInfo.setPercent(getHealth() / getMaxHealth());
        if (!isEntityAlive()) return;
        if (enragedFor > 0) enragedFor--;
        else if (isEnraged() && getHealth() >= Math.ceil(getMaxHealth() * 0.25F)) setEnraged(false);
        if (getAnimation() == ANIMATION_JUMP) {
            if (getAnimationTick() >= 15 && getAnimationTick() <= 25 && jumpTarget != null) {
                Vec3d d = new Vec3d(jumpTarget.x - posX, 0, jumpTarget.z - posZ);
                if (d.lengthSquared() > 1.0E-7D) d = d.scale(0.155F).addVector(motionX * 0.2, 0, motionZ * 0.2);
                motionX = d.x; motionZ = d.z;
                motionY = (10 - Math.min(getAnimationTick() - 10, 10)) * 0.2F + d.lengthVector() * 0.3F;
                velocityChanged = true;
            } else {
                if (onGround && !prevOnGround) {
                    hurtEntitiesAround(getPositionVector(), 10F, attackDamage() * 0.5F, 2F, false);
                    playSound(ACSounds.get("luxtructosaurus_stomp"), 4F, 0.8F);
                }
                motionY -= 0.2;
            }
        }
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() >= 10 && getAnimationTick() < 55 && getAnimationTick() % 5 == 0) rainTephra();
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() > 10 && getAnimationTick() < 50) scareMobs();
        if (getAnimation() == ANIMATION_STOMP && getAnimationTick() == 30 && postStompTicks <= 0) {
            stompMakesFissures = isEnraged();
            postStompTicks = stompMakesFissures ? 15 : 50;
            playSound(ACSounds.get("luxtructosaurus_stomp"), 3F, 1F);
            lastStompPos = new BlockPos(this);
            hurtEntitiesAround(getPositionVector(), 10F, attackDamage() * 1.2F, 2F, false);
        }
        if (getAnimation() == ANIMATION_RIGHT_KICK && getAnimationTick() == 8) hurtEntitiesAround(getPositionVector().add(offset(-2, 0, 2.5F)), 5F, attackDamage() * 0.8F, 2F, false);
        if (getAnimation() == ANIMATION_LEFT_KICK && getAnimationTick() == 8) hurtEntitiesAround(getPositionVector().add(offset(2, 0, 2.5F)), 5F, attackDamage() * 0.8F, 2F, false);
        if ((getAnimation() == ANIMATION_LEFT_WHIP || getAnimation() == ANIMATION_RIGHT_WHIP) && getAnimationTick() > 20 && getAnimationTick() < 30)
            hurtEntitiesAround(tailPart2.centeredPosition(), 12F, attackDamage(), 2F, isEnraged());
        if (getAnimation() == ANIMATION_SPEW_FLAMES && getAnimationTick() > 10 && getAnimationTick() < 70) burnWithBreath(13);
        if (postStompTicks > 0) { postStompTicks--; tickStompAttack(); }
        if (reducedDamageTicks > 0) reducedDamageTicks--;
        if (ticksExisted % 10 == 0) {
            EntityLivingBase t = getAttackTarget();
            if (t != null && t.isEntityAlive() && !(t instanceof EntityPlayer) && world.getClosestPlayerToEntity(this, 150) == null) heal(6);
        }
        breakCollidedBlocks();
    }

    private float attackDamage() { return (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue(); }

    /** rotateOffsetVec(offset, 0, bodyYaw). */
    private Vec3d offset(float x, float y, float z) { return new Vec3d(x, y, z).rotateYaw(-renderYawOffset * ((float) Math.PI / 180F)); }

    @Override
    protected void tickAttacks() { /* all attack hits are timed in serverTick (original values) */ }

    public boolean hurtEntitiesAround(Vec3d c, float radius, float dmg, float knockback, boolean fire) {
        boolean flag = false;
        DamageSource src = DamageSource.causeMobDamage(this);
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius))) {
            if (e == this || e instanceof LuxtructosaurusEntity || isOnSameTeam(e) || e.getDistanceSq(c.x, c.y, c.z) > radius * radius) continue;
            if (e instanceof EntityPlayer && (((EntityPlayer) e).capabilities.isCreativeMode || ((EntityPlayer) e).isSpectator())) continue;
            if (e.attackEntityFrom(src, dmg)) {
                flag = true;
                if (fire) e.setFire(10);
                e.knockBack(this, knockback, c.x - e.posX, c.z - e.posZ);
            }
        }
        return flag;
    }

    /** Roar: tephra bombs fall from the cave roof around it (or from high up in the open). */
    private void rainTephra() {
        BlockPos at = new BlockPos(this).add(rand.nextInt(20) - 10, 2, rand.nextInt(20) - 10);
        int top = Math.min(255, (int) posY + 100);
        while (at.getY() < top && !world.getBlockState(at).getMaterial().isSolid()) at = at.up();
        at = at.down();
        TephraEntity t = new TephraEntity(world, this);
        t.setPosition(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        t.setMaxScale(1F + 2F * rand.nextFloat());
        Vec3d v = new Vec3d(rand.nextFloat() - 0.5F, -1, rand.nextFloat() - 0.5F).normalize().scale(rand.nextInt(20) + 20);
        t.shoot(v.x, v.y, v.z, 5 + rand.nextFloat() * 2F, 1 + rand.nextFloat() * 0.5F);
        world.spawnEntity(t);
    }

    /** The roar sends every other mob running. */
    private void scareMobs() {
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(64, 20, 64))) {
            if (e == this || e instanceof LuxtructosaurusEntity || isOnSameTeam(e) || !(e instanceof EntityCreature)) continue;
            EntityCreature m = (EntityCreature) e;
            if (m instanceof DinosaurEntity && ((DinosaurEntity) m).isSitting()) continue;
            m.setAttackTarget(null);
            m.setRevengeTarget(null);
            if (m.onGround) { m.motionX = m.motionX * 0.7 + (rand.nextFloat() - 0.5F) * 0.1F; m.motionZ = m.motionZ * 0.7 + (rand.nextFloat() - 0.5F) * 0.1F; }
            if (m.getNavigator().noPath()) {
                Vec3d away = RandomPositionGenerator.findRandomTargetBlockAwayFrom(m, 30, 7, getPositionVector());
                if (away != null) m.getNavigator().tryMoveToXYZ(away.x, away.y, away.z, 2D);
            }
        }
    }

    /** Fire breath: widening cone of burning damage and fire blocks (burnWithBreath). */
    private void burnWithBreath(float maxDistance) {
        float burned = 0F, w = 1F;
        Vec3d head = headPart.centeredPosition();
        float angle = renderYawOffset + MathHelper.wrapDegrees(rotationYawHead - renderYawOffset);
        boolean grief = net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this);
        while (burned < maxDistance) {
            w++;
            Vec3d at = head.add(new Vec3d(0, 0, burned).rotateYaw(-angle * ((float) Math.PI / 180F)));
            if (grief && rand.nextFloat() < 0.5F * (1F - (maxDistance - burned) / maxDistance)) {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(MathHelper.floor(at.x + (rand.nextFloat() - 0.5F) * 2F * burned), MathHelper.floor(at.y), MathHelper.floor(at.z + (rand.nextFloat() - 0.5F) * 2F * burned));
                while (p.getY() > 1 && canFissureMoveThrough(p)) p.move(net.minecraft.util.EnumFacing.DOWN);
                p.move(net.minecraft.util.EnumFacing.UP);
                if (world.getBlockState(p).getBlock().isReplaceable(world, p)) world.setBlockState(p, Blocks.FIRE.getDefaultState());
            }
            hurtEntitiesAround(at, w, 3F, 0.3F, true);
            burned += w;
        }
    }

    private void tickStompAttack() {
        BlockPos pos = lastStompPos == null ? new BlockPos(this) : lastStompPos;
        if (stompMakesFissures) placeFissureRing(1 + Math.max(0, (int) Math.ceil((20 - postStompTicks) * 2.3F)), pos.getX(), pos.getZ());
        else if (postStompTicks >= 49) for (int i = 0; i < 40; i++) {
            // ground-crack dust ring
            double a = rand.nextDouble() * Math.PI * 2, r = 4 + rand.nextDouble() * 8;
            BlockPos p = new BlockPos(posX + Math.cos(a) * r, posY - 1, posZ + Math.sin(a) * r);
            ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_DUST, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.15, net.minecraft.block.Block.getStateId(world.getBlockState(p)));
        }
    }

    /** Enraged stomps tear Voronoi-cracked fissures of primal magma in an expanding ring. */
    private void placeFissureRing(int width, int cx, int cz) {
        int y0 = (int) (posY + height * 0.5F);
        BlockPos center = new BlockPos(cx, y0, cz);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = -width - 1; i <= width + 1; i++) for (int j = -width - 1; j <= width + 1; j++) {
            p.setPos(cx + i, y0, cz + j);
            double dist = Math.sqrt(p.distanceSq(center));
            if (dist > width + 2 || dist <= width - 2 || !world.isBlockLoaded(p)) continue;
            while (p.getY() > 1 && canFissureMoveThrough(p)) p.move(net.minecraft.util.EnumFacing.DOWN);
            if (placeFissureBlock(p)) ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, p.getX() + rand.nextFloat(), p.getY() + 1.5F, p.getZ() + rand.nextFloat(), 1, 0D, 0D, 0D, 0D);
        }
    }

    private boolean placeFissureBlock(BlockPos.MutableBlockPos pos) {
        float sc = 0.08F;
        VoronoiGenerator.VoronoiInfo info = FISSURES.get2(pos.getX() * sc, pos.getZ() * sc);
        if (info.distance1() - sc * 4 >= info.distance()) return false;
        if (!net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this)) return true;
        int depth = 3, y = pos.getY();
        boolean flag = false;
        for (int i = 0; i <= depth; i++) {
            IBlockState st = world.getBlockState(pos);
            if (pos.getY() <= 1 || st.getBlock() == Blocks.BEDROCK || st.getBlockHardness(world, pos) < 0 || st.getBlock() == ACBlocks.PRIMAL_MAGMA || st.getBlock() == com.pride.alexscaves.misc.ACMisc.FISSURE_PRIMAL_MAGMA) break;
            world.setBlockState(pos, i == depth ? com.pride.alexscaves.misc.ACMisc.FISSURE_PRIMAL_MAGMA.getDefaultState().withProperty(com.pride.alexscaves.misc.MiscBlocks.Fissure.REGEN_HEIGHT, depth) : Blocks.AIR.getDefaultState());
            flag = true;
            pos.move(net.minecraft.util.EnumFacing.DOWN);
        }
        pos.setY(y);
        return flag;
    }

    private boolean canFissureMoveThrough(BlockPos p) {
        IBlockState st = world.getBlockState(p);
        return !st.getMaterial().isSolid() || st.getMaterial() == Material.LEAVES || st.getMaterial() == Material.WOOD || !st.isFullCube();
    }

    /** Walks through trees (LUXTRUCTOSAURUS_BREAKS: leaves, logs, pewen branches) and boils water into stone. */
    private void breakCollidedBlocks() {
        if (ticksExisted % 2 != 0) return;
        boolean grief = net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this);
        if (!(collidedHorizontally || isInWater() || grief)) return;
        if (getAnimation() == ANIMATION_JUMP && getAnimationTick() > 24 && onGround) return;
        AxisAlignedBB bb = getEntityBoundingBox().grow(0.2);
        for (BlockPos p : BlockPos.getAllInBoxMutable(new BlockPos(bb.minX - 1, bb.minY - 1, bb.minZ - 1), new BlockPos(bb.maxX + 1, bb.maxY + 2, bb.maxZ + 1))) {
            IBlockState st = world.getBlockState(p);
            if (grief && (st.getMaterial() == Material.LEAVES || st.getBlock() instanceof net.minecraft.block.BlockLog || st.getBlock() == ACBlocks.PEWEN_LOG || st.getBlock() == ACBlocks.PEWEN_BRANCH || st.getBlock() == ACBlocks.PEWEN_PINES))
                world.destroyBlock(p, rand.nextFloat() < 0.3F);
            if (st.getMaterial() == Material.WATER) { world.setBlockState(p, Blocks.STONE.getDefaultState()); world.playEvent(1501, p, 0); }
        }
    }

    // ------------------------------------------------------------------ client effects
    private Vec3d rot(Vec3d v, float pitch, float yaw) { return v.rotatePitch(-pitch * ((float) Math.PI / 180F)).rotateYaw(-yaw * ((float) Math.PI / 180F)); }

    private void clientEffects() {
        if (isEntityAlive()) {
            if (isEnraged()) {
                if (rand.nextInt(8) == 0) world.spawnParticle(EnumParticleTypes.DRIP_LAVA, posX + (rand.nextDouble() - 0.5) * width, posY + height * (0.3 + rand.nextDouble() * 0.6), posZ + (rand.nextDouble() - 0.5) * width, 0, 0, 0);
                if (rand.nextInt(3) == 0) world.spawnParticle(EnumParticleTypes.LAVA, posX + (rand.nextDouble() - 0.5) * width, posY + rand.nextDouble() * height, posZ + (rand.nextDouble() - 0.5) * width, 0, 0, 0);
                if (getAnimation() == ANIMATION_RIGHT_WHIP || getAnimation() == ANIMATION_LEFT_WHIP) {
                    Vec3d tail = tailPart3.centeredPosition();
                    ACParticles.dino(world, 61, tail.x + (rand.nextFloat() - 0.5F) * 2, tail.y + 0.5, tail.z + (rand.nextFloat() - 0.5F) * 2, (rand.nextFloat() - 0.5F) * 0.1F, rand.nextFloat() * 0.1F, (rand.nextFloat() - 0.5F) * 0.1F);
                }
            }
            if (getAnimation() == ANIMATION_SPEW_FLAMES && getAnimationTick() > 10 && getAnimationTick() < 70) {
                // the flame stream: seven jets fanned 10 degrees apart, out of the mouth
                Vec3d head = headPart.centeredPosition();
                float flameRot = renderYawOffset + MathHelper.wrapDegrees(rotationYawHead - renderYawOffset);
                Vec3d mouth = head.add(rot(new Vec3d(0, 0.2, 1.4), 0, flameRot));
                for (int i = -3; i <= 3; i++) {
                    Vec3d d = rot(new Vec3d(0, rand.nextFloat() * 0.2F - 0.1F, rand.nextFloat() * 0.5F + 0.5F), (rand.nextFloat() - 0.5F) * 5F, flameRot + i * 10);
                    ACParticles.dino(world, 61, mouth.x, mouth.y, mouth.z, d.x, d.y - 0.08, d.z);
                }
                if (rand.nextBoolean()) ACParticles.dino(world, 60, mouth.x, mouth.y, mouth.z, (rand.nextFloat() - 0.5F) * 0.1, 0.05, (rand.nextFloat() - 0.5F) * 0.1);
            }
            if (getAnimation() == ANIMATION_JUMP && getAnimationTick() > 25 && onGround && !prevOnGround) screenShake = Math.max(screenShake, 3F);
            if (getAnimation() == ANIMATION_ROAR && getAnimationTick() > 5 && getAnimationTick() < 50) screenShake = Math.max(screenShake, 1.5F);
            if (getAnimation() == ANIMATION_ROAR && getAnimationTick() > 10 && getAnimationTick() < 45 && rand.nextBoolean()) {
                Vec3d head = headPart.centeredPosition();
                ACParticles.dino(world, 63, head.x + rand.nextGaussian(), head.y + rand.nextGaussian(), head.z + rand.nextGaussian(), rand.nextGaussian() * 0.1, 0.1, rand.nextGaussian() * 0.1);
            }
            if (ticksExisted % 20 == 0) {
                EntityPlayer me = com.pride.alexscaves.AlexsCaves.PROXY.clientPlayer();
                if (me != null && me.getDistanceSq(this) < 80 * 80) ACParticles.dino(world, 69, posX, posY, posZ, 1, 0, 0);
            }
        }
    }

    private void snortParticles() {
        Vec3d head = headPart.centeredPosition();
        for (float side : new float[]{-0.25F, 0.25F}) {
            Vec3d d = rot(new Vec3d(side, 0.5F, 0.75F), rotationPitch, rotationYawHead);
            Vec3d n = head.add(d);
            ACParticles.dino(world, 60, n.x, n.y, n.z, d.x * 0.1, d.y * 0.1, d.z * 0.1);
        }
    }

    @Override
    protected void onStep() {
        playSound(ACSounds.get("luxtructosaurus_step"), screenShake <= 1F ? 4F : 2F, 1F);
        screenShake = Math.max(screenShake, 3F);
        if (world.isRemote) {
            IBlockState below = world.getBlockState(new BlockPos(this).down());
            for (int i = 0; i < 12; i++) world.spawnParticle(EnumParticleTypes.BLOCK_DUST, posX + (rand.nextDouble() - 0.5) * width, posY, posZ + (rand.nextDouble() - 0.5) * width, 0, 0.15, 0, net.minecraft.block.Block.getStateId(below));
        }
    }

    // ------------------------------------------------------------------ death
    /** Epic death: stays standing, plays ANIMATION_EPIC_DEATH, crumbles into ash at 100-110, flings glowing loot. */
    @Override
    protected void onDeathUpdate() {
        deathTime++;
        if (getAnimation() != ANIMATION_EPIC_DEATH) { setAnimation(ANIMATION_EPIC_DEATH); setAnimationTick(0); }
        setEnraged(true);
        rotationPitch = 0;
        rotationYawHead = rotationYaw;
        motionX = motionZ = 0;
        if (world.isRemote) {
            int t = getAnimationTick();
            if (t < 100 && rand.nextInt(3) == 0) ACParticles.dino(world, 63, posX + (rand.nextDouble() - 0.5) * width, posY + rand.nextDouble() * height, posZ + (rand.nextDouble() - 0.5) * width, 0, 0.05, 0);
            if (t >= 70 && t < 100) screenShake = Math.max(screenShake, (t - 70) / 10F);
            if (t == 100) ACParticles.dino(world, 64, posX, posY + height * 0.5, posZ, 0, 0, 0);
            if (t >= 100 && t <= 110) {
                for (int i = 0; i < 50; i++) {
                    SauropodPart part = allParts[rand.nextInt(allParts.length + 3) % allParts.length];
                    boolean body = rand.nextInt(3) == 0;
                    Vec3d c = body ? getPositionVector().addVector(0, height * 0.5, 0) : part.centeredPosition();
                    float sz = body ? width * 0.5F : part.width;
                    ACParticles.dino(world, 62, c.x + (rand.nextFloat() - 0.5F) * sz * 2, c.y + (rand.nextFloat() - 0.5F) * sz * 2, c.z + (rand.nextFloat() - 0.5F) * sz * 2,
                            0.3F - rand.nextFloat() * 0.1F - 0.1F, 0.2F - rand.nextFloat() * 0.1F, 0.3F - rand.nextFloat() * 0.1F - 0.1F);
                }
            }
        } else if (getAnimationTick() > 110 || deathTime > 140) {
            if (!droppedLoot) {
                droppedLoot = true;
                List<ItemStack> loot = new ArrayList<>();
                loot.add(new ItemStack(ACItems.TECTONIC_SHARD));
                loot.add(new ItemStack(ACItems.HEAVY_BONE, 4 + rand.nextInt(3)));
                loot.add(new ItemStack(ACItems.TOUGH_HIDE, 2 + rand.nextInt(3)));
                loot.add(new ItemStack(ACBlocks.VOLCANIC_CORE));
                for (ItemStack s : loot) for (int i = 0; i < s.getCount(); i++) {
                    ItemStack one = s.copy(); one.setCount(1);
                    EntityItem it = new EntityItem(world, posX + 3F - 6F * rand.nextFloat(), posY + 4, posZ + 3F - 6F * rand.nextFloat(), one);
                    Vec3d d = new Vec3d(1F - rand.nextFloat(), 0, 1F - rand.nextFloat()).normalize().scale(rand.nextFloat() * 0.4F + 0.4F);
                    it.motionX = d.x; it.motionY = 0.2; it.motionZ = d.z;
                    it.setGlowing(true);
                    it.setDefaultPickupDelay();
                    it.lifespan = Integer.MAX_VALUE;
                    world.spawnEntity(it);
                }
                int xp = experienceValue;
                while (xp > 0) { int s = net.minecraft.entity.item.EntityXPOrb.getXPSplit(xp); xp -= s; world.spawnEntity(new net.minecraft.entity.item.EntityXPOrb(world, posX, posY + 3, posZ, s)); }
                for (EntityPlayer p : world.getEntitiesWithinAABB(EntityPlayer.class, getEntityBoundingBox().grow(64)))
                    p.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("entity.alexscaves.luxtructosaurus.slain_message").setStyle(new net.minecraft.util.text.Style().setColor(net.minecraft.util.text.TextFormatting.GOLD)), true);
            }
            world.setEntityState(this, (byte) 60);
            setDead();
        }
    }

    @Override protected void dropFewItems(boolean hit, int looting) { /* thrown out by the death sequence */ }
    @Override protected boolean canDropLoot() { return false; }

    // ------------------------------------------------------------------ misc
    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (src == DamageSource.IN_WALL) return false;
        if (reducedDamageTicks > 0) amount *= 0.35F;
        if (src.isProjectile()) amount *= 0.55F;
        if (src.getImmediateSource() instanceof DinosaurEntity) amount *= 0.65F;
        if (src.getTrueSource() instanceof net.minecraft.entity.monster.EntityGolem) amount *= 0.5F;
        boolean hurt = super.attackEntityFrom(src, amount);
        if (hurt && reducedDamageTicks == 0) reducedDamageTicks = 10;
        return hurt;
    }

    public boolean isEnraged() { return dataManager.get(ENRAGED); }
    public void setEnraged(boolean b) { dataManager.set(ENRAGED, b); }
    public float getEnragedProgress(float pt) { return (prevEnragedProgress + (enragedProgress - prevEnragedProgress) * pt) * 0.05F; }

    @Override public void addTrackingPlayer(EntityPlayerMP p) { super.addTrackingPlayer(p); bossInfo.addPlayer(p); }
    @Override public void removeTrackingPlayer(EntityPlayerMP p) { super.removeTrackingPlayer(p); bossInfo.removePlayer(p); }
    @Override public void setCustomNameTag(String name) { super.setCustomNameTag(name); bossInfo.setName(getDisplayName()); }
    @Override public boolean isNonBoss() { return false; }
    @Override protected boolean canDespawn() { return false; }
    @Override public net.minecraft.entity.EnumCreatureAttribute getCreatureAttribute() { return net.minecraft.entity.EnumCreatureAttribute.UNDEAD; }
    @Override public void playLivingSound() { if (tryAnimation(ANIMATION_SPEAK)) playSound(ACSounds.get("luxtructosaurus_idle"), 4F, 1F); }
    @Override public int getTalkInterval() { return 200; }
    @Override protected String stepSound() { return "luxtructosaurus_step"; }
    @Override protected String stompSound() { return "luxtructosaurus_stomp"; }
    @Override protected String kickSound() { return "luxtructosaurus_kick"; }
    @Override protected String tailSound() { return "luxtructosaurus_tail"; }
    @Override protected float stompDamage() { return attackDamage() * 1.2F; }
    @Override public boolean isBreedingItem(ItemStack s) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("luxtructosaurus_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("luxtructosaurus_death"); }
    @Override protected float getSoundVolume() { return 3F; }
    @Override public boolean isPotionApplicable(net.minecraft.potion.PotionEffect e) { return e.getPotion() != com.pride.alexscaves.registry.ACPotions.STUNNED && super.isPotionApplicable(e); }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("EnragedFor", enragedFor); }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); enragedFor = t.getInteger("EnragedFor"); if (hasCustomName()) bossInfo.setName(getDisplayName()); }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 60) {
            ACParticles.dino(world, 69, posX, posY, posZ, 0, 0, 0);
            ACParticles.dino(world, 64, posX, posY + height * 0.5, posZ, 0, 0, 0);
            for (int i = 0; i < 60; i++) world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, posX + (rand.nextDouble() - 0.5) * width, posY + rand.nextDouble() * height, posZ + (rand.nextDouble() - 0.5) * width, rand.nextGaussian() * 0.05, 0.1, rand.nextGaussian() * 0.05);
            for (int i = 0; i < 40; i++) ACParticles.dino(world, 61, posX + (rand.nextDouble() - 0.5) * width, posY + rand.nextDouble() * height * 0.5, posZ + (rand.nextDouble() - 0.5) * width, rand.nextGaussian() * 0.1, 0.1, rand.nextGaussian() * 0.1);
        } else super.handleStatusUpdate(id);
    }
}
