package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Atlatitan: the gentle giant. Browses tree canopies with its long neck; kicks, stomps and tail-whips when hurt. */
public class AtlatitanEntity extends SauropodBaseEntity implements com.pride.alexscaves.network.ACNetwork.IRiderKeyListener {
    private static final net.minecraft.network.datasync.DataParameter<Integer> RIDEABLE_FOR = net.minecraft.network.datasync.EntityDataManager.createKey(AtlatitanEntity.class, net.minecraft.network.datasync.DataSerializers.VARINT);
    private static final net.minecraft.network.datasync.DataParameter<Float> METER = net.minecraft.network.datasync.EntityDataManager.createKey(AtlatitanEntity.class, net.minecraft.network.datasync.DataSerializers.FLOAT);

    public AtlatitanEntity(World w) { super(w); setSize(5.0F, 8.0F); }

    @Override public float getScale() { return isChild() ? 0.15F : 1F; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(RIDEABLE_FOR, 0); dataManager.register(METER, 0F); }

    public int getRideableFor() { return dataManager.get(RIDEABLE_FOR); }
    public void setRideableFor(int t) { dataManager.set(RIDEABLE_FOR, t); }
    public float getMeterAmount() { return dataManager.get(METER); }

    /** Serene Salad makes a grown atlatitan friendly enough to ride for 10 minutes. */
    @Override
    public boolean processInteract(EntityPlayer p, net.minecraft.util.EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == ACItems.SERENE_SALAD && !isChild()) {
            if (!p.capabilities.isCreativeMode) { s.shrink(1); p.inventory.addItemStackToInventory(new ItemStack(net.minecraft.init.Items.BOWL)); }
            if (!world.isRemote) setRideableFor(12000);
            return true;
        }
        if (super.processInteract(p, hand)) return true;
        if (getRideableFor() > 0 && !isChild() && !isBeingRidden() && !p.isSneaking()) {
            if (!world.isRemote) p.startRiding(this);
            return true;
        }
        return false;
    }

    @Override
    public void onRiderKey(net.minecraft.entity.player.EntityPlayerMP rider, int key) {
        if (key == 1 && getMeterAmount() >= 1F && getAnimation() == NO_ANIMATION) {
            rotationYaw = renderYawOffset = rider.rotationYawHead;
            tryAnimation(ANIMATION_STOMP);
            dataManager.set(METER, 0F);
        }
    }

    @Override public net.minecraft.entity.Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return getControllingPassenger() instanceof EntityPlayer; }
    @Override protected boolean canFitPassenger(net.minecraft.entity.Entity e) { return getPassengers().isEmpty(); }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        net.minecraft.entity.Entity c = getControllingPassenger();
        if (isBeingRidden() && c instanceof EntityPlayer) {
            EntityPlayer r = (EntityPlayer) c;
            setAttackTarget(null);
            float f = r.moveForward < 0 ? 0.5F : 1F;
            riderWantsToMove = r.moveForward != 0 || r.moveStrafing != 0;
            if (riderWantsToMove && getAnimation() != ANIMATION_STOMP) {
                rotationYaw = r.rotationYaw; prevRotationYaw = rotationYaw;
                rotationPitch = r.rotationPitch * 0.25F;
                setRotation(rotationYaw, rotationPitch);
                renderYawOffset = rotationYaw; rotationYawHead = rotationYaw;
            }
            // lurching sauropod gait: speed peaks as the legs push off (getRiddenSpeed)
            float speed = 0F;
            if (areLegsMoving()) {
                float slam = getLegSlamAmount(2.0F, 0.66F);
                if (slam >= 0.65F) speed = (slam - 0.65F) / 0.35F;
            }
            setAIMoveSpeed((float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * Math.max(speed, riderWantsToMove ? 0.25F : 0F));
            super.travel(r.moveStrafing * 0.35F, vertical, r.moveForward * 0.8F * f);
            return;
        }
        riderWantsToMove = false;
        super.travel(strafe, vertical, forward);
    }

    @Override
    public void updatePassenger(net.minecraft.entity.Entity p) {
        if (!isPassenger(p)) return;
        float seatY = 0.5F, seatZ = 0.5F;
        if (getAnimation() == ANIMATION_STOMP) {
            float a = com.pride.alexscaves.world.ACMath.cullAnimationTick(getAnimationTick(), 1F, ANIMATION_STOMP, 1.0F, 0, 30);
            seatY += a * 1.5F; seatZ += a * -4.5F;
        }
        double yaw = Math.toRadians(renderYawOffset);
        p.setPosition(posX - Math.sin(yaw) * seatZ, posY + seatY + getMountedYOffset() - getLegSolverBodyOffset() + p.getYOffset(), posZ + Math.cos(yaw) * seatZ);
        p.fallDistance = 0;
    }

    @Override public double getMountedYOffset() { return height * 0.75; }
    @Override protected boolean canDespawn() { return super.canDespawn() && getRideableFor() <= 0; }

    @Override
    public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("RideableTime", getRideableFor()); }
    @Override
    public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound t) { super.readEntityFromNBT(t); setRideableFor(t.getInteger("RideableTime")); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) {
            if (getRideableFor() > 0) setRideableFor(getRideableFor() - 1);
            if (ticksExisted % 100 == 0 && getHealth() < getMaxHealth()) heal(2);
            float m = getMeterAmount();
            if (isBeingRidden()) {
                if (m < 1F) {
                    dataManager.set(METER, Math.min(1F, m + 0.0025F));
                    if (m + 0.0025F >= 1F && getControllingPassenger() instanceof EntityPlayer)
                        ((EntityPlayer) getControllingPassenger()).sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("entity.alexscaves.atlatitan.stomp_ready"), true);
                }
            } else if (m != 0F) dataManager.set(METER, 0F);
        } else if (getRideableFor() > 0 && !isBeingRidden() && rand.nextInt(8) == 0) {
            net.minecraft.util.math.Vec3d h = headPart.centeredPosition();
            world.spawnParticle(net.minecraft.util.EnumParticleTypes.HEART, h.x + (rand.nextFloat() - 0.5F) * 2F, h.y + rand.nextFloat() * 2F, h.z + (rand.nextFloat() - 0.5F) * 2F, 0, 0.05, 0);
        }
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.325 * 0.6);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(400);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(8);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return new Object[][]{{ANIMATION_STOMP, -1}, {ANIMATION_LEFT_KICK, -1}, {ANIMATION_RIGHT_KICK, -1}, {ANIMATION_LEFT_WHIP, -1}, {ANIMATION_RIGHT_WHIP, -1}}; }
            public void onHit(EntityLivingBase t, Animation a) {}
        }, 1.2, 3.0));
        tasks.addTask(2, new EntityAIMate(this, 1.0D));
        tasks.addTask(4, new EntityAITempt(this, 1.1D, Item.getItemFromBlock(ACBlocks.TREE_STAR), false));
        tasks.addTask(5, new NibbleTreesGoal());
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D, 0.001F));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 30.0F));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    /** AtlatitanNibbleTreesGoal: stretch up to a canopy and strip leaves. */
    private class NibbleTreesGoal extends EntityAIBase {
        BlockPos target;
        NibbleTreesGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (rand.nextInt(200) != 0 || getAttackTarget() != null) return false;
            for (int i = 0; i < 40; i++) {
                BlockPos p = new BlockPos(AtlatitanEntity.this).add(rand.nextInt(30) - 15, 5 + rand.nextInt(10), rand.nextInt(30) - 15);
                if (world.getBlockState(p).getMaterial() == Material.LEAVES || world.getBlockState(p).getBlock() == ACBlocks.PEWEN_PINES) { target = p; return true; }
            }
            return false;
        }
        public boolean shouldContinueExecuting() { return target != null && getAttackTarget() == null; }
        public void updateTask() {
            getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 10, 10);
            if (getDistanceSq(target.getX() + 0.5, posY, target.getZ() + 0.5) > 64) getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
            else {
                getNavigator().clearPath();
                if (tryAnimation(ANIMATION_EAT_LEAVES)) {
                    if (net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, AtlatitanEntity.this)) world.destroyBlock(target, false);
                    heal(10);
                }
                target = null;
            }
        }
    }

    @Override
    public void playLivingSound() { if (tryAnimation(ANIMATION_SPEAK)) playSound(ACSounds.get("atlatitan_idle"), 3F, getSoundPitch()); }

    @Override protected String stepSound() { return "atlatitan_step"; }
    @Override protected String stompSound() { return "atlatitan_stomp"; }
    @Override protected String kickSound() { return "atlatitan_kick"; }
    @Override protected String tailSound() { return "atlatitan_tail"; }
    @Override protected float stompDamage() { return 8F; }
    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == Item.getItemFromBlock(ACBlocks.TREE_STAR); }
    @Override public Block getEggBlock() { return ACBlocks.ATLATITAN_EGG; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("atlatitan_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("atlatitan_death"); }
    @Override protected float getSoundVolume() { return 3F; }
    @Override protected void dropFewItems(boolean hit, int looting) {
        dropItem(isBurning() ? ACItems.COOKED_DINOSAUR_CHOP : ACItems.DINOSAUR_CHOP, 4 + rand.nextInt(3 + looting));
        dropItem(ACItems.HEAVY_BONE, 2 + rand.nextInt(2));
        dropItem(ACItems.TOUGH_HIDE, 1 + rand.nextInt(2));
    }
    @Override public float getEyeHeight() { return height * 0.9F; }
}
