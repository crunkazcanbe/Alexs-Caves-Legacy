package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Base for the Abyssal Chasm swimmers (1.20 WaterAnimal + smooth swim control): water pathing, a guardian-style
 * move helper that steers in 3D, fish pitch from vertical speed, a land-flop progress, and drowning in air.
 */
public abstract class SwimmingMob extends EntityCreature {
    protected final Progress land = new Progress(5F);
    public float fishPitch, prevFishPitch;
    /** Acceleration multiplier while swimming (moveRelative friction). */
    protected float swimAccel = 0.05F;

    public SwimmingMob(World w) {
        super(w);
        setPathPriority(PathNodeType.WATER, 0F);
        moveHelper = new SwimMoveHelper(this);
    }

    @Override protected PathNavigate createNavigator(World w) { return new PathNavigateSwimmer(this, w); }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean getCanSpawnHere() { return world.getBlockState(new BlockPos(this)).getMaterial() == Material.WATER; }
    @Override public boolean isNotColliding() { return world.checkNoEntityCollision(getEntityBoundingBox(), this); }
    @Override public int getTalkInterval() { return 160; }
    @Override protected boolean canDespawn() { return !hasCustomName(); }
    @Override public float getBlockPathWeight(BlockPos pos) { return world.getBlockState(pos).getMaterial() == Material.WATER ? 10F : -10F; }

    /** Water-breathing: lose air out of water and drown (EntityWaterMob.onEntityUpdate). */
    @Override
    public void onEntityUpdate() {
        int air = getAir();
        super.onEntityUpdate();
        if (isEntityAlive() && !isInWater() && breathesWater()) {
            setAir(--air);
            if (getAir() == -20) { setAir(0); attackEntityFrom(DamageSource.DROWN, 2F); }
        } else setAir(300);
    }

    protected boolean breathesWater() { return true; }

    @Override
    public void onUpdate() {
        prevFishPitch = fishPitch;
        super.onUpdate();
        boolean wet = isInWater();
        land.tick(!wet);
        double dy = world.isRemote ? posY - prevPosY : motionY;
        float target = wet ? MathHelper.clamp((float) dy * 25F, -1.4F, 1.4F) * -57.29578F : 0F;
        fishPitch = ACMath.approachDegrees(fishPitch, target, 4F);
        if (!wet && onGround && flopsOnLand() && rand.nextInt(10) == 0) {
            motionX += (rand.nextFloat() * 2F - 1F) * 0.2F; motionY += 0.3F; motionZ += (rand.nextFloat() * 2F - 1F) * 0.2F;
            onGround = false; isAirBorne = true;
        }
    }

    protected boolean flopsOnLand() { return true; }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (isServerWorld() && isInWater()) {
            moveRelative(strafe, vertical, forward, swimAccel);
            move(MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
            if (getNavigator().noPath() && getAttackTarget() == null) motionY -= sinkSpeed();
        } else super.travel(strafe, vertical, forward);
    }

    protected double sinkSpeed() { return 0.005D; }

    public float getLandProgress(float pt) { return land.get(pt); }
    public float getFishPitch(float pt) { return prevFishPitch + (fishPitch - prevFishPitch) * pt; }

    /** Guardian-style move helper: turns toward the target and pushes vertically. */
    public static class SwimMoveHelper extends EntityMoveHelper {
        private final EntityLiving mob;
        public SwimMoveHelper(EntityLiving m) { super(m); mob = m; }
        @Override
        public void onUpdateMoveHelper() {
            if (action == Action.MOVE_TO && !mob.getNavigator().noPath() && mob.isInWater()) {
                double dx = posX - mob.posX, dy = posY - mob.posY, dz = posZ - mob.posZ;
                double d = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
                if (d < 0.3) { mob.setAIMoveSpeed(0F); action = Action.WAIT; return; }
                float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29578F) - 90F;
                mob.rotationYaw = limitAngle(mob.rotationYaw, yaw, 12F);
                mob.renderYawOffset = mob.rotationYaw;
                float speedNow = (float) (speed * mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
                mob.setAIMoveSpeed(mob.getAIMoveSpeed() + (speedNow - mob.getAIMoveSpeed()) * 0.125F);
                mob.motionY += dy / d * mob.getAIMoveSpeed() * (mob instanceof SwimmingMob ? ((SwimmingMob) mob).swimAccel : 0.1F);
            } else if (mob.isInWater()) {
                mob.setAIMoveSpeed(0F);
            } else super.onUpdateMoveHelper();
        }
    }

    /** Swims to random water spots (AnimalRandomlySwimGoal). */
    public static class RandomSwimGoal extends EntityAIBase {
        private final EntityCreature mob;
        private final int chance, xz, y;
        private final double speed;
        public RandomSwimGoal(EntityCreature mob, int chance, int xz, int y, double speed) { this.mob = mob; this.chance = chance; this.xz = xz; this.y = y; this.speed = speed; setMutexBits(1); }
        @Override public boolean shouldExecute() {
            if (!mob.isInWater() || mob.getRNG().nextInt(chance) != 0) return false;
            BlockPos p = findWater(mob, xz, y);
            return p != null && mob.getNavigator().tryMoveToXYZ(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, speed);
        }
        @Override public boolean shouldContinueExecuting() { return !mob.getNavigator().noPath(); }
    }

    public static BlockPos findWater(EntityCreature mob, int xz, int y) {
        for (int i = 0; i < 10; i++) {
            BlockPos p = new BlockPos(mob.posX + mob.getRNG().nextInt(xz * 2 + 1) - xz, mob.posY + mob.getRNG().nextInt(y * 2 + 1) - y, mob.posZ + mob.getRNG().nextInt(xz * 2 + 1) - xz);
            if (mob.world.getBlockState(p).getMaterial() == Material.WATER && mob.world.getBlockState(p.up()).getMaterial() == Material.WATER) return p;
        }
        return null;
    }
}
