package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Ferrouslime: a blob of magnetic gel holding little robot heads; ferrouslimes merge into bigger ones. */
public class FerrouslimeEntity extends EntityMob implements IMagneticMob {
    private static final DataParameter<Integer> HEADS = EntityDataManager.createKey(FerrouslimeEntity.class, DataSerializers.VARINT);
    public int prevHeadCount = 1;
    private float merge = 1F, prevMerge = 1F, size, prevSize;

    public FerrouslimeEntity(World w) { super(w); setSize(0.85F, 0.85F); experienceValue = 4; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(HEADS, 1); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.22);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIAttackMelee(this, 1.1, false));
        tasks.addTask(3, new EntityAIBase() { // merge with nearby ferrouslimes
            FerrouslimeEntity other;
            { setMutexBits(1); }
            public boolean shouldExecute() {
                if (getHeadCount() >= 5 || ticksExisted % 20 != 0 || getAttackTarget() != null) return false;
                for (FerrouslimeEntity f : world.getEntitiesWithinAABB(FerrouslimeEntity.class, getEntityBoundingBox().grow(8))) if (f != FerrouslimeEntity.this && f.getHeadCount() + getHeadCount() <= 5) { other = f; return true; }
                return false;
            }
            public boolean shouldContinueExecuting() { return other != null && other.isEntityAlive(); }
            public void updateTask() {
                getNavigator().tryMoveToEntityLiving(other, 1.0);
                if (getDistance(other) < 1.2F && getEntityId() < other.getEntityId()) {
                    setHeadCount(getHeadCount() + other.getHeadCount());
                    heal(other.getHealth());
                    other.setDead();
                    playSound(ACSounds.get("ferrouslime_combine"), 1F, 1F);
                    other = null;
                }
            }
        });
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.8));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public int getHeadCount() { return dataManager.get(HEADS); }
    public void setHeadCount(int n) {
        dataManager.set(HEADS, MathHelper.clamp(n, 1, 5));
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10 * getHeadCount());
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2 + getHeadCount());
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (HEADS.equals(key)) { float s = 0.85F + (getHeadCount() - 1) * 0.25F; setSize(s, s); }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevMerge = merge; prevSize = size;
        if (prevHeadCount != getHeadCount()) { if (getHeadCount() > prevHeadCount) merge = 0F; prevHeadCount = getHeadCount(); }
        if (merge < 1F) merge = Math.min(1F, merge + 0.1F);
        size += ((0.6F + getHeadCount() * 0.3F) - size) * 0.2F;
        if (ticksExisted % 30 == 0 && (Math.abs(motionX) + Math.abs(motionZ)) > 0.02) playSound(ACSounds.get("ferrouslime_move_loop"), 0.5F, 1F);
    }

    public float getSlimeSize(float pt) { return prevSize + (size - prevSize) * pt; }
    public float getMergeProgress(float pt) { return prevMerge + (merge - prevMerge) * pt; }

    /** Head i (1-based) orbit offset inside the gel. */
    public Vec3d getHeadOffsetPos(int i) {
        if (getHeadCount() == 1) return Vec3d.ZERO;
        double a = (i / (double) getHeadCount()) * Math.PI * 2;
        double r = 0.25 + getHeadCount() * 0.06;
        return new Vec3d(Math.sin(a) * r, (i % 2) * 0.2 - 0.1, Math.cos(a) * r);
    }

    @Override
    public void setDead() {
        if (!world.isRemote && getHealth() <= 0 && getHeadCount() > 1) {
            for (int i = 0; i < getHeadCount() - 1 && i < 2; i++) {
                FerrouslimeEntity f = new FerrouslimeEntity(world);
                f.setLocationAndAngles(posX + rand.nextGaussian() * 0.3, posY + 0.2, posZ + rand.nextGaussian() * 0.3, rand.nextFloat() * 360, 0);
                world.spawnEntity(f);
            }
        }
        super.setDead();
    }

    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("ferrouslime_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("ferrouslime_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(ACItems.FERROUSLIME_BALL, 1 + rand.nextInt(1 + looting)); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Heads", getHeadCount()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setHeadCount(Math.max(1, t.getInteger("Heads"))); }
    @Override public boolean getCanSpawnHere() { return true; }
}
