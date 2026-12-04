package com.pride.alexscaves.biome.candy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** One body segment of a gum worm: trails the entity in front at a fixed distance; hits go to the head. Not saved. */
public class GumWormSegmentEntity extends Entity {
    private static final DataParameter<Integer> FRONT = EntityDataManager.createKey(GumWormSegmentEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HEAD = EntityDataManager.createKey(GumWormSegmentEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> INDEX = EntityDataManager.createKey(GumWormSegmentEntity.class, DataSerializers.VARINT);
    private float zRot, prevZRot;
    public int hurtFlash;

    public GumWormSegmentEntity(World w) { super(w); setSize(2F, 2F); noClip = true; }

    void setup(GumWormEntity head, Entity front, int index) { dataManager.set(HEAD, head.getEntityId()); dataManager.set(FRONT, front.getEntityId()); dataManager.set(INDEX, index); }

    @Override protected void entityInit() { dataManager.register(FRONT, -1); dataManager.register(HEAD, -1); dataManager.register(INDEX, 0); }
    public int getIndex() { return dataManager.get(INDEX); }
    public Entity getFrontEntity() { return world.getEntityByID(dataManager.get(FRONT)); }
    public GumWormEntity getHead() { Entity e = world.getEntityByID(dataManager.get(HEAD)); return e instanceof GumWormEntity ? (GumWormEntity) e : null; }
    public float getBodyZRot(float pt) { return prevZRot + (zRot - prevZRot) * pt; }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch; prevZRot = zRot;
        if (hurtFlash > 0) hurtFlash--;
        Entity front = getFrontEntity();
        GumWormEntity head = getHead();
        if (front == null || head == null || head.isDead) { if (!world.isRemote && ticksExisted > 40) setDead(); return; }
        zRot = head.getBodyZRot(1F) - getIndex() * 12F;
        double gap = front instanceof GumWormEntity ? 2.6 : 1.8;
        Vec3d f = front.getPositionVector();
        Vec3d d = getPositionVector().subtract(f);
        double len = d.lengthVector();
        if (len > gap || ticksExisted < 2) {
            Vec3d n = len < 1e-4 ? new Vec3d(0, 0, -1).rotateYaw(-front.rotationYaw * (float) Math.PI / 180F) : d.scale(1 / len);
            Vec3d to = f.add(n.scale(gap));
            setPosition(to.x, to.y, to.z);
        }
        Vec3d dir = f.subtract(getPositionVector());
        double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        rotationYaw = (float) (MathHelper.atan2(dir.z, dir.x) * 180 / Math.PI) - 90F;
        rotationPitch = (float) (-MathHelper.atan2(dir.y, h) * 180 / Math.PI);
    }

    @Override
    public boolean attackEntityFrom(DamageSource s, float amount) {
        GumWormEntity head = getHead();
        hurtFlash = 10;
        return head != null && !isEntityInvulnerable(s) && head.attackEntityFrom(s, amount * 0.75F);
    }

    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean canBePushed() { return false; }
    @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
    @Override public boolean isEntityEqual(Entity e) { return this == e || getHead() == e; }
    @Override public boolean processInitialInteract(EntityPlayer p, net.minecraft.util.EnumHand hand) { return false; }
}
