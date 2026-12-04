package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Shared giant-sauropod logic (SauropodBaseEntity): slow heavy walk cycle with its own walk-animation clock,
 * a 7-segment neck/tail chain that lags behind the body, stomps that shake the ground and launch mobs,
 * kicks and tail whips.
 */
public abstract class SauropodBaseEntity extends DinosaurEntity {
    private static final DataParameter<Boolean> WALKING = EntityDataManager.createKey(SauropodBaseEntity.class, DataSerializers.BOOLEAN);
    public static final Animation ANIMATION_SPEAK = Animation.create(15);
    public static final Animation ANIMATION_ROAR = Animation.create(60);
    public static final Animation ANIMATION_EPIC_DEATH = Animation.create(120);
    public static final Animation ANIMATION_SUMMON = Animation.create(120);
    public static final Animation ANIMATION_STOMP = Animation.create(50);
    public static final Animation ANIMATION_SPEW_FLAMES = Animation.create(80);
    public static final Animation ANIMATION_JUMP = Animation.create(45);
    public static final Animation ANIMATION_LEFT_KICK = Animation.create(20);
    public static final Animation ANIMATION_RIGHT_KICK = Animation.create(20);
    public static final Animation ANIMATION_LEFT_WHIP = Animation.create(40);
    public static final Animation ANIMATION_RIGHT_WHIP = Animation.create(40);
    public static final Animation ANIMATION_EAT_LEAVES = Animation.create(100);
    public final LegSolver.Quadruped legSolver = new LegSolver.Quadruped(0.2F, 2F, 1.2F, 1.9F, 2);
    public final SauropodPart neckPart1, neckPart2, neckPart3, headPart, tailPart1, tailPart2, tailPart3;
    public final SauropodPart[] allParts;
    private final float[] yawBuffer = new float[128];
    private int yawPointer = -1;
    private float neckXRot, neckYRot, tailXRot, tailYRot;
    private float walkAnimPosition, prevWalkAnimPosition, walkAnimSpeed, prevWalkAnimSpeed, legBackAmount, prevLegBackAmount;
    private float raiseArms, prevRaiseArms;
    private double lastStompX, lastStompZ;
    private int stepCooldown;
    /** Set by a ridden sauropod's travel(): legs keep cycling while the rider holds a movement key. */
    protected boolean riderWantsToMove;
    /** Client camera shake strength (read by ClientEvents), decays every tick. */
    public float screenShake, prevScreenShake;

    public float getScreenShake(float pt) { return prevScreenShake + (screenShake - prevScreenShake) * pt; }

