package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.block.ACBlock;
import com.pride.alexscaves.block.ACPillar;
import com.pride.alexscaves.block.ACSlab;
import com.pride.alexscaves.block.ACStairs;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockTorch;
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
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Abyssal Chasm blocks (ACBlockRegistry abyssal section). */
public final class AbyssalBlocks {
    private AbyssalBlocks() {}

    /** Declared before the blocks: static fields initialise in order and the glowing blocks need it in createBlockState. */
    public static final PropertyBool ACTIVE = PropertyBool.create("active");
    public static final SoundType DEEP = SoundType.STONE;
    public static final SoundType BONE = SoundType.STONE;

    public static final Block ABYSSMARINE = ACBlocks.reg("abyssmarine", new ACBlock(Material.ROCK, DEEP, 2.5F, 50F));
    public static final Block ABYSSMARINE_STAIRS = ACBlocks.reg("abyssmarine_stairs", new ACStairs(ABYSSMARINE.getDefaultState()));
    public static final Block ABYSSMARINE_SLAB = ACBlocks.reg("abyssmarine_slab", new ACSlab(Material.ROCK, DEEP, 2.5F, 50F));
    public static final Block ABYSSMARINE_BRICKS = ACBlocks.reg("abyssmarine_bricks", new Glowing());
    public static final Block ABYSSMARINE_BRICK_STAIRS = ACBlocks.reg("abyssmarine_brick_stairs", new GlowingStairs(ABYSSMARINE_BRICKS.getDefaultState()));
    public static final Block ABYSSMARINE_BRICK_SLAB = ACBlocks.reg("abyssmarine_brick_slab", new GlowingSlab());
    public static final Block ABYSSMARINE_PILLAR = ACBlocks.reg("abyssmarine_pillar", new GlowingPillar());
    public static final Block ABYSSMARINE_TILES = ACBlocks.reg("abyssmarine_tiles", new Glowing());
    public static final Block ABYSSAL_ALTAR = ACBlocks.reg("abyssal_altar", new AltarBlock());
    public static final Block MUCK = ACBlocks.reg("muck", new Muck());
    public static final Block TUBE_WORM = ACBlocks.reg("tube_worm", new TubeWorm());
    public static final Block HOLLOW_BONE = ACBlocks.reg("hollow_bone", new ACPillar(Material.ROCK, BONE, 2F, 2F) {
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    });
    public static final Block THIN_BONE = ACBlocks.reg("thin_bone", new ThinBone());
    public static final Block BONE_NODULE = ACBlocks.reg("bone_nodule", new Attached(Material.ROCK, BONE, 2F, 8, 4, false));
    public static final Block BONE_RIBS = ACBlocks.reg("bone_ribs", new BoneRibs());
    public static final Block BALEEN_BONE = ACBlocks.reg("baleen_bone", new Baleen());
    public static final Block SMOOTH_BONE = ACBlocks.reg("smooth_bone", new ACBlock(Material.ROCK, BONE, 2F, 2F));
    public static final Block SMOOTH_BONE_STAIRS = ACBlocks.reg("smooth_bone_stairs", new ACStairs(SMOOTH_BONE.getDefaultState()));
    public static final Block SMOOTH_BONE_SLAB = ACBlocks.reg("smooth_bone_slab", new ACSlab(Material.ROCK, BONE, 2F, 2F));
    public static final Block BONE_WORMS = ACBlocks.reg("bone_worms", new AttachedWater(14, 4));
    public static final Block PING_PONG_SPONGE = ACBlocks.reg("ping_pong_sponge", new Sponge());
    public static final Block DUSK_ANEMONE = ACBlocks.reg("dusk_anemone", new WaterPlant(SoundType.PLANT, 0F).box(1, 0, 1, 15, 12, 15));
    public static final Block TWILIGHT_ANEMONE = ACBlocks.reg("twilight_anemone", new WaterPlant(SoundType.PLANT, 0F).box(1, 0, 1, 15, 12, 15));
    public static final Block MIDNIGHT_ANEMONE = ACBlocks.reg("midnight_anemone", new WaterPlant(SoundType.PLANT, 0F).box(1, 0, 1, 15, 12, 15));
    public static final Block MUSSEL = ACBlocks.reg("mussel", new Mussel());
    public static final Block BLOCK_OF_PEARL = ACBlocks.reg("block_of_pearl", new ACBlock(Material.ROCK, SoundType.GLASS, 3.5F, 6F));
    public static final Block BIOLUMINESCENT_TORCH = ACBlocks.reg("bioluminescent_torch", new BioTorch());
    public static final Block DEPTH_GLASS = ACBlocks.reg("depth_glass", new DepthGlass());

