package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Watcher: a gaunt shadow stalker born from a sacrificed gloomoth. It hunts players across huge distances, turns into a
 * flying shade to cross gaps, and POSSESSES its victim: your camera is pulled into the watcher's eyes and you freeze
 * until you mash jump to break free (or it reaches you). Port of WatcherEntity + WatcherAttackGoal.
 */
public class WatcherEntity extends ForlornMob {
    private static final DataParameter<Boolean> RUNNING = EntityDataManager.createKey(WatcherEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SHADE = EntityDataManager.createKey(WatcherEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> POSSESSED = EntityDataManager.createKey(WatcherEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Float> STRENGTH = EntityDataManager.createKey(WatcherEntity.class, DataSerializers.FLOAT);
    public static final Animation ANIMATION_ATTACK_0 = Animation.create(15);
    public static final Animation ANIMATION_ATTACK_1 = Animation.create(15);
    static final String COOLDOWN_TAG = "alexscaves_last_possessed_time";
    private final Progress run = new Progress(5F), shade = new Progress(5F);
    private int lastPossession = -1000, possessedTimeout, retreatFor, possessions;
    private Vec3d retreatTo;

    public WatcherEntity(World w) { super(w, "watcher"); setSize(0.9F, 1.9F); experienceValue = 15; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(RUNNING, false); dataManager.register(SHADE, false); dataManager.register(POSSESSED, -1); dataManager.register(STRENGTH, 0F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(128);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1D, 0.01F));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(3, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, UnderzealotEntity.class, WatcherEntity.class, ForsakenEntity.class));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, 10, false, false, null));
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_ATTACK_0, ANIMATION_ATTACK_1}; }

    public boolean isShadeMode() { return dataManager.get(SHADE); }
    public float getRunAmount(float pt) { return run.get(pt); }
    public float getShadeAmount(float pt) { return shade.get(pt); }
    public float getPossessionStrength() { return dataManager.get(STRENGTH); }
    public Entity getPossessedEntity() { int id = dataManager.get(POSSESSED); return id < 0 ? null : world.getEntityByID(id); }

    /** Client sends this when the possessed player presses jump (PossessionKeyMessage). */
    public void struggle() { dataManager.set(STRENGTH, Math.min(1F, getPossessionStrength() + 0.12F)); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        run.tick(dataManager.get(RUNNING));
        shade.tick(isShadeMode());
        if (world.isRemote) {
            if (isShadeMode() && rand.nextBoolean()) world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX + (rand.nextFloat() - 0.5) * width, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * width, 0, 0, 0);
            return;
        }
        setNoGravity(isShadeMode());
        fallDistance = 0;
        Entity possessed = getPossessedEntity();
        if (possessed != null) {
            if (!possessed.isEntityAlive() || !isEntityAlive()) { endPossession(possessed); }
            else {
                possessedTimeout++;
                float s = getPossessionStrength();
                if (possessedTimeout > 140) s = Math.min(1F, s + 0.1F);
                else s = Math.max(0F, s - 0.05F);
                dataManager.set(STRENGTH, s);
                possessed.motionX = 0; possessed.motionZ = 0;
                if (possessed.getDistance(this) < 1.5F || s >= 1F && possessedTimeout > 40) endPossession(possessed);
            }
        }
        tickAttack();
    }

    private void endPossession(Entity p) {
        if (p instanceof EntityPlayer) setCooldown((EntityPlayer) p);
        dataManager.set(POSSESSED, -1);
        possessedTimeout = 0;
    }

    private boolean canPossess(EntityPlayer p) {
        NBTTagCompound d = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        return world.getTotalWorldTime() - d.getLong(COOLDOWN_TAG) >= 300;
    }

    static void setCooldown(EntityPlayer p) {
        NBTTagCompound root = p.getEntityData();
        NBTTagCompound d = root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        d.setLong(COOLDOWN_TAG, p.world.getTotalWorldTime());
        root.setTag(EntityPlayer.PERSISTED_NBT_TAG, d);
    }

    private void tickAttack() {
        EntityLivingBase t = getAttackTarget();
        if (t == null || !t.isEntityAlive()) { dataManager.set(RUNNING, false); dataManager.set(SHADE, false); return; }
        double dist = getDistance(t);
        getLookHelper().setLookPositionWithEntity(t, 30, 30);
        if (retreatFor-- > 0 && retreatTo != null) {
            Vec3d v = retreatTo.subtract(getPositionVector());
            if (v.lengthVector() > 1) { v = v.normalize().scale(0.2); motionX += v.x * 0.5; motionY += v.y * 0.5; motionZ += v.z * 0.5; dataManager.set(SHADE, true); }
            else retreatTo = null;
        } else {
            boolean ground = ticksExisted % 20 != 0 || getNavigator().getPathToEntityLiving(t) != null;
            dataManager.set(SHADE, !ground && !(dist < 6 && canEntityBeSeen(t) && onGround));
            if (dist > t.width + width + 0.5F) {
                double speed = (dataManager.get(RUNNING) ? 1.3 : 1.0) + Math.min(Math.log(possessions + 1), 1) * 0.6;
                if (isShadeMode()) {
                    Vec3d d = t.getPositionEyes(1F).subtract(getPositionVector()).normalize().scale(0.05 * speed);
                    motionX += d.x; motionY += d.y + 0.01; motionZ += d.z;
                    motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
                    rotationYaw = renderYawOffset = (float) (Math.atan2(motionZ, motionX) * 180 / Math.PI) - 90F;
                } else getNavigator().tryMoveToEntityLiving(t, speed);
            } else if (canEntityBeSeen(t)) {
                getNavigator().clearPath();
                if (getAnimation() == NO_ANIMATION) { tryAnimation(rand.nextBoolean() ? ANIMATION_ATTACK_0 : ANIMATION_ATTACK_1); playSound(ACSounds.get("watcher_attack"), 1F, 1F); }
                else if (getAnimationTick() == 8) {
                    hitIfClose(t, 1F, 1F);
                    t.knockBack(this, 0.5F, posX - t.posX, posZ - t.posZ);
                    retreatFor = 30 + rand.nextInt(30);
                    Vec3d away = t.getPositionVector().subtract(getPositionVector()).normalize().scale(-15);
                    retreatTo = getPositionVector().add(away).addVector(0, 3, 0);
                }
            }
        }
        if (possessions > 2 || dist < 20) dataManager.set(RUNNING, true);
        // possess: once in a while, from far away, if the victim isn't on cooldown
        if (t instanceof EntityPlayerMP && getPossessedEntity() == null && ticksExisted - lastPossession > 100 && dist > 6 && canEntityBeSeen(t) && canPossess((EntityPlayer) t)) {
            lastPossession = ticksExisted;
            possessions++;
            setCooldown((EntityPlayer) t);
            dataManager.set(POSSESSED, t.getEntityId());
            dataManager.set(STRENGTH, 1F);
            possessedTimeout = 0;
            playSound(ACSounds.get("watcher_scare"), 3F, 1F);
        }
    }

    @Override public void fall(float d, float m) {}
    @Override public boolean isPushedByWater() { return !isShadeMode(); }
    @Override protected boolean canDespawn() { return false; }
    @Override protected void dropFewItems(boolean hit, int looting) { int g = rand.nextInt(2 + rand.nextInt(1 + looting)); if (g > 0) dropItem(ForlornItems.OCCULT_GEM, g); int t = rand.nextInt(3 + rand.nextInt(2 + looting)); if (t > 0) dropItem(ForlornItems.DARK_TATTERS, t); }
}
