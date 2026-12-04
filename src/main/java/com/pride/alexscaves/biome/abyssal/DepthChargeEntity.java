package com.pride.alexscaves.biome.abyssal;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/**
 * Depth charge: sinks slowly through water and explodes on contact or after its fuse. Unlike vanilla TNT
 * it still breaks blocks underwater (the MineExplosion behaviour of the original).
 */
public class DepthChargeEntity extends EntityThrowable {
    private int fuse = 60;

    public DepthChargeEntity(World w) { super(w); setSize(0.7F, 0.7F); }
    public DepthChargeEntity(World w, EntityLivingBase thrower) { super(w, thrower); setSize(0.7F, 0.7F); }

    @Override protected float getGravityVelocity() { return isInWater() ? 0.01F : 0.03F; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (isInWater()) { motionX *= 0.9; motionZ *= 0.9; if (world.isRemote && rand.nextInt(2) == 0) world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX, posY + 0.3, posZ, 0, 0.05, 0); }
        if (!world.isRemote && --fuse <= 0) explode();
    }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (r.entityHit != null && r.entityHit == getThrower()) return;
        if (!world.isRemote) explode();
    }

    public void explode() {
        underwaterExplosion(world, this, posX, posY + 0.35, posZ, 4F, true);
        setDead();
    }

    /** Vanilla explosion plus clearing blocks within the radius even when water would have shielded them. */
    public static void underwaterExplosion(World w, net.minecraft.entity.Entity source, double x, double y, double z, float power, boolean breakBlocks) {
        boolean grief = breakBlocks && w.getGameRules().getBoolean("mobGriefing");
        w.createExplosion(source, x, y, z, power, grief);
        if (!grief) return;
        int r = (int) Math.ceil(power * 0.6F);
        BlockPos c = new BlockPos(x, y, z);
        for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-r, -r, -r), c.add(r, r, r))) {
            if (p.distanceSq(c) > r * r) continue;
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial() == Material.AIR || s.getMaterial().isLiquid() || s.getBlockHardness(w, p) < 0 || s.getBlock().getExplosionResistance(w, p, source, null) > 30F) continue;
            boolean wet = false;
            for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.values()) if (w.getBlockState(p.offset(f)).getMaterial() == Material.WATER) { wet = true; break; }
            if (!wet) continue;
            s.getBlock().dropBlockAsItemWithChance(w, p.toImmutable(), s, 0.3F, 0);
            w.setBlockState(p.toImmutable(), Blocks.WATER.getDefaultState(), 3);
        }
    }

    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Fuse", fuse); }
    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound t) { super.readEntityFromNBT(t); fuse = t.getInteger("Fuse"); }
}
