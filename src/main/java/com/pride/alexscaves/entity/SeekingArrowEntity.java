package com.pride.alexscaves.entity;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Seeking arrow: locks onto the nearest living thing (search box grows as it flies) and curves into it. */
public class SeekingArrowEntity extends EntityArrow {
    private static final DataParameter<Integer> TARGET = EntityDataManager.createKey(SeekingArrowEntity.class, DataSerializers.VARINT);
    private boolean stopSeeking;

    public SeekingArrowEntity(World w) { super(w); }
    public SeekingArrowEntity(World w, EntityLivingBase shooter) { super(w, shooter); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(TARGET, -1); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        boolean flying = !inGround && !stopSeeking;
        int id = dataManager.get(TARGET);
        if (flying) {
            if (id == -1) {
                if (!world.isRemote) {
                    Entity closest = null;
                    double grow = Math.min(10, 3 + ticksExisted / 4);
                    for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(grow))) {
                        if (e == shootingEntity || !e.isEntityAlive() || (shootingEntity != null && e.isOnSameTeam(shootingEntity))) continue;
                        if (closest == null || e.getDistance(this) < closest.getDistance(this)) closest = e;
                    }
                    if (closest != null) { playSound(ACSounds.get("seeking_arrow_lockon"), 5F, 1F); dataManager.set(TARGET, closest.getEntityId()); }
                }
            } else {
                Entity t = world.getEntityByID(id);
                if (t != null) {
                    Vec3d arc = new Vec3d(t.posX - posX, t.posY + 0.65 * t.height - posY, t.posZ - posZ);
                    if (arc.lengthVector() > t.width) {
                        Vec3d m = new Vec3d(motionX, motionY, motionZ).scale(0.3).add(arc.normalize().scale(0.7));
                        motionX = m.x; motionY = m.y; motionZ = m.z;
                    }
                }
            }
        }
        if (world.isRemote && !inGround) {
            AlexsCaves.PROXY.particle(6, posX + motionX, posY + motionY, posZ + motionZ, posX + motionX + rand.nextFloat() - 0.5, posY + motionY + rand.nextFloat() - 0.5, posZ + motionZ + rand.nextFloat() - 0.5);
        }
    }

    @Override
    protected void onHit(RayTraceResult r) {
        if (r.entityHit != null) stopSeeking = true;
        super.onHit(r);
        if (inGround || r.entityHit != null) playSound(ACSounds.get("seeking_arrow_hit"), 1F, 1F);
    }

    @Override protected ItemStack getArrowStack() { return new ItemStack(ACItems.SEEKING_ARROW); }
}
