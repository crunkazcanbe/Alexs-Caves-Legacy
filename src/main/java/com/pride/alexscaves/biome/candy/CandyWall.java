package com.pride.alexscaves.biome.candy;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/** 1.16+ style wall (up + north/east/south/west = none/low/tall) so the original multipart blockstates load unchanged. */
public class CandyWall extends Block {
    public enum Side implements IStringSerializable { NONE, LOW, TALL; public String getName() { return name().toLowerCase(); } }
    public static final PropertyBool UP = PropertyBool.create("up");
    public static final PropertyEnum<Side> NORTH = PropertyEnum.create("north", Side.class);
    public static final PropertyEnum<Side> EAST = PropertyEnum.create("east", Side.class);
    public static final PropertyEnum<Side> SOUTH = PropertyEnum.create("south", Side.class);
    public static final PropertyEnum<Side> WEST = PropertyEnum.create("west", Side.class);
    private static final AxisAlignedBB POST = new AxisAlignedBB(0.25, 0, 0.25, 0.75, 1, 0.75);

    public CandyWall(Material m, SoundType s, float hardness, float resistance) {
        super(m);
        setSoundType(s); setHardness(hardness); setResistance(resistance);
        setDefaultState(blockState.getBaseState().withProperty(UP, true).withProperty(NORTH, Side.NONE).withProperty(EAST, Side.NONE).withProperty(SOUTH, Side.NONE).withProperty(WEST, Side.NONE));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, UP, NORTH, EAST, SOUTH, WEST); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState(); }
    @Override public int getMetaFromState(IBlockState s) { return 0; }
    @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override public boolean isFullCube(IBlockState s) { return false; }
    @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return false; }
    @Override public net.minecraft.util.BlockRenderLayer getBlockLayer() { return net.minecraft.util.BlockRenderLayer.CUTOUT; }
    @Override public boolean canPlaceTorchOnTop(IBlockState s, IBlockAccess w, BlockPos p) { return true; }

    private boolean connects(IBlockAccess w, BlockPos pos, EnumFacing f) {
        BlockPos o = pos.offset(f);
        IBlockState s = w.getBlockState(o);
        Block b = s.getBlock();
        if (b instanceof CandyWall || b instanceof net.minecraft.block.BlockWall) return true;
        if (b instanceof BlockFenceGate) return true;
        return s.getBlockFaceShape(w, o, f.getOpposite()) == BlockFaceShape.SOLID && s.getMaterial().isOpaque() && !isExceptBlockForAttachWithPiston(b);
    }

    private Side side(IBlockAccess w, BlockPos pos, EnumFacing f) {
        if (!connects(w, pos, f)) return Side.NONE;
        IBlockState above = w.getBlockState(pos.up());
        return above.getBlock() != Blocks_AIR() && above.getBlockFaceShape(w, pos.up(), EnumFacing.DOWN) != BlockFaceShape.UNDEFINED ? Side.TALL : Side.LOW;
    }

    private static Block Blocks_AIR() { return net.minecraft.init.Blocks.AIR; }

    @Override
    public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos pos) {
        Side n = side(w, pos, EnumFacing.NORTH), e = side(w, pos, EnumFacing.EAST), so = side(w, pos, EnumFacing.SOUTH), we = side(w, pos, EnumFacing.WEST);
        boolean straight = (n != Side.NONE && so != Side.NONE && e == Side.NONE && we == Side.NONE) || (e != Side.NONE && we != Side.NONE && n == Side.NONE && so == Side.NONE);
        boolean up = !straight || !w.isAirBlock(pos.up());
        return s.withProperty(UP, up).withProperty(NORTH, n).withProperty(EAST, e).withProperty(SOUTH, so).withProperty(WEST, we);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos pos) {
        s = getActualState(s, w, pos);
        double x1 = s.getValue(WEST) != Side.NONE ? 0 : 0.25, x2 = s.getValue(EAST) != Side.NONE ? 1 : 0.75;
        double z1 = s.getValue(NORTH) != Side.NONE ? 0 : 0.25, z2 = s.getValue(SOUTH) != Side.NONE ? 1 : 0.75;
        return new AxisAlignedBB(x1, 0, z1, x2, 1, z2);
    }

    @Override
    public void addCollisionBoxToList(IBlockState s, World w, BlockPos pos, AxisAlignedBB box, List<AxisAlignedBB> out, @Nullable Entity e, boolean actual) {
        AxisAlignedBB b = getBoundingBox(s, w, pos);
        addCollisionBoxToList(pos, box, out, new AxisAlignedBB(b.minX, 0, b.minZ, b.maxX, 1.5, b.maxZ));
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) {
        return f != EnumFacing.UP && f != EnumFacing.DOWN ? BlockFaceShape.MIDDLE_POLE_THICK : BlockFaceShape.CENTER_BIG;
    }

    @Override public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return side != EnumFacing.DOWN || super.shouldSideBeRendered(s, w, p, side); }
}
