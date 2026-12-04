package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicItems;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/** Thrown cinder brick: hurts, and smashes weak blocks (glass, leaves...). */
public class CinderBrickEntity extends EntityThrowable {
    public CinderBrickEntity(World w) { super(w); }
    public CinderBrickEntity(World w, EntityLivingBase thrower) { super(w, thrower); }

    @Override protected float getGravityVelocity() { return 0.05F; }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (r.entityHit != null) r.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 2F + rand.nextInt(2));
        if (!world.isRemote) {
            world.setEntityState(this, (byte) 3);
            if (r.typeOfHit == RayTraceResult.Type.BLOCK) {
                IBlockState s = world.getBlockState(r.getBlockPos());
                if (s.getBlock().getExplosionResistance(null) < 5F && s.getBlockHardness(world, r.getBlockPos()) >= 0 && !world.isAirBlock(r.getBlockPos())) world.destroyBlock(r.getBlockPos(), true);
            }
            setDead();
        }
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 3) for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX, posY, posZ, 0, 0, 0, net.minecraft.item.Item.getIdFromItem(ToxicItems.CINDER_BRICK));
    }
}
