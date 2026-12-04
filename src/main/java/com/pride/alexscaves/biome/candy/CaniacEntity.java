package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Caniac: a lanky maniac with candy-cane arms that windmill faster the longer it chases you; it lunges in,
 * hooks you with its canes and reels you back to it (CaniacMeleeGoal).
 */
public class CaniacEntity extends CandyMob {
    public static final Animation ANIMATION_LUNGE = Animation.create(35);
    private static final DataParameter<Float> SPIN = EntityDataManager.createKey(CaniacEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> RUNNING = EntityDataManager.createKey(CaniacEntity.class, DataSerializers.BOOLEAN);
    private float leftArm, rightArm, prevLeftArm, prevRightArm, run, prevRun;
    private boolean spinSecond;
    private int swingSound;

    public CaniacEntity(World w) { super(w, "caniac", 0.9F, 2.3F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(SPIN, 0F); dataManager.register(RUNNING, false); }
    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); attrs(38, 0.25, 2, 48, 0); }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIAvoidEntity<>(this, EntityWolf.class, 10F, 1.0, 1.2));
        tasks.addTask(1, new Melee());
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(5, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public float getArmAngle(boolean left, float pt) { return left ? prevLeftArm + (leftArm - prevLeftArm) * pt : prevRightArm + (rightArm - prevRightArm) * pt; }
    public float getRunProgress(float pt) { return (prevRun + (run - prevRun) * pt) * 0.2F; }
    public boolean isLeftHanded() { return getEntityId() % 3 == 0; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevLeftArm = leftArm; prevRightArm = rightArm; prevRun = run;
        float spin = dataManager.get(SPIN);
        if (spin > 0 && isEntityAlive()) {
            if (swingSound-- < 0) { swingSound = 5 + rand.nextInt(10); playSound(ACSounds.get("caniac_swing"), 1F, 1F); }
            if (isLeftHanded()) { leftArm += spin; if (leftArm % 360 > 180) spinSecond = true; if (spinSecond) rightArm += spin; }
            else { rightArm += spin; if (rightArm % 360 > 180) spinSecond = true; if (spinSecond) leftArm += spin; }
            for (boolean left : new boolean[]{true, false}) {
                float a = MathHelper.wrapDegrees(left ? leftArm : rightArm) % 180;
                if (world.isRemote && a > 70) world.spawnParticle(EnumParticleTypes.CRIT, posX + (rand.nextFloat() - 0.5) * 2, posY + 1.6, posZ + (rand.nextFloat() - 0.5) * 2, 0, 0, 0);
                if (!world.isRemote && a > 75) armHit(left);
            }
        } else {
            spinSecond = false;
            float f = getAnimation() == ANIMATION_LUNGE ? 40 : 15;
            leftArm = ACMath.approachDegrees(leftArm, 0, f);
            rightArm = ACMath.approachDegrees(rightArm, 0, f);
        }
        boolean running = dataManager.get(RUNNING);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(running ? 0.4 : 0.25);
        stepHeight = running ? 1.1F : 0.6F;
        run = MathHelper.clamp(run + (running ? 1 : -1), 0, 5);
        if (getAnimation() == ANIMATION_LUNGE && getAnimationTick() == 10) playSound(ACSounds.get("caniac_attack"), 1F, 1F);
    }

    private void armHit(boolean left) {
        Vec3d side = new Vec3d(left ? 0.9 : -0.9, 1.4, 0).rotateYaw(-renderYawOffset * (float) Math.PI / 180F);
        Vec3d at = getPositionVector().add(side);
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(at.x - 1, at.y - 1, at.z - 1, at.x + 1, at.y + 1, at.z + 1)))
            if (e != this && !(e instanceof CaniacEntity) && e.attackEntityFrom(DamageSource.causeMobDamage(this), damage())) e.knockBack(this, 0.1F, posX - e.posX, posZ - e.posZ);
    }

    class Melee extends EntityAIBase {
        int chase;
        Melee() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void resetTask() { dataManager.set(RUNNING, false); dataManager.set(SPIN, 0F); chase = 0; }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            double dist = getDistance(t);
            getLookHelper().setLookPositionWithEntity(t, 30, 30);
            if (getAnimation() == ANIMATION_LUNGE) {
                dataManager.set(SPIN, 0F);
                getNavigator().clearPath();
                int tick = getAnimationTick();
                if (tick > 15) {
                    Vec3d d = getPositionVector().subtract(t.getPositionVector());
                    if (dist < 10) {
                        t.motionX = t.motionX * 0.3 + d.x * 0.1; t.motionY = t.motionY * 0.3 + d.y * 0.1; t.motionZ = t.motionZ * 0.3 + d.z * 0.1; t.velocityChanged = true;
                        if (tick > 19 && tick <= 22 && canEntityBeSeen(t) && dist < 3.5) t.attackEntityFrom(DamageSource.causeMobDamage(CaniacEntity.this), 3F);
                    }
                } else if (tick > 10 && tick <= 13) {
                    Vec3d d = t.getPositionVector().subtract(getPositionVector()).normalize();
                    motionX += d.x * 1.3; motionY += 0.35; motionZ += d.z * 1.3;
                }
            } else {
                chase++;
                dataManager.set(SPIN, Math.min(30F, chase * 5F));
                if (dist > width + t.width) {
                    getNavigator().tryMoveToEntityLiving(t, 1.0);
                    dataManager.set(RUNNING, true);
                    if (dist < 12 && dist > 4 && rand.nextInt(15) == 0) tryAnimation(ANIMATION_LUNGE);
                } else dataManager.set(RUNNING, false);
            }
        }
    }

    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(net.minecraft.item.Item.getItemFromBlock(CandyBlocks.CANDY_CANE), 1 + rand.nextInt(2 + looting)); }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_LUNGE}; }
}
