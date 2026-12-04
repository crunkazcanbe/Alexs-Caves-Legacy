package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;

/**
 * Gammaroach: irradiated cockroach. Hunts anything irradiated, sprays a radioactive cloud when hit, and carries other
 * monsters on its back toward you. Feed it a Spelunkie to calm it (it then stays).
 */
public class GammaroachEntity extends ToxicMob {
    public static final Animation ANIMATION_SPRAY = Animation.create(40);
    public static final Animation ANIMATION_RAM = Animation.create(25);
    private static final DataParameter<Integer> SPRAY_COOLDOWN = EntityDataManager.createKey(GammaroachEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> FED = EntityDataManager.createKey(GammaroachEntity.class, DataSerializers.BOOLEAN);

    public GammaroachEntity(World w) { super(w); setSize(1.25F, 0.9F); stepHeight = 1.1F; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(SPRAY_COOLDOWN, 0); dataManager.register(FED, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.4D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new Melee());
        tasks.addTask(2, new EntityAIWanderAvoidWater(this, 1.0D, 0.02F));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(4, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityLivingBase.class, 20, false, true,
                e -> e != null && e.isPotionActive(ToxicCaves.IRRADIATED) && !(e instanceof RaycatEntity) && !isFed()));
    }

    public int getSprayCooldown() { return dataManager.get(SPRAY_COOLDOWN); }
    public void setSprayCooldown(int t) { dataManager.set(SPRAY_COOLDOWN, t); }
    public boolean isFed() { return dataManager.get(FED); }
    public void setFed(boolean b) { dataManager.set(FED, b); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && getSprayCooldown() > 0) setSprayCooldown(getSprayCooldown() - 1);
        if (getAnimation() == ANIMATION_SPRAY) {
            if (getAnimationTick() == 10 && !world.isRemote) radiationCloud(world, posX, posY + 0.2, posZ, 2.3F, 200, 2000, 0);
            else if (getAnimationTick() >= 10 && getAnimationTick() <= 30 && world.isRemote) {
                for (int i = 0; i < 2; i++) {
                    double ox = rand.nextFloat() - 0.5, oy = rand.nextFloat() - 0.5, oz = rand.nextFloat() - 0.5;
                    double l = Math.sqrt(ox * ox + oy * oy + oz * oz) + 1e-4;
                    ToxicCaves.fx(ToxicParticleKinds.GAMMAROACH, posX + (rand.nextDouble() - 0.5) * 2, posY + getEyeHeight(), posZ + (rand.nextDouble() - 0.5) * 2, ox / l * 0.1, oy / l * 0.1 + 0.05, oz / l * 0.1);
                }
            }
        }
        if (!world.isRemote && isBeingRidden() && getAttackTarget() == null) removePassengers();
    }

    public void triggerSpraying() {
        if (getSprayCooldown() <= 0 && getAnimation() == NO_ANIMATION) {
            playSound(ACSounds.get("gammaroach_spray"), 1F, 1F);
            tryAnimation(ANIMATION_SPRAY);
            setSprayCooldown(10000 + rand.nextInt(24000));
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        boolean prev = super.attackEntityFrom(src, amount);
        if (prev && src.getTrueSource() instanceof EntityLivingBase && !((EntityLivingBase) src.getTrueSource()).isPotionActive(ToxicCaves.IRRADIATED)) triggerSpraying();
        return prev;
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (getAnimation() == ANIMATION_RAM || getAnimation() == ANIMATION_SPRAY) { strafe = 0; forward = 0; }
        super.travel(strafe, vertical, forward);
    }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == ToxicItems.SPELUNKIE && (getAttackTarget() == p || !isFed())) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            if (!world.isRemote) { setFed(true); setRevengeTarget(null); setAttackTarget(null); enablePersistence(); world.setEntityState(this, (byte) 49); }
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override
    public void handleStatusUpdate(byte b) {
        if (b == 49) {
            for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX, posY + height * 0.5, posZ, (rand.nextFloat() - 0.5) * 0.1, rand.nextFloat() * 0.15, (rand.nextFloat() - 0.5) * 0.1, net.minecraft.item.Item.getIdFromItem(ToxicItems.SPELUNKIE));
        } else super.handleStatusUpdate(b);
    }

    @Override public double getMountedYOffset() { return height * 0.8; }
    @Override public EnumCreatureAttribute getCreatureAttribute() { return EnumCreatureAttribute.ARTHROPOD; }
    @Override protected boolean canDespawn() { return !isFed() && !hasCustomName(); }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SPRAY, ANIMATION_RAM}; }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("SprayCooldown", getSprayCooldown()); t.setBoolean("Fed", isFed()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setSprayCooldown(t.getInteger("SprayCooldown")); setFed(t.getBoolean("Fed")); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("gammaroach_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("gammaroach_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("gammaroach_death"); }
    @Override protected void playStepSound(BlockPos p, Block b) { playSound(ACSounds.get("gammaroach_step"), 1F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) { int n = rand.nextInt(4 + looting); if (n > 0) dropItem(ToxicItems.TOXIC_PASTE, n); }
    @Override protected boolean isValidLightLevel() { return true; }

    /** MeleeGoal: rams the target; now and then fetches another monster on its back and carries it over. */
    private class Melee extends EntityAIBase {
        private int checkForMobsTime;
        private EntityLiving pickup;
        Melee() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void resetTask() {
            if (pickup != null) { if (pickup.getRidingEntity() == GammaroachEntity.this) pickup.dismountRidingEntity(); pickup = null; checkForMobsTime = 20; }
        }
        public void updateTask() {
            checkForMobsTime--;
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            if (checkForMobsTime < 0) {
                checkForMobsTime = 120 + rand.nextInt(100);
                List<EntityLiving> list = world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(30, 12, 30),
                        e -> e instanceof IMob && !(e instanceof GammaroachEntity) && e.getDistance(t) > 5 && !e.isRiding() && e.width < 1.5F);
                list.sort(Comparator.comparingDouble(GammaroachEntity.this::getDistanceSq));
                if (!list.isEmpty()) pickup = list.get(0);
            }
            if (pickup == null || pickup.getRidingEntity() == GammaroachEntity.this || !pickup.isEntityAlive()) {
                getNavigator().tryMoveToEntityLiving(t, 1.0D);
                getLookHelper().setLookPositionWithEntity(t, 180, 30);
                if (getDistance(t) < 1.5F + t.width) {
                    if (getAnimation() == NO_ANIMATION) tryAnimation(ANIMATION_RAM);
                    else if (getAnimation() == ANIMATION_RAM && getAnimationTick() == 10) {
                        playSound(ACSounds.get("gammaroach_attack"), 1F, 1F);
                        t.attackEntityFrom(DamageSource.causeMobDamage(GammaroachEntity.this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
                    }
                    if (pickup != null) { pickup.dismountRidingEntity(); pickup = null; }
                }
            } else {
                getNavigator().tryMoveToEntityLiving(pickup, 1.0D);
                if (getDistance(pickup) < 1.5F + pickup.width) { pickup.startRiding(GammaroachEntity.this, true); pickup.attackEntityFrom(DamageSource.CACTUS, 1); }
            }
        }
    }
}
