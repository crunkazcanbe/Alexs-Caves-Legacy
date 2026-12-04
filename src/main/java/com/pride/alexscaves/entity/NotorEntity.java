package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Notor: a little propeller drone that zips around scanning creatures, landing to rest. */
public class NotorEntity extends EntityCreature implements IMagneticMob {
    private final Progress ground = new Progress(5F);
    private float propeller, prevPropeller;
    private Vec3d flyTarget;
    private int restTime;
    public EntityLivingBase scanTarget;

    public NotorEntity(World w) { super(w); setSize(0.5F, 0.65F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
    }

    @Override protected void initEntityAI() { tasks.addTask(8, new EntityAILookIdle(this)); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevPropeller = propeller;
        boolean flying = !onGround || restTime <= 0;
        ground.tick(!flying);
        if (flying) propeller += 40F;
        if (world.isRemote) return;
        setNoGravity(restTime <= 0);
        if (restTime > 0) { restTime--; return; }
        if (flyTarget == null || getDistanceSq(flyTarget.x, flyTarget.y, flyTarget.z) < 1.5 || rand.nextInt(100) == 0) {
            if (rand.nextInt(10) == 0) {
                java.util.List<EntityLivingBase> l = world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(16), e -> e != this && !(e instanceof NotorEntity));
                if (!l.isEmpty()) { scanTarget = l.get(rand.nextInt(l.size())); flyTarget = scanTarget.getPositionVector().addVector(0, scanTarget.height + 1.5, 0); }
            } else if (rand.nextInt(6) == 0) {
                restTime = 100 + rand.nextInt(200);
                flyTarget = null;
                return;
            } else {
                BlockPos p = new BlockPos(this).add(rand.nextInt(16) - 8, rand.nextInt(7) - 3, rand.nextInt(16) - 8);
                if (world.isAirBlock(p)) flyTarget = new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            }
        }
        if (flyTarget != null) {
            Vec3d d = flyTarget.subtract(getPositionVector());
            if (d.lengthVector() > 0.2) { Vec3d m = d.normalize().scale(0.05); motionX += m.x; motionY += m.y; motionZ += m.z; }
            rotationYaw = (float) (Math.atan2(motionZ, motionX) * 180 / Math.PI) - 90F;
            renderYawOffset = rotationYaw;
        }
        motionX *= 0.88; motionY *= 0.88; motionZ *= 0.88;
        if (ticksExisted % 30 == 0) playSound(ACSounds.get("notor_flying"), 0.4F, 1F);
    }

    public float getGroundProgress(float pt) { return ground.get(pt); }
    public float getPropellerAngle(float pt) { return prevPropeller + (propeller - prevPropeller) * pt; }

    @Override public void fall(float d, float m) {}
    @Override protected boolean canDespawn() { return true; }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("notor_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("notor_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("notor_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (rand.nextBoolean()) dropItem(ACItems.NOTOR_GIZMO, 1); }
}
