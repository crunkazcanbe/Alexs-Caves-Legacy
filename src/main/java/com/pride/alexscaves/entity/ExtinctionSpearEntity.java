package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * ExtinctionSpearEntity: thrown Extinction Spear. Hits for 10 and sets fire; a Subterranodon spirit carries the
 * victim up. Stuck in a block it wiggles for a second, bursts (no block damage) and flies back to its thrower.
 */
public class ExtinctionSpearEntity extends ThrownSpearEntity {
    private static final DataParameter<Boolean> WIGGLING = EntityDataManager.createKey(ExtinctionSpearEntity.class, DataSerializers.BOOLEAN);
    private int ticksWiggling;
    private boolean dealtDamage, returning;

    public ExtinctionSpearEntity(World w) { super(w); setDamage(10D); }
    public ExtinctionSpearEntity(World w, EntityLivingBase thrower, ItemStack stack) { super(w, thrower, stack); setDamage(10D); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(WIGGLING, false); }
    public boolean isWiggling() { return dataManager.get(WIGGLING); }

    @Override
    public void onUpdate() {
        if (returning) { returnHome(); return; }
        super.onUpdate();
        if (world.isRemote && !inGround) {
            world.spawnParticle(EnumParticleTypes.FLAME, posX, posY + 0.25, posZ, -motionX * 0.2, -motionY * 0.2, -motionZ * 0.2);
        }
        if (world.isRemote || !inGround || !(shootingEntity instanceof EntityPlayer)) return;
        if (isWiggling()) {
            if (ticksWiggling++ > 20) {
                dataManager.set(WIGGLING, false);
                world.newExplosion(shootingEntity, posX, posY, posZ, 1.5F, false, false); // TephraExplosion, BlockInteraction.KEEP
            }
        } else if (ticksWiggling > 0 || dealtDamage) {
            returning = true;
        }
    }

    /** Loyalty-style flight back to the thrower's eyes, through blocks (setNoPhysics). */
    private void returnHome() {
        Entity owner = shootingEntity;
        if (owner == null || !owner.isEntityAlive()) {
            if (!world.isRemote) { entityDropItem(getArrowStack(), 0.1F); setDead(); }
            return;
        }
        onEntityUpdate();
        noClip = true;
        Vec3d to = new Vec3d(owner.posX, owner.posY + owner.getEyeHeight(), owner.posZ).subtract(posX, posY, posZ);
        Vec3d v = new Vec3d(motionX, motionY, motionZ).scale(0.95).add(to.normalize().scale(0.3));
        motionX = v.x; motionY = v.y; motionZ = v.z;
        setPosition(posX + motionX, posY + motionY, posZ + motionZ);
        float h = net.minecraft.util.math.MathHelper.sqrt(motionX * motionX + motionZ * motionZ);
        rotationYaw = (float) (net.minecraft.util.math.MathHelper.atan2(motionX, motionZ) * 180 / Math.PI);
        rotationPitch = (float) (net.minecraft.util.math.MathHelper.atan2(motionY, h) * 180 / Math.PI);
        if (!world.isRemote && to.lengthVector() < 1.5 && owner instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) owner;
            if (pickupStatus != PickupStatus.CREATIVE_ONLY && !p.inventory.addItemStackToInventory(getArrowStack())) entityDropItem(getArrowStack(), 0.1F);
            setDead();
        }
    }

    @Override
    protected void onHit(RayTraceResult r) {
        if (returning) return;
        if (r.entityHit == null) {
            super.onHit(r);
            if (inGround && !dealtDamage) dataManager.set(WIGGLING, true);
            return;
        }
        if (dealtDamage || r.entityHit == shootingEntity) return;
        Entity e = r.entityHit;
        dealtDamage = true;
        e.setFire(5);
        Entity owner = shootingEntity;
        DamageSource src = DamageSource.causeThrownDamage(this, owner == null ? this : owner);
        if (e.attackEntityFrom(src, 10F) && !(e instanceof EntityEnderman) && owner instanceof EntityPlayer && !world.isRemote) {
            DinosaurSpiritEntity spirit = new DinosaurSpiritEntity(world);
            spirit.setPosition(e.posX, e.posY + e.height, e.posZ);
            spirit.setType(DinosaurSpiritEntity.Type.SUBTERRANODON);
            spirit.setEnchantmentLevel(com.pride.alexscaves.enchant.ACEnchants.level(getArrowStack(), "plummeting_flight"));
            spirit.setPlayer((EntityPlayer) owner);
            spirit.setTarget(e);
            spirit.lookAt(owner);
            playSound(ACSounds.get("extinction_spear_summon"), 1F, 1F);
            world.spawnEntity(spirit);
        }
        motionX *= -0.01; motionY *= -0.1; motionZ *= -0.01;
        playSound(ACSounds.get("extinction_spear_hit"), 1F, 1F);
        if (owner instanceof EntityPlayerMP) returning = true;
    }
}
