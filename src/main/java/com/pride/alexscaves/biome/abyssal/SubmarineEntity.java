package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * Submarine (SubmarineEntity): a one-seat copper sub. W/S throttle, A/D turn, Space rise, Ctrl dive,
 * R toggles the floodlights. The floodlights really light the water ahead (self-reverting light-water blocks)
 * and draw the Hullbreaker's attention. Hull takes damage in 5 stages (repair with copper ingots); sneak-punch
 * an empty sub to pick it back up. Keeps the rider's air topped up.
 */
public class SubmarineEntity extends Entity implements ACNetwork.IRiderKeyListener, IAnimatedEntity {
    private static final DataParameter<Float> ACCEL = EntityDataManager.createKey(SubmarineEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> LIGHTS = EntityDataManager.createKey(SubmarineEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> DAMAGE = EntityDataManager.createKey(SubmarineEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> OXIDIZATION = EntityDataManager.createKey(SubmarineEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> ALERT = EntityDataManager.createKey(SubmarineEntity.class, DataSerializers.VARINT);
    private static final float TOP_SPEED = 0.65F;

    private float leftProp, rightProp, backProp, prevLeftProp, prevRightProp, prevBackProp;
    private int lSteps; private double lx, ly, lz, lyr, lxr;
    private boolean up, down;
    private int turnLeftTicks, turnRightTicks, creakTime, oxidizeTime = 24000 * 3;
    private double damageSustained;
    public int shakeTime;
    private float sonar, prevSonar;
    private boolean wereLightsOn;
    @Nullable private BlockPos lightAt;

    public SubmarineEntity(World w) { super(w); setSize(3.5F, 3.3F); stepHeight = 1F; preventEntitySpawning = true; }

    @Override
    protected void entityInit() {
        dataManager.register(ACCEL, 0F);
        dataManager.register(LIGHTS, false);
        dataManager.register(DAMAGE, 0);
        dataManager.register(OXIDIZATION, 0);
        dataManager.register(ALERT, 0);
    }

    public float getAcceleration() { return dataManager.get(ACCEL); }
    public void setAcceleration(float f) { dataManager.set(ACCEL, f); }
    public boolean areLightsOn() { return dataManager.get(LIGHTS); }
    public void setLightsOn(boolean b) { dataManager.set(LIGHTS, b); }
    public int getDamageLevel() { return dataManager.get(DAMAGE); }
    public void setDamageLevel(int i) { dataManager.set(DAMAGE, i); }
    public int getOxidizationLevel() { return dataManager.get(OXIDIZATION); }
    public void setOxidizationLevel(int i) { dataManager.set(OXIDIZATION, i); }
    public void alert() { if (getDamageLevel() <= 3) dataManager.set(ALERT, 100); }

    // model hooks
    public float getLeftPropellerRot(float pt) { return prevLeftProp + (leftProp - prevLeftProp) * pt; }
    public float getRightPropellerRot(float pt) { return prevRightProp + (rightProp - prevRightProp) * pt; }
    public float getBackPropellerRot(float pt) { return prevBackProp + (backProp - prevBackProp) * pt; }
    public float getViewYRot(float pt) { return prevRotationYaw + MathHelper.wrapDegrees(rotationYaw - prevRotationYaw) * pt; }
    public float getViewXRot(float pt) { return prevRotationPitch + (rotationPitch - prevRotationPitch) * pt; }
    @Nullable public Entity getFirstPassenger() { return getControllingPassenger(); }
    public float getWaterHeight() {
        float h = 0;
        for (int i = 0; i < 4; i++) if (world.getBlockState(new BlockPos(posX, posY + i, posZ)).getMaterial() == Material.WATER) h = i + 1;
        return h;
    }
    public float getSonarFlashAmount(float pt) {
        float f = prevSonar + (sonar - prevSonar) * pt;
        float f1 = (float) (f * (Math.cos((ticksExisted + pt) * 0.4F) + 1F) * 0.5F);
        return 1F - f + f1;
    }

    @Nullable @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public boolean canBePushed() { return false; }
    @Override public AxisAlignedBB getCollisionBoundingBox() { return getEntityBoundingBox(); }
    @Nullable @Override public AxisAlignedBB getCollisionBox(Entity e) { return e.canBePushed() ? e.getEntityBoundingBox() : null; }
    @Override public boolean canPassengerSteer() { return false; } // server drives it from the rider's input
    @Override public boolean shouldDismountInWater(Entity rider) { return false; }
    @Override public boolean canRiderInteract() { return true; }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 160 * 160; }

    // ------------------------------------------------------------ IAnimatedEntity (only so the rider R key is forwarded)
    @Override public int getAnimationTick() { return 0; }
    @Override public void setAnimationTick(int t) {}
    @Override public Animation getAnimation() { return NO_ANIMATION; }
    @Override public void setAnimation(Animation a) {}
    @Override public Animation[] getAnimations() { return new Animation[0]; }

    /** key 1 = R (lights); 100+bits = held controls from AbyssalClient (1 rise, 2 dive). */
    @Override
    public void onRiderKey(EntityPlayerMP rider, int key) {
        if (key == 1 || key == 12) setLightsOn(!areLightsOn());
        else if (key >= 100) { up = (key & 1) != 0; down = (key & 2) != 0; }
    }

    @Override
    public void onUpdate() {
        prevLeftProp = leftProp; prevRightProp = rightProp; prevBackProp = backProp;
        prevSonar = sonar;
        super.onUpdate();
        boolean wet = getWaterHeight() >= 1.5F;
        if (dataManager.get(ALERT) > 0 && sonar < 1F) sonar += 0.25F;
        if (dataManager.get(ALERT) <= 0 && sonar > 0F) sonar -= 0.25F;
        float accel = getAcceleration();
        if (world.isRemote) {
            if (lSteps > 0) {
                double nx = posX + (lx - posX) / lSteps, ny = posY + (ly - posY) / lSteps, nz = posZ + (lz - posZ) / lSteps;
                rotationYaw = (float) (rotationYaw + MathHelper.wrapDegrees(lyr - rotationYaw) / lSteps);
                rotationPitch = (float) (rotationPitch + (lxr - rotationPitch) / lSteps);
                --lSteps;
                setPosition(nx, ny, nz);
            }
            if (isBeingRidden() && wet && Math.abs(accel) > 0.05F) {
                Vec3d b = new Vec3d(0, 0.3, -2).rotatePitch((float) Math.toRadians(-rotationPitch)).rotateYaw((float) Math.toRadians(-rotationYaw));
                for (int i = 0; i < 1 + rand.nextInt(4); i++) world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX + b.x + rand.nextFloat() - 0.5, posY + height * 0.5 + b.y + rand.nextFloat() - 0.5, posZ + b.z + rand.nextFloat() - 0.5, 0, 0.1, 0);
            }
        } else {
            Entity rider = getControllingPassenger();
            if (rider instanceof EntityLivingBase) control((EntityLivingBase) rider);
            else { up = down = false; }
            accel = getAcceleration(); // control() just changed it; decaying the stale value cancelled the throttle
            if (down || getDamageLevel() >= 4 && !onGround) motionY -= 0.08;
            else if (up && getWaterHeight() > 1.5F) motionY += 0.08;
            if (accel < 0F) setAcceleration(Math.min(0F, accel + 0.01F));
            if (accel > 0F) setAcceleration(Math.max(0F, accel - 0.01F));
            if (Math.abs(accel) > 0) {
                Vec3d v = new Vec3d(0, 0, MathHelper.clamp(accel, -0.25F, TOP_SPEED) * 0.2F).rotatePitch(-rotationPitch * 0.017453292F).rotateYaw(-rotationYaw * 0.017453292F);
                motionX += v.x; motionY += v.y; motionZ += v.z;
            }
            if (isInWater()) {
                move(MoverType.SELF, motionX, motionY, motionZ);
                motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
            } else {
                motionY -= 0.5;
                move(MoverType.SELF, motionX * 0.9, motionY * 0.9, motionZ * 0.9);
                motionX *= 0.1; motionY *= 0.3; motionZ *= 0.1;
            }
            if (getOxidizationLevel() < 3 && --oxidizeTime <= 0) { oxidizeTime = 24000 * (2 + rand.nextInt(2)); dataManager.set(OXIDIZATION, getOxidizationLevel() + 1); }
            if (dataManager.get(ALERT) > 0) {
                dataManager.set(ALERT, dataManager.get(ALERT) - 1);
                if (isBeingRidden() && ticksExisted % 20 == 0) playSound(ACSounds.get("submarine_sonar"), 1F, 1F);
            }
            if (getDamageLevel() > 0 && isBeingRidden() && creakTime-- <= 0) { creakTime = 500 - getDamageLevel() * 120 + rand.nextInt(60); playSound(ACSounds.get("submarine_creak"), 1F, 1F); }
            if (ticksExisted % 200 == 0 && damageSustained > 0) damageSustained--;
            if (ticksExisted % 4 == 0) updateFloodlight();
            if (getDamageLevel() >= 4) removePassengers();
        }
        float pitchSet = MathHelper.clamp(-(float) motionY * 2F, -1F, 1F) * -57.29578F * Math.signum(accel + 0.01F);
        float rot = accel * 30 + Math.signum(accel) * 15;
        backProp += rot;
        leftProp += rot + (turnLeftTicks > 0 ? 5 * turnLeftTicks : 0);
        rightProp += rot + (turnRightTicks > 0 ? 5 * turnRightTicks : 0);
        if (turnLeftTicks > 0) turnLeftTicks--;
        if (turnRightTicks > 0) turnRightTicks--;
        if (shakeTime > 0) shakeTime--;
        if (wereLightsOn != areLightsOn()) { playSound(ACSounds.get(wereLightsOn ? "submarine_light_off" : "submarine_light_on"), 1F, 1F); wereLightsOn = areLightsOn(); }
        if (!world.isRemote) rotationPitch = ACMath.approachDegrees(rotationPitch, MathHelper.clamp(getDamageLevel() >= 4 ? 0 : pitchSet, -50, 50), 2F);
    }

    private void control(EntityLivingBase p) {
        if (p.moveStrafing != 0) {
            float turn = Math.signum(p.moveStrafing);
            if (turn > 0) turnLeftTicks = 5; else turnRightTicks = 5;
            rotationYaw -= turn * 2.5F;
        }
        if (p.moveForward != 0) setAcceleration(ACMath.approach(getAcceleration(), p.moveForward > 0 ? 1F : -0.5F, 0.02F));
        p.setAir(Math.min(p.getAir() + 2, 300));
        if (p instanceof EntityPlayer) ((EntityPlayer) p).addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.NIGHT_VISION, 220, 0, false, false));
    }

