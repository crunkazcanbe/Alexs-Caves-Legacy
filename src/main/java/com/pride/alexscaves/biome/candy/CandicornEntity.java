package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.entity.AnimatedMeleeGoal;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Candicorn: the candy-cane unicorn. Herds roam the cavity; tame one with caramel apples (1 in 3), saddle and
 * ride it — sprinting makes it lower its horn and charge, bowling over anything in front (CandicornEntity).
 * Sneak-right-click cycles wander / sit / follow.
 */
public class CandicornEntity extends EntityTameable implements IAnimatedMob, ICandyMob {
    public static final Animation ANIMATION_BUCK = Animation.create(25), ANIMATION_TAIL_FLICK_1 = Animation.create(12), ANIMATION_TAIL_FLICK_2 = Animation.create(12),
            ANIMATION_NIBBLE_IDLE = Animation.create(35), ANIMATION_STAB = Animation.create(25);
    private static final DataParameter<Integer> VARIANT = EntityDataManager.createKey(CandicornEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> SADDLED = EntityDataManager.createKey(CandicornEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> RUNNING = EntityDataManager.createKey(CandicornEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CHARGING = EntityDataManager.createKey(CandicornEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> COMMAND = EntityDataManager.createKey(CandicornEntity.class, DataSerializers.VARINT);
    private final Progress run = new Progress(5F), sit = new Progress(5F), leap = new Progress(5F), vehicle = new Progress(5F);
    private float charge, prevCharge, maneAngle, prevManeAngle, tailYaw, prevTailYaw, leapPitch, prevLeapPitch;
    private Animation anim = NO_ANIMATION;
    private int animTick;

    public CandicornEntity(World w) { super(w); setSize(1.7F, 2.25F); stepHeight = 1.1F; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(VARIANT, 0); dataManager.register(SADDLED, false); dataManager.register(RUNNING, false); dataManager.register(CHARGING, false); dataManager.register(COMMAND, 0); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(64);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, aiSit);
        tasks.addTask(2, new EntityAIFollowOwner(this, 1.0, 8F, 1.4F) {
            @Override public boolean shouldExecute() { return dataManager.get(COMMAND) == 2 && super.shouldExecute(); }
        });
        tasks.addTask(3, new EntityAIPanic(this, 1.4) { @Override public boolean shouldExecute() { return isChild() && super.shouldExecute(); } });
        tasks.addTask(4, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return new Object[][]{{ANIMATION_STAB, 12}, {ANIMATION_BUCK, 12}}; }
            public void onHit(EntityLivingBase t, Animation a) {
                t.attackEntityFrom(DamageSource.causeMobDamage(CandicornEntity.this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
                if (a == ANIMATION_BUCK) t.knockBack(CandicornEntity.this, 1F, posX - t.posX, posZ - t.posZ);
            }
        }, 1.4, 0.5));
        tasks.addTask(5, new EntityAIMate(this, 1.0));
        tasks.addTask(6, new EntityAIFollowParent(this, 1.0));
        tasks.addTask(7, new EntityAIWanderAvoidWater(this, 1.0));
        tasks.addTask(8, new EntityAITempt(this, 1.1, CandyItems.CARAMEL_APPLE, false));
        tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8F));
        tasks.addTask(10, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, true));
    }

    public int getVariant() { return dataManager.get(VARIANT); }
    public boolean isSaddled() { return dataManager.get(SADDLED); }
    public float getRunProgress(float pt) { return run.get(pt); }
    public float getSitProgress(float pt) { return sit.get(pt); }
    public float getLeapProgress(float pt) { return leap.get(pt); }
    public float getVehicleProgress(float pt) { return vehicle.get(pt); }
    public float getChargeProgress(float pt) { return (prevCharge + (charge - prevCharge) * pt) * 0.2F; }
    public float getManeAngle(float pt) { return prevManeAngle + (maneAngle - prevManeAngle) * pt; }
    public float getTailYaw(float pt) { return prevTailYaw + (tailYaw - prevTailYaw) * pt; }
    public float getLeapPitch(float pt) { return prevLeapPitch + (leapPitch - prevLeapPitch) * pt; }

    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
        dataManager.set(VARIANT, rand.nextInt(5));
        return super.onInitialSpawn(d, data);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        AnimationHandler.INSTANCE.updateAnimations(this);
        prevCharge = charge; prevManeAngle = maneAngle; prevTailYaw = tailYaw; prevLeapPitch = leapPitch;
        boolean charging = dataManager.get(CHARGING);
        run.tick(dataManager.get(RUNNING) || charging || (isBeingRidden() && getControllingPassenger() != null && getControllingPassenger().isSprinting()));
        sit.tick(isSitting());
        leap.tick(!onGround && !isInWater());
        vehicle.tick(isBeingRidden());
        charge = charging ? Math.min(5F, charge + 1) : Math.max(0, charge - 0.25F);
        maneAngle = ACMath.approachDegrees(maneAngle, isBeingRidden() && getControllingPassenger() != null ? getControllingPassenger().rotationYaw - renderYawOffset : 0, 10);
        tailYaw = ACMath.approachDegrees(tailYaw, renderYawOffset, 8);
        leapPitch += (MathHelper.clamp((float) (-motionY * 60), -40, 40) - leapPitch) * 0.3F;
        if (world.isRemote) return;
        if (getAnimation() == NO_ANIMATION && rand.nextInt(150) == 0) tryAnimation(new Animation[]{ANIMATION_TAIL_FLICK_1, ANIMATION_TAIL_FLICK_2, ANIMATION_NIBBLE_IDLE}[rand.nextInt(3)]);
        Entity rider = getControllingPassenger();
        boolean wantCharge = rider instanceof EntityPlayer && rider.isSprinting();
        if (wantCharge != charging) dataManager.set(CHARGING, wantCharge);
        if (charging) {
            Vec3d focal = getPositionVector().add(new Vec3d(0, 0, 1.5).rotateYaw((float) Math.toRadians(-renderYawOffset)));
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(1.5))) {
                if (e == this || e == rider || e.isOnSameTeam(this) || e.getDistanceSq(focal.x, focal.y, focal.z) > 4) continue;
                if (e.attackEntityFrom(DamageSource.causeMobDamage(this), 6F)) { e.knockBack(this, 2F, focal.x - e.posX, focal.z - e.posZ); playSound(ACSounds.get("candicorn_charge_start"), 1F, 1F); }
            }
            if (ticksExisted % 4 == 0) ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.SPELL_MOB, posX, posY + 1, posZ, 3, 0.5, 0.5, 0.5, 1.0);
        }
    }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == CandyItems.CARAMEL_APPLE && !isTamed()) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            if (!world.isRemote) {
                if (rand.nextInt(3) == 0) { setTamedBy(p); navigator.clearPath(); setAttackTarget(null); dataManager.set(COMMAND, 2); playTameEffect(true); world.setEntityState(this, (byte) 7); }
                else { playTameEffect(false); world.setEntityState(this, (byte) 6); }
            }
            return true;
        }
        if (s.getItem() == Items.SADDLE && !isSaddled() && !isChild() && isTamed()) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            dataManager.set(SADDLED, true);
            playSound(net.minecraft.init.SoundEvents.ENTITY_PIG_SADDLE, 0.5F, 1F);
            return true;
        }
        if (isTamed() && isOwner(p) && !isBreedingItem(s)) {
            if (s.getItem() == Items.SHEARS && isSaddled()) { dataManager.set(SADDLED, false); if (!world.isRemote) dropItem(Items.SADDLE, 1); return true; }
            if (p.isSneaking()) {
                int c = (dataManager.get(COMMAND) + 1) % 3;
                dataManager.set(COMMAND, c);
                setSitting(c == 1);
                aiSit.setSitting(c == 1);
                if (!world.isRemote) p.sendStatusMessage(new TextComponentTranslation("entity.alexscaves.all.command_" + c, getDisplayName()), true);
                return true;
            }
            if (isSaddled() && !isBeingRidden()) { if (!world.isRemote) p.startRiding(this); return true; }
        }
        return super.processInteract(p, hand);
    }

    // ---- riding (horse-like)
    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return getControllingPassenger() instanceof EntityLivingBase; }
    @Override public double getMountedYOffset() { return height * 0.78; }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        Entity e = getControllingPassenger();
        if (isBeingRidden() && e instanceof EntityLivingBase) {
            EntityLivingBase r = (EntityLivingBase) e;
            rotationYaw = r.rotationYaw; prevRotationYaw = rotationYaw;
            rotationPitch = r.rotationPitch * 0.5F;
            setRotation(rotationYaw, rotationPitch);
            renderYawOffset = rotationYaw; rotationYawHead = renderYawOffset;
            strafe = r.moveStrafing * 0.5F;
            forward = r.moveForward;
            if (forward <= 0) forward *= 0.25F;
            stepHeight = 1.1F;
            jumpMovementFactor = getAIMoveSpeed() * 0.1F;
            if (canPassengerSteer()) {
                float speed = (float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
                setAIMoveSpeed(dataManager.get(CHARGING) ? speed * 1.9F : r.isSprinting() ? speed * 1.6F : speed);
                super.travel(strafe, vertical, forward);
            } else { motionX = motionY = motionZ = 0; }
            return;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == CandyItems.CARAMEL_APPLE; }
    @Override public EntityAgeable createChild(EntityAgeable other) { CandicornEntity c = new CandicornEntity(world); c.dataManager.set(VARIANT, rand.nextBoolean() ? getVariant() : ((CandicornEntity) other).getVariant()); return c; }
    @Override public boolean canMateWith(net.minecraft.entity.passive.EntityAnimal o) { return o instanceof CandicornEntity && o != this && isInLove() && o.isInLove(); }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("candicorn_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("candicorn_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("candicorn_death"); }
    @Override protected void playStepSound(net.minecraft.util.math.BlockPos p, net.minecraft.block.Block b) { playSound(ACSounds.get(run.cur > 2 ? "candicorn_gallop" : "candicorn_step"), 0.4F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (isSaddled()) dropItem(Items.SADDLE, 1); if (rand.nextInt(3) == 0) dropItem(CandyItems.SWEET_TOOTH, 1); }
    @Override public boolean getCanSpawnHere() { return true; }

    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Variant", getVariant()); t.setBoolean("Saddled", isSaddled()); t.setInteger("Command", dataManager.get(COMMAND)); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(VARIANT, t.getInteger("Variant")); dataManager.set(SADDLED, t.getBoolean("Saddled")); dataManager.set(COMMAND, t.getInteger("Command")); }

    @Override public int getAnimationTick() { return animTick; }
    @Override public void setAnimationTick(int t) { animTick = t; }
    @Override public Animation getAnimation() { return anim; }
    @Override public void setAnimation(Animation a) { anim = a == null ? NO_ANIMATION : a; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_BUCK, ANIMATION_TAIL_FLICK_1, ANIMATION_TAIL_FLICK_2, ANIMATION_NIBBLE_IDLE, ANIMATION_STAB}; }
    @Override public boolean tryAnimation(Animation a) { if (anim != NO_ANIMATION) return false; if (!world.isRemote) AnimationHandler.INSTANCE.sendAnimationMessage(this, a); return true; }
}
