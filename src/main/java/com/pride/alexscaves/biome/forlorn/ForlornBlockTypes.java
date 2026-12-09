package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.*;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

/** Forlorn Hollows block classes (1.12 versions of the original GuanoBlock, MothBallBlock, BeholderBlock ...). */
public final class ForlornBlockTypes {
    private ForlornBlockTypes() {}

    static AxisAlignedBB px(double x1, double y1, double z1, double x2, double y2, double z2) { return new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); }

    /** Bats sink into guano and are slowed like in the original (GuanoBlock.isForlornEntity). */
    static boolean forlornEntity(Entity e) { return e instanceof EntityBat || e instanceof VesperEntity; }

    /** Guano block: falls like sand, 14px tall for walking (you sink in), flies buzz above it. */
    public static class Guano extends BlockFalling {
        private static final AxisAlignedBB SHAPE = px(0, 0, 0, 16, 14, 16);
        public Guano() { super(Material.GROUND); setSoundType(SoundType.SLIME); setHardness(0.3F); }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return SHAPE; }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos p, IBlockState s, Entity e) {
            if (forlornEntity(e)) { e.motionX *= 0.9; e.motionZ *= 0.9; }
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos pos, Random r) {
            if (r.nextInt(20) == 0) ForlornParticles.fly(w, pos.getX() + 0.5 + r.nextFloat() - 0.5, pos.getY() + 1.2 + r.nextFloat() * 0.5, pos.getZ() + 0.5 + r.nextFloat() - 0.5);
        }
        @SideOnly(Side.CLIENT) @Override public int getDustColor(IBlockState s) { return 0x402721; }
    }

    /** Guano layer: snow-like 1..8 layers that fall when unsupported (FallingGuanoEntity -> vanilla falling block). */
    public static class GuanoLayer extends Block {
        public static final PropertyInteger LAYERS = PropertyInteger.create("layers", 1, 8);
        public GuanoLayer() { super(Material.GROUND); setSoundType(SoundType.SLIME); setHardness(0.3F); setDefaultState(blockState.getBaseState().withProperty(LAYERS, 1)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, LAYERS); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(LAYERS, (m & 7) + 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(LAYERS) - 1; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return new AxisAlignedBB(0, 0, 0, 1, s.getValue(LAYERS) / 8D, 1); }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return new AxisAlignedBB(0, 0, 0, 1, (s.getValue(LAYERS) - 1) / 8D, 1); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return s.getValue(LAYERS) == 8; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f == EnumFacing.DOWN || s.getValue(LAYERS) == 8 ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
        @Override public boolean isTopSolid(IBlockState s) { return s.getValue(LAYERS) == 8; }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return false; }
        @Override public int quantityDropped(IBlockState s, int f, Random r) { return s.getValue(LAYERS); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return ForlornItems.GUANO; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            IBlockState here = w.getBlockState(pos);
            return here.getBlock() == this ? here.withProperty(LAYERS, Math.min(8, here.getValue(LAYERS) + 1)) : getDefaultState();
        }
        @Override public void onBlockAdded(World w, BlockPos p, IBlockState s) { w.scheduleUpdate(p, this, 2); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) { w.scheduleUpdate(p, this, 2); }
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            if (w.isRemote || pos.getY() < 1) return;
            IBlockState below = w.getBlockState(pos.down());
            if (below.getBlock() == this && below.getValue(LAYERS) < 8) {
                // settle onto the layer below
                int total = below.getValue(LAYERS) + s.getValue(LAYERS);
                w.setBlockState(pos.down(), below.withProperty(LAYERS, Math.min(8, total)));
                if (total > 8) w.setBlockState(pos, s.withProperty(LAYERS, total - 8)); else w.setBlockToAir(pos);
            } else if (BlockFalling.canFallThrough(below) && w.isAreaLoaded(pos.add(-32, -32, -32), pos.add(32, 32, 32))) {
                w.spawnEntity(new com.pride.alexscaves.misc.ACFallingBlock.Guano(w, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, s));
            }
        }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos p, IBlockState s, Entity e) { if (forlornEntity(e)) { e.motionX *= 0.9; e.motionZ *= 0.9; } }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos pos, Random r) {
            if (r.nextInt(40) == 0) ForlornParticles.fly(w, pos.getX() + 0.5 + r.nextFloat() - 0.5, pos.getY() + 1.2 + r.nextFloat() * 0.5, pos.getZ() + 0.5 + r.nextFloat() - 0.5);
        }
        @SideOnly(Side.CLIENT) @Override public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) {
            return side == EnumFacing.UP || super.shouldSideBeRendered(s, w, p, side);
        }
    }

    /** Thin wall (1.20 WallBlock): up + four connecting sides. */
    public static class Wall extends Block {
        public static final PropertyBool UP = PropertyBool.create("up");
        public static final PropertyBool NORTH = PropertyBool.create("north"), EAST = PropertyBool.create("east"), SOUTH = PropertyBool.create("south"), WEST = PropertyBool.create("west");
        private static final AxisAlignedBB[] AABB = {px(4, 0, 4, 12, 16, 12), px(4, 0, 4, 12, 16, 16), px(0, 0, 4, 12, 16, 12), px(0, 0, 4, 12, 16, 16), px(4, 0, 0, 12, 16, 12), px(5, 0, 0, 11, 16, 16), px(0, 0, 0, 12, 16, 12), px(0, 0, 0, 12, 16, 16),
                px(4, 0, 4, 16, 16, 12), px(4, 0, 4, 16, 16, 16), px(0, 0, 5, 16, 16, 11), px(0, 0, 4, 16, 16, 16), px(4, 0, 0, 16, 16, 12), px(4, 0, 0, 16, 16, 16), px(0, 0, 0, 16, 16, 12), px(0, 0, 0, 16, 16, 16)};
        public Wall(Material m, SoundType s, float h, float r) { super(m); setSoundType(s); setHardness(h); setResistance(r); setDefaultState(blockState.getBaseState().withProperty(UP, true).withProperty(NORTH, false).withProperty(EAST, false).withProperty(SOUTH, false).withProperty(WEST, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, UP, NORTH, EAST, SOUTH, WEST); }
        @Override public int getMetaFromState(IBlockState s) { return 0; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return false; }
        private boolean connects(IBlockAccess w, BlockPos p, EnumFacing f) {
            IBlockState s = w.getBlockState(p.offset(f));
            Block b = s.getBlock();
            return b instanceof Wall || b instanceof BlockWall || b instanceof BlockFenceGate || (s.getBlockFaceShape(w, p.offset(f), f.getOpposite()) == BlockFaceShape.SOLID && !isExceptBlockForAttachWithPiston(b));
        }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            boolean n = connects(w, p, EnumFacing.NORTH), e = connects(w, p, EnumFacing.EAST), so = connects(w, p, EnumFacing.SOUTH), we = connects(w, p, EnumFacing.WEST);
            boolean straight = n && so && !e && !we || !n && !so && e && we;
            return s.withProperty(UP, !straight || !w.isAirBlock(p.up())).withProperty(NORTH, n).withProperty(EAST, e).withProperty(SOUTH, so).withProperty(WEST, we);
        }
        private static int idx(IBlockState s) { return (s.getValue(SOUTH) ? 1 : 0) | (s.getValue(WEST) ? 2 : 0) | (s.getValue(NORTH) ? 4 : 0) | (s.getValue(EAST) ? 8 : 0); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return AABB[idx(s.getActualState(w, p))]; }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { AxisAlignedBB a = AABB[idx(s.getActualState(w, p))]; return new AxisAlignedBB(a.minX, 0, a.minZ, a.maxX, 1.5, a.maxZ); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f.getAxis() == EnumFacing.Axis.Y ? BlockFaceShape.CENTER_BIG : BlockFaceShape.MIDDLE_POLE_THICK; }
        @SideOnly(Side.CLIENT) @Override public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return side != EnumFacing.DOWN || super.shouldSideBeRendered(s, w, p, side); }
    }

    /** Door whose item is the thornwood_door item. */
    public static class Door extends BlockDoor {
        public Door() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(3F); disableStats(); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return s.getValue(HALF) == EnumDoorHalf.UPPER ? Items.AIR : ForlornItems.THORNWOOD_DOOR; }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(ForlornItems.THORNWOOD_DOOR); }
    }

    public static class Trapdoor extends BlockTrapDoor {
        public Trapdoor() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(3F); }
    }

    public static class Button extends BlockButtonWood {
        public Button() { setSoundType(SoundType.WOOD); setHardness(0.5F); }
    }

    public static class Plate extends BlockPressurePlate {
        public Plate() { super(Material.WOOD, Sensitivity.EVERYTHING); setSoundType(SoundType.WOOD); setHardness(0.5F); }
    }

    public static class Gate extends BlockFenceGate {
        public Gate() { super(BlockPlanks.EnumType.DARK_OAK); setSoundType(SoundType.WOOD); setHardness(2F); setResistance(3F); }
    }

    /** Thornwood branch: thorny 6-way stick; hurts like a sweet berry bush when you walk through. */
    public static class Branch extends Block {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        public Branch() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(1F); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(FACING, f); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            switch (s.getValue(FACING).getAxis()) { case X: return px(0, 4, 4, 16, 12, 12); case Z: return px(4, 4, 0, 12, 12, 16); default: return px(4, 0, 4, 12, 16, 12); }
        }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos p, IBlockState s, Entity e) {
            if (!w.isRemote && e instanceof EntityLivingBase && !(e instanceof com.pride.alexscaves.biome.forlorn.UnderzealotEntity) && (Math.abs(e.motionX) > 0.003 || Math.abs(e.motionZ) > 0.003)) e.attackEntityFrom(DamageSource.CACTUS, 1F);
        }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return r.nextInt(3) == 0 ? Items.STICK : Item.getItemFromBlock(this); }
    }

    /** Moth ball: 1..5 stacked fuzzy balls on the floor. */
    public static class MothBall extends Block {
        public static final PropertyInteger BALLS = PropertyInteger.create("balls", 1, 5);
        public MothBall() { super(Material.CLOTH, MapColor.SILVER); setSoundType(SoundType.CLOTH); setHardness(0.5F); setDefaultState(blockState.getBaseState().withProperty(BALLS, 1)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, BALLS); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(BALLS, Math.min(5, (m & 7) + 1)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(BALLS) - 1; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return s.getValue(BALLS) > 1 ? px(1, 0, 1, 15, 4, 15) : px(6, 0, 6, 10, 4, 10); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return w.getBlockState(p.down()).isSideSolid(w, p.down(), EnumFacing.UP) || w.getBlockState(p).getBlock() == this; }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) { if (!w.getBlockState(p.down()).isSideSolid(w, p.down(), EnumFacing.UP)) { dropBlockAsItem(w, p, s, 0); w.setBlockToAir(p); } }
        @Override public int quantityDropped(IBlockState s, int f, Random r) { return s.getValue(BALLS); }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return false; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            IBlockState here = w.getBlockState(pos);
            return here.getBlock() == this ? here.withProperty(BALLS, Math.min(5, here.getValue(BALLS) + 1)) : getDefaultState();
        }
        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            if (held.getItem() == Item.getItemFromBlock(this) && s.getValue(BALLS) < 5) {
                if (!w.isRemote) { w.setBlockState(pos, s.withProperty(BALLS, s.getValue(BALLS) + 1)); if (!p.capabilities.isCreativeMode) held.shrink(1); w.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1, 1); }
                return true;
            }
            return false;
        }
    }

    /** Horizontal-facing small decoration (forsaken idol). */
    public static class Idol extends Block {
        public static final PropertyDirection FACING = BlockHorizontal.FACING;
        public Idol() { super(Material.ROCK, MapColor.SAND); setSoundType(SoundType.STONE); setHardness(2F); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex(); }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
        @Override public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return s.getValue(FACING).getAxis() == EnumFacing.Axis.X ? px(2, 0, 3, 14, 16, 13) : px(3, 0, 2, 13, 16, 14); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    /** Beholder: a stalked eye you can look through with a bound Occult Gem; renders as an animated block entity. */
    public static class Beholder extends Block implements ITileEntityProvider {
        public Beholder() { super(Material.ROCK, MapColor.RED); setSoundType(SoundType.STONE); setHardness(1F); setResistance(12F); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.ENTITYBLOCK_ANIMATED; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return px(3, 0, 3, 13, 16, 13); }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return w.getBlockState(p.down()).isSideSolid(w, p.down(), EnumFacing.UP); }
        @Nullable @Override public TileEntity createNewTileEntity(World w, int meta) { return new BeholderTile(); }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
    }

    /** Cave plant that grows on any solid floor (CavePlantBlock): underweed. */
    public static class Weed extends com.pride.alexscaves.block.ACPlant {
        public Weed() { box(2, 0, 2, 14, 13, 14); }
        @Override protected boolean canSustainBush(IBlockState s) { return s.isFullCube() || s.getMaterial() == Material.GROUND || s.getMaterial() == Material.GRASS; }
        @Override public EnumOffsetType getOffsetType() { return EnumOffsetType.XZ; }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return true; }
    }

    /** Thornwood sapling grows a thornwood tree. */
    public static class Sapling extends Weed implements IGrowable {
        public Sapling() { setTickRandomly(true); box(2, 0, 2, 14, 12, 14); }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return false; }
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) { super.updateTick(w, pos, s, r); if (!w.isRemote && r.nextInt(7) == 0) grow(w, r, pos, s); }
        public boolean canGrow(World w, BlockPos p, IBlockState s, boolean client) { return true; }
        public boolean canUseBonemeal(World w, Random r, BlockPos p, IBlockState s) { return r.nextFloat() < 0.45F; }
        public void grow(World w, Random r, BlockPos pos, IBlockState s) {
            w.setBlockToAir(pos);
            if (!ForlornFeatures.thornwoodTree(w, r, pos, false)) w.setBlockState(pos, s, 4);
        }
    }

    /** Simple ore that drops an item (coprolith coal ore, guanostone redstone ore). */
    public static class Ore extends com.pride.alexscaves.block.ACBlock {
        private final Item drop; private final int min, max, xpMin, xpMax;
        public Ore(Item drop, int min, int max, int xpMin, int xpMax, float h) { super(Material.ROCK, SoundType.STONE, h, 3F); this.drop = drop; this.min = min; this.max = max; this.xpMin = xpMin; this.xpMax = xpMax; setHarvestLevel("pickaxe", drop == Items.REDSTONE ? 2 : 0); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return drop; }
        @Override public int quantityDropped(IBlockState s, int f, Random r) { return min + r.nextInt(max - min + 1 + f); }
        @Override public int getExpDrop(IBlockState s, IBlockAccess w, BlockPos p, int f) { Random r = w instanceof World ? ((World) w).rand : new Random(); return xpMin + r.nextInt(xpMax - xpMin + 1); }
        @Override protected boolean canSilkHarvest() { return true; }
    }
}
