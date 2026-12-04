package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.material.Material;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Tripodfish: swims low over the seafloor and plants itself on its three long fins to wait for prey drifting by. */
public class TripodfishEntity extends SwimmingMob {
    private static final DataParameter<Boolean> STANDING = EntityDataManager.createKey(TripodfishEntity.class, DataSerializers.BOOLEAN);
    private final Progress stand = new Progress(5F);
    private int standFor, fleeFor;

    public TripodfishEntity(World w) { super(w); setSize(0.95F, 0.5F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(STANDING, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(8);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.6);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIBase() { // AvoidHurtGoal
            { setMutexBits(1); }
            public boolean shouldExecute() { return fleeFor > 0 && getRevengeTarget() != null; }
            public void startExecuting() {
                setStanding(false);
                double dx = posX - getRevengeTarget().posX, dz = posZ - getRevengeTarget().posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                getNavigator().tryMoveToXYZ(posX + dx / d * 10, posY + 2, posZ + dz / d * 10, 1.6);
            }
        });
        tasks.addTask(2, new EntityAIBase() { // WanderGoal: swim to a floor spot, then stand there
            { setMutexBits(1); }
            public boolean shouldExecute() {
                if (isStanding() || !isInWater() || rand.nextInt(60) != 0) return false;
                BlockPos p = findWater(TripodfishEntity.this, 12, 4);
                if (p == null) return false;
                while (p.getY() > 2 && world.getBlockState(p.down()).getMaterial() == Material.WATER) p = p.down();
                return getNavigator().tryMoveToXYZ(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
            }
            public boolean shouldContinueExecuting() { return !getNavigator().noPath(); }
            public void resetTask() { if (isInWater() && !world.getBlockState(new BlockPos(TripodfishEntity.this).down()).getMaterial().isLiquid()) { setStanding(true); standFor = 200 + rand.nextInt(400); } }
        });
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 6F) { public boolean shouldExecute() { return !isStanding() && super.shouldExecute(); } });
        tasks.addTask(4, new EntityAILookIdle(this) { public boolean shouldExecute() { return !isStanding() && super.shouldExecute(); } });
    }

    public boolean isStanding() { return dataManager.get(STANDING); }
    public void setStanding(boolean b) { dataManager.set(STANDING, b); }
    public float getStandProgress(float pt) { return stand.get(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        stand.tick(isStanding());
        if (!world.isRemote) {
            if (fleeFor > 0) fleeFor--;
            if (isStanding()) {
                motionX = 0; motionZ = 0;
                if (--standFor <= 0 || !isInWater()) setStanding(false);
            }
        }
    }

    @Override protected double sinkSpeed() { return 0.02D; }

    @Override
    public boolean attackEntityFrom(DamageSource s, float amount) {
        boolean r = super.attackEntityFrom(s, amount);
        if (r) { fleeFor = 60 + rand.nextInt(40); setStanding(false); }
        return r;
    }

    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Standing", isStanding()); t.setInteger("StandFor", standFor); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setStanding(t.getBoolean("Standing")); standFor = t.getInteger("StandFor"); }

    @Override protected boolean processInteract(EntityPlayer p, EnumHand hand) { return AbyssalEntities.bucket(this, p, hand, AbyssalItems.TRIPODFISH_BUCKET) || super.processInteract(p, hand); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("tripodfish_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("tripodfish_hurt"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(isBurning() ? AbyssalItems.COOKED_TRIPODFISH : AbyssalItems.TRIPODFISH, 1); }
}
