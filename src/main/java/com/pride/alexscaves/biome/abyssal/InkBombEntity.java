package com.pride.alexscaves.biome.abyssal;

import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/** Ink bomb: bursts into a lingering ink cloud that blinds (glow ink also makes things glow). */
public class InkBombEntity extends EntityThrowable {
    private boolean glow;

    public InkBombEntity(World w) { super(w); }
    public InkBombEntity(World w, EntityLivingBase thrower, boolean glow) { super(w, thrower); this.glow = glow; }

    public boolean isGlow() { return glow; }
    public ItemStack stack() { return new ItemStack(glow ? AbyssalItems.GLOW_INK_BOMB : AbyssalItems.INK_BOMB); }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (r.entityHit != null && r.entityHit == getThrower()) return;
        if (!world.isRemote) {
            EntityAreaEffectCloud cloud = new EntityAreaEffectCloud(world, posX, posY, posZ);
            cloud.setOwner(getThrower());
            cloud.setRadius(2.5F);
            cloud.setRadiusOnUse(-0.25F);
            cloud.setWaitTime(0);
            cloud.setDuration(120);
            cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
            cloud.setParticle(glow ? EnumParticleTypes.SPELL_MOB : EnumParticleTypes.SPELL_MOB);
            if (glow) cloud.setColor(0x3FFFE6);
            else cloud.setColor(0x050505);
            cloud.addEffect(new PotionEffect(MobEffects.BLINDNESS, 100));
            if (glow) cloud.addEffect(new PotionEffect(MobEffects.GLOWING, 300));
            world.spawnEntity(cloud);
            world.setEntityState(this, (byte) 3);
            setDead();
        }
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 3) for (int i = 0; i < 24; i++) world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY, posZ, (rand.nextFloat() - 0.5) * 0.3, rand.nextFloat() * 0.2, (rand.nextFloat() - 0.5) * 0.3);
        else super.handleStatusUpdate(id);
    }

    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Glow", glow); }
    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound t) { super.readEntityFromNBT(t); glow = t.getBoolean("Glow"); }
}
