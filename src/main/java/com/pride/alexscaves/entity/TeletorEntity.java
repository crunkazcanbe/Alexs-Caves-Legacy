package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Teletor: a floating magnet-robot that wields a metal weapon telekinetically, keeping its distance. */
public class TeletorEntity extends EntityMob implements IMagneticMob {
    private static final DataParameter<Integer> WEAPON_ID = EntityDataManager.createKey(TeletorEntity.class, DataSerializers.VARINT);
    private final Progress control = new Progress(5F);
    private Vec3d hoverTarget;

    public TeletorEntity(World w) { super(w); setSize(0.99F, 1.99F); setNoGravity(true); experienceValue = 8; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(WEAPON_ID, -1); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 16.0F));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public Entity getWeapon() { int id = dataManager.get(WEAPON_ID); return id < 0 ? null : world.getEntityByID(id); }
    public float getControlProgress(float pt) { return control.get(pt); }
    public boolean areLegsCrossed(float limbSwingAmount) { return limbSwingAmount < 0.1F; }
    public Vec3d getEyePosition(float pt) { return getPositionEyes(pt); }
    public Vec3d getViewVector(float pt) { return getLook(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        control.tick(getWeapon() != null && getAttackTarget() != null);
        if (world.isRemote) {
            if (rand.nextInt(4) == 0) com.pride.alexscaves.client.ACParticles.ambient(world, posX, posY + 0.2, posZ, rand.nextBoolean());
            return;
        }
        Entity weapon = getWeapon();
        if (weapon == null || !weapon.isEntityAlive()) {
            for (MagneticWeaponEntity old : world.getEntitiesWithinAABB(MagneticWeaponEntity.class, getEntityBoundingBox().grow(32))) if (old.controllerEntity() == this) { dataManager.set(WEAPON_ID, old.getEntityId()); return; }
            if (ticksExisted % 20 == 0) {
                MagneticWeaponEntity m = new MagneticWeaponEntity(world, this, new ItemStack(rand.nextBoolean() ? Items.IRON_SWORD : rand.nextBoolean() ? Items.IRON_AXE : Items.GOLDEN_SWORD), true);
                world.spawnEntity(m);
                dataManager.set(WEAPON_ID, m.getEntityId());
            }
        }
        // hover 2-3 blocks above the ground and keep 6 blocks from the target
        EntityLivingBase t = getAttackTarget();
        if (t != null) {
            Vec3d away = getPositionVector().subtract(t.getPositionVector());
            away = new Vec3d(away.x, 0, away.z).normalize().scale(6);
            hoverTarget = t.getPositionVector().add(away).addVector(0, 2.5, 0);
            getLookHelper().setLookPositionWithEntity(t, 30, 30);
        } else if (hoverTarget == null || getDistanceSq(hoverTarget.x, hoverTarget.y, hoverTarget.z) < 2 || rand.nextInt(80) == 0) {
            BlockPos p = new BlockPos(this).add(rand.nextInt(14) - 7, 0, rand.nextInt(14) - 7);
            int g = 0;
            while (g < 12 && world.isAirBlock(p.down())) { p = p.down(); g++; }
            hoverTarget = new Vec3d(p.getX() + 0.5, p.getY() + 1.5 + rand.nextInt(2), p.getZ() + 0.5);
        }
        if (hoverTarget != null) {
            Vec3d d = hoverTarget.subtract(getPositionVector());
            if (d.lengthVector() > 0.2) { Vec3d m = d.normalize().scale(0.06); motionX += m.x; motionY += m.y; motionZ += m.z; }
            if (t == null) { rotationYaw = (float) (Math.atan2(motionZ, motionX) * 180 / Math.PI) - 90F; renderYawOffset = rotationYaw; }
        }
        motionX *= 0.85; motionY *= 0.85; motionZ *= 0.85;
        if (ticksExisted % 60 == 0) playSound(ACSounds.get("teletor_float"), 0.5F, 1F);
    }

    @Override public void fall(float d, float m) {}
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("teletor_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("teletor_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("teletor_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (rand.nextInt(3) == 0 || looting > 0) dropItem(ACItems.TELECORE, 1); }
    @Override public boolean getCanSpawnHere() { return true; }
}
