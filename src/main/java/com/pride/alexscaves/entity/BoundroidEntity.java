package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Boundroid: a heavy magnetic head chained to a winch that clings to the ceiling. It drifts above its
 * victim, then drops and slams down, gets dazed, and the winch reels it back up.
 */
public class BoundroidEntity extends EntityMob implements IMagneticMob {
    private static final DataParameter<Integer> WINCH_ID = EntityDataManager.createKey(BoundroidEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> SCARED = EntityDataManager.createKey(BoundroidEntity.class, DataSerializers.BOOLEAN);
    private final Progress ground = new Progress(5F);
    private int slamCooldown, dazed;
    private boolean slamming;

    public BoundroidEntity(World w) { super(w); setSize(1.4F, 0.75F); experienceValue = 10; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(WINCH_ID, -1); dataManager.register(SCARED, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }

    @Override
    protected void initEntityAI() {
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public BoundroidWinchEntity getWinch() { Entity e = world.getEntityByID(dataManager.get(WINCH_ID)); return e instanceof BoundroidWinchEntity ? (BoundroidWinchEntity) e : null; }
    public void setWinch(BoundroidWinchEntity w) { dataManager.set(WINCH_ID, w.getEntityId()); }
    public boolean isScared() { return dataManager.get(SCARED); }
    public float getGroundProgress(float pt) { return ground.get(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        ground.tick(onGround);
        if (world.isRemote) return;
        BoundroidWinchEntity winch = getWinch();
        if (winch == null) {
            if (ticksExisted > 5 && ticksExisted % 20 == 0) {
                // spawn our winch on the ceiling above
                BlockPos p = new BlockPos(this);
                int up = 0;
                while (up < 20 && world.isAirBlock(p.up())) { p = p.up(); up++; }
                winch = new BoundroidWinchEntity(world);
                winch.setPosition(posX, p.getY() + 1 - winch.height, posZ);
                winch.setHead(this);
                world.spawnEntity(winch);
                setWinch(winch);
            }
            return;
        }
        if (slamCooldown > 0) slamCooldown--;
        if (dazed > 0) {
            dazed--;
            dataManager.set(SCARED, true);
            if (dazed % 10 == 0) world.spawnParticle(EnumParticleTypes.CRIT, posX, posY + 1, posZ, 0, 0.1, 0);
            return;
        }
        dataManager.set(SCARED, false);
        EntityLivingBase t = getAttackTarget();
        double hangY = winch.posY - 2.5;
        if (slamming) {
            motionY -= 0.25;
            if (onGround) {
                slamming = false; slamCooldown = 60; dazed = 30;
                playSound(ACSounds.get("boundroid_slam"), 2F, 1F);
                for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(1.2, 0.5, 1.2))) {
                    if (e != this && !(e instanceof BoundroidWinchEntity)) e.attackEntityFrom(DamageSource.causeMobDamage(this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
                }
                ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_DUST, posX, posY, posZ, 30, 0.8, 0.1, 0.8, 0.1, net.minecraft.block.Block.getStateId(world.getBlockState(new BlockPos(this).down())));
            }
            return;
        }
        double tx = t != null ? t.posX : winch.posX, tz = t != null ? t.posZ : winch.posZ;
        motionX += (tx - posX) * 0.02; motionZ += (tz - posZ) * 0.02;
        motionY += (hangY - posY) * 0.05 + 0.08;
        motionX *= 0.85; motionY *= 0.8; motionZ *= 0.85;
        if (t != null && slamCooldown == 0 && Math.abs(t.posX - posX) < 1.0 && Math.abs(t.posZ - posZ) < 1.0 && posY > t.posY + 1) {
            slamming = true;
            playSound(ACSounds.get("boundroid_dazed"), 1F, 1.5F);
        }
        winch.pullTowards(posX, posZ, t != null);
    }

    @Override public void fall(float d, float m) {}
    @Override public void setDead() { super.setDead(); BoundroidWinchEntity w = getWinch(); if (w != null && !world.isRemote) w.onHeadDied(); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("boundroid_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("boundroid_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("boundroid_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (rand.nextBoolean()) dropItem(ACItems.HEAVYWEIGHT, 1); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); }
    @Override public boolean getCanSpawnHere() { return true; }
}
