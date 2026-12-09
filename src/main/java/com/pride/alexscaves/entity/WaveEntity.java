package com.pride.alexscaves.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Water wave (WaveEntity): rolls forward along its yaw, foams, shoves and hurts what it touches, then slams down.
 * Thrown by deep one mages (5 fanned waves) and the ortholance Tsunami enchant.
 */
public class WaveEntity extends Entity {
    private static final DataParameter<Boolean> SLAMMING = EntityDataManager.createKey(WaveEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> LIFESPAN = EntityDataManager.createKey(WaveEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> WAITING = EntityDataManager.createKey(WaveEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Float> Y_ROT = EntityDataManager.createKey(WaveEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> SCALE = EntityDataManager.createKey(WaveEntity.class, DataSerializers.FLOAT);
    @Nullable private EntityLivingBase owner;
    @Nullable private UUID ownerId;
    private float slam, prevSlam;
    public int activeWaveTicks;

    public WaveEntity(World w) { super(w); setSize(0.9F, 0.9F); stepHeight = 2F; }
    public WaveEntity(World w, EntityLivingBase shooter) { this(w); owner = shooter; ownerId = shooter.getUniqueID(); }

    @Override protected void entityInit() {
        dataManager.register(SLAMMING, false); dataManager.register(LIFESPAN, 10); dataManager.register(WAITING, 0);
        dataManager.register(Y_ROT, 0F); dataManager.register(SCALE, 1F);
    }

    public float getYRot() { return dataManager.get(Y_ROT); }
    public void setYRot(float f) { dataManager.set(Y_ROT, f); rotationYaw = f; }
    public int getLifespan() { return dataManager.get(LIFESPAN); }
    public void setLifespan(int t) { dataManager.set(LIFESPAN, t); }
    public void setWaitingTicks(int t) { dataManager.set(WAITING, t); }
    public boolean isSlamming() { return dataManager.get(SLAMMING); }
    public void setSlamming(boolean b) { dataManager.set(SLAMMING, b); }
    public float getWaveScale() { return dataManager.get(SCALE); }
    public void setWaveScale(float s) { dataManager.set(SCALE, s); setSize(0.9F * s, 0.9F * s); }
    public float getSlamAmount(float pt) { return (prevSlam + (slam - prevSlam) * pt) * 0.1F; }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        if (SCALE.equals(key)) setSize(0.9F * getWaveScale(), 0.9F * getWaveScale());
        super.notifyDataManagerChange(key);
    }

    @Nullable
    private EntityLivingBase owner() {
        if (owner == null && ownerId != null && !world.isRemote) {
            for (Entity e : world.loadedEntityList) if (ownerId.equals(e.getUniqueID()) && e instanceof EntityLivingBase) { owner = (EntityLivingBase) e; break; }
        }
        return owner;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevSlam = slam;
        int wait = dataManager.get(WAITING);
        if (wait > 0) { if (!world.isRemote) dataManager.set(WAITING, wait - 1); setInvisible(true); return; }
        if (isInvisible()) setInvisible(false);
        if (isSlamming() && slam < 10F) slam += 1F;
        if (isSlamming() && slam >= 10F && !world.isRemote) { setDead(); return; }
        if (!hasNoGravity() && !isInWater()) motionY -= 0.04F;
        float f = Math.min(activeWaveTicks / 10F, 1F);
        Vec3d dir = new Vec3d(0, 0, f * f * 0.2F).rotateYaw((float) Math.toRadians(-getYRot()));
        rotationYaw = getYRot();
        if (world.isRemote) {
            float sc = getWaveScale();
            for (int n = 0; n < sc; n++) for (int i = 0; i <= 4; i++) {
                float xo = i / 4F - 0.5F + (rand.nextFloat() - 0.5F) * 0.2F;
                particle((0.2F + rand.nextFloat() * 0.2F) * sc, 1.2F, xo * 1.2F * sc, EnumParticleTypes.WATER_WAKE);
                particle((0.2F + rand.nextFloat() * 0.2F) * sc, -0.2F, xo * 1.4F * sc, EnumParticleTypes.WATER_SPLASH);
            }
        } else {
            attack(getSlamAmount(1F) * 2 + 1 + getWaveScale());
        }
        motionX = motionX * 0.9 + dir.x; motionY = motionY * 0.9 + dir.y; motionZ = motionZ * 0.9 + dir.z;
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.99; motionY *= 0.98; motionZ *= 0.99;
        if (!world.isRemote && (activeWaveTicks > getLifespan() || activeWaveTicks > 10 && Math.sqrt(motionX * motionX + motionZ * motionZ) < 0.04)) setSlamming(true);
        activeWaveTicks++;
    }

    private void particle(float y, float z, float x, EnumParticleTypes t) {
        Vec3d v = new Vec3d(x, y, z).rotateYaw((float) Math.toRadians(-getYRot()));
        world.spawnParticle(t, posX + v.x, posY + v.y, posZ + v.z, motionX, 0.1F, motionZ);
    }

    private void attack(float dmg) {
        EntityLivingBase o = owner();
        DamageSource src = DamageSource.causeIndirectDamage(this, o).setProjectile();
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(0.5))) {
            if (e == o || (o != null && o.isOnSameTeam(e)) || e instanceof com.pride.alexscaves.biome.abyssal.DeepOneBaseEntity) continue;
            e.attackEntityFrom(src, dmg + 1F);
            setSlamming(true);
            e.knockBack(this, 0.1F + 0.5F * dmg, MathHelper.sin(getYRot() * 0.017453292F), -MathHelper.cos(getYRot() * 0.017453292F));
        }
    }

    @Override protected void readEntityFromNBT(NBTTagCompound t) {
        if (t.hasUniqueId("Owner")) ownerId = t.getUniqueId("Owner");
        if (t.hasKey("Lifespan")) setLifespan(t.getInteger("Lifespan"));
        setYRot(t.getFloat("WaveYRot"));
        if (t.hasKey("WaveScale")) setWaveScale(t.getFloat("WaveScale"));
    }

    @Override protected void writeEntityToNBT(NBTTagCompound t) {
        if (ownerId != null) t.setUniqueId("Owner", ownerId);
        t.setInteger("Lifespan", getLifespan());
        t.setFloat("WaveYRot", getYRot());
        t.setFloat("WaveScale", getWaveScale());
    }
}
