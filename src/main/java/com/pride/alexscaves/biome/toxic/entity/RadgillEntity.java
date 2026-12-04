package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Radgill: a glowing-eyed fish that lives in acid lakes; flops on land; scoop it up with an acid bucket. */
public class RadgillEntity extends EntityCreature {
    private float landProgress, prevLandProgress, fishPitch, prevFishPitch;
    private boolean wasInLiquid;
    private Vec3d swimTarget;
    private int retarget;

    public RadgillEntity(World w) { super(w); setSize(0.9F, 0.6F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(8D);
    }

    @Override protected void initEntityAI() {}

    private boolean liquidAt(BlockPos p) { return world.getBlockState(p).getMaterial().isLiquid(); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevLandProgress = landProgress;
        prevFishPitch = fishPitch;
        boolean inLiquid = isInWater();
        boolean grounded = onGround && !inLiquid;
        if (grounded && landProgress < 5F) landProgress++;
        if (!grounded && landProgress > 0F) landProgress--;
        fishPitch = MathHelper.clamp((float) motionY * 1.8F, -1F, 1F) * -(float) (180F / Math.PI);
        if (inLiquid != wasInLiquid) {
            for (int i = 0; i < 5 + rand.nextInt(5); i++) {
                ToxicCaves.fx(ToxicParticleKinds.RADGILL_SPLASH, posX + (rand.nextDouble() - 0.5) * 0.8, getEntityBoundingBox().minY + 0.1, posZ + (rand.nextDouble() - 0.5) * 0.8,
                        (rand.nextDouble() - 0.5) * 0.3, 0.1 + rand.nextFloat() * 0.3, (rand.nextDouble() - 0.5) * 0.3);
            }
            wasInLiquid = inLiquid;
        }
        if (world.isRemote) return;
        if (!inLiquid && isEntityAlive()) {
            if (onGround && rand.nextFloat() < 0.1F) {
                motionX += (rand.nextFloat() * 2F - 1F) * 0.2F; motionY += 0.5D; motionZ += (rand.nextFloat() * 2F - 1F) * 0.2F;
                rotationYaw = rand.nextFloat() * 360F;
                playSound(ACSounds.get("radgill_flop"), getSoundVolume(), getSoundPitch());
            }
            if (ticksExisted % 20 == 0 && getAir() <= 0) attackEntityFrom(DamageSource.DROWN, 2F);
            setAir(getAir() - 20);
        } else {
            setAir(300);
            swim();
        }
    }

    private void swim() {
        if (swimTarget == null || --retarget <= 0 || getDistanceSq(swimTarget.x, swimTarget.y, swimTarget.z) < 1.5) {
            retarget = 60 + rand.nextInt(80);
            swimTarget = null;
            for (int i = 0; i < 10; i++) {
                BlockPos p = new BlockPos(posX + rand.nextInt(13) - 6, posY + rand.nextInt(7) - 3, posZ + rand.nextInt(13) - 6);
                if (liquidAt(p)) { swimTarget = new Vec3d(p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5); break; }
            }
            if (swimTarget == null) return;
        }
        double dx = swimTarget.x - posX, dy = swimTarget.y - posY, dz = swimTarget.z - posZ;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 0.01) return;
        float speed = (float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * 0.12F;
        motionX += dx / d * speed; motionY += dy / d * speed + 0.01; motionZ += dz / d * speed;
        float yaw = (float) (MathHelper.atan2(dz, dx) * 180F / Math.PI) - 90F;
        rotationYaw = rotationYaw + MathHelper.clamp(MathHelper.wrapDegrees(yaw - rotationYaw), -10F, 10F);
        renderYawOffset = rotationYaw;
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (isInWater()) {
            move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.85; motionY *= 0.85; motionZ *= 0.85;
            prevLimbSwingAmount = limbSwingAmount;
            float f = MathHelper.sqrt((posX - prevPosX) * (posX - prevPosX) + (posZ - prevPosZ) * (posZ - prevPosZ)) * 6F;
            limbSwingAmount += (Math.min(f, 1F) - limbSwingAmount) * 0.4F;
            limbSwing += limbSwingAmount;
        } else super.travel(strafe, vertical, forward);
    }

    public float getFishPitch(float pt) { return prevFishPitch + (fishPitch - prevFishPitch) * pt; }
    public float getLandProgress(float pt) { return (prevLandProgress + (landProgress - prevLandProgress) * pt) * 0.2F; }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if ((s.getItem() == ToxicItems.ACID_BUCKET) && isEntityAlive()) {
            playSound(SoundEvents.ITEM_BUCKET_FILL_LAVA, 1F, 1F);
            s.shrink(1);
            ItemStack bucket = new ItemStack(ToxicItems.RADGILL_BUCKET);
            if (hasCustomName()) bucket.setStackDisplayName(getCustomNameTag());
            if (s.isEmpty()) p.setHeldItem(hand, bucket);
            else if (!p.inventory.addItemStackToInventory(bucket)) p.dropItem(bucket, false);
            setDead();
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean getCanSpawnHere() { return world.getBlockState(new BlockPos(this)).getBlock() == ToxicBlocks.ACID || isInWater(); }
    @Override public boolean isNotColliding() { return world.checkNoEntityCollision(getEntityBoundingBox(), this); }
    @Override protected boolean canDespawn() { return !hasCustomName(); }
    @Override public void fall(float d, float m) {}
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("radgill_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("radgill_hurt"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(isBurning() ? ToxicItems.COOKED_RADGILL : ToxicItems.RADGILL, 1); }
    @Override public boolean isEntityInvulnerable(DamageSource s) { return s == ToxicCaves.ACID_DAMAGE || s == ToxicCaves.RADIATION_DAMAGE || super.isEntityInvulnerable(s); }
}
