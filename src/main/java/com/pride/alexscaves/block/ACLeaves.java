package com.pride.alexscaves.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Non-decaying cutout leaves (ancient leaves, pewen pines). */
public class ACLeaves extends Block {
    private final boolean fullCube;

    public ACLeaves(boolean fullCube) {
        super(Material.LEAVES);
        this.fullCube = fullCube;
        setSoundType(SoundType.PLANT);
        setHardness(0.2F);
        setLightOpacity(1);
    }

    @Override
    public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override
    public boolean isFullCube(IBlockState s) { return fullCube; }
    @Override
    public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT_MIPPED; }
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return fullCube ? FULL_BLOCK_AABB : NULL_AABB; }
    @Override
    public boolean isLeaves(IBlockState s, IBlockAccess w, BlockPos p) { return true; }
    @Override
    public boolean isPassable(IBlockAccess w, BlockPos p) { return !fullCube; }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return true; }
}
