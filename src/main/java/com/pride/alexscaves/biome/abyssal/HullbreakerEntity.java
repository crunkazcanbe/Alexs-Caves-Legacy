package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Hullbreaker: the Abyssal Chasm's giant anglerfish-whale. Anything that glows in the dark water (glowing
 * effect, lanternfish, gossamer worms, a submarine with its floodlights on) draws its interest; it circles and
 * studies it, its lure pulsing brighter, until curiosity tips into an attack: bites, and head bashes that
 * crush blocks and submarine hulls. Dies in a long sequence spitting out the wrecks it swallowed.
 */
public class HullbreakerEntity extends SwimmingMob implements IMob, IAnimatedMob {
    public static final Animation ANIMATION_PUZZLE = Animation.create(60);
    public static final Animation ANIMATION_BITE = Animation.create(20);
    public static final Animation ANIMATION_BASH = Animation.create(25);
    public static final Animation ANIMATION_DIE = Animation.create(50);
    private static final DataParameter<Integer> INTEREST = EntityDataManager.createKey(HullbreakerEntity.class, DataSerializers.VARINT);

    public final Part headPart, tail1Part, tail2Part, tail3Part, tail4Part;
    public final Part[] allParts;
    private final float[] yawBuffer = new float[128];
    private int yawPointer = -1;
    private Animation animation = NO_ANIMATION;
    private int animationTick;
    private float pulse, prevPulse;
    private final List<ItemStack> deathItems = new ArrayList<>();
    private boolean collectedLoot;
    private int blockBreakCooldown;

