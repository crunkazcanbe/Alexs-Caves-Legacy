package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Brainiac: a mutant with an exposed brain. Carries a waste drum on its back to throw at you or drink to heal, licks from
 * afar with a long irradiating tongue, smashes and bites up close, and bites open new drums it finds.
 */
public class BrainiacEntity extends ToxicMob {
    public static final Animation ANIMATION_THROW_BARREL = Animation.create(30);
    public static final Animation ANIMATION_DRINK_BARREL = Animation.create(75);
    public static final Animation ANIMATION_BITE = Animation.create(25);
    public static final Animation ANIMATION_SMASH = Animation.create(20);
    private static final DataParameter<Boolean> HAS_BARREL = EntityDataManager.createKey(BrainiacEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> TONGUE_TARGET_ID = EntityDataManager.createKey(BrainiacEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> TONGUE_SHOOT_TICK = EntityDataManager.createKey(BrainiacEntity.class, DataSerializers.VARINT);
    private float prevRaiseArms, raiseArms, prevLeftArm, leftArm, prevTongue, tongue, prevTongueDist, tongueDist;

    public BrainiacEntity(World w) { super(w); setSize(1.3F, 2.5F); stepHeight = 1.1F; }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(HAS_BARREL, true);
        dataManager.register(TONGUE_TARGET_ID, -1);
        dataManager.register(TONGUE_SHOOT_TICK, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new Melee());
        tasks.addTask(2, new PickupBarrel());
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0D, 0.02F));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(3, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityVillager.class, true));
    }

    public boolean hasBarrel() { return dataManager.get(HAS_BARREL); }
    public void setHasBarrel(boolean b) { dataManager.set(HAS_BARREL, b); }
    public int getLickTicks() { return dataManager.get(TONGUE_SHOOT_TICK); }
    public void setLickTicks(int t) { dataManager.set(TONGUE_SHOOT_TICK, t); }
    public Entity getTongueTarget() { int id = dataManager.get(TONGUE_TARGET_ID); return id == -1 ? null : world.getEntityByID(id); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevRaiseArms = raiseArms; prevLeftArm = leftArm; prevTongue = tongue; prevTongueDist = tongueDist;
        if (getAnimation() == ANIMATION_SMASH && raiseArms < 5F) raiseArms++;
        if (getAnimation() != ANIMATION_SMASH && raiseArms > 0F) raiseArms--;
        if (raisingLeftArm() && leftArm < 5F) leftArm++;
        if (!raisingLeftArm() && leftArm > 0F) leftArm--;
        if (getLickTicks() > 0 && tongue < 10F) tongue++;
        if (getLickTicks() <= 0 && tongue > 0F) tongue--;
        if (!world.isRemote && hasBarrel()) {
            if (getAnimation() == ANIMATION_DRINK_BARREL && getAnimationTick() >= 60) {
                setHasBarrel(false);
                heal(10);
                addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 400, 0));
                addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 400, 0));
                addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 400, 4));
            }
            if (getAnimation() == ANIMATION_THROW_BARREL && getAnimationTick() >= 15) {
                EntityLivingBase t = getAttackTarget();
                if (t != null && t.isEntityAlive()) {
                    setHasBarrel(false);
                    Vec3d hand = new Vec3d(0.65, -0.3, 0.9).rotatePitch(-rotationPitch * 0.017453292F).rotateYaw(-rotationYawHead * 0.017453292F);
                    Vec3d from = getPositionEyes(1F).add(hand);
                    ThrownWasteDrumEntity drum = new ThrownWasteDrumEntity(world);
                    drum.setPosition(from.x, from.y, from.z);
                    Vec3d toss = new Vec3d((t.posX - from.x) * 0.35, 0, (t.posZ - from.z) * 0.35).addVector(0, 0.4, 0);
                    drum.rotationYaw = -((float) MathHelper.atan2(toss.x, toss.z)) * 180F / (float) Math.PI;
                    Vec3d v = toss.normalize().scale(t.getDistance(this) * 0.2F);
                    drum.motionX = v.x; drum.motionY = v.y; drum.motionZ = v.z;
                    world.spawnEntity(drum);
                }
            }
        }
        Entity tt = getTongueTarget();
        if (world.isRemote) {
            if (tt != null && tt.isEntityAlive()) tongueDist = getDistance(tt) - 0.5F;
        } else {
            EntityLivingBase t = getAttackTarget();
            if (getLickTicks() > 0) {
                setLickTicks(getLickTicks() - 1);
                if (t != null && t.isEntityAlive() && canEntityBeSeen(t) && t.getDistance(this) < 20) {
                    dataManager.set(TONGUE_TARGET_ID, t.getEntityId());
                    getLookHelper().setLookPositionWithEntity(t, 90F, 90F);
                } else dataManager.set(TONGUE_TARGET_ID, -1);
            } else dataManager.set(TONGUE_TARGET_ID, -1);
            if (tt instanceof EntityLivingBase && tongue >= 5F) {
                postAttack((EntityLivingBase) tt);
                tt.attackEntityFrom(DamageSource.causeMobDamage(this), 4);
                ((EntityLivingBase) tt).knockBack(this, 0.3F, posX - tt.posX, posZ - tt.posZ);
                setLickTicks(0);
            }
        }
    }

    public boolean raisingLeftArm() { return getAnimation() == ANIMATION_DRINK_BARREL || getAnimation() == ANIMATION_BITE || getAnimation() == ANIMATION_THROW_BARREL; }
    public float getRaiseArmsAmount(float pt) { return (prevRaiseArms + (raiseArms - prevRaiseArms) * pt) * 0.2F; }
    public float getRaiseLeftArmAmount(float pt) { return (prevLeftArm + (leftArm - prevLeftArm) * pt) * 0.2F; }
    public float getLastTongueDistance(float pt) { return prevTongueDist + (tongueDist - prevTongueDist) * pt; }
    public float getShootTongueAmount(float pt) { return (prevTongue + (tongue - prevTongue) * pt) * 0.1F; }

    public void postAttack(EntityLivingBase e) { if (e != null && e.isEntityAlive()) e.addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 400)); }

    @Override public EnumCreatureAttribute getCreatureAttribute() { return EnumCreatureAttribute.UNDEAD; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_THROW_BARREL, ANIMATION_DRINK_BARREL, ANIMATION_SMASH, ANIMATION_BITE}; }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("HasBarrel", hasBarrel()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setHasBarrel(t.getBoolean("HasBarrel")); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("brainiac_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("brainiac_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("brainiac_death"); }
    @Override protected void playStepSound(BlockPos p, Block b) { playSound(ACSounds.get("brainiac_step"), 1F, 1F); }

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextInt(2) == 0) dropItem(ToxicItems.GREEN_SOYLENT, 1);
        int f = rand.nextInt(3 + looting);
        if (f > 0) dropItem(Items.ROTTEN_FLESH, f);
        if (rand.nextInt(2) == 0) dropItem(ToxicItems.CHARRED_REMNANT, 1);
        if (hasBarrel() && hit) dropItem(Item.getItemFromBlock(ToxicBlocks.WASTE_DRUM), 1);
    }

    private class Melee extends EntityAIBase {
        private int tongueCooldown;
        Melee() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (tongueCooldown > 0) tongueCooldown--;
            if (t == null) return;
            double dist = getDistance(t);
            if (getAnimation() == NO_ANIMATION) {
                if (getHealth() < getMaxHealth() * 0.5F && hasBarrel() && rand.nextInt(20) == 0) tryAnimation(ANIMATION_DRINK_BARREL);
                getNavigator().tryMoveToEntityLiving(t, 1.2D);
                if (canEntityBeSeen(t)) {
                    if (getHealth() < getMaxHealth() * 0.75F && dist < 20 && hasBarrel() && rand.nextInt(30) == 0) {
                        tryAnimation(ANIMATION_THROW_BARREL);
                        playSound(ACSounds.get("brainiac_throw"), 1F, 1F);
                    }
                    if (dist < width + t.width + 3.5D) {
                        tryAnimation(rand.nextBoolean() ? ANIMATION_SMASH : ANIMATION_BITE);
                        playSound(ACSounds.get("brainiac_attack"), 1F, 1F);
                        return;
                    }
                    if (tongueCooldown == 0 && rand.nextInt(16) == 0 && dist < 25) {
                        playSound(ACSounds.get("brainiac_lick"), 1F, 1F);
                        setLickTicks(20);
                        tongueCooldown = 15 + rand.nextInt(15);
                    }
                } else setLickTicks(0);
            }
            getLookHelper().setLookPositionWithEntity(t, 30F, 30F);
            if (getAnimation() == ANIMATION_SMASH && getAnimationTick() == 12) hit(t, 2);
            if (getAnimation() == ANIMATION_BITE && getAnimationTick() == 12) hit(t, 1);
        }
        private void hit(EntityLivingBase t, float mult) {
            if (canEntityBeSeen(t) && getDistance(t) < width + t.width + 2.0D) {
                t.attackEntityFrom(DamageSource.causeMobDamage(BrainiacEntity.this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * mult);
                postAttack(t);
                t.knockBack(BrainiacEntity.this, 0.3F, posX - t.posX, posZ - t.posZ);
            }
        }
    }

    /** Walks to a waste drum within 20 blocks and bites it open to carry it. */
    private class PickupBarrel extends EntityAIBase {
        private BlockPos target;
        private int delay;
        PickupBarrel() { setMutexBits(3); }
        public boolean shouldExecute() {
            if (hasBarrel() || getAttackTarget() != null || --delay > 0) return false;
            delay = 40 + rand.nextInt(40);
            BlockPos me = new BlockPos(BrainiacEntity.this);
            for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-20, -6, -20), me.add(20, 6, 20))) {
                if (world.getBlockState(p).getBlock() == ToxicBlocks.WASTE_DRUM) { target = p.toImmutable(); return true; }
            }
            return false;
        }
        public boolean shouldContinueExecuting() { return target != null && !hasBarrel() && world.getBlockState(target).getBlock() == ToxicBlocks.WASTE_DRUM; }
        public void resetTask() { target = null; }
        public void updateTask() {
            getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 30F, 30F);
            if (getDistanceSq(target.getX() + 0.5, target.getY(), target.getZ() + 0.5) > (width + 1.5) * (width + 1.5)) {
                if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5, 1.0D);
                return;
            }
            getNavigator().clearPath();
            if (getAnimation() == NO_ANIMATION) tryAnimation(ANIMATION_BITE);
            if (getAnimation() == ANIMATION_BITE && getAnimationTick() == 12) { world.destroyBlock(target, false); setHasBarrel(true); }
        }
    }
}
