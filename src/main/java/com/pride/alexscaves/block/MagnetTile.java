package com.pride.alexscaves.block;

import com.pride.alexscaves.client.ACParticles;
import com.pride.alexscaves.magnet.MagnetUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** Ticks the magnet: pulls (scarlet) or pushes (azure) metal entities inside its beam. */
public class MagnetTile extends TileEntity implements ITickable {
    public static final int RANGE = 6;

    @Override
    public void update() {
        IBlockState s = world.getBlockState(pos);
        if (!(s.getBlock() instanceof MagnetBlock) || !s.getValue(MagnetBlock.POWERED)) return;
        boolean azure = ((MagnetBlock) s.getBlock()).azure;
        EnumFacing dir = s.getValue(ACFacingBlock.FACING);
        AxisAlignedBB box = new AxisAlignedBB(pos).expand(dir.getFrontOffsetX() * RANGE, dir.getFrontOffsetY() * RANGE, dir.getFrontOffsetZ() * RANGE).grow(0.5);
        Vec3d center = new Vec3d(pos).addVector(0.5, 0.5, 0.5);
        for (Entity e : world.getEntitiesWithinAABB(Entity.class, box)) {
            if (!MagnetUtil.isPulledByMagnets(e)) continue;
            Vec3d pull = azure ? e.getPositionVector().subtract(center) : center.subtract(e.getPositionVector());
            if (pull.lengthVector() > 1F) pull = pull.normalize();
            float strength = 0.2F;
            e.motionX += pull.x * strength * 0.5; e.motionY += pull.y * strength * 0.5 + (azure ? 0 : 0.04); e.motionZ += pull.z * strength * 0.5;
            e.fallDistance = 0;
            e.velocityChanged = true;
        }
        if (world.isRemote && world.rand.nextFloat() < 0.3F) {
            Vec3d edge = center.addVector(dir.getFrontOffsetX() * (RANGE - 1.5), dir.getFrontOffsetY() * (RANGE - 1.5), dir.getFrontOffsetZ() * (RANGE - 1.5));
            Vec3d d = edge.addVector(world.rand.nextFloat() - 0.5F, world.rand.nextFloat() - 0.5F, world.rand.nextFloat() - 0.5F);
            if (azure) ACParticles.magneticFlow(world, true, center, d);
            else ACParticles.magneticFlow(world, false, d, center);
        }
    }
}
