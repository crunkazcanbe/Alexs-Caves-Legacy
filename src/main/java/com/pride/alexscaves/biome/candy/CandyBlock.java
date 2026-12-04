package com.pride.alexscaves.biome.candy;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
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

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Function;

/**
 * Generic candy block with any set of (stored) properties, so the original 1.20 blockstate files work as-is.
 * Meta = index into the valid states (max 16). "facing" is set from the clicked face (6-way) or the player's
 * look (horizontal); "axis" from the clicked face. Shapes come from a per-state box function.
 */
public class CandyBlock extends Block {
    private static final ThreadLocal<IProperty<?>[]> BUILDING = new ThreadLocal<>();
    private IProperty<?>[] props;
    private List<IBlockState> metaStates;
    private BlockRenderLayer layer = BlockRenderLayer.SOLID;
    private boolean full = true, collide = true, horizontalFromPlayer;
    private Function<IBlockState, AxisAlignedBB> box = s -> FULL_BLOCK_AABB;

    public CandyBlock(Material m, SoundType s, float hardness, float resistance, IProperty<?>... props) {
        super(init(m, props));
        BUILDING.remove();
        setSoundType(s);
        setHardness(hardness);
        setResistance(resistance);
    }

    private static Material init(Material m, IProperty<?>[] props) { BUILDING.set(props); return m; }

    @Override
    protected BlockStateContainer createBlockState() {
        props = BUILDING.get();
        if (props == null) props = new IProperty<?>[0];
        return new BlockStateContainer(this, props);
    }

    public CandyBlock layer(BlockRenderLayer l) { layer = l; return this; }
    public CandyBlock light(int l) { setLightLevel(l / 15F); return this; }
    /** Not a full cube: custom box per state; collide=false for walk-through decorations. */
    public CandyBlock shape(Function<IBlockState, AxisAlignedBB> f, boolean collide) { box = f; full = false; this.collide = collide; return this; }
    public CandyBlock horizontalFacingFromPlayer() { horizontalFromPlayer = true; return this; }
    public CandyBlock def(IBlockState s) { setDefaultState(s); return this; }

    private List<IBlockState> states() {
        if (metaStates == null) metaStates = blockState.getValidStates();
        return metaStates;
    }

    @Override public IBlockState getStateFromMeta(int meta) { List<IBlockState> l = states(); return meta < l.size() ? l.get(meta) : getDefaultState(); }
    @Override public int getMetaFromState(IBlockState s) { return Math.max(0, Math.min(15, states().indexOf(s))); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState s = getDefaultState();
        for (IProperty p : props) {
            if (p instanceof PropertyDirection && p.getName().equals("facing")) {
                EnumFacing f = horizontalFromPlayer || !p.getAllowedValues().contains(EnumFacing.UP) ? placer.getHorizontalFacing().getOpposite() : facing;
                if (p.getAllowedValues().contains(f)) s = s.withProperty(p, f);
            } else if (p.getName().equals("axis") && p instanceof PropertyEnum) {
                for (Object v : p.getAllowedValues()) if (v.toString().equals(facing.getAxis().getName())) s = s.withProperty(p, (Comparable) v);
            }
        }
        return s;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public IBlockState withRotation(IBlockState s, Rotation r) {
        for (IProperty p : props) if (p instanceof PropertyDirection && p.getName().equals("facing")) {
            EnumFacing f = r.rotate((EnumFacing) s.getValue(p));
            if (p.getAllowedValues().contains(f)) return s.withProperty(p, f);
        }
        return s;
    }

    @Override public IBlockState withMirror(IBlockState s, Mirror m) {
        for (IProperty<?> p : props) if (p instanceof PropertyDirection && p.getName().equals("facing")) return withRotation(s, m.toRotation((EnumFacing) s.getValue(p)));
        return s;
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box.apply(s); }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return collide ? box.apply(s) : NULL_AABB; }
    @Override public boolean isOpaqueCube(IBlockState s) { return full && layer == BlockRenderLayer.SOLID; }
    @Override public boolean isFullCube(IBlockState s) { return full; }
    @Override public BlockRenderLayer getBlockLayer() { return layer; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return full ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
    @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return !collide; }

    @Override
    public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos pos, EnumFacing side) {
        if (layer == BlockRenderLayer.TRANSLUCENT && full && w.getBlockState(pos.offset(side)).getBlock() == this) return false;
        return super.shouldSideBeRendered(s, w, pos, side);
    }

    /** Box helper in pixels. */
    public static AxisAlignedBB px(double x1, double y1, double z1, double x2, double y2, double z2) { return new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); }

    /** 6-way box: a box standing on the floor (UP) rotated to the given facing (the face it points to). */
    public static AxisAlignedBB facingBox(EnumFacing f, double inset, double height) {
        double a = inset, b = 16 - inset, h = height;
        switch (f) {
            case DOWN: return px(a, 16 - h, a, b, 16, b);
            case EAST: return px(0, a, a, h, b, b);
            case WEST: return px(16 - h, a, a, 16, b, b);
            case SOUTH: return px(a, a, 0, b, b, h);
            case NORTH: return px(a, a, 16 - h, b, b, 16);
            default: return px(a, 0, a, b, h, b);
        }
    }
}
