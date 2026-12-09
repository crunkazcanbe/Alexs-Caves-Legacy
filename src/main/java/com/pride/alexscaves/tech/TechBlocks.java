package com.pride.alexscaves.tech;

import com.pride.alexscaves.biome.abyssal.AbyssalBlocks;
import com.pride.alexscaves.biome.forlorn.ForlornBlockTypes;
import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRailBase;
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
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

/** Missing upstream tech blocks: rebar, metal scaffolding, magnetic activator, hologram projector, maglev rail, quarry, siren light, drain, six walls. */
public final class TechBlocks {
    private TechBlocks() {}

    public static final SoundType SCAFFOLD_SOUND = new SoundType(1F, 1F, com.pride.alexscaves.registry.ACSounds.get("scrap_metal_break"), com.pride.alexscaves.registry.ACSounds.get("metal_scaffolding_climb"),
            com.pride.alexscaves.registry.ACSounds.get("scrap_metal_place"), com.pride.alexscaves.registry.ACSounds.get("scrap_metal_breaking"), com.pride.alexscaves.registry.ACSounds.get("metal_scaffolding_climb"));

    public static final Block METAL_REBAR = ACBlocks.reg("metal_rebar", new Rebar(false));
    public static final Block METAL_SCAFFOLDING = ACBlocks.reg("metal_scaffolding", new Scaffolding(false));
    public static final Block MAGNETIC_ACTIVATOR = ACBlocks.reg("magnetic_activator", new Activator());
    public static final Block HOLOGRAM_PROJECTOR = ACBlocks.reg("hologram_projector", new HologramProjector());
    public static final Block MAGNETIC_LEVITATION_RAIL = ACBlocks.reg("magnetic_levitation_rail", new MaglevRail());
    public static final Block QUARRY = ACBlocks.reg("quarry", new Quarry());
    public static final Block RUSTY_REBAR = ACBlocks.reg("rusty_rebar", new Rebar(true));
    public static final Block RUSTY_SCAFFOLDING = ACBlocks.reg("rusty_scaffolding", new Scaffolding(true));
    public static final Block SIREN_LIGHT = ACBlocks.reg("siren_light", new SirenLight());
    public static final Block DRAIN = ACBlocks.reg("drain", new Drain());
    public static final Block RADROCK_WALL = ACBlocks.reg("radrock_wall", new ForlornBlockTypes.Wall(Material.ROCK, ToxicBlocks.RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_BRICK_WALL = ACBlocks.reg("radrock_brick_wall", new ForlornBlockTypes.Wall(Material.ROCK, ToxicBlocks.RADROCK_SOUND, 4F, 11F));
    public static final Block CINDER_BLOCK_WALL = ACBlocks.reg("cinder_block_wall", new ForlornBlockTypes.Wall(Material.ROCK, ToxicBlocks.CINDER_SOUND, 5F, 20F));
    public static final Block ABYSSMARINE_WALL = ACBlocks.reg("abyssmarine_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 2.5F, 50F));
    public static final Block ABYSSMARINE_BRICK_WALL = ACBlocks.reg("abyssmarine_brick_wall", new GlowWall());
    public static final Block SMOOTH_BONE_WALL = ACBlocks.reg("smooth_bone_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 2F, 2F));

    static void load() {}

    private static AxisAlignedBB px(double a, double b, double c, double d, double e, double f) { return new AxisAlignedBB(a / 16, b / 16, c / 16, d / 16, e / 16, f / 16); }

    /** Ferromagnetic blocks (upstream tag alexscaves:ferromagnetic_blocks): magnets pull/push them as moving metal. */
    public static boolean isFerromagnetic(IBlockState s) {
        Block b = s.getBlock();
        String n = b.getRegistryName() == null ? "" : b.getRegistryName().toString();
        switch (n) {
            case "alexscaves:scrap_metal": case "alexscaves:scrap_metal_plate": case "alexscaves:metal_swarf": case "alexscaves:metal_scaffolding":
            case "alexscaves:metal_barrel": case "alexscaves:waste_drum": case "alexscaves:rusty_scrap_metal": case "alexscaves:rusty_scrap_metal_plate":
            case "alexscaves:rusty_barrel": case "alexscaves:rusty_scaffolding": case "alexscaves:metal_rebar": case "alexscaves:rusty_rebar":
            case "alexscaves:magnetic_activator": case "alexscaves:hologram_projector": case "alexscaves:magnetic_light": case "alexscaves:quarry":
            case "alexscaves:heart_of_iron": case "alexscaves:nuclear_siren": case "alexscaves:flood_basalt":
            case "minecraft:iron_block": case "minecraft:iron_ore": case "minecraft:cauldron": case "minecraft:hopper": case "minecraft:mob_spawner":
            case "minecraft:iron_door": case "minecraft:iron_trapdoor": case "minecraft:iron_bars": case "minecraft:heavy_weighted_pressure_plate":
            case "minecraft:anvil": case "minecraft:tripwire_hook": case "minecraft:rail": case "minecraft:golden_rail": case "minecraft:detector_rail":
            case "minecraft:activator_rail": case "alexscaves:magnetic_levitation_rail":
                return true;
            default:
                ItemStack st = new ItemStack(b);
                if (st.isEmpty()) return false; // air, fluids and item-less blocks (OreDictionary rejects empty stacks)
                for (int id : net.minecraftforge.oredict.OreDictionary.getOreIDs(st)) {
                    String o = net.minecraftforge.oredict.OreDictionary.getOreName(id);
                    if (o.equals("blockIron") || o.equals("oreIron")) return true;
                }
                return false;
        }
    }

    /** Upstream tag alexscaves:unmovable + unbreakables. */
    public static boolean unmovable(World w, BlockPos p, IBlockState s) {
        return s.getBlockHardness(w, p) < 0 || s.getBlock() == Blocks.BEDROCK || s.getBlock() == Blocks.OBSIDIAN || s.getBlock().hasTileEntity(s) && s.getBlock() != QUARRY && s.getBlock() != HOLOGRAM_PROJECTOR;
    }

    // ------------------------------------------------------------------ rebar
    /** RebarBlock: a thin bar along any of X/Y/Z; clicking a rebar with rebar adds the clicked axis; breaking takes one axis at a time. Acid rusts it (ACCopper.corrode). */
    public static class Rebar extends Block {
        public static final PropertyBool CX = PropertyBool.create("connect_x"), CY = PropertyBool.create("connect_y"), CZ = PropertyBool.create("connect_z");
        final boolean rusty;
        public Rebar(boolean rusty) {
            super(Material.IRON); this.rusty = rusty; setSoundType(ToxicBlocks.SCRAP_SOUND); setHardness(2F);
            setDefaultState(blockState.getBaseState().withProperty(CX, false).withProperty(CY, true).withProperty(CZ, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, CX, CY, CZ); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(CX, (m & 1) != 0).withProperty(CY, (m & 2) != 0).withProperty(CZ, (m & 4) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return (s.getValue(CX) ? 1 : 0) | (s.getValue(CY) ? 2 : 0) | (s.getValue(CZ) ? 4 : 0); }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        static PropertyBool prop(EnumFacing.Axis a) { return a == EnumFacing.Axis.X ? CX : a == EnumFacing.Axis.Y ? CY : CZ; }

        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(CY, false).withProperty(prop(f.getAxis()), true);
        }

        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            if (p.isSneaking() || held.getItem() != Item.getItemFromBlock(this) || s.getValue(prop(f.getAxis()))) return false;
            if (!w.isRemote) {
                w.setBlockState(pos, s.withProperty(prop(f.getAxis()), true), 3);
                SoundType st = getSoundType(s, w, pos, p);
                w.playSound(null, pos, st.getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, (st.getVolume() + 1F) / 2F, st.getPitch() * 0.8F);
                if (!p.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }

        /** Breaking a multi-axis rebar removes one axis and drops one rebar (RebarBlock.playerDestroy). */
        @Override public boolean removedByPlayer(IBlockState s, World w, BlockPos pos, EntityPlayer p, boolean willHarvest) {
            int axes = (s.getValue(CX) ? 1 : 0) + (s.getValue(CY) ? 1 : 0) + (s.getValue(CZ) ? 1 : 0);
            if (axes <= 1) return super.removedByPlayer(s, w, pos, p, willHarvest);
            IBlockState next = s.getValue(CX) ? s.withProperty(CX, false) : s.getValue(CY) ? s.withProperty(CY, false) : s.withProperty(CZ, false);
            if (!w.isRemote) {
                if (!p.capabilities.isCreativeMode) spawnAsEntity(w, pos, new ItemStack(this));
                w.playEvent(2001, pos, Block.getStateId(s));
                w.setBlockState(pos, next, 3);
            }
            return false;
        }

        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            double minX = 7, minY = 7, minZ = 7, maxX = 9, maxY = 9, maxZ = 9;
            if (s.getValue(CX)) { minX = 0; maxX = 16; }
            if (s.getValue(CY)) { minY = 0; maxY = 16; }
            if (s.getValue(CZ)) { minZ = 0; maxZ = 16; }
            return px(minX, minY, minZ, maxX, maxY, maxZ);
        }
        @Override public void addCollisionBoxToList(IBlockState s, World w, BlockPos pos, AxisAlignedBB box, List<AxisAlignedBB> list, @Nullable Entity e, boolean actual) {
            addCollisionBoxToList(pos, box, list, px(7, 7, 7, 9, 9, 9));
            if (s.getValue(CX)) addCollisionBoxToList(pos, box, list, px(0, 7, 7, 16, 9, 9));
            if (s.getValue(CY)) addCollisionBoxToList(pos, box, list, px(7, 0, 7, 9, 16, 9));
            if (s.getValue(CZ)) addCollisionBoxToList(pos, box, list, px(7, 7, 0, 9, 9, 16));
        }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) {
            if (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) return s.withProperty(CX, s.getValue(CZ)).withProperty(CZ, s.getValue(CX));
            return s;
        }
    }

    // ------------------------------------------------------------------ scaffolding
    /** MetalScaffoldingBlock: stands on the top unless sneaking, walk through the sides, climb inside (jump up, sneak down; ScaffoldClimb); unsupported > 12 falls. */
    public static class Scaffolding extends Block {
        public static final int MAX = 12;
        public static final PropertyInteger DISTANCE = PropertyInteger.create("distance", 0, MAX);
        public static final PropertyBool BOTTOM = PropertyBool.create("bottom");
        final boolean rusty;
        public Scaffolding(boolean rusty) {
            super(Material.IRON); this.rusty = rusty; setSoundType(SCAFFOLD_SOUND); setHardness(5F); setResistance(15F); setHarvestLevel("pickaxe", 0);
            setDefaultState(blockState.getBaseState().withProperty(DISTANCE, MAX).withProperty(BOTTOM, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, DISTANCE, BOTTOM); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(DISTANCE, Math.min(m, MAX)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(DISTANCE); }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) { int d = s.getValue(DISTANCE); return s.withProperty(BOTTOM, d > 0 && !(w.getBlockState(p.down()).getBlock() instanceof Scaffolding)); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return true; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f == EnumFacing.UP ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
        @SideOnly(Side.CLIENT) @Override public boolean shouldSideBeRendered(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return w.getBlockState(p.offset(side)).getBlock() != this || side.getAxis() == EnumFacing.Axis.Y; }

        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(DISTANCE, distance(w, pos));
        }
        @Override public boolean canPlaceBlockAt(World w, BlockPos pos) { return super.canPlaceBlockAt(w, pos) && distance(w, pos) < MAX; }
        @Override public void onBlockAdded(World w, BlockPos pos, IBlockState s) { if (!w.isRemote) w.scheduleUpdate(pos, this, 1); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) { if (!w.isRemote) w.scheduleUpdate(pos, this, 1); }

        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            int d = distance(w, pos);
            if (d == MAX) {
                if (s.getValue(DISTANCE) == MAX) {
                    EntityFallingBlock fall = new EntityFallingBlock(w, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, s.withProperty(DISTANCE, MAX));
                    w.spawnEntity(fall);
                } else w.destroyBlock(pos, true);
                return;
            }
            if (d != s.getValue(DISTANCE)) w.setBlockState(pos, s.withProperty(DISTANCE, d), 3);
        }

        public static int distance(IBlockAccess w, BlockPos pos) {
            IBlockState below = w.getBlockState(pos.down());
            int i = MAX;
            if (below.getBlock() instanceof Scaffolding) i = below.getValue(DISTANCE);
            else if (below.getBlockFaceShape(w, pos.down(), EnumFacing.UP) == BlockFaceShape.SOLID) return 0;
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                IBlockState n = w.getBlockState(pos.offset(f));
                if (n.getBlock() instanceof Scaffolding) { i = Math.min(i, n.getValue(DISTANCE) + 1); if (i == 1) break; }
            }
            return i;
        }

        private static final AxisAlignedBB[] STABLE = {px(0, 14, 0, 16, 16, 16), px(0, 0, 0, 2, 16, 2), px(14, 0, 0, 16, 16, 2), px(0, 0, 14, 2, 16, 16), px(14, 0, 14, 16, 16, 16)};
        private static final AxisAlignedBB UNSTABLE_BOTTOM = px(0, 0, 0, 16, 2, 16);

        @Override public void addCollisionBoxToList(IBlockState s, World w, BlockPos pos, AxisAlignedBB box, List<AxisAlignedBB> list, @Nullable Entity e, boolean actual) {
            if (e == null) { for (AxisAlignedBB a : STABLE) addCollisionBoxToList(pos, box, list, a); return; }
            if (e.posY >= pos.getY() + 1 - 1.0E-5 && !e.isSneaking()) { for (AxisAlignedBB a : STABLE) addCollisionBoxToList(pos, box, list, a); }
            else if (s.getValue(DISTANCE) != 0 && s.getActualState(w, pos).getValue(BOTTOM) && e.posY >= pos.getY() - 1.0E-5) addCollisionBoxToList(pos, box, list, UNSTABLE_BOTTOM);
        }
        @Override public boolean isLadder(IBlockState s, IBlockAccess w, BlockPos pos, EntityLivingBase e) { return !(e instanceof EntityPlayer); }
    }

    // ------------------------------------------------------------------ magnetic activator
    /** MagneticActivatorBlock: faces the placer; a constant redstone source out of its back. Magnets move it like any ferromagnetic block. */
    public static class Activator extends Block {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        public Activator() { super(Material.IRON); setSoundType(ToxicBlocks.SCRAP_SOUND); setHardness(5F); setResistance(15F); setHarvestLevel("pickaxe", 0); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.SOUTH)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer));
        }
        @Override public boolean canProvidePower(IBlockState s) { return true; }
        @Override public int getWeakPower(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return s.getValue(FACING).getOpposite() == side ? 15 : 0; }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
        @Override public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }
    }

    // ------------------------------------------------------------------ hologram projector
    public static class HologramProjector extends Block {
        public HologramProjector() { super(Material.IRON); setSoundType(SoundType.METAL); setHardness(1F); setResistance(5F); setLightLevel(10 / 15F); }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Override public TileEntity createTileEntity(World w, IBlockState s) { return new TechTiles.Projector(); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return px(0, 0, 0, 16, 4, 16); }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            TileEntity te = w.getTileEntity(pos);
            if (!(te instanceof TechTiles.Projector) || p.isSneaking() || held.getItem() != TechItems.HOLOCODER) return false;
            if (!w.isRemote) {
                net.minecraft.nbt.NBTTagCompound tag = held.hasTagCompound() ? held.getTagCompound().getCompoundTag("BoundEntityTag") : null;
                if (tag == null || !tag.hasKey("id")) {
                    tag = new net.minecraft.nbt.NBTTagCompound();
                    tag.setString("id", "minecraft:player");
                    tag.setUniqueId("UUID", p.getUniqueID());
                    tag.setString("Name", p.getName());
                }
                ((TechTiles.Projector) te).setEntity(tag, p.rotationYawHead);
                w.playSound(null, pos, com.pride.alexscaves.registry.ACSounds.get("hologram_stop"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
                if (!p.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }
        @Override public void breakBlock(World w, BlockPos pos, IBlockState s) {
            w.playSound(null, pos, com.pride.alexscaves.registry.ACSounds.get("hologram_stop"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
            super.breakBlock(w, pos, s);
        }
    }

    // ------------------------------------------------------------------ maglev rail
    /** MagneticLevitationRailBlock: straight-only rail, +0.3 max speed; minecarts over it hover and self-propel (Maglev). */
    public static class MaglevRail extends BlockRailBase {
        public static final PropertyEnum<EnumRailDirection> SHAPE = PropertyEnum.create("shape", EnumRailDirection.class, d -> d != EnumRailDirection.NORTH_EAST && d != EnumRailDirection.NORTH_WEST && d != EnumRailDirection.SOUTH_EAST && d != EnumRailDirection.SOUTH_WEST);
        public MaglevRail() { super(true); setSoundType(SoundType.METAL); setHardness(0.7F); setLightLevel(3 / 15F); setDefaultState(blockState.getBaseState().withProperty(SHAPE, EnumRailDirection.NORTH_SOUTH)); }
        @Override public IProperty<EnumRailDirection> getShapeProperty() { return SHAPE; }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, SHAPE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(SHAPE, EnumRailDirection.byMetadata(m & 7)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(SHAPE).getMetadata(); }
        @Override public float getRailMaxSpeed(World w, EntityMinecart cart, BlockPos pos) { return super.getRailMaxSpeed(w, cart, pos) + 0.3F; }
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return 0xF000F0; }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) {
            EnumRailDirection d = s.getValue(SHAPE);
            if (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) {
                switch (d) {
                    case NORTH_SOUTH: return s.withProperty(SHAPE, EnumRailDirection.EAST_WEST);
                    case EAST_WEST: return s.withProperty(SHAPE, EnumRailDirection.NORTH_SOUTH);
                    case ASCENDING_EAST: return s.withProperty(SHAPE, r == Rotation.CLOCKWISE_90 ? EnumRailDirection.ASCENDING_SOUTH : EnumRailDirection.ASCENDING_NORTH);
                    case ASCENDING_WEST: return s.withProperty(SHAPE, r == Rotation.CLOCKWISE_90 ? EnumRailDirection.ASCENDING_NORTH : EnumRailDirection.ASCENDING_SOUTH);
                    case ASCENDING_NORTH: return s.withProperty(SHAPE, r == Rotation.CLOCKWISE_90 ? EnumRailDirection.ASCENDING_EAST : EnumRailDirection.ASCENDING_WEST);
                    case ASCENDING_SOUTH: return s.withProperty(SHAPE, r == Rotation.CLOCKWISE_90 ? EnumRailDirection.ASCENDING_WEST : EnumRailDirection.ASCENDING_EAST);
                    default: return s;
                }
            }
            if (r == Rotation.CLOCKWISE_180) {
                switch (d) {
                    case ASCENDING_EAST: return s.withProperty(SHAPE, EnumRailDirection.ASCENDING_WEST);
                    case ASCENDING_WEST: return s.withProperty(SHAPE, EnumRailDirection.ASCENDING_EAST);
                    case ASCENDING_NORTH: return s.withProperty(SHAPE, EnumRailDirection.ASCENDING_SOUTH);
                    case ASCENDING_SOUTH: return s.withProperty(SHAPE, EnumRailDirection.ASCENDING_NORTH);
                    default: return s;
                }
            }
            return s;
        }
    }

    // ------------------------------------------------------------------ quarry
    /** QuarryBlock: finds 4 magnetic lights (a rectangle behind it), binds the nearest quarry smasher, which mines the area and hands items back. */
    public static class Quarry extends Block {
        public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
        public Quarry() { super(Material.IRON); setSoundType(ToxicBlocks.SCRAP_SOUND); setHardness(5F); setResistance(12F); setLightLevel(5 / 15F); setHarvestLevel("pickaxe", 0); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex(); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
        }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Override public TileEntity createTileEntity(World w, IBlockState s) { return new TechTiles.QuarryTile(); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return 0xF000F0; }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
        @Override public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }
    }

    // ------------------------------------------------------------------ siren light
    /** SirenLightBlock: redstone-powered rotating beacon, dye it to recolour the beams (TESR). */
    public static class SirenLight extends Block {
        /** 1.20 DyeColor.getTextColor() by wool metadata (white, orange, magenta, light blue, yellow, lime, pink, gray, light gray, cyan, purple, blue, brown, green, red, black). */
        static final int[] TEXT_COLORS = {0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080, 0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000};
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        public static final PropertyBool POWERED = PropertyBool.create("powered");
        public SirenLight() { super(Material.IRON); setSoundType(SoundType.GLASS); setHardness(1F); setResistance(12F); setHarvestLevel("pickaxe", 0); setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(POWERED, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, POWERED); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7)).withProperty(POWERED, (m & 8) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex() | (s.getValue(POWERED) ? 8 : 0); }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(POWERED) ? 10 : 0; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, f).withProperty(POWERED, w.isBlockPowered(pos));
        }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Override public TileEntity createTileEntity(World w, IBlockState s) { return new TechTiles.Siren(); }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.ENTITYBLOCK_ANIMATED; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            switch (s.getValue(FACING)) {
                case DOWN: return px(3, 6, 3, 13, 16, 13);
                case NORTH: return px(3, 3, 6, 13, 13, 16);
                case SOUTH: return px(3, 3, 0, 13, 13, 10);
                case EAST: return px(0, 3, 3, 10, 13, 13);
                case WEST: return px(6, 3, 3, 16, 13, 13);
                default: return px(3, 0, 3, 13, 10, 13);
            }
        }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
            boolean p = w.isBlockPowered(pos);
            if (!w.isRemote && p != s.getValue(POWERED)) w.setBlockState(pos, s.withProperty(POWERED, p), 3);
        }
        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            TileEntity te = w.getTileEntity(pos);
            if (p.isSneaking() || !(te instanceof TechTiles.Siren) || held.getItem() != net.minecraft.init.Items.DYE) return false;
            int color = TEXT_COLORS[EnumDyeColor.byDyeDamage(held.getMetadata()).getMetadata()];
            if (((TechTiles.Siren) te).setColor(color)) {
                w.playSound(null, pos, net.minecraft.init.SoundEvents.ENTITY_ITEMFRAME_ADD_ITEM, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1.4F);
                if (!p.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }
        @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
    }

    // ------------------------------------------------------------------ drain
    /** DrainBlock: redstone opens it; water above is drained (up to 64 sources, nearest-highest first) and poured out below it. */
    public static class Drain extends Block {
        public static final PropertyBool OPEN = PropertyBool.create("open");
        public Drain() { super(Material.IRON); setSoundType(SoundType.METAL); setHardness(5F); setResistance(15F); setHarvestLevel("pickaxe", 0); setDefaultState(blockState.getBaseState().withProperty(OPEN, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, OPEN); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(OPEN, m == 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(OPEN) ? 1 : 0; }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) { return getDefaultState().withProperty(OPEN, w.isBlockPowered(pos)); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
            if (w.isRemote) return;
            boolean p = w.isBlockPowered(pos);
            if (p != s.getValue(OPEN)) { w.setBlockState(pos, s.withProperty(OPEN, p), 3); w.scheduleUpdate(pos, this, 20); }
            else if (p) w.scheduleUpdate(pos, this, 20);
        }
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            if (w.isRemote || !s.getValue(OPEN)) return;
            if (TechDrain.drain(w, pos)) w.scheduleUpdate(pos, this, 20);
        }
    }

    // ------------------------------------------------------------------ abyssmarine brick wall (altar glow)
    public static class GlowWall extends ForlornBlockTypes.Wall {
        public GlowWall() { super(Material.ROCK, SoundType.STONE, 2.5F, 50F); setDefaultState(getDefaultState().withProperty(AbyssalBlocks.ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, UP, NORTH, EAST, SOUTH, WEST, AbyssalBlocks.ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(AbyssalBlocks.ACTIVE, (m & 1) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(AbyssalBlocks.ACTIVE) ? 1 : 0; }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getBlock() == this && s.getValue(AbyssalBlocks.ACTIVE) ? 7 : 0; }
    }
}
