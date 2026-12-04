package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicConfig;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Nucleeper: a walking nuclear reactor. Gets close, its core closes up with a siren wail, then it goes off like a small nuke. Fears raycats. */
public class NucleeperEntity extends EntityMob {
    private static final DataParameter<Boolean> TRIGGERED = EntityDataManager.createKey(NucleeperEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> CLOSE_TIME = EntityDataManager.createKey(NucleeperEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> EXPLODING = EntityDataManager.createKey(NucleeperEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CHARGED = EntityDataManager.createKey(NucleeperEntity.class, DataSerializers.BOOLEAN);
    private float closeProgress, prevCloseProgress, explodeProgress, prevExplodeProgress, sirenAngle, prevSirenAngle;
    private int catScareTime;
    private boolean spawnedExplosion;

    public NucleeperEntity(World w) { super(w); setSize(0.98F, 3.95F); stepHeight = 1.1F; }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(TRIGGERED, false);
        dataManager.register(CLOSE_TIME, 0);
        dataManager.register(EXPLODING, false);
        dataManager.register(CHARGED, false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIAvoidEntity<RaycatEntity>(this, RaycatEntity.class, 10F, 1.0D, 1.2D) {
            @Override public void updateTask() { super.updateTask(); catScareTime = 20; }
        });
        tasks.addTask(2, new EntityAIBase() {
            { setMutexBits(3); }
            public boolean shouldExecute() { return getAttackTarget() != null && getAttackTarget().isEntityAlive(); }
            public void updateTask() {
                EntityLivingBase t = getAttackTarget();
                getNavigator().tryMoveToEntityLiving(t, 1.0D);
                getLookHelper().setLookPositionWithEntity(t, 30F, 30F);
                if (getDistance(t) < 3.5F + t.width) setTriggered(true);
            }
        });
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0D, 0.02F));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(5, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public boolean isTriggered() { return dataManager.get(TRIGGERED); }
    public void setTriggered(boolean b) { dataManager.set(TRIGGERED, b); }
    public int getCloseTime() { return dataManager.get(CLOSE_TIME); }
    public void setCloseTime(int t) { dataManager.set(CLOSE_TIME, t); }
    public boolean isExploding() { return dataManager.get(EXPLODING); }
    public void setExploding(boolean b) { dataManager.set(EXPLODING, b); }
    public boolean isCharged() { return dataManager.get(CHARGED); }
    public void setCharged(boolean b) { dataManager.set(CHARGED, b); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevCloseProgress = closeProgress;
        prevExplodeProgress = explodeProgress;
        prevSirenAngle = sirenAngle;
        int time = getCloseTime();
        int fuse = ToxicConfig.nucleeperFuseTime;
        if (isExploding() && explodeProgress < 5F) explodeProgress++;
        if (!isExploding() && explodeProgress > 0F) explodeProgress--;
        if (isTriggered() && !world.isRemote) {
            if (catScareTime > 0 && !isExploding()) {
                if (time > 0) setCloseTime(time - 1); else setTriggered(false);
            } else if (time < fuse) setCloseTime(time + 1);
            else if (isEntityAlive()) setExploding(true);
        }
        if (isTriggered() && isEntityAlive() && ticksExisted % 20 == 0) playSound(ACSounds.get("nucleeper_charge"), 2F, 0.8F + closeProgress * 0.6F);
        sirenAngle += (10F + 30F * closeProgress) % 360F;
        closeProgress = (float) time / fuse;
        if (catScareTime > 0) catScareTime--;
        if (isExploding() && explodeProgress >= 5F) {
            setDead();
            if (!world.isRemote && !spawnedExplosion) {
                spawnedExplosion = true;
                NuclearExplosionEntity ex = new NuclearExplosionEntity(world);
                ex.setPosition(posX, posY, posZ);
                ex.setSize(isCharged() ? 1.75F : 1F);
                ex.setNoGriefing(!world.getGameRules().getBoolean("mobGriefing"));
                world.spawnEntity(ex);
            }
        }
        if (isCharged() && isEntityAlive() && ticksExisted % 150 == 0) heal(1);
    }

    @Override public void onStruckByLightning(EntityLightningBolt bolt) { super.onStruckByLightning(bolt); setCharged(true); }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == Items.FLINT_AND_STEEL || s.getItem() == Items.FIRE_CHARGE) {
            world.playSound(p, posX, posY, posZ, s.getItem() == Items.FIRE_CHARGE ? SoundEvents.ITEM_FIRECHARGE_USE : SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.HOSTILE, 1F, rand.nextFloat() * 0.4F + 0.8F);
            if (!world.isRemote) { setTriggered(true); s.damageItem(1, p); }
            p.swingArm(hand);
            return true;
        }
        return super.processInteract(p, hand);
    }

    public float getCloseProgress(float pt) { return prevCloseProgress + (closeProgress - prevCloseProgress) * pt; }
    public float getSirenAngle(float pt) { return prevSirenAngle + (sirenAngle - prevSirenAngle) * pt; }
    public float getExplodeProgress(float pt) { return (prevExplodeProgress + (explodeProgress - prevExplodeProgress) * pt) * 0.2F; }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Charged", isCharged()); t.setInteger("CloseTime", getCloseTime()); }
    @Override
    public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setCharged(t.getBoolean("Charged")); setCloseTime(t.getInteger("CloseTime")); }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("nucleeper_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("nucleeper_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("nucleeper_death"); }
    @Override protected void playStepSound(BlockPos p, Block b) { playSound(ACSounds.get("nucleeper_step"), 1F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextInt(2) == 0) dropItem(ToxicItems.FISSILE_CORE, 1);
        int g = rand.nextInt(3 + looting);
        if (g > 0) dropItem(Items.GUNPOWDER, g);
    }
}