    public SauropodBaseEntity(World w) {
        super(w);
        stepHeight = 3.2F;
        neckPart1 = new SauropodPart(this, this, 3F, 3F);
        neckPart2 = new SauropodPart(this, neckPart1, 2F, 2F);
        neckPart3 = new SauropodPart(this, neckPart2, 2F, 1.5F);
        headPart = new SauropodPart(this, neckPart3, 2F, 2F);
        tailPart1 = new SauropodPart(this, this, 3F, 2F);
        tailPart2 = new SauropodPart(this, tailPart1, 2.5F, 1.5F);
        tailPart3 = new SauropodPart(this, tailPart2, 2F, 1F);
        allParts = new SauropodPart[]{neckPart1, neckPart2, neckPart3, headPart, tailPart1, tailPart2, tailPart3};
    }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(WALKING, false); }

    public float getScale() { return isChild() ? 0.25F : 1F; }
    public boolean isFakeEntity() { return false; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) dataManager.set(WALKING, riderWantsToMove || !isBeingRidden() && (motionX * motionX + motionZ * motionZ > 0.0001 || getNavigator().getPath() != null && !getNavigator().noPath()));
        prevRaiseArms = raiseArms;
        boolean raise = getAnimation() == ANIMATION_LEFT_KICK || getAnimation() == ANIMATION_RIGHT_KICK || getAnimation() == ANIMATION_STOMP || getAnimation() == ANIMATION_JUMP;
        if (raise && raiseArms < 5F) raiseArms++;
        if (!raise && raiseArms > 0F) raiseArms--;
        legSolver.update(this, renderYawOffset, getScale());
        tickMultipart();
        tickWalking();
        tickAttacks();
        prevScreenShake = screenShake;
        if (screenShake > 0) screenShake = Math.max(0, screenShake - 0.15F);
    }

    private void tickMultipart() {
        if (yawPointer == -1) for (int i = 0; i < yawBuffer.length; i++) yawBuffer[i] = renderYawOffset;
        if (++yawPointer == yawBuffer.length) yawPointer = 0;
        yawBuffer[yawPointer] = renderYawOffset;
        float neckSpeed = getAnimation() == ANIMATION_ROAR ? 30F : getAnimation() == ANIMATION_SPEW_FLAMES ? 40F : 6F;
        float tailSpeed = getAnimation() == ANIMATION_LEFT_WHIP || getAnimation() == ANIMATION_RIGHT_WHIP ? 30F : 10F;
        neckXRot = ACMath.approachDegrees(neckXRot, getTargetNeckXRot(), neckSpeed) % 360F;
        neckYRot = ACMath.approachDegrees(neckYRot, getTargetNeckYRot(), neckSpeed) % 360F;
        tailXRot = ACMath.approachDegrees(tailXRot, getTargetTailXRot(), tailSpeed) % 360F;
        tailYRot = ACMath.approachDegrees(tailYRot, getTargetTailYRot(), tailSpeed) % 360F;
        Vec3d center = getPositionVector().addVector(0, height * 0.5F - getLegSolverBodyOffset(), 0);
        float hx = neckXRot / 4F, hy = neckYRot / 4F, tx = tailXRot / 3F, ty = tailYRot / 3F;
        float addY = 0, addZ = 0;
        if (getAnimation() == ANIMATION_STOMP) { float f = ACMath.cullAnimationTick(getAnimationTick(), 2, ANIMATION_STOMP, 1F, 0, 30); addY = 4 * f; addZ = -4 * f; }
        float s = getScale(), yaw = renderYawOffset;
        neckPart1.setPosCenteredY(rot(new Vec3d(0, 2F + addY, 5F + addZ).scale(s), hx, yaw + hy).add(center));
        neckPart2.setPosCenteredY(rot(new Vec3d(0, 0, 2.5F).scale(s), hx, yaw + hy * 2F).add(neckPart1.centeredPosition()));
        neckPart3.setPosCenteredY(rot(new Vec3d(0, 0, 2F).scale(s), hx, yaw + hy * 3F).add(neckPart2.centeredPosition()));
        headPart.setPosCenteredY(rot(new Vec3d(0, 0, 2.5F).scale(s), hx, yaw + hy * 4F).add(neckPart3.centeredPosition()));
        tailPart1.setPosCenteredY(rot(new Vec3d(0, -0.5F, -3.5F).scale(s), tx, yaw + ty).add(center));
        tailPart2.setPosCenteredY(rot(new Vec3d(0, -0.25F, -3.25F).scale(s), tx, yaw + ty * 2F).add(tailPart1.centeredPosition()));
        tailPart3.setPosCenteredY(rot(new Vec3d(0, 0, -2.5F).scale(s), tx, yaw + ty * 3F).add(tailPart2.centeredPosition()));
    }

    private static Vec3d rot(Vec3d v, float xRot, float yRot) {
        return v.rotatePitch(-xRot * ((float) Math.PI / 180F)).rotateYaw(-yRot * ((float) Math.PI / 180F));
    }

    public float getYawFromBuffer(int pointer, float pt) {
        int i = yawPointer - pointer & 127, j = yawPointer - pointer - 1 & 127;
        float d0 = yawBuffer[j];
        return d0 + (yawBuffer[i] - d0) * pt;
    }

    public float getTargetNeckXRot() {
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() < 50) return -140F;
        if (getAnimation() == ANIMATION_EPIC_DEATH && getAnimationTick() < 110) return -140F;
        if (getAnimation() == ANIMATION_SUMMON && getAnimationTick() < 70) return -60F;
        if (getAnimation() == ANIMATION_STOMP && getAnimationTick() <= 30) return 30F;
        if (getAnimation() == ANIMATION_SPEW_FLAMES && getAnimationTick() < 70) return 60 + (float) (Math.sin(getAnimationTick() * 0.4F) * 10F);
        if (getAnimation() == ANIMATION_EAT_LEAVES) return -60F;
        return -30F;
    }

    public float getTargetNeckYRot() {
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() < 50) return (float) (Math.sin(getAnimationTick() * 0.2F) * 40F);
        if (getAnimation() == ANIMATION_EPIC_DEATH && getAnimationTick() < 110) return (float) (Math.sin(getAnimationTick() * 0.1F) * 20F);
        if (getAnimation() == ANIMATION_SUMMON && getAnimationTick() < 50) return 110;
        if (getAnimation() == ANIMATION_SPEW_FLAMES && getAnimationTick() < 70) return (float) (Math.sin(getAnimationTick() * 0.1F) * 40F);
        return MathHelper.clamp(MathHelper.wrapDegrees(rotationYawHead - renderYawOffset), -60, 60);
    }

    public float getTargetTailXRot() {
        if (getAnimation() == ANIMATION_ROAR && getAnimationTick() < 50) return -20F;
        if (getAnimation() == ANIMATION_EPIC_DEATH && getAnimationTick() < 110) return -20F;
        if (getAnimation() == ANIMATION_SUMMON) return -100F;
        return 0F;
    }

    public float getTargetTailYRot() {
        if (getAnimation() == ANIMATION_LEFT_WHIP) return getAnimationTick() > 24 ? 70F : -70;
        if (getAnimation() == ANIMATION_RIGHT_WHIP) return getAnimationTick() > 24 ? -70F : 70;
        return MathHelper.wrapDegrees(getYawFromBuffer(20, 1.0F) - renderYawOffset);
    }

    public boolean areLegsMoving() {
        return dataManager.get(WALKING) || getAnimation() == ANIMATION_LEFT_WHIP || getAnimation() == ANIMATION_RIGHT_WHIP;
    }

    public float getLegSlamAmount(float walkSpeed, float offset) {
        return Math.abs((float) Math.cos(getWalkAnimPosition(1.0F) * 0.05F * walkSpeed - (Math.PI * offset)));
    }

    private void tickWalking() {
        prevWalkAnimPosition = walkAnimPosition; prevWalkAnimSpeed = walkAnimSpeed; prevLegBackAmount = legBackAmount;
        float f = getLegSlamAmount(2.0F, 0.333F), f1 = getLegSlamAmount(2.0F, 0.666F);
        float speed = (float) Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
        if (areLegsMoving()) {
            walkAnimPosition += walkAnimSpeed;
            if (getAnimation() == ANIMATION_LEFT_WHIP || getAnimation() == ANIMATION_RIGHT_WHIP) walkAnimSpeed = ACMath.approach(walkAnimSpeed, 4.0F, 0.66F);
            else walkAnimSpeed = ACMath.approach(walkAnimSpeed, isChild() ? 2.0F : 1.0F, isChild() ? 0.2F : 0.1F);
        } else {
            if (f > 0.05) walkAnimPosition += Math.min(f - 0.05F, walkAnimSpeed);
            if (walkAnimSpeed > 0.0F) walkAnimSpeed = Math.max(0, walkAnimSpeed - 0.025F);
        }
        if (f <= 0.05 && walkAnimSpeed > 0.0F && onGround && (speed > 0.003F || isBeingRidden()) && stepCooldown <= 0) { onStep(); stepCooldown = 5; }
        if (f1 < 0.65F) { lastStompX = posX; lastStompZ = posZ; }
        if (stepCooldown > 0) stepCooldown--;
        double sx = posX - lastStompX, sz = posZ - lastStompZ;
        float stompDist = MathHelper.sqrt(sx * sx + sz * sz);
        if (speed <= 0.003 || !areLegsMoving()) stompDist = 0;
        legBackAmount = MathHelper.clamp(ACMath.approach(legBackAmount, stompDist, speed), -1, 1);
    }

    protected void onStep() {
        playSound(ACSounds.get(stepSound()), isChild() ? 0.5F : 2F, 1F);
        if (!isChild() && world.isRemote) {
            IBlockState below = world.getBlockState(new BlockPos(this).down());
            for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.BLOCK_DUST, posX + (rand.nextDouble() - 0.5) * width, posY, posZ + (rand.nextDouble() - 0.5) * width, 0, 0.1, 0, net.minecraft.block.Block.getStateId(below));
        }
    }

    protected abstract String stepSound();

    /** Stomp lands on tick 30, kicks on tick 10, whips on tick 25: area knockback like the original. */
    protected void tickAttacks() {
        if (world.isRemote) return;
        if (getAnimation() == ANIMATION_STOMP && getAnimationTick() == 30) {
            playSound(ACSounds.get(stompSound()), 4F, 1F);
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(6 * getScale(), 2, 6 * getScale()))) {
                if (e == this || isPassenger(e) || (isTamed() && isOwner(e))) continue;
                e.attackEntityFrom(DamageSource.causeMobDamage(this), stompDamage());
                e.motionY += 0.8; e.velocityChanged = true;
            }
        }
        if ((getAnimation() == ANIMATION_LEFT_KICK || getAnimation() == ANIMATION_RIGHT_KICK) && getAnimationTick() == 10) {
            double yaw = Math.toRadians(renderYawOffset + 90 + (getAnimation() == ANIMATION_LEFT_KICK ? -30 : 30));
            double fx = posX + Math.cos(yaw) * width * 0.8, fz = posZ + Math.sin(yaw) * width * 0.8;
            playSound(ACSounds.get(kickSound()), 2F, 1F);
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(fx - 2.5, posY, fz - 2.5, fx + 2.5, posY + 4, fz + 2.5))) {
                if (e == this || isPassenger(e)) continue;
                e.attackEntityFrom(DamageSource.causeMobDamage(this), stompDamage() * 0.8F);
                e.knockBack(this, 2.0F, posX - e.posX, posZ - e.posZ);
            }
        }
        if ((getAnimation() == ANIMATION_LEFT_WHIP || getAnimation() == ANIMATION_RIGHT_WHIP) && getAnimationTick() == 25) {
            Vec3d t = tailPart3.centeredPosition();
            playSound(ACSounds.get(tailSound()), 2F, 1F);
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(t.x - 3, t.y - 3, t.z - 3, t.x + 3, t.y + 3, t.z + 3))) {
                if (e == this || isPassenger(e)) continue;
                e.attackEntityFrom(DamageSource.causeMobDamage(this), stompDamage());
                e.knockBack(this, 2.5F, posX - e.posX, posZ - e.posZ);
            }
        }
    }

    protected abstract String stompSound();
    protected abstract String kickSound();
    protected abstract String tailSound();
    protected abstract float stompDamage();

    public float getLegSolverBodyOffset() {
        float bl = legSolver.backLeft.getHeight(1F), br = legSolver.backRight.getHeight(1F), fl = legSolver.frontLeft.getHeight(1F), fr = legSolver.frontRight.getHeight(1F);
        float arms = 1F - (raiseArms / 5F);
        return Math.max(Math.max(bl, br), arms * Math.max(fl, fr)) * 0.8F;
    }

    public float getRaiseArmsAmount(float pt) { return (prevRaiseArms + (raiseArms - prevRaiseArms) * pt) * 0.2F; }
    public float getWalkAnimPosition(float pt) { return prevWalkAnimPosition + (walkAnimPosition - prevWalkAnimPosition) * pt; }
    public float getWalkAnimSpeed(float pt) { return prevWalkAnimSpeed + (walkAnimSpeed - prevWalkAnimSpeed) * pt; }
    public float getLegBackAmount(float pt) { return prevLegBackAmount + (legBackAmount - prevLegBackAmount) * pt; }

    @Override
    public Animation[] getAnimations() { return new Animation[]{ANIMATION_SPEAK, ANIMATION_ROAR, ANIMATION_EPIC_DEATH, ANIMATION_SUMMON, ANIMATION_STOMP, ANIMATION_SPEW_FLAMES, ANIMATION_JUMP, ANIMATION_LEFT_KICK, ANIMATION_RIGHT_KICK, ANIMATION_LEFT_WHIP, ANIMATION_RIGHT_WHIP, ANIMATION_EAT_LEAVES}; }

    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithEntity(Entity e) { if (!(e instanceof SauropodBaseEntity)) super.collideWithEntity(e); }
    @Override public void fall(float d, float m) {}
    @Override public int getVerticalFaceSpeed() { return 10; }
    @Override public int getHorizontalFaceSpeed() { return 6; }
}