    /** Real light: a self-reverting glowing water block ~6 blocks ahead of the floodlights. */
    private void updateFloodlight() {
        BlockPos target = null;
        if (areLightsOn() && isInWater()) {
            Vec3d look = new Vec3d(0, 0, 1).rotatePitch(-rotationPitch * 0.017453292F).rotateYaw(-rotationYaw * 0.017453292F);
            for (int d = 7; d >= 3 && target == null; d--) {
                BlockPos p = new BlockPos(posX + look.x * d, posY + height * 0.5 + look.y * d, posZ + look.z * d);
                if (world.getBlockState(p).getBlock() == Blocks.WATER && world.getBlockState(p).getValue(net.minecraft.block.BlockLiquid.LEVEL) == 0 || world.getBlockState(p).getBlock() == AbyssalBlocks.LIGHT_WATER) target = p;
            }
        }
        if (lightAt != null && !lightAt.equals(target) && world.getBlockState(lightAt).getBlock() == AbyssalBlocks.LIGHT_WATER) world.setBlockState(lightAt, Blocks.WATER.getDefaultState(), 3);
        if (target != null && world.getBlockState(target).getBlock() == Blocks.WATER) world.setBlockState(target, AbyssalBlocks.LIGHT_WATER.getDefaultState(), 3);
        lightAt = target;
    }

