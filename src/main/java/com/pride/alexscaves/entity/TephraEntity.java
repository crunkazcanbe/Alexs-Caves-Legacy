package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * TephraEntity: a glowing volcanic bomb the Luxtructosaurus rains down while roaring. Grows as it flies,
 * trails smoke, whistles, and explodes (with fire) on whatever it hits.
 */
public class TephraEntity extends Entity {
    private static final DataParameter<Float> MAX_SCALE = EntityDataManager.createKey(TephraEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> SCALE = EntityDataManager.createKey(TephraEntity.class, DataSerializers.FLOAT);
    public float prevScale;
    private EntityLivingBase owner;
    private int clipFor = 5;
    private boolean whistled;

    public TephraEntity(World w) { super(w); setSize(0.6F, 0.6F); }

    public TephraEntity(World w, EntityLivingBase owner) { this(w); this.owner = owner; }

    @Override
    protected void entityInit() { dataManager.register(MAX_SCALE, 1F); dataManager.register(SCALE, 0.1F); }

    public float getMaxScale() { return dataManager.get(MAX_SCALE); }
    public void setMaxScale(float s) { dataManager.set(MAX_SCALE, s); }
    public float getScale() { return dataManager.get(SCALE); }
    public float getLerpedScale(float pt) { return prevScale + (getScale() - prevScale) * pt; }

    /** Projectile-style launch (velocity scaled, slightly inaccurate). */
    public void shoot(double x, double y, double z, float velocity, float inaccuracy) {
        Vec3d v = new Vec3d(x, y, z).normalize().addVector(rand.nextGaussian() * 0.0075 * inaccuracy, rand.nextGaussian() * 0.0075 * inaccuracy, rand.nextGaussian() * 0.0075 * inaccuracy).scale(velocity);
        motionX = v.x; motionY = v.y; motionZ = v.z;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevScale = getScale();
        if (!whistled) { whistled = true; playSound(ACSounds.get("tephra_whistle"), 8F, MathHelper.clamp(2F - getMaxScale() * 0.5F, 0.5F, 2F)); }
        if (!world.isRemote) {
            float s = getScale();
            dataManager.set(SCALE, s + MathHelper.clamp(getMaxScale() - s, -0.1F, 0.1F));
        } else {
            for (int j = 0; j < 1 + rand.nextInt(2); j++) {
                float sc = getScale();
                com.pride.alexscaves.client.ACParticles.dino(world, 60, posX + (rand.nextDouble() - 0.5) * sc + motionX, posY + rand.nextDouble() * sc + motionY, posZ + (rand.nextDouble() - 0.5) * sc + motionZ,
                        (rand.nextFloat() - 0.5F) * 0.025F, (rand.nextFloat() - 0.5F) * 0.025F, (rand.nextFloat() - 0.5F) * 0.025F);
            }
            if (rand.nextBoolean()) com.pride.alexscaves.client.ACParticles.dino(world, 63, posX, posY + 0.3, posZ, rand.nextGaussian() * 0.05, rand.nextGaussian() * 0.05, rand.nextGaussian() * 0.05);
        }
        Vec3d start = new Vec3d(posX, posY, posZ), end = new Vec3d(posX + motionX, posY + motionY, posZ + motionZ);
        if (!world.isRemote && clipFor <= 0) {
            RayTraceResult hit = world.rayTraceBlocks(start, end, false, true, false);
            Vec3d endHit = hit != null ? hit.hitVec : end;
            Entity ent = null;
            double best = Double.MAX_VALUE;
            for (Entity e : world.getEntitiesWithinAABBExcludingEntity(this, getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(1))) {
                if (!e.canBeCollidedWith() || e == owner || owner != null && e.isRidingOrBeingRiddenBy(owner) || e instanceof SauropodBaseEntity && owner instanceof SauropodBaseEntity) continue;
                RayTraceResult r = e.getEntityBoundingBox().grow(0.3).calculateIntercept(start, endHit);
                if (r != null && start.squareDistanceTo(r.hitVec) < best) { best = start.squareDistanceTo(r.hitVec); ent = e; }
            }
            if (ent != null || hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) { explode(); return; }
        }
        if (clipFor > 0) clipFor--;
        posX += motionX; posY += motionY; posZ += motionZ;
        motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        motionY -= 0.1;
        setPosition(posX, posY, posZ);
        if (isInWater() || ticksExisted > 400) { if (!world.isRemote) explode(); }
    }

    private void explode() {
        boolean grief = net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, owner != null ? owner : this);
        world.newExplosion(owner != null ? owner : this, posX, posY + height * 0.5, posZ, 1F + getMaxScale(), grief, grief);
        world.setEntityState(this, (byte) 3);
        setDead();
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 3) {
            com.pride.alexscaves.client.ACParticles.dino(world, 64, posX, posY, posZ, 12 + getMaxScale() * 6, 0, 0);
            for (int i = 0; i < 16; i++) com.pride.alexscaves.client.ACParticles.dino(world, 61, posX, posY + 0.5, posZ, rand.nextGaussian() * 0.25, rand.nextFloat() * 0.3, rand.nextGaussian() * 0.25);
        } else super.handleStatusUpdate(id);
    }

    @Override public boolean isInRangeToRenderDist(double d) { return d < 256 * 256; }
    @Override public boolean isBurning() { return false; }

    @Override
    protected void readEntityFromNBT(NBTTagCompound t) { setMaxScale(t.getFloat("MaxScale")); dataManager.set(SCALE, t.getFloat("Scale")); }

    @Override
    protected void writeEntityToNBT(NBTTagCompound t) { t.setFloat("MaxScale", getMaxScale()); t.setFloat("Scale", getScale()); }
}
