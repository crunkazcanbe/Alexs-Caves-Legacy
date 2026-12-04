package com.pride.alexscaves.block;

import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;

/** Small blocks whose properties mirror the original blockstate files. */
public final class ACStateBlocks {
    private ACStateBlocks() {}

    static AxisAlignedBB px(double x1, double y1, double z1, double x2, double y2, double z2) { return new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); }

    /** galena_pillar: axis + shape 0 single, 1 start, 2 end, 3 middle (from neighbours along the axis). */
    public static class GalenaPillar extends ACPillar {
        public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 3);
        public GalenaPillar() { super(Material.ROCK, SoundType.STONE, 3F, 8F); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, AXIS, SHAPE); }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            EnumFacing.Axis a = s.getValue(AXIS);
            EnumFacing pos = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, a);
            boolean up = w.getBlockState(p.offset(pos)).getBlock() == this, down = w.getBlockState(p.offset(pos.getOpposite())).getBlock() == this;
            int shape = up && down ? 3 : up ? 1 : down ? 2 : 0;
            return s.withProperty(SHAPE, shape);
        }
    }

    /** galena_spire (shape 0..3 from base to tip) and tesla_bulb, pointing up or hanging down. */
    public static class Spire extends Block {
        public static final PropertyBool DOWN = PropertyBool.create("down");
        public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 3);
        private final boolean bulb;
        private Spire(boolean bulb) {
            super(Material.ROCK);
            this.bulb = bulb;
            setSoundType(bulb ? SoundType.GLASS : SoundType.STONE);
            setHardness(bulb ? 0.5F : 2F);
            if (bulb) setLightLevel(1F);
            setDefaultState(blockState.getBaseState().withProperty(DOWN, false));
        }
        @Override protected BlockStateContainer createBlockState() { return BUILDING_BULB.get() ? new BlockStateContainer(this, DOWN) : new BlockStateContainer(this, DOWN, SHAPE); }
        static final ThreadLocal<Boolean> BUILDING_BULB = ThreadLocal.withInitial(() -> false);
        public static Spire create(boolean bulb) { BUILDING_BULB.set(bulb); try { return new Spire(bulb); } finally { BUILDING_BULB.set(false); } }
    /** Full-bright faces (stands in for the glowing look; light emission itself stays the original's). */
    public boolean emissive;
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public int getPackedLightmapCoords(net.minecraft.block.state.IBlockState s, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos p) { return emissive ? 0xF000F0 : super.getPackedLightmapCoords(s, w, p); }

        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(DOWN, (m & 1) == 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(DOWN) ? 1 : 0; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            if (bulb) return s;
            boolean down = s.getValue(DOWN);
            int n = 0;
            BlockPos q = p;
            for (int i = 0; i < 3; i++) { q = down ? q.down() : q.up(); if (w.getBlockState(q).getBlock() == this) n++; else break; }
            return s.withProperty(SHAPE, 3 - Math.min(3, n));
        }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(DOWN, f == EnumFacing.DOWN);
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return px(3, 0, 3, 13, 16, 13); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    /** neodymium pillars: facing + top (the tip of a pillar column). */
    public static class NeodymiumPillar extends ACFacingBlock {
        public static final PropertyBool TOP = PropertyBool.create("top");
        public NeodymiumPillar() { super(Material.IRON, ACBlocks.NEODYMIUM_SOUND, 2F, 6F, false, true, 16); setLightLevel(2 / 15F); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, TOP); }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            return s.withProperty(TOP, w.getBlockState(p.offset(s.getValue(FACING))).getBlock() != this);
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            switch (s.getValue(FACING).getAxis()) {
                case X: return px(0, 3, 3, 16, 13, 13);
                case Z: return px(3, 3, 0, 13, 13, 16);
                default: return px(3, 0, 3, 13, 16, 13);
            }
        }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    }

    /** primal_magma: active (glowing, hot) when something stands on it. */
    public static class PrimalMagma extends Block {
        public static final PropertyBool ACTIVE = PropertyBool.create("active");
        public PrimalMagma() { super(Material.ROCK); setSoundType(SoundType.STONE); setHardness(2F); setLightLevel(0.4F); setTickRandomly(true); setDefaultState(blockState.getBaseState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ACTIVE); }
    /** Full-bright faces (stands in for the glowing look; light emission itself stays the original's). */
    public boolean emissive;
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public int getPackedLightmapCoords(net.minecraft.block.state.IBlockState s, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos p) { return emissive ? 0xF000F0 : super.getPackedLightmapCoords(s, w, p); }

        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ACTIVE, m == 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ACTIVE) ? 1 : 0; }
        @Override public void onEntityWalk(World w, BlockPos p, Entity e) {
            if (!e.isImmuneToFire() && e instanceof EntityLivingBase && !e.isSneaking()) e.attackEntityFrom(net.minecraft.util.DamageSource.HOT_FLOOR, 1F);
            if (!w.isRemote && !w.getBlockState(p).getValue(ACTIVE)) w.setBlockState(p, getDefaultState().withProperty(ACTIVE, true));
        }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) { if (s.getValue(ACTIVE) && r.nextInt(3) == 0) w.setBlockState(p, s.withProperty(ACTIVE, false)); }
    }

    /** Dinosaur eggs: hatch 0..2 (+ eggs 1..4 for clutches); hatch into baby dinosaurs. */
    public static class DinoEgg extends Block {
        public static final PropertyInteger HATCH = PropertyInteger.create("hatch", 0, 2);
        public static final PropertyInteger EGGS = PropertyInteger.create("eggs", 1, 4);
        private final boolean multiple;
        private final String entity;
        private final AxisAlignedBB box;
        private DinoEgg(String entity, boolean multiple, int w, int h) {
            super(Material.DRAGON_EGG);
            this.entity = entity; this.multiple = multiple;
            double i = (16 - w) / 2D;
            box = multiple ? px(3, 0, 3, 13, 8, 13) : px(i, 0, i, 16 - i, h, 16 - i);
            setSoundType(SoundType.METAL);
            setHardness(0.5F);
            setTickRandomly(true);
            IBlockState d = blockState.getBaseState().withProperty(HATCH, 0);
            if (multiple) d = d.withProperty(EGGS, 1);
            setDefaultState(d);
        }
        @Override protected BlockStateContainer createBlockState() { return BUILDING_MULTI.get() ? new BlockStateContainer(this, EGGS, HATCH) : new BlockStateContainer(this, HATCH); }
        static final ThreadLocal<Boolean> BUILDING_MULTI = ThreadLocal.withInitial(() -> false);
        public static DinoEgg create(String entity, boolean multiple, int w, int h) { BUILDING_MULTI.set(multiple); try { return new DinoEgg(entity, multiple, w, h); } finally { BUILDING_MULTI.set(false); } }
        @Override public IBlockState getStateFromMeta(int m) {
            IBlockState s = getDefaultState().withProperty(HATCH, Math.min(2, m & 3));
            if (multiple) s = s.withProperty(EGGS, ((m >> 2) & 3) + 1);
            return s;
        }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(HATCH) | (multiple ? (s.getValue(EGGS) - 1) << 2 : 0); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return multiple ? s.getValue(EGGS) : 1; }

        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            if (multiple && held.getItem() == net.minecraft.item.Item.getItemFromBlock(this) && s.getValue(EGGS) < 4) {
                if (!w.isRemote) { w.setBlockState(pos, s.withProperty(EGGS, s.getValue(EGGS) + 1)); if (!p.capabilities.isCreativeMode) held.shrink(1); }
                return true;
            }
            return false;
        }

        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            if (w.isRemote || r.nextInt(3) != 0) return;
            int hatch = s.getValue(HATCH);
            if (hatch < 2) {
                w.playSound(null, pos, net.minecraft.init.SoundEvents.ENTITY_CHICKEN_EGG, net.minecraft.util.SoundCategory.BLOCKS, 0.7F, 0.9F + r.nextFloat() * 0.2F);
                w.setBlockState(pos, s.withProperty(HATCH, hatch + 1), 2);
            } else {
                int n = multiple ? s.getValue(EGGS) : 1;
                w.setBlockToAir(pos);
                for (int i = 0; i < n; i++) com.pride.alexscaves.entity.ACEntityUtil.spawnBaby(w, entity, pos);
            }
        }
    }

    /** metal_swarf: falls like sand. */
    public static class Swarf extends BlockFalling {
        public Swarf() { super(Material.SAND); setSoundType(SoundType.METAL); setHardness(0.6F); }
        @Override public int getDustColor(IBlockState s) { return 0x404253; }
    }

    /** cycad: trunk with the leafy top only on the highest block. */
    public static class Cycad extends ACPlant {
        public static final PropertyBool TOP = PropertyBool.create("top");
        public Cycad() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(1F); box(4, 0, 4, 12, 16, 12); setDefaultState(blockState.getBaseState().withProperty(TOP, true)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TOP); }
        @Override public int getMetaFromState(IBlockState s) { return 0; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) { return s.withProperty(TOP, w.getBlockState(p.up()).getBlock() != this); }
        @Override protected boolean canSustainBush(IBlockState s) { return s.getBlock() == this || super.canSustainBush(s); }
    }

    /** tree_star: flat leaf rosette (faces up). */
    public static class TreeStar extends ACPlant {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        public TreeStar() { box(1, 0, 1, 15, 4, 15); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m)); }
        @Override public boolean canBlockStay(World w, BlockPos p, IBlockState s) {
            if (s.getBlock() != this) return super.canBlockStay(w, p, s);
            BlockPos on = p.offset(s.getValue(FACING).getOpposite());
            IBlockState o = w.getBlockState(on);
            return o.getMaterial().isSolid() || o.getMaterial() == Material.LEAVES;
        }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(FACING, f); }
        @Override public boolean canPlaceBlockOnSide(World w, BlockPos p, EnumFacing side) { IBlockState o = w.getBlockState(p.offset(side.getOpposite())); return o.getMaterial().isSolid() || o.getMaterial() == Material.LEAVES; }
    }

    /** flytrap: opens and closes; snaps shut on small creatures. */
    public static class Flytrap extends ACPlant {
        public static final PropertyBool OPEN = PropertyBool.create("open");
        public Flytrap() { box(3, 0, 3, 13, 14, 13); setTickRandomly(true); setDefaultState(blockState.getBaseState().withProperty(OPEN, true)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, OPEN); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(OPEN, m == 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(OPEN) ? 0 : 1; }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) { if (!s.getValue(OPEN)) w.setBlockState(p, s.withProperty(OPEN, true)); }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos p, IBlockState s, Entity e) {
            if (!w.isRemote && s.getValue(OPEN) && e instanceof EntityLivingBase) {
                w.setBlockState(p, s.withProperty(OPEN, false));
                e.attackEntityFrom(net.minecraft.util.DamageSource.CACTUS, 1F);
                w.scheduleUpdate(p, this, 60);
            }
        }
    }

    /** curly_fern: two blocks tall (half lower/upper) with a random facing. */
    public static class CurlyFern extends ACPlant {
        public static final PropertyEnum<net.minecraft.block.BlockDoublePlant.EnumBlockHalf> HALF = PropertyEnum.create("half", net.minecraft.block.BlockDoublePlant.EnumBlockHalf.class);
        public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
        public CurlyFern() { box(1, 0, 1, 15, 16, 15); setDefaultState(blockState.getBaseState().withProperty(HALF, net.minecraft.block.BlockDoublePlant.EnumBlockHalf.LOWER).withProperty(FACING, EnumFacing.NORTH)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, HALF); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(HALF, (m & 4) != 0 ? net.minecraft.block.BlockDoublePlant.EnumBlockHalf.UPPER : net.minecraft.block.BlockDoublePlant.EnumBlockHalf.LOWER).withProperty(FACING, EnumFacing.getHorizontal(m & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex() | (s.getValue(HALF) == net.minecraft.block.BlockDoublePlant.EnumBlockHalf.UPPER ? 4 : 0); }
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return super.canPlaceBlockAt(w, p) && w.isAirBlock(p.up()); }
        @Override public boolean canBlockStay(World w, BlockPos p, IBlockState s) {
            if (s.getBlock() != this) return super.canBlockStay(w, p, s);
            if (s.getValue(HALF) == net.minecraft.block.BlockDoublePlant.EnumBlockHalf.UPPER) return w.getBlockState(p.down()).getBlock() == this;
            return w.getBlockState(p.up()).getBlock() == this && super.canBlockStay(w, p, s);
        }
        @Override public void onBlockPlacedBy(World w, BlockPos p, IBlockState s, EntityLivingBase placer, ItemStack stack) {
            w.setBlockState(p.up(), s.withProperty(HALF, net.minecraft.block.BlockDoublePlant.EnumBlockHalf.UPPER), 2);
        }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
        }
        public static void place(World w, BlockPos p, EnumFacing f, Block b) {
            w.setBlockState(p, b.getDefaultState().withProperty(FACING, f), 2);
            w.setBlockState(p.up(), b.getDefaultState().withProperty(FACING, f).withProperty(HALF, net.minecraft.block.BlockDoublePlant.EnumBlockHalf.UPPER), 2);
        }
    }

    /** archaic_vine (growing tip) and archaic_vine_plant (stem): hang from the ceiling. */
    public static class ArchaicVine extends ACPlant {
        private final boolean head;
        public ArchaicVine(boolean head) { this.head = head; box(4, 0, 4, 12, 16, 12); setTickRandomly(head); }
        @Override public boolean canBlockStay(World w, BlockPos p, IBlockState s) {
            Block above = w.getBlockState(p.up()).getBlock();
            return above == ACBlocks.ARCHAIC_VINE_PLANT || w.getBlockState(p.up()).isSideSolid(w, p.up(), EnumFacing.DOWN);
        }
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return w.getBlockState(p).getBlock().isReplaceable(w, p) && canBlockStay(w, p, getDefaultState()); }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) {
            if (!canBlockStay(w, p, s)) { w.destroyBlock(p, true); return; }
            if (head && r.nextInt(10) == 0 && w.isAirBlock(p.down())) {
                w.setBlockState(p, ACBlocks.ARCHAIC_VINE_PLANT.getDefaultState());
                w.setBlockState(p.down(), getDefaultState());
            }
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public boolean isLadder(IBlockState s, IBlockAccess w, BlockPos p, EntityLivingBase e) { return true; }
    }

    /** pewen_branch: horizontal branch with optional pine tufts; rotation 0..7 (45 degree steps). */
    public static class PewenBranch extends Block {
        public static final PropertyBool PINES = PropertyBool.create("pines");
        public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 7);
        public PewenBranch() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(1.5F); setDefaultState(blockState.getBaseState().withProperty(PINES, false).withProperty(ROTATION, 0)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, PINES, ROTATION); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ROTATION, m & 7).withProperty(PINES, (m & 8) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ROTATION) | (s.getValue(PINES) ? 8 : 0); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return px(2, 5, 2, 14, 11, 14); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            int rot = Math.round(net.minecraft.util.math.MathHelper.wrapDegrees(placer.rotationYaw + 180F) / 45F) & 7;
            return getDefaultState().withProperty(ROTATION, rot);
        }
    }

    public static IProperty<?>[] none() { return new IProperty<?>[0]; }
}