    @Override
    public void setDead() {
        if (!world.isRemote && lightAt != null && world.getBlockState(lightAt).getBlock() == AbyssalBlocks.LIGHT_WATER) world.setBlockState(lightAt, Blocks.WATER.getDefaultState(), 3);
        super.setDead();
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) return;
        float f1 = -(rotationPitch / 40F);
        Vec3d seat = new Vec3d(0, -0.2, 0.8 + f1).rotatePitch((float) Math.toRadians(-rotationPitch)).rotateYaw((float) Math.toRadians(-rotationYaw));
        passenger.setPosition(posX + seat.x, posY + height * 0.5 + seat.y + passenger.getYOffset(), posZ + seat.z);
        if (passenger instanceof EntityLivingBase) {
            EntityLivingBase l = (EntityLivingBase) passenger;
            l.renderYawOffset = rotationYaw;
            float f = MathHelper.wrapDegrees(l.rotationYaw - rotationYaw), c = MathHelper.clamp(f, -105F, 105F);
            l.prevRotationYaw += c - f; l.rotationYaw += c - f; l.setRotationYawHead(l.rotationYaw);
        }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer p, EnumHand hand) {
        if (p.isSneaking()) return false;
        ItemStack s = p.getHeldItem(hand);
        if (com.pride.alexscaves.copper.ACCopper.isOre(s, "ingotCopper") && getDamageLevel() > 0) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            playSound(ACSounds.get("submarine_repair"), 1F, 1F);
            setDamageLevel(getDamageLevel() - 1);
            damageSustained = 0;
            return true;
        }
        if (s.getItem() == Items.SLIME_BALL && getOxidizationLevel() > 0) { // stands in for honeycomb/axe scraping
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            dataManager.set(OXIDIZATION, getOxidizationLevel() - 1);
            return true;
        }
        if (!world.isRemote && getDamageLevel() < 4) p.startRiding(this);
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (isEntityInvulnerable(src) || world.isRemote || isDead) return false;
        if (src == DamageSource.DROWN || src == DamageSource.CACTUS || src == DamageSource.HOT_FLOOR || src.isFireDamage() || src == DamageSource.FALL || src == DamageSource.IN_WALL) return false;
        if (src.getTrueSource() instanceof EntityPlayer && ((EntityPlayer) src.getTrueSource()).isSneaking() && !isBeingRidden()) {
            entityDropItem(new ItemStack(AbyssalItems.SUBMARINE), 1F);
            setDead();
            return true;
        }
        damageSustained += amount;
        world.setEntityState(this, (byte) 48);
        if (damageSustained >= 10) {
            damageSustained = 0;
            world.setEntityState(this, (byte) 47);
            if (getDamageLevel() >= 4) {
                for (int i = 0; i < 2 + rand.nextInt(3); i++) entityDropItem(com.pride.alexscaves.copper.ACCopper.ingot(1), 0F);
                playSound(ACSounds.get("submarine_destroy"), 2F, 1F);
                setDead();
                return true;
            }
            setDamageLevel(getDamageLevel() + 1);
        }
        playSound(ACSounds.get("submarine_hit"), 1F, 1F);
        return true;
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 47) {
            shakeTime = 20;
            for (int i = 0; i < 10; i++) world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + (rand.nextFloat() - 0.5) * width, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * width, 0, 0.1, 0, net.minecraft.block.Block.getStateId(Blocks.IRON_BLOCK.getDefaultState()));
        } else if (id == 48) shakeTime = 10;
        else super.handleStatusUpdate(id);
    }

    @Override
    public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int steps, boolean tp) {
        lx = x; ly = y; lz = z; lyr = yaw; lxr = pitch; lSteps = 10;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound t) {
        setLightsOn(t.getBoolean("Lights"));
        setDamageLevel(t.getInteger("DamageLevel"));
        dataManager.set(OXIDIZATION, t.getInteger("Oxidization"));
        oxidizeTime = t.hasKey("OxidizeTime") ? t.getInteger("OxidizeTime") : oxidizeTime;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound t) {
        t.setBoolean("Lights", areLightsOn());
        t.setInteger("DamageLevel", getDamageLevel());
        t.setInteger("Oxidization", getOxidizationLevel());
        t.setInteger("OxidizeTime", oxidizeTime);
    }
}
