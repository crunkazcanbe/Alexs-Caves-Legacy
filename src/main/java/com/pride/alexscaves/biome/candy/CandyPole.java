package com.pride.alexscaves.biome.candy;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Candy cane pole: thin pole whose top hooks over to a neighbouring pole (CandyCanePoleBlock.connectsTo). */
public class CandyPole extends Block {
    public static final PropertyBool NORTH = PropertyBool.create("north"), EAST = PropertyBool.create("east"), SOUTH = PropertyBool.create("south"), WEST = PropertyBool.create("west");
    private static final AxisAlignedBB BOX = CandyBlock.px(6, 0, 6, 10, 16, 10);

    public CandyPole() {
        super(Material.ROCK);
        setSoundType(CandyBlocks.HARD_CANDY);
        setHardness(0.5F);
        setDefaultState(blockState.getBaseState().withProperty(NORTH, false).withProperty(EAST, false).withProperty(SOUTH, false).withProperty(WEST, false));
    }

    public static PropertyBool prop(EnumFacing f) { return f == EnumFacing.NORTH ? NORTH : f == EnumFacing.EAST ? EAST : f == EnumFacing.SOUTH ? SOUTH : WEST; }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, NORTH, EAST, SOUTH, WEST); }
    @Override public IBlockState getStateFromMeta(int m) { return getDefaultState(); }
    @Override public int getMetaFromState(IBlockState s) { return 0; }

    @Override
    public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos pos) {
        boolean topFree = !(w.getBlockState(pos.up()).getBlock() instanceof CandyPole);
        for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
            BlockPos o = pos.offset(f);
            boolean c = topFree && w.getBlockState(o).getBlock() instanceof CandyPole && !(w.getBlockState(o.up()).getBlock() instanceof CandyPole);
            s = s.withProperty(prop(f), c);
        }
        return s;
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX; }
    @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override public boolean isFullCube(IBlockState s) { return false; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.MIDDLE_POLE; }
}