    public HullbreakerEntity(World w) {
        super(w);
        setSize(4.65F, 4.5F);
        swimAccel = 0.06F;
        experienceValue = 60;
        headPart = new Part(this, 3, 2);
        tail1Part = new Part(this, 2, 2);
        tail2Part = new Part(tail1Part, 2, 1.5F);
        tail3Part = new Part(tail2Part, 2.5F, 1.5F);
        tail4Part = new Part(tail3Part, 1.5F, 1F);
        allParts = new Part[]{headPart, tail1Part, tail2Part, tail3Part, tail4Part};
        ignoreFrustumCheck = true;
    }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(INTEREST, 0); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(16);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(400);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.6);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(80);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }

    /** HullbreakerEntity.GLOWING_TARGET */
    public static boolean glowing(EntityLivingBase e) {
        if (!e.isInWater() || !e.isEntityAlive()) return false;
        if (e.isPotionActive(MobEffects.GLOWING) || e instanceof LanternfishEntity || e instanceof GossamerWormEntity || e instanceof DeepOneMageEntity) return true;
        return e.getRidingEntity() instanceof SubmarineEntity && ((SubmarineEntity) e.getRidingEntity()).areLightsOn();
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new Melee());
        tasks.addTask(1, new Inspect());
        tasks.addTask(2, new RandomSwimGoal(this, 10, 35, 15, 1.0));
        tasks.addTask(3, new EntityAILookIdle(this));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 16F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    public int getInterestLevel() { return dataManager.get(INTEREST); }
    public void setInterestLevel(int i) { dataManager.set(INTEREST, i); }
    public float getPulseAmount(float pt) { return (prevPulse + (pulse - prevPulse) * pt) * 0.2F; }

    // ------------------------------------------------------------ animation
    @Override public int getAnimationTick() { return animationTick; }
    @Override public void setAnimationTick(int t) { animationTick = t; }
    @Override public Animation getAnimation() { return animation; }
    @Override public void setAnimation(Animation a) { animation = a == null ? NO_ANIMATION : a; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_PUZZLE, ANIMATION_BITE, ANIMATION_BASH, ANIMATION_DIE}; }
    @Override public boolean tryAnimation(Animation a) {
        if (world.isRemote || animation != NO_ANIMATION) return false;
        AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }

    @Override
    public void onUpdate() {
        tickMultipart();
        super.onUpdate();
        // only one hullbreaker per stretch of chasm (spawn rule: max group 1)
        if (!world.isRemote && ticksExisted == 2 && !isNoDespawnRequired() && world.getEntitiesWithinAABB(HullbreakerEntity.class, getEntityBoundingBox().grow(96)).size() > 1) setDead();
        renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, renderYawOffset, 5F);
        prevPulse = pulse;
        pulse += getInterestLevel() * 0.45F;
        if (!world.isRemote && isInWater() && !world.getBlockState(new BlockPos(posX, posY + height - 1, posZ)).getMaterial().isLiquid()) motionY -= 0.05;
        if (animation == ANIMATION_BASH && animationTick > 10 && animationTick <= 20) breakBlocks();
        if (blockBreakCooldown > 0) blockBreakCooldown--;
        AnimationHandler.INSTANCE.updateAnimations(this);
    }

    // SwimmingMob uses deltaY*25 for small fish; the whale pitches far less
    @Override public float getFishPitch(float pt) { return super.getFishPitch(pt) * 0.08F; }

    private void breakBlocks() {
        if (blockBreakCooldown-- > 0 || world.isRemote || !world.getGameRules().getBoolean("mobGriefing") || !(getAttackTarget() instanceof EntityPlayer)) return;
        Vec3d look = getLook(1F);
        AxisAlignedBB box = headPart.box().grow(1.2).offset(look.x, look.y, look.z);
        boolean any = false;
        for (BlockPos p : BlockPos.getAllInBoxMutable(new BlockPos(box.minX, box.minY - 1, box.minZ), new BlockPos(box.maxX, box.maxY + 1, box.maxZ))) {
            IBlockState s = world.getBlockState(p);
            if (s.getMaterial().isLiquid() || s.getMaterial() == net.minecraft.block.material.Material.AIR) continue;
            if (s.getBlockHardness(world, p) < 0 || s.getBlock().getExplosionResistance(world, p, this, null) > 15) continue;
            world.destroyBlock(p.toImmutable(), true);
            any = true;
        }
        if (any) { motionX *= 0.6; motionZ *= 0.6; blockBreakCooldown = 3; }
    }

    private void tickMultipart() {
        if (yawPointer == -1) for (int i = 0; i < yawBuffer.length; i++) yawBuffer[i] = renderYawOffset;
        if (++yawPointer == yawBuffer.length) yawPointer = 0;
        yawBuffer[yawPointer] = renderYawOffset;
        Vec3d center = new Vec3d(posX, posY + height * 0.5, posZ);
        headPart.setPosCenteredY(rot(new Vec3d(0, 0, 3.5), fishPitch * 0.08F + rotationPitch, rotationYawHead).add(center));
        tail1Part.setPosCenteredY(rot(new Vec3d(swimDegree(1F, 4), 0, -3.5), fishPitch * 0.08F, getYawFromBuffer(2, 1F)).add(center));
        tail2Part.setPosCenteredY(rot(new Vec3d(swimDegree(1F, 3), 0, -2), fishPitch * 0.08F, getYawFromBuffer(4, 1F)).add(tail1Part.centeredPosition()));
        tail3Part.setPosCenteredY(rot(new Vec3d(swimDegree(2F, 2), 0, -2.65), fishPitch * 0.08F, getYawFromBuffer(6, 1F)).add(tail2Part.centeredPosition()));
        tail4Part.setPosCenteredY(rot(new Vec3d(swimDegree(1.5F, 1), 0, -3), fishPitch * 0.08F, getYawFromBuffer(8, 1F)).add(tail3Part.centeredPosition()));
    }

    private double swimDegree(float width, float sinOffset) {
        double move = Math.cos(limbSwing * 0.33F + sinOffset) * limbSwingAmount * width * 0.8F;
        double idle = Math.sin(ticksExisted * 0.05F + sinOffset) * width * 0.5F;
        return (move + idle * (1 - limbSwingAmount)) * (1 - land.get(1F));
    }

    private static Vec3d rot(Vec3d v, float xRot, float yRot) { return v.rotatePitch(-xRot * 0.017453292F).rotateYaw(-yRot * 0.017453292F); }

    public float getYawFromBuffer(int pointer, float pt) {
        int i = yawPointer - pointer & 127, j = yawPointer - pointer - 1 & 127;
        float d0 = yawBuffer[j];
        return d0 + (yawBuffer[i] - d0) * pt;
    }

    // ------------------------------------------------------------ AI
    class Melee extends EntityAIBase {
        Melee() { setMutexBits(3); }
        public boolean shouldExecute() { return getAttackTarget() != null && getAttackTarget().isEntityAlive(); }
        public void startExecuting() { setInterestLevel(6); }
        public void resetTask() { setInterestLevel(0); }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            double d = getDistance(t);
            float f = width + t.width;
            if (d < f + 7 && animation == NO_ANIMATION) {
                if (tryAnimation(rand.nextBoolean() && canEntityBeSeen(t) ? ANIMATION_BITE : ANIMATION_BASH) && isInWater()) playSound(ACSounds.get("hullbreaker_attack"), 3F, 1F);
            }
            if (d > f + 2) { getLookHelper().setLookPositionWithEntity(t, 10F, 10F); if (ticksExisted % 5 == 0) getNavigator().tryMoveToEntityLiving(t, 1.6); }
            if (animation == ANIMATION_BITE && animationTick > 10 && animationTick <= 14) hit(t, 1F);
            if (animation == ANIMATION_BASH && animationTick > 10 && animationTick <= 12) hit(t, 1.5F);
            if (t.getRidingEntity() instanceof SubmarineEntity) ((SubmarineEntity) t.getRidingEntity()).alert();
        }
        private void hit(EntityLivingBase t, float mult) {
            if (canEntityBeSeen(t) && getDistance(t) < width + t.width + 5) {
                float dmg = (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * mult;
                t.attackEntityFrom(DamageSource.causeMobDamage(HullbreakerEntity.this), dmg);
                t.knockBack(HullbreakerEntity.this, 0.8F + 0.5F * mult, posX - t.posX, posZ - t.posZ);
                Entity v = t.getRidingEntity();
                if (v != null) { v.motionX = t.motionX; v.motionY = t.motionY; v.motionZ = t.motionZ; v.attackEntityFrom(DamageSource.causeMobDamage(HullbreakerEntity.this), dmg * 0.5F); }
            }
        }
    }

    /** HullbreakerInspectMobGoal: circle and stare at glowing things, growing more interested each phase. */
    class Inspect extends EntityAIBase {
        EntityLivingBase inspecting;
        boolean clockwise, staring;
        int phase, maxPhase;
        float circleAngle;
        Inspect() { setMutexBits(3); }
        public boolean shouldExecute() {
            if (rand.nextInt(60) != 0 && world.getTotalWorldTime() % 10 != 0) return false;
            EntityLivingBase best = null;
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(80), HullbreakerEntity::glowing)) {
                if (e == HullbreakerEntity.this || e instanceof HullbreakerEntity) continue;
                if ((best == null || e.getDistanceSq(HullbreakerEntity.this) < best.getDistanceSq(HullbreakerEntity.this)) && canEntityBeSeen(e)) best = e;
            }
            inspecting = best;
            return best != null;
        }
        public boolean shouldContinueExecuting() { return inspecting != null && inspecting.isEntityAlive() && (getAttackTarget() == null || !getAttackTarget().isEntityAlive()); }
        public void startExecuting() { staring = true; clockwise = rand.nextBoolean(); phase = 0; maxPhase = 60; circleAngle = rand.nextFloat() * 360F; }
        public void resetTask() { inspecting = null; }
        public void updateTask() {
            if (getInterestLevel() >= 5 && glowing(inspecting)) {
                if (!(inspecting instanceof EntityPlayer) || !((EntityPlayer) inspecting).capabilities.isCreativeMode) setAttackTarget(inspecting);
                inspecting = null;
                return;
            }
            if (rand.nextInt(20) == 0 && !glowing(inspecting)) { inspecting = null; return; }
            if (animation == ANIMATION_PUZZLE && animationTick > 50) phase = maxPhase;
            if (phase++ > maxPhase) {
                setInterestLevel(getInterestLevel() + 1);
                staring = rand.nextBoolean() && !staring;
                phase = 0;
                maxPhase = staring ? 120 : 160;
            }
            double d = getDistance(inspecting);
            if (staring) {
                getLookHelper().setLookPositionWithEntity(inspecting, 10F, 10F);
                getNavigator().clearPath();
                if (d < 18) tryAnimation(ANIMATION_PUZZLE);
                else if (ticksExisted % 10 == 0) getNavigator().tryMoveToEntityLiving(inspecting, 0.8);
            } else if (ticksExisted % 10 == 0) {
                circleAngle += clockwise ? 18F : -18F;
                double r = 14 + getInterestLevel();
                double x = inspecting.posX + Math.cos(Math.toRadians(circleAngle)) * r, z = inspecting.posZ + Math.sin(Math.toRadians(circleAngle)) * r;
                getNavigator().tryMoveToXYZ(x, inspecting.posY + 1, z, 1.0);
            }
        }
    }

    // ------------------------------------------------------------ death: long sequence, spits out loot
    @Override
    protected void onDeathUpdate() {
        deathTime++;
        if (animation != ANIMATION_DIE) { animation = ANIMATION_DIE; animationTick = Math.min(animationTick, 0); }
        rotationPitch = 0;
        if (animationTick < ANIMATION_DIE.getDuration() - 1) animationTick++;
        if (!world.isRemote) {
            if (!collectedLoot) {
                collectedLoot = true;
                deathItems.add(new ItemStack(AbyssalItems.SEA_GLASS_SHARDS, 2 + rand.nextInt(4)));
                deathItems.add(new ItemStack(ACBlocks.SCRAP_METAL, 2 + rand.nextInt(3)));
                deathItems.add(com.pride.alexscaves.copper.ACCopper.ingot(2 + rand.nextInt(7)));
                deathItems.add(new ItemStack(AbyssalItems.IMMORTAL_EMBRYO));
                deathItems.add(new ItemStack(com.pride.alexscaves.copper.ACCopper.ENIGMATIC_ENGINE));
            }
            if (deathTime > 10 && deathTime % 7 == 0 && !deathItems.isEmpty()) spit(deathItems.remove(rand.nextInt(deathItems.size())));
            if (deathTime > 50) {
                for (ItemStack s : deathItems) spit(s);
                deathItems.clear();
                if (recentlyHit > 0) dropExperience();
                setDead();
            }
        }
    }

    private void dropExperience() {
        int xp = experienceValue;
        while (xp > 0) { int i = net.minecraft.entity.item.EntityXPOrb.getXPSplit(xp); xp -= i; world.spawnEntity(new net.minecraft.entity.item.EntityXPOrb(world, posX, posY + 1, posZ, i)); }
    }

    private void spit(ItemStack s) {
        Vec3d look = new Vec3d(getLook(1F).x, 0, getLook(1F).z);
        Vec3d mouth = headPart.centeredPosition().add(look.scale(-0.5));
        EntityItem item = new EntityItem(world, mouth.x, mouth.y + 0.5, mouth.z, s);
        Vec3d v = look.addVector(rand.nextFloat() * 0.2 - 0.1, rand.nextFloat() * 0.2 - 0.1, rand.nextFloat() * 0.2 - 0.1).normalize().scale(0.8 + rand.nextFloat() * 0.3);
        item.motionX = v.x; item.motionY = v.y; item.motionZ = v.z;
        item.setGlowing(true);
        item.setDefaultPickupDelay();
        world.spawnEntity(item);
    }

    @Override protected void dropFewItems(boolean hit, int looting) {}
    @Override public boolean isNonBoss() { return false; }
    @Override protected boolean breathesWater() { return true; }
    @Override public float getEyeHeight() { return height * 0.45F; }
    @Override public boolean getCanSpawnHere() { return super.getCanSpawnHere() && posY < 40 && world.getEntitiesWithinAABB(HullbreakerEntity.class, getEntityBoundingBox().grow(96)).isEmpty(); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(isInWater() ? "hullbreaker_idle" : "hullbreaker_land_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get(isInWater() ? "hullbreaker_hurt" : "hullbreaker_land_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get(isInWater() ? "hullbreaker_death" : "hullbreaker_land_death"); }
    @Override protected float getSoundVolume() { return 4F; }

    @Override
    public boolean attackEntityFrom(DamageSource s, float a) {
        if (s.isProjectile()) a *= 0.35F;
        return super.attackEntityFrom(s, a);
    }

    /** Positional body segment (HullbreakerPartEntity) used by the model chain and the bash hitbox. */
    public static class Part {
        private final Object connectedTo;
        private final HullbreakerEntity parent;
        public final float width, height;
        public double x, y, z, prevX, prevY, prevZ;
        Part(Object connectedTo, float w, float h) {
            this.connectedTo = connectedTo; this.width = w; this.height = h;
            this.parent = connectedTo instanceof Part ? ((Part) connectedTo).parent : (HullbreakerEntity) connectedTo;
        }
        void setPosCenteredY(Vec3d c) { prevX = x; prevY = y; prevZ = z; x = c.x; y = c.y - height * 0.5; z = c.z; }
        Vec3d centeredPosition() { return new Vec3d(x, y + height * 0.5, z); }
        Vec3d centeredPosition(float pt) { return new Vec3d(prevX + (x - prevX) * pt, prevY + (y - prevY) * pt + height * 0.5, prevZ + (z - prevZ) * pt); }
        AxisAlignedBB box() { return new AxisAlignedBB(x - width / 2, y, z - width / 2, x + width / 2, y + height, z + width / 2); }
        public float calculateAnimationAngle(float pt, boolean pitch) {
            HullbreakerEntity p = parent;
            float parentRot = p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt;
            Vec3d connection = connectedTo instanceof Part ? ((Part) connectedTo).centeredPosition(pt)
                    : new Vec3d(p.prevPosX + (p.posX - p.prevPosX) * pt, p.prevPosY + (p.posY - p.prevPosY) * pt + p.height * 0.5, p.prevPosZ + (p.posZ - p.prevPosZ) * pt);
            Vec3d center = centeredPosition(pt);
            Vec3d back = center.add(connection.subtract(center).normalize().scale(-width));
            double d0 = connection.x - back.x, d1 = connection.y - back.y, d2 = connection.z - back.z;
            if (pitch) return MathHelper.wrapDegrees((float) (-(MathHelper.atan2(d1, MathHelper.sqrt(d0 * d0 + d2 * d2)) * 180F / Math.PI))) * 0.35F;
            return (float) (MathHelper.atan2(d2, d0) * 57.2957763671875D) - 90F - parentRot;
        }
    }
}