    /** Submarine floodlight: water that glows for a moment (reverts unless a lit submarine keeps refreshing it). */
    public static final Block LIGHT_WATER = ACBlocks.regNoItem("light_water", new LightWater());

    public static void load() {}

    public static class LightWater extends WaterPlant {
        public LightWater() { super(SoundType.STONE, 100F); light(15); setCreativeTab(null); setLightOpacity(3); }
        @Override public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState s) { return net.minecraft.util.EnumBlockRenderType.INVISIBLE; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos pos) { return true; }
        @Override public boolean canCollideCheck(IBlockState s, boolean hitIfLiquid) { return false; }
        @Override public void onBlockAdded(World w, BlockPos pos, IBlockState s) { w.scheduleUpdate(pos, this, 30); }
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            boolean lit = false;
            for (SubmarineEntity sub : w.getEntitiesWithinAABB(SubmarineEntity.class, new AxisAlignedBB(pos).grow(10))) if (sub.areLightsOn()) lit = true;
            if (lit) w.scheduleUpdate(pos, this, 30); else w.setBlockState(pos, Blocks.WATER.getDefaultState());
        }
        @Override protected boolean supported(World w, BlockPos pos, IBlockState s) { return true; }
        @Override public net.minecraft.item.Item getItemDropped(IBlockState s, Random r, int f) { return net.minecraft.init.Items.AIR; }
    }

    static AxisAlignedBB px(double x1, double y1, double z1, double x2, double y2, double z2) { return new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); }

    /** Box of a plate of the given size stuck to the face opposite {@code facing} (facing = direction it points). */
    static AxisAlignedBB attached(EnumFacing f, double w, double t) {
        double a = (16 - w) / 2, b = 16 - a;
        switch (f) {
            case DOWN: return px(a, 16 - t, a, b, 16, b);
            case EAST: return px(0, a, a, t, b, b);
            case WEST: return px(16 - t, a, a, 16, b, b);
            case SOUTH: return px(a, a, 0, b, b, t);
            case NORTH: return px(a, a, 16 - t, b, b, 16);
            default: return px(a, 0, a, b, t, b);
        }
    }

    // ------------------------------------------------------------ altar-activated glow (ActivatedByAltar)
    static final int MAX_DISTANCE = 15;

    static boolean glows(Block b) { return b instanceof Glowing || b instanceof GlowingStairs || b instanceof GlowingSlab || b instanceof GlowingPillar || b.getDefaultState().getPropertyKeys().contains(ACTIVE); }

    /** Flood-fill the connected glowing abyssmarine around an altar (the original's DISTANCE propagation, done at once). */
    public static void spreadGlow(World w, BlockPos altar, boolean on) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        ArrayDeque<Integer> d = new ArrayDeque<>();
        q.add(altar); d.add(0); seen.add(altar);
        while (!q.isEmpty() && seen.size() < 4000) {
            BlockPos p = q.poll(); int dist = d.poll();
            if (dist >= MAX_DISTANCE) continue;
            for (EnumFacing f : EnumFacing.values()) {
                BlockPos n = p.offset(f);
                if (!seen.add(n) || !w.isBlockLoaded(n)) continue;
                IBlockState s = w.getBlockState(n);
                if (!glows(s.getBlock())) continue;
                if (s.getValue(ACTIVE) != on) w.setBlockState(n, s.withProperty(ACTIVE, on), 2);
                q.add(n); d.add(dist + 1);
            }
        }
    }

    public static class Glowing extends ACBlock {
        public Glowing() { super(Material.ROCK, DEEP, 2.5F, 50F); setDefaultState(blockState.getBaseState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ACTIVE, (m & 1) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ACTIVE) ? 1 : 0; }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getValue(ACTIVE) ? 7 : 0; }
        @Override public int damageDropped(IBlockState s) { return 0; }
    }

    public static class GlowingStairs extends ACStairs {
        public GlowingStairs(IBlockState base) { super(base); setDefaultState(getDefaultState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, HALF, SHAPE, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 7).withProperty(ACTIVE, (m & 8) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(ACTIVE) ? 8 : 0); }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(ACTIVE) ? 7 : 0; }
    }

    public static class GlowingSlab extends ACSlab {
        public GlowingSlab() { super(Material.ROCK, DEEP, 2.5F, 50F); setDefaultState(getDefaultState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TYPE, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 3).withProperty(ACTIVE, (m & 4) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(ACTIVE) ? 4 : 0); }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(ACTIVE) ? 7 : 0; }
    }

    public static class GlowingPillar extends ACPillar {
        public GlowingPillar() { super(Material.ROCK, DEEP, 2.5F, 50F); setDefaultState(getDefaultState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, AXIS, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 12).withProperty(ACTIVE, (m & 1) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(ACTIVE) ? 1 : 0); }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(ACTIVE) ? 7 : 0; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(AXIS, f.getAxis());
        }
    }

    // ------------------------------------------------------------ altar
    public static class AltarBlock extends Block {
        public AltarBlock() {
            super(Material.ROCK);
            setSoundType(DEEP); setHardness(3F); setResistance(50F);
            setDefaultState(blockState.getBaseState().withProperty(ACTIVE, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ACTIVE, (m & 1) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ACTIVE) ? 1 : 0; }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(ACTIVE) ? 5 : 0; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Nullable @Override public net.minecraft.tileentity.TileEntity createTileEntity(World w, IBlockState s) { return new AltarTile(); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f == EnumFacing.UP || f == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }

        @Override
        public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            net.minecraft.tileentity.TileEntity te = w.getTileEntity(pos);
            if (!(te instanceof AltarTile) || hand != EnumHand.MAIN_HAND) return false;
            if (!w.isRemote) ((AltarTile) te).playerUse(p);
            return true;
        }

        @Override
        public void breakBlock(World w, BlockPos pos, IBlockState s) {
            net.minecraft.tileentity.TileEntity te = w.getTileEntity(pos);
            if (te instanceof AltarTile && !((AltarTile) te).item.isEmpty()) spawnAsEntity(w, pos, ((AltarTile) te).item);
            if (s.getValue(ACTIVE)) spreadGlow(w, pos, false);
            super.breakBlock(w, pos, s);
        }
    }

    // ------------------------------------------------------------ muck
    public static class Muck extends BlockFalling {
        private static final AxisAlignedBB COLLIDE = px(0, 0, 0, 16, 13, 16);
        public Muck() { super(Material.SAND); setSoundType(SoundType.SLIME); setHardness(0.5F); }
        @Override public int getDustColor(IBlockState s) { return 0x5C5C6E; }
        static boolean oceanWalker(Entity e) {
            if (e instanceof EntityLivingBase && ((EntityLivingBase) e).getItemStackFromSlot(EntityEquipmentSlot.FEET).getItem() == AbyssalItems.DIVING_BOOTS) return true;
            return AbyssalEntities.isSeafloorDenizen(e);
        }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return COLLIDE; }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos pos, IBlockState s, Entity e) {
            if (oceanWalker(e)) {
                if (e.posY < pos.getY() + 1) { e.setPosition(e.posX, pos.getY() + 1.0, e.posZ); if (e.motionY < 0.1) e.motionY += 0.1; }
            } else { e.motionX *= 0.85; e.motionZ *= 0.85; }
        }
    }

    // ------------------------------------------------------------ underwater flora
    public enum TubeShape implements IStringSerializable {
        STRAIGHT, TURN, ELBOW;
        public String getName() { return name().toLowerCase(); }
    }

    public static class TubeWorm extends WaterPlant {
        public static final PropertyEnum<TubeShape> TYPE = PropertyEnum.create("type", TubeShape.class);
        public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
        public TubeWorm() {
            super(SoundType.STONE, 2F);
            box(4, 0, 4, 12, 16, 12).solid();
            setDefaultState(blockState.getBaseState().withProperty(TYPE, TubeShape.STRAIGHT).withProperty(FACING, EnumFacing.NORTH));
        }
        @Override protected IProperty<?>[] extraProps() { return new IProperty<?>[]{TYPE, FACING}; }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(TYPE, TubeShape.values()[(m >> 2) % 3]).withProperty(FACING, EnumFacing.getHorizontal(m & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(TYPE).ordinal() << 2 | s.getValue(FACING).getHorizontalIndex(); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            if (s.getValue(TYPE) == TubeShape.STRAIGHT) return box;
            EnumFacing f = s.getValue(FACING);
            AxisAlignedBB turn = px(4, 0, 4, 12, 8, 12).expand(f.getFrontOffsetX() * 0.25, 0, f.getFrontOffsetZ() * 0.25);
            return s.getValue(TYPE) == TubeShape.TURN ? turn : turn.union(box);
        }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            BlockPos against = pos.offset(f.getOpposite());
            if (f.getAxis().isHorizontal() && w.getBlockState(against).getBlock() == this) {
                boolean floor = w.getBlockState(pos.down()).isSideSolid(w, pos.down(), EnumFacing.UP);
                return getDefaultState().withProperty(TYPE, floor ? TubeShape.TURN : TubeShape.ELBOW).withProperty(FACING, f.getOpposite());
            }
            return getDefaultState();
        }
        @Override protected boolean supported(World w, BlockPos pos, IBlockState s) {
            if (s.getValue(TYPE) != TubeShape.STRAIGHT) return true;
            return super.supported(w, pos, s);
        }
    }

    public static class Sponge extends WaterPlant {
        public static final PropertyBool TOP = PropertyBool.create("top");
        public Sponge() { super(SoundType.PLANT, 0F); box(3, 0, 3, 13, 16, 13); light(5); setDefaultState(blockState.getBaseState().withProperty(TOP, true)); }
        @Override protected IProperty<?>[] extraProps() { return new IProperty<?>[]{TOP}; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) { return s.withProperty(TOP, w.getBlockState(p.up()).getBlock() != this); }
        @Override public Block.EnumOffsetType getOffsetType() { return Block.EnumOffsetType.XZ; }
    }

    /** Six-way attached block (bone nodule); size = plate width, thick = depth in pixels. */
    public static class Attached extends Block {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        final double size, thick;
        public Attached(Material m, SoundType s, float h, double size, double thick, boolean unused) {
            super(m); setSoundType(s); setHardness(h); this.size = size; this.thick = thick;
            setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(FACING, f); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return attached(s.getValue(FACING), size, thick); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    /** Underwater, attached to a face (bone worms). */
    public static class AttachedWater extends WaterPlant {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        final double size, thick;
        public AttachedWater(double size, double thick) { super(SoundType.SLIME, 0.5F); this.size = size; this.thick = thick; setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP)); }
        @Override protected IProperty<?>[] extraProps() { return new IProperty<?>[]{FACING}; }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(FACING, f); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return attached(s.getValue(FACING), size, thick); }
        @Override protected boolean supported(World w, BlockPos pos, IBlockState s) {
            EnumFacing f = s.getValue(FACING);
            BlockPos on = pos.offset(f.getOpposite());
            return w.getBlockState(on).getBlockFaceShape(w, on, f) == BlockFaceShape.SOLID || w.getBlockState(on).getMaterial() == Material.ROCK;
        }
    }

    public static class Mussel extends AttachedWater {
        public static final PropertyInteger MUSSELS = PropertyInteger.create("mussels", 1, 5);
        public Mussel() { super(14, 4); setHardness(1F); setSoundType(SoundType.STONE); setTickRandomly(true); setDefaultState(getDefaultState().withProperty(MUSSELS, 1)); }
        @Override protected IProperty<?>[] extraProps() { return new IProperty<?>[]{FACING, MUSSELS}; }
        // 6 facings x 5 counts don't fit in meta: meta keeps the count, the facing is re-derived from the supporting neighbour
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(MUSSELS, Math.min(5, (m & 7) + 1)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(MUSSELS) - 1; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            for (EnumFacing f : new EnumFacing[]{EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST, EnumFacing.DOWN}) {
                BlockPos on = p.offset(f.getOpposite());
                if (w.getBlockState(on).getMaterial() == Material.ROCK || w.getBlockState(on).isFullCube()) return s.withProperty(FACING, f);
            }
            return s;
        }
        @Override protected boolean supported(World w, BlockPos pos, IBlockState s) {
            for (EnumFacing f : EnumFacing.values()) if (w.getBlockState(pos.offset(f)).getMaterial() == Material.ROCK || w.getBlockState(pos.offset(f)).isFullCube()) return true;
            return false;
        }
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            if (r.nextInt(20) == 0 && s.getValue(MUSSELS) < 5) w.setBlockState(pos, s.withProperty(MUSSELS, s.getValue(MUSSELS) + 1), 2);
        }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return s.getValue(MUSSELS); }
    }

    // ------------------------------------------------------------ bones
    public static class ThinBone extends BlockRotatedPillar {
        public static final PropertyInteger OFFSET = PropertyInteger.create("offset", 0, 2);
        public ThinBone() { super(Material.ROCK); setSoundType(BONE); setHardness(2F); setDefaultState(getDefaultState().withProperty(OFFSET, 0)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, AXIS, OFFSET); }
        @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 12).withProperty(OFFSET, Math.min(2, m & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | s.getValue(OFFSET); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            switch (s.getValue(AXIS)) { case X: return px(0, 6, 6, 16, 10, 10); case Z: return px(6, 6, 0, 10, 10, 16); default: return px(6, 0, 6, 10, 16, 10); }
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    public static class BoneRibs extends Block {
        public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
        public static final PropertyBool UNDER = PropertyBool.create("under");
        public BoneRibs() { super(Material.ROCK); setSoundType(BONE); setHardness(2F); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(UNDER, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, UNDER); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)).withProperty(UNDER, (m & 4) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex() | (s.getValue(UNDER) ? 4 : 0); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()).withProperty(UNDER, f == EnumFacing.DOWN || hy > 0.5F && f != EnumFacing.UP);
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    public static class Baleen extends Block {
        public static final PropertyBool X = PropertyBool.create("x");
        public Baleen() { super(Material.ROCK); setSoundType(BONE); setHardness(2F); setDefaultState(blockState.getBaseState().withProperty(X, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, X); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(X, m == 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(X) ? 1 : 0; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(X, placer.getHorizontalFacing().getAxis() == EnumFacing.Axis.X); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return s.getValue(X) ? px(0, 0, 6, 16, 4, 10) : px(6, 0, 0, 10, 4, 16); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    }

    // ------------------------------------------------------------ torch + glass
    public static class BioTorch extends BlockTorch {
        public BioTorch() { setLightLevel(14F / 15F); setSoundType(SoundType.WOOD); setHardness(0F); }
        /** Wall placements become the separate bioluminescent_wall_torch block (original registry layout). */
        @Override public IBlockState getStateForPlacement(World w, BlockPos p, EnumFacing f, float x, float y, float z, int m, net.minecraft.entity.EntityLivingBase pl, net.minecraft.util.EnumHand h) {
            IBlockState s = super.getStateForPlacement(w, p, f, x, y, z, m, pl, h);
            if (this == BIOLUMINESCENT_TORCH && s.getValue(FACING) != EnumFacing.UP) return com.pride.alexscaves.misc.ACMisc.BIOLUMINESCENT_WALL_TORCH.getDefaultState().withProperty(FACING, s.getValue(FACING));
            return s;
        }
        @Override public void randomDisplayTick(IBlockState s, World w, BlockPos pos, Random r) {
            double x = pos.getX() + 0.5, y = pos.getY() + 0.7, z = pos.getZ() + 0.5;
            EnumFacing f = s.getValue(FACING);
            if (f.getAxis().isHorizontal()) { EnumFacing o = f.getOpposite(); x += 0.27 * o.getFrontOffsetX(); y += 0.22; z += 0.27 * o.getFrontOffsetZ(); }
            com.pride.alexscaves.client.particle.SpriteFx.spawn(w, com.pride.alexscaves.client.particle.SpriteFx.BIO_POP, x, y, z, 0, 0, 0); // original: bio_pop every animateTick
        }
    }

    public static class DepthGlass extends Block {
        public static final PropertyBool UP = PropertyBool.create("up"), DOWN = PropertyBool.create("down"), NORTH = PropertyBool.create("north"),
                SOUTH = PropertyBool.create("south"), EAST = PropertyBool.create("east"), WEST = PropertyBool.create("west");
        public DepthGlass() { super(Material.GLASS); setSoundType(SoundType.GLASS); setHardness(1.5F); setResistance(30F); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, UP, DOWN, NORTH, SOUTH, EAST, WEST); }
        @Override public int getMetaFromState(IBlockState s) { return 0; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            return s.withProperty(UP, w.getBlockState(p.up()).getBlock() == this).withProperty(DOWN, w.getBlockState(p.down()).getBlock() == this)
                    .withProperty(NORTH, w.getBlockState(p.north()).getBlock() == this).withProperty(SOUTH, w.getBlockState(p.south()).getBlock() == this)
                    .withProperty(EAST, w.getBlockState(p.east()).getBlock() == this).withProperty(WEST, w.getBlockState(p.west()).getBlock() == this);
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing f) {
            return w.getBlockState(p.offset(f)).getBlock() != this && super.shouldSideBeRendered(s, w, p, f);
        }
    }
}
