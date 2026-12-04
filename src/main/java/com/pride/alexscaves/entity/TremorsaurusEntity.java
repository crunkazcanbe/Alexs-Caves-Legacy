package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACPotions;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Tremorsaurus: the apex predator. Sniffs, roars (stunning everything nearby), bites and shakes prey.
 * Stun it with a primitive club and feed it Serene Salad (a few times) to tame; tamed ones are rideable,
 * the attack key bites and the roar key roars.
 */
public class TremorsaurusEntity extends DinosaurEntity implements ACNetwork.IRiderKeyListener {
    public static final Animation ANIMATION_SNIFF = Animation.create(30);
    public static final Animation ANIMATION_SPEAK = Animation.create(15);
    public static final Animation ANIMATION_ROAR = Animation.create(55);
    public static final Animation ANIMATION_BITE = Animation.create(15);
    public static final Animation ANIMATION_SHAKE_PREY = Animation.create(40);
    public final LegSolver legSolver = new LegSolver(new LegSolver.Leg(-0.45F, 0.75F, 1.0F, false), new LegSolver.Leg(-0.45F, -0.75F, 1.0F, false));
    private int tameAttempts, roarCooldown;
    private EntityLivingBase heldPrey;
    public boolean princess;

    public TremorsaurusEntity(World w) { super(w); setSize(2.5F, 3.85F); stepHeight = 1.1F; }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(14);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(150);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, aiSit);
        tasks.addTask(2, new AnimatedMeleeGoal<TremorsaurusEntity>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return new Object[][]{{ANIMATION_BITE, 11}, {ANIMATION_BITE, 11}, {ANIMATION_SHAKE_PREY, 36}}; }
            public void onHit(EntityLivingBase t, Animation a) {
                playSound(ACSounds.get(a == ANIMATION_SHAKE_PREY ? "tremorsaurus_throw" : "tremorsaurus_bite"), 1F, getSoundPitch());
                if (attackEntityAsMob(t)) t.knockBack(TremorsaurusEntity.this, a == ANIMATION_SHAKE_PREY ? 1.2F : 0.5F, posX - t.posX, posZ - t.posZ);
            }
        }, 1.4, 1.2) {
            @Override public void startExecuting() { if (roarCooldown <= 0 && rand.nextInt(3) == 0) roar(); }
        });
        tasks.addTask(3, new EntityAIFollowOwner(this, 1.1D, 10.0F, 3.0F));
        tasks.addTask(4, new EntityAIMate(this, 1.0D));
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D, 0.0111F));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 15.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, true));
        targetTasks.addTask(4, new EntityAITargetNonTamed<>(this, EntityAnimal.class, false, e -> e != null && !(e instanceof TremorsaurusEntity) && !e.isChild() && rand.nextInt(4) == 0));
        targetTasks.addTask(5, new EntityAITargetNonTamed<>(this, EntityPlayer.class, true, e -> e != null && getDistanceSq(e) < 400));
    }

    public void roar() {
        if (tryAnimation(ANIMATION_ROAR)) roarCooldown = 300;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (roarCooldown > 0) roarCooldown--;
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() == 5) playSound(ACSounds.get("tremorsaurus_roar"), 4F, getSoundPitch());
        if (!world.isRemote && getAnimation() == ANIMATION_ROAR && getAnimationTick() == 15) {
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(10, 4, 10))) {
                if (e == this || e.isRidingOrBeingRiddenBy(this) || (isTamed() && (isOwner(e) || (e instanceof EntityPlayer && isTamed())))) continue;
                if (e instanceof TremorsaurusEntity) continue;
                e.addPotionEffect(new PotionEffect(ACPotions.STUNNED, 80 + rand.nextInt(40), 0, false, false));
            }
        }
        if (getAnimation() == ANIMATION_SPEAK && getAnimationTick() == 3) playSound(ACSounds.get("tremorsaurus_idle"), getSoundVolume(), getSoundPitch());
        if (getAnimation() == ANIMATION_SNIFF && getAnimationTick() == 5) playSound(ACSounds.get("tremorsaurus_idle"), getSoundVolume() * 0.6F, getSoundPitch() * 1.2F);
        if (ticksExisted % 100 == 0 && getHealth() < getMaxHealth()) heal(2);
        legSolver.update(this, isChild() ? 0.5F : 1F);
        if (!world.isRemote) tickHeldPrey();
    }

    /** Shake-prey attack: the victim is held in the jaws and thrashed side to side, then thrown (original held mob). */
    private void tickHeldPrey() {
        EntityLivingBase t = getAttackTarget();
        if (getAnimation() == ANIMATION_SHAKE_PREY && getAnimationTick() <= 35 && t != null && t.isEntityAlive() && t.getDistance(this) < (isBeingRidden() ? 10F : 5.5F) && !(t instanceof EntityPlayer && ((EntityPlayer) t).capabilities.isCreativeMode)) {
            heldPrey = t;
            net.minecraft.util.math.Vec3d jaw = new net.minecraft.util.math.Vec3d(0, -0.75, 3F);
            if (getAnimationTick() <= 5) jaw = jaw.subtract(0, 1.5F * (getAnimationTick() / 5F), 0);
            else jaw = jaw.rotateYaw(0.8F * (float) Math.cos(ticksExisted * 0.6F));
            net.minecraft.util.math.Vec3d p = jaw.rotatePitch(-rotationPitch * 0.017453292F).rotateYaw(-rotationYawHead * 0.017453292F).add(getPositionEyes(1F));
            t.motionX = p.x - t.posX; t.motionY = p.y - t.posY; t.motionZ = p.z - t.posZ;
            t.velocityChanged = true;
            t.fallDistance = 0;
            if (getAnimationTick() % 10 == 0) t.attackEntityFrom(DamageSource.causeMobDamage(this), 5 + rand.nextInt(2));
        } else if (heldPrey != null) {
            heldPrey.motionX *= 0.6; heldPrey.motionZ *= 0.6;
            playSound(ACSounds.get("tremorsaurus_throw"), 1F, getSoundPitch());
            heldPrey = null;
        }
    }

    @Override
    public void onRiderKey(EntityPlayerMP rider, int key) {
        if (key == 0) tryAnimation(ANIMATION_BITE);
        else if (key == 1 && roarCooldown <= 0) roar();
    }

    @Override
    protected void collideWithEntity(Entity e) {
        super.collideWithEntity(e);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        // rider bite lands on whatever is in front
        if (!world.isRemote && isBeingRidden() && getAnimation() == ANIMATION_BITE && getAnimationTick() == 11) {
            double yaw = Math.toRadians(rotationYaw + 90);
            double fx = posX + Math.cos(yaw) * 3, fz = posZ + Math.sin(yaw) * 3;
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(fx - 1.5, posY, fz - 1.5, fx + 1.5, posY + 3, fz + 1.5))) {
                if (e != this && !isPassenger(e)) { playSound(ACSounds.get("tremorsaurus_bite"), 1F, 1F); attackEntityAsMob(e); }
            }
        }
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        Entity rider = getControllingPassenger();
        if (isBeingRidden() && rider instanceof EntityLivingBase) {
            EntityLivingBase r = (EntityLivingBase) rider;
            rotationYaw = r.rotationYaw; prevRotationYaw = rotationYaw;
            rotationPitch = 0; setRotation(rotationYaw, 0);
            renderYawOffset = rotationYaw; rotationYawHead = rotationYaw;
            if (getAnimation() == ANIMATION_ROAR) { super.travel(0, 0, 0); return; }
            setAIMoveSpeed((float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * 1.5F);
            super.travel(r.moveStrafing * 0.5F, vertical, r.moveForward);
            return;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return getControllingPassenger() instanceof EntityLivingBase; }
    @Override public double getMountedYOffset() { return height * 0.72; }
    @Override public boolean canOwnerMount(EntityPlayer p) { return !isChild(); }

    @Override
    public void updatePassenger(Entity p) {
        if (isPassenger(p)) {
            double yaw = Math.toRadians(renderYawOffset + 90);
            p.setPosition(posX + Math.cos(yaw) * 0.3, posY + getMountedYOffset() + p.getYOffset(), posZ + Math.sin(yaw) * 0.3);
        }
    }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (!isTamed() && s.getItem() == ACItems.SERENE_SALAD && isPotionActive(ACPotions.STUNNED)) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            removePotionEffect(ACPotions.STUNNED);
            if (!world.isRemote) {
                tameAttempts++;
                if (tameAttempts > 3 && rand.nextInt(2) == 0 || tameAttempts > 8) { setTamedBy(p); world.setEntityState(this, (byte) 7); }
                else world.setEntityState(this, (byte) 6);
            }
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override
    public void playLivingSound() {
        if (rand.nextBoolean()) tryAnimation(ANIMATION_SNIFF); else tryAnimation(ANIMATION_SPEAK);
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SNIFF, ANIMATION_SPEAK, ANIMATION_ROAR, ANIMATION_BITE, ANIMATION_SHAKE_PREY}; }
    @Override public boolean tamesFromHatching() { return true; }
    @Override public boolean isBreedingItem(ItemStack s) { return isTamed() && (s.getItem() == ACItems.DINOSAUR_CHOP || s.getItem() == ACItems.COOKED_DINOSAUR_CHOP); }
    @Override public Block getEggBlock() { return ACBlocks.TREMORSAURUS_EGG; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("tremorsaurus_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("tremorsaurus_death"); }
    @Override protected void playStepSound(net.minecraft.util.math.BlockPos p, Block b) { if (!isChild()) playSound(ACSounds.get("tremorsaurus_stomp"), 0.6F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) {
        dropItem(isBurning() ? ACItems.COOKED_DINOSAUR_CHOP : ACItems.DINOSAUR_CHOP, 2 + rand.nextInt(2 + looting));
        dropItem(ACItems.HEAVY_BONE, rand.nextInt(2) + 1);
        if (rand.nextBoolean()) dropItem(ACItems.TOUGH_HIDE, 1);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("TameAttempts", tameAttempts); }
    @Override
    public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); tameAttempts = t.getInteger("TameAttempts"); }

    @Override public float getEyeHeight() { return height * 0.85F; }
    public float getScreenShakeAmount(float pt) { return getAnimation() == ANIMATION_ROAR ? MathHelper.clamp(1F - Math.abs(getAnimationTick() - 25) / 25F, 0, 1) : 0; }
}
