package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.IAnimals;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Gloomoth: a big pale moth of the Forlorn Hollows. Drawn to light (torches, lanterns, glowstone...), circles it,
 * shies away from moth balls, rests on the floor. Underzealots sacrifice gloomoths to make a Watcher.
 */
public class GloomothEntity extends EntityCreature implements IAnimals, Sacrifice {
    private static final DataParameter<Boolean> FLYING = EntityDataManager.createKey(GloomothEntity.class, DataSerializers.BOOLEAN);
    private final Progress fly = new Progress(5F);
    final Flier flier = new Flier();
    private BlockPos lightPos;
    private Vec3d flightTarget;
    private int refreshLight, restTime, flapTime, sacrificeTime;
    private boolean beingSacrificed;

    public GloomothEntity(World w) { super(w); setSize(0.99F, 0.9F); experienceValue = 1; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(FLYING, true); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
    }

    public boolean isFlying() { return dataManager.get(FLYING); }
    public float getFlyProgress(float pt) { return fly.get(pt); }
    public float getFlightPitch(float pt) { return flier.pitch(pt); }
    public float getFlightRoll(float pt) { return flier.roll(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        fly.tick(isFlying());
        flier.tick(this);
        if (world.isRemote) return;
        if (isRiding()) { dataManager.set(FLYING, false); tickSacrifice(); return; }
        if (isFlying()) {
            setNoGravity(true);
            if (--flapTime <= 0) { flapTime = 8 + rand.nextInt(10); playSound(ACSounds.get("gloomoth_flap"), 0.7F, 1F); }
            if (lightPos != null && --refreshLight < 0) {
                refreshLight = 40 + rand.nextInt(100);
                if (getDistanceSq(lightPos) > 256 || world.getBlockState(lightPos).getLightValue(world, lightPos) <= 0 || nearMothBall(lightPos)) lightPos = null;
            }
            if (lightPos == null && ticksExisted % 20 == 0) lightPos = findLight();
            if (lightPos != null) {
                // spiral round the light like a real moth
                double a = ticksExisted * 0.12 + getEntityId();
                flightTarget = new Vec3d(lightPos.getX() + 0.5 + Math.cos(a) * 1.6, lightPos.getY() + 0.8 + Math.sin(a * 1.7) * 0.6, lightPos.getZ() + 0.5 + Math.sin(a) * 1.6);
            } else if (flightTarget == null || getDistanceSq(flightTarget.x, flightTarget.y, flightTarget.z) < 2 || rand.nextInt(100) == 0) {
                BlockPos p = new BlockPos(this).add(rand.nextInt(16) - 8, rand.nextInt(8) - 3, rand.nextInt(16) - 8);
                if (world.isAirBlock(p)) flightTarget = new Vec3d(p).addVector(0.5, 0.5, 0.5);
                if (rand.nextInt(30) == 0 && lightPos == null) dataManager.set(FLYING, false);
            }
            if (flightTarget != null) Flier.steer(this, flightTarget, 0.03);
            motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        } else {
            setNoGravity(false);
            if (onGround && ++restTime > 200 + rand.nextInt(200) || findLight() != null && rand.nextInt(40) == 0 || hurtTime > 0) { restTime = 0; dataManager.set(FLYING, true); motionY = 0.3; }
        }
    }

    private boolean nearMothBall(BlockPos p) {
        for (BlockPos q : BlockPos.getAllInBoxMutable(p.add(-6, -3, -6), p.add(6, 3, 6))) if (world.getBlockState(q).getBlock() == ForlornBlocks.MOTH_BALL) return true;
        return false;
    }

    private BlockPos findLight() {
        BlockPos me = new BlockPos(this);
        for (int i = 0; i < 24; i++) {
            BlockPos p = me.add(rand.nextInt(25) - 12, rand.nextInt(13) - 6, rand.nextInt(25) - 12);
            IBlockState s = world.getBlockState(p);
            if (s.getLightValue(world, p) >= 10 && !s.isOpaqueCube() && !nearMothBall(p)) return p;
        }
        return null;
    }

    private void tickSacrifice() {
        if (!beingSacrificed) return;
        if (--sacrificeTime < 10) world.setEntityState(this, (byte) 61);
        if (sacrificeTime < 0) {
            if (getRidingEntity() instanceof UnderzealotEntity) ((UnderzealotEntity) getRidingEntity()).postSacrifice();
            dismountRidingEntity();
            WatcherEntity w = new WatcherEntity(world);
            w.copyLocationAndAnglesFrom(this);
            world.spawnEntity(w);
            playSound(ACSounds.get("watcher_spawn"), 8F, 1F);
            setDead();
        }
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 61) for (int i = 0; i < 6; i++) world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX + rand.nextGaussian() * 0.4, posY + rand.nextFloat(), posZ + rand.nextGaussian() * 0.4, 0, 0.05, 0);
        else super.handleStatusUpdate(id);
    }

    @Override public boolean isValidSacrifice(int fromGround) { return fromGround < 9; }
    @Override public void triggerSacrificeIn(int t) { beingSacrificed = true; sacrificeTime = t; }

    @Override public void fall(float d, float m) {}
    @Override protected boolean canDespawn() { return !beingSacrificed; }
    @Override public boolean getCanSpawnHere() { return true; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("gloomoth_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("gloomoth_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { int n = rand.nextInt(3) + rand.nextInt(1 + looting * 2); if (n > 0) dropItem(ForlornItems.MOTH_DUST, n); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Flying", isFlying()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(FLYING, t.getBoolean("Flying")); }
}
