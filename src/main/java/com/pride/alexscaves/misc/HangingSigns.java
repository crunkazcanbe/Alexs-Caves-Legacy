package com.pride.alexscaves.misc;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;
import java.util.function.Supplier;

/**
 * 1.20 hanging signs on 1.12: a ceiling sign (16 rotations; chained in a V, or straight down when "attached" to a
 * thin block / turned off-axis) and a wall sign that sticks out from a wall on a plank. Text = the vanilla sign tile,
 * drawn on both faces (1.12 signs have one text side).
 */
public final class HangingSigns {
    private HangingSigns() {}

    public static class Tile extends TileEntitySign {}

    abstract static class Base extends Block implements ITileEntityProvider {
        final Supplier<Item> item;
        Base(Supplier<Item> item) { super(Material.WOOD); this.item = item; setSoundType(SoundType.WOOD); setHardness(1F); }
        @Override public TileEntity createNewTileEntity(World w, int meta) { return new Tile(); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return true; }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.INVISIBLE; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public boolean canSpawnInBlock() { return true; }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return item.get(); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(item.get()); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) {
            if (!canStay(w, p, s)) { dropBlockAsItem(w, p, s, 0); w.setBlockToAir(p); }
        }
        abstract boolean canStay(IBlockAccess w, BlockPos p, IBlockState s);
    }

    public static class Ceiling extends Base {
        public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 15);
        private static final AxisAlignedBB BOX = new AxisAlignedBB(0.1875, 0, 0.1875, 0.8125, 1, 0.8125);
        public Ceiling(Supplier<Item> item) { super(item); setDefaultState(blockState.getBaseState().withProperty(ROTATION, 0)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ROTATION); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ROTATION, m & 15); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ROTATION); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX; }
        @Override boolean canStay(IBlockAccess w, BlockPos p, IBlockState s) { return !w.isAirBlock(p.up()); }
    }

    public static class Wall extends Base {
        public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
        public Wall(Supplier<Item> item) { super(item); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex(); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            return s.getValue(FACING).getAxis() == EnumFacing.Axis.X ? new AxisAlignedBB(0.375, 0.125, 0, 0.625, 1, 1) : new AxisAlignedBB(0, 0.125, 0.375, 1, 1, 0.625);
        }
        /** The plank runs perpendicular to FACING: needs a solid side or another wall hanging sign at one of its ends. */
        @Override boolean canStay(IBlockAccess w, BlockPos p, IBlockState s) {
            EnumFacing f = s.getValue(FACING);
            return holds(w, p, f.rotateY()) || holds(w, p, f.rotateYCCW());
        }
        private static boolean holds(IBlockAccess w, BlockPos p, EnumFacing d) {
            IBlockState o = w.getBlockState(p.offset(d));
            return o.getBlock() instanceof Wall || o.getBlockFaceShape(w, p.offset(d), d.getOpposite()) == BlockFaceShape.SOLID;
        }
    }

    /** HangingSignItem: under a block -> ceiling sign; on a wall side -> wall sign facing the player. */
    public static class SignItem extends Item {
        private final Block ceiling, wall;
        public SignItem(Block ceiling, Block wall) { this.ceiling = ceiling; this.wall = wall; setMaxStackSize(16); }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World w, BlockPos pos, EnumHand hand, EnumFacing face, float hx, float hy, float hz) {
            if (face == EnumFacing.UP) return EnumActionResult.FAIL;
            boolean replace = w.getBlockState(pos).getBlock().isReplaceable(w, pos);
            BlockPos at = replace ? pos : pos.offset(face);
            ItemStack stack = player.getHeldItem(hand);
            if (!player.canPlayerEdit(at, face, stack) || !w.getBlockState(at).getBlock().isReplaceable(w, at)) return EnumActionResult.FAIL;
            IBlockState st;
            if (face == EnumFacing.DOWN) {
                IBlockState above = w.getBlockState(at.up());
                boolean attached = player.isSneaking() || above.getBlockFaceShape(w, at.up(), EnumFacing.DOWN) != BlockFaceShape.SOLID;
                int rot = attached ? MathHelper.floor((player.rotationYaw + 180F) * 16F / 360F + 0.5D) & 15
                        : (player.getHorizontalFacing().getOpposite().getHorizontalIndex() * 4) & 15;
                st = ceiling.getDefaultState().withProperty(Ceiling.ROTATION, rot);
            } else {
                // board faces the player: the horizontal direction across the clicked face closest to the look
                EnumFacing a = face.rotateY(), b = face.rotateYCCW();
                double dot = player.getLookVec().x * a.getFrontOffsetX() + player.getLookVec().z * a.getFrontOffsetZ();
                st = wall.getDefaultState().withProperty(Wall.FACING, (dot > 0 ? a : b).getOpposite());
            }
            if (!((Base) st.getBlock()).canStay(w, at, st)) return EnumActionResult.FAIL;
            if (w.isRemote) return EnumActionResult.SUCCESS;
            w.setBlockState(at, st, 11);
            SoundType snd = SoundType.WOOD;
            w.playSound(null, at, snd.getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, 1F, 0.8F);
            TileEntity te = w.getTileEntity(at);
            if (te instanceof TileEntitySign && !ItemBlock.setTileEntityNBT(w, player, at, stack)) player.openEditSign((TileEntitySign) te);
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }
    }

    /** Model yaw in degrees (HangingSignRenderer: -rotation*22.5 / -facing yaw). */
    public static float yaw(IBlockState s) {
        if (s.getBlock() instanceof Ceiling) return -s.getValue(Ceiling.ROTATION) * 22.5F;
        if (s.getBlock() instanceof Wall) return -s.getValue(Wall.FACING).getHorizontalAngle();
        return 0F;
    }

    /** Straight chains when hung off-axis or from something without a full bottom face. */
    public static boolean attached(IBlockAccess w, BlockPos p, IBlockState s) {
        return s.getBlock() instanceof Ceiling && (s.getValue(Ceiling.ROTATION) % 4 != 0 || w.getBlockState(p.up()).getBlockFaceShape(w, p.up(), EnumFacing.DOWN) != BlockFaceShape.SOLID);
    }
}
