package com.pride.alexscaves.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Block with a 6-way "facing" (chiseled limestone, cave paintings, neodymium nodes, magnetic light). */
public class ACFacingBlock extends Block {
    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    private final boolean full;
    private final boolean placeAgainst;
    private final double thick;
    private BlockRenderLayer layer = BlockRenderLayer.SOLID;

    /** @param full full cube; else a thin plate of the given thickness (pixels) against the clicked face. */
    public ACFacingBlock(Material m, SoundType s, float hardness, float resistance, boolean full, boolean placeAgainst, double thickPixels) {
        super(m);
        setSoundType(s);
        setHardness(hardness);
        setResistance(resistance);
        this.full = full;
        this.placeAgainst = placeAgainst;
        this.thick = thickPixels / 16D;
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
    }

    public ACFacingBlock layer(BlockRenderLayer l) { layer = l; return this; }
    public ACFacingBlock light(int l) { setLightLevel(l / 15F); return this; }
    /** Full-bright faces (stands in for the glowing look; light emission itself stays the original's). */
    public boolean emissive;
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public int getPackedLightmapCoords(net.minecraft.block.state.IBlockState s, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos p) { return emissive ? 0xF000F0 : super.getPackedLightmapCoords(s, w, p); }


    @Override
    protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override
    public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(meta)); }
    @Override
    public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
    @Override
    public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
    @Override
    public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }

    @Override
    public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        if (placeAgainst) return getDefaultState().withProperty(FACING, facing);
        return getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer).getOpposite());
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
        if (full) return FULL_BLOCK_AABB;
        double t = thick;
        switch (s.getValue(FACING)) {
            case DOWN: return new AxisAlignedBB(0.1875, 1 - t, 0.1875, 0.8125, 1, 0.8125);
            case NORTH: return new AxisAlignedBB(0.1875, 0.1875, 1 - t, 0.8125, 0.8125, 1);
            case SOUTH: return new AxisAlignedBB(0.1875, 0.1875, 0, 0.8125, 0.8125, t);
            case WEST: return new AxisAlignedBB(1 - t, 0.1875, 0.1875, 1, 0.8125, 0.8125);
            case EAST: return new AxisAlignedBB(0, 0.1875, 0.1875, t, 0.8125, 0.8125);
            default: return new AxisAlignedBB(0.1875, 0, 0.1875, 0.8125, t, 0.8125);
        }
    }

    @Override
    public boolean isOpaqueCube(IBlockState s) { return full && layer == BlockRenderLayer.SOLID; }
    @Override
    public boolean isFullCube(IBlockState s) { return full; }
    @Override
    public BlockRenderLayer getBlockLayer() { return layer; }
    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return full ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
}
