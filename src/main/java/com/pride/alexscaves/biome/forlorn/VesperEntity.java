package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Vesper: a giant cave bat-thing. Sleeps hanging from the ceiling until something walks underneath, then dives,
 * bites, orbits and dives again (VesperAttackGoal). Underzealots sacrifice vespers to summon the Forsaken.
 */
public class VesperEntity extends ForlornMob implements Sacrifice {
    private static final DataParameter<Boolean> FLYING = EntityDataManager.createKey(VesperEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> HANGING = EntityDataManager.createKey(VesperEntity.class, DataSerializers.BOOLEAN);
    public static final Animation ANIMATION_BITE = Animation.create(13);
    private final Progress fly = new Progress(5F), sleep = new Progress(5F), captured = new Progress(5F);
    private final Flier flier = new Flier();
    private Vec3d orbitFrom, wander;
    private int orbitTime, maxOrbit = 80, groundedFor, sacrificeTime, flapTime, hangSearch;
    private boolean beingSacrificed;

    public VesperEntity(World w) { super(w, "vesper"); setSize(1.2F, 1.65F); experienceValue = 8; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(FLYING, false); dataManager.register(HANGING, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(52);
    }

    @Override
    protected void initEntityAI() {
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        // VesperTargetUnderneathEntities: only notices what walks below it (or anything once awake)
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, 10, true, false, p -> !isHanging() || (p != null && p.posY < posY && Math.abs(p.posX - posX) < 6 && Math.abs(p.posZ - posZ) < 6)));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, GloomothEntity.class, 20, true, false, null));
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_BITE}; }

    public boolean isFlying() { return dataManager.get(FLYING); }
    public boolean isHanging() { return dataManager.get(HANGING); }
    public float getFlyProgress(float pt) { return fly.get(pt); }
    public float getSleepProgress(float pt) { return sleep.get(pt); }
    public float getCapturedProgress(float pt) { return captured.get(pt); }
    public float getFlightPitch(float pt) { return flier.pitch(pt); }
    public float getFlightRoll(float pt) { return flier.roll(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        fly.tick(isFlying());
        sleep.tick(isHanging());
        captured.tick(isRiding());
        flier.tick(this);
        if (world.isRemote) return;
        if (isRiding()) { dataManager.set(FLYING, false); dataManager.set(HANGING, false); tickSacrifice(); return; }
        if (isHanging()) {
            setNoGravity(true);
            motionX = motionY = motionZ = 0;
            BlockPos ceil = new BlockPos(posX, posY + height + 0.2, posZ);
            if (!world.getBlockState(ceil).isSideSolid(world, ceil, net.minecraft.util.EnumFacing.DOWN) || getAttackTarget() != null || hurtTime > 0) {
                dataManager.set(HANGING, false); dataManager.set(FLYING, true);
                playSound(ACSounds.get("vesper_scream"), 2F, 1F);
            }
            return;
        }
        EntityLivingBase t = getAttackTarget();
        if (groundedFor > 0) { groundedFor--; dataManager.set(FLYING, false); }
        else if (!isFlying()) dataManager.set(FLYING, true);
        setNoGravity(isFlying());
        if (isFlying() && --flapTime <= 0) { flapTime = 10 + rand.nextInt(6); playSound(ACSounds.get("vesper_flap"), 0.8F, 1F); }
        if (t != null && t.isEntityAlive()) {
            Vec3d goal;
            if (orbitFrom == null) goal = t.getPositionEyes(1F);
            else if (orbitTime < maxOrbit) {
                orbitTime++;
                float zoom = 1F - orbitTime / (float) maxOrbit;
                double a = orbitTime * 0.12 + getEntityId();
                double r = 3 + zoom * 5;
                goal = orbitFrom.addVector(Math.cos(a) * r, 4 + zoom * 3, Math.sin(a) * r);
            } else { orbitTime = 0; orbitFrom = null; goal = t.getPositionEyes(1F); }
            if (isFlying()) Flier.steer(this, goal, 0.07);
            else getNavigator().tryMoveToEntityLiving(t, 1D);
            getLookHelper().setLookPositionWithEntity(t, 30, 30);
            if (getDistance(t) < (width + t.width) + 0.5F) {
                if (getAnimation() == NO_ANIMATION) tryAnimation(ANIMATION_BITE);
            }
            if (getAnimation() == ANIMATION_BITE && getAnimationTick() == 8 && canEntityBeSeen(t)) {
                boolean blocking = t.isActiveItemStackBlocking();
                hitIfClose(t, 1F, 1F);
                maxOrbit = 60 + rand.nextInt(80);
                orbitFrom = t.getPositionEyes(1F);
                if (blocking) { groundedFor = 60 + rand.nextInt(40); dataManager.set(FLYING, false); orbitFrom = null; }
            }
        } else if (isFlying()) {
            // look for a ceiling to hang from, else wander through the dark
            if (++hangSearch % 40 == 0) {
                BlockPos up = new BlockPos(this);
                for (int i = 0; i < 16 && world.isAirBlock(up.up()); i++) up = up.up();
                if (!world.isAirBlock(up.up()) && world.getBlockState(up.up()).isSideSolid(world, up.up(), net.minecraft.util.EnumFacing.DOWN) && rand.nextInt(3) == 0) wander = new Vec3d(up.getX() + 0.5, up.getY() + 1 - height, up.getZ() + 0.5);
                else { BlockPos p = new BlockPos(this).add(rand.nextInt(20) - 10, rand.nextInt(10) - 4, rand.nextInt(20) - 10); if (world.isAirBlock(p)) wander = new Vec3d(p).addVector(0.5, 0.5, 0.5); }
            }
            if (wander != null) {
                Flier.steer(this, wander, 0.04);
                if (getDistanceSq(wander.x, wander.y, wander.z) < 0.6 && !world.isAirBlock(new BlockPos(posX, posY + height + 0.2, posZ))) {
                    dataManager.set(HANGING, true); dataManager.set(FLYING, false); wander = null;
                    setPosition(Math.floor(posX) + 0.5, Math.floor(posY + height + 0.2) - height, Math.floor(posZ) + 0.5);
                }
            }
        }
        if (isFlying()) { motionX *= 0.91; motionY *= 0.91; motionZ *= 0.91; }
    }

    private void tickSacrifice() {
        if (!beingSacrificed) return;
        if (--sacrificeTime < 10) world.setEntityState(this, (byte) 61);
        if (sacrificeTime < 0) {
            if (getRidingEntity() instanceof UnderzealotEntity) ((UnderzealotEntity) getRidingEntity()).postSacrifice();
            dismountRidingEntity();
            ForsakenEntity f = new ForsakenEntity(world);
            f.copyLocationAndAnglesFrom(this);
            world.spawnEntity(f);
            f.summoned();
            setDead();
        }
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 61) for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX + rand.nextGaussian() * 0.5, posY + rand.nextFloat() * height, posZ + rand.nextGaussian() * 0.5, 0, 0.05, 0);
        else super.handleStatusUpdate(id);
    }

    @Override public boolean isValidSacrifice(int fromGround) { return fromGround < (isHanging() ? 3 : 9); }
    @Override public void triggerSacrificeIn(int t) { beingSacrificed = true; sacrificeTime = t; }

    @Override public void fall(float d, float m) {}
    @Override public int getTalkInterval() { return isHanging() ? 80 : 140; }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(isHanging() ? "vesper_quiet_idle" : "vesper_idle"); }
    @Override protected boolean canDespawn() { return !beingSacrificed; }
    @Override protected void dropFewItems(boolean hit, int looting) { int g = rand.nextInt(3); if (g > 0) dropItem(ForlornItems.GUANO, g); if (rand.nextBoolean()) dropItem(ForlornItems.VESPER_WING, 1); }

    @Override
    public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, net.minecraft.entity.IEntityLivingData data) {
        // spawn hanging from the nearest ceiling above
        BlockPos p = new BlockPos(this);
        for (int i = 0; i < 24 && world.isAirBlock(p.up()); i++) p = p.up();
        if (!world.isAirBlock(p.up())) { setPosition(p.getX() + 0.5, p.getY() + 1 - height, p.getZ() + 0.5); dataManager.set(HANGING, true); }
        return super.onInitialSpawn(d, data);
    }

    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Hanging", isHanging()); t.setBoolean("Flying", isFlying()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(HANGING, t.getBoolean("Hanging")); dataManager.set(FLYING, t.getBoolean("Flying")); }
}
