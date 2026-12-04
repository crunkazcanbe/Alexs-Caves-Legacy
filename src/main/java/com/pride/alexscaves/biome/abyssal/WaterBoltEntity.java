package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/** Water bolt (sea staff / deep one mage): a weightless bubble shot that curves toward its target. */
public class WaterBoltEntity extends EntityThrowable {
    @Nullable public EntityLivingBase target;
    public boolean seek;

    public WaterBoltEntity(World w) { super(w); setSize(0.6F, 0.6F); }
    public WaterBoltEntity(World w, EntityLivingBase thrower) { super(w, thrower); setSize(0.6F, 0.6F); }

    @Override protected float getGravityVelocity() { return 0F; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 100) { setDead(); return; }
        if (world.isRemote) {
            for (int i = 0; i < 2; i++) world.spawnParticle(isInWater() ? EnumParticleTypes.WATER_BUBBLE : EnumParticleTypes.WATER_SPLASH, posX + (rand.nextFloat() - 0.5) * 0.4, posY + 0.3, posZ + (rand.nextFloat() - 0.5) * 0.4, 0, 0, 0);
            return;
        }
        if (seek && target == null && ticksExisted % 5 == 0 && getThrower() != null) {
            double best = 16 * 16;
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(12))) {
                if (e == getThrower() || !(e instanceof IMob) || !e.isEntityAlive()) continue;
                double d = getDistanceSq(e);
                if (d < best) { best = d; target = e; }
            }
        }
        if (target != null && target.isEntityAlive()) {
            Vec3d want = new Vec3d(target.posX - posX, target.posY + target.height * 0.5 - posY, target.posZ - posZ).normalize();
            double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
            motionX += (want.x * speed - motionX) * 0.15; motionY += (want.y * speed - motionY) * 0.15; motionZ += (want.z * speed - motionZ) * 0.15;
        }
    }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (world.isRemote) return;
        Entity hit = r.entityHit;
        if (hit != null && hit == getThrower()) return;
        if (hit instanceof DeepOneBaseEntity && getThrower() instanceof DeepOneBaseEntity) return;
        if (hit != null) hit.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, getThrower()), 4F);
        playSound(ACSounds.get("sea_staff_hit"), 1F, 1F);
        world.setEntityState(this, (byte) 3);
        setDead();
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 3) for (int i = 0; i < 12; i++) world.spawnParticle(EnumParticleTypes.WATER_SPLASH, posX, posY, posZ, (rand.nextFloat() - 0.5) * 0.3, rand.nextFloat() * 0.3, (rand.nextFloat() - 0.5) * 0.3);
        else super.handleStatusUpdate(id);
    }
}
