package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.biome.toxic.entity.NuclearBombEntity;
import com.pride.alexscaves.block.ACBlock;
import com.pride.alexscaves.block.ACFacingBlock;
import com.pride.alexscaves.block.ACPillar;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.Random;

/** Behaviour blocks of the Toxic Caves (RadrockUraniumOreBlock, AcidBlock, GeothermalVentBlock, NuclearBombBlock...). */
public final class ToxicBlockTypes {
    private ToxicBlockTypes() {}

    static void hum(World w, BlockPos pos, Random r, int chance) {
        if (r.nextInt(chance) == 0) w.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ACSounds.get("uranium_hum"), SoundCategory.BLOCKS, 0.5F, r.nextFloat() * 0.4F + 0.8F, false);
    }

    /** Spawns a particle on a random open face (the original's animateTick helper). */
    static void faceParticle(World w, BlockPos pos, Random r, int kind, boolean notUp) {
        EnumFacing d = EnumFacing.random(r);
        if (notUp && d == EnumFacing.UP) return;
        BlockPos o = pos.offset(d);
        if (w.getBlockState(o).isSideSolid(w, o, d.getOpposite())) return;
        double x = d.getFrontOffsetX() == 0 ? r.nextDouble() : 0.5 + d.getFrontOffsetX() * 0.6;
        double y = d.getFrontOffsetY() == 0 ? r.nextDouble() : 0.5 + d.getFrontOffsetY() * 0.6;
        double z = d.getFrontOffsetZ() == 0 ? r.nextDouble() : 0.5 + d.getFrontOffsetZ() * 0.6;
        ToxicCaves.fx(kind, pos.getX() + x, pos.getY() + y, pos.getZ() + z, 0, 0, 0);
    }

    /** Full-bright lightmap: 1.12 stand-in for the original's emissiveRendering (blocks with a light value render flat, so this wins). */
    public static final int FULL_BRIGHT = 0xF000F0;

    public static class Emissive extends ACBlock {
        public Emissive(Material m, SoundType s, float h, float r) { super(m, s, h, r); }
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return FULL_BRIGHT; }
    }

    // ------------------------------------------------------------------ ores / rock
    public static class UraniumOre extends ACBlock {
        public UraniumOre() { super(Material.ROCK, ToxicBlocks.URANIUM_SOUND, 5F, 11F); layer(BlockRenderLayer.CUTOUT); light(4); setHarvestLevel("pickaxe", 2); }
        @Override public boolean isOpaqueCube(IBlockState s) { return true; }
        @Override public Item getItemDropped(IBlockState s, Random r, int fortune) { return ToxicItems.URANIUM; }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return 1 + (fortune > 0 ? r.nextInt(fortune + 1) : 0); }
        @Override public int getExpDrop(IBlockState s, IBlockAccess w, BlockPos p, int fortune) { return RANDOM.nextInt(2); }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) { hum(w, p, r, 80); }
    }

    public static class AcidicRadrock extends ACBlock {
        public AcidicRadrock() { super(Material.ROCK, ToxicBlocks.RADROCK_SOUND, 2.5F, 7F); layer(BlockRenderLayer.CUTOUT); light(3); }
        @Override public boolean isOpaqueCube(IBlockState s) { return true; }
        @Override public void harvestBlock(World w, EntityPlayer p, BlockPos pos, IBlockState s, @Nullable TileEntity te, ItemStack tool) {
            super.harvestBlock(w, p, pos, s, te, tool);
            if (EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0 && w.rand.nextInt(3) == 0) w.setBlockState(pos, ToxicBlocks.ACID.getDefaultState());
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) { faceParticle(w, p, r, ToxicParticleKinds.ACID_DROP, true); }
    }

    // ------------------------------------------------------------------ acid
    public static class AcidBlock extends BlockFluidClassic {
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return FULL_BRIGHT; }
        public AcidBlock(Fluid f) { super(f, Material.WATER); setLightLevel(5 / 15F); setHardness(100F); setQuantaPerBlock(6); }

        /** AcidBlock.tickCorrosion: rusts scrap metal and ages copper next to it. */
        @Override public void onBlockAdded(World w, BlockPos pos, IBlockState s) { super.onBlockAdded(w, pos, s); com.pride.alexscaves.copper.ACCopper.corrode(w, pos); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) { super.neighborChanged(s, w, pos, b, from); com.pride.alexscaves.copper.ACCopper.corrode(w, pos); }

        @Override
        public void onEntityCollidedWithBlock(World w, BlockPos pos, IBlockState s, Entity e) {
            if (w.isRemote || !(e instanceof EntityLivingBase) || ToxicCaves.resistsAcid(e)) return;
            EntityLivingBase l = (EntityLivingBase) e;
            boolean armor = false;
            for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
                if (slot.getSlotType() != EntityEquipmentSlot.Type.ARMOR) continue;
                ItemStack a = l.getItemStackFromSlot(slot);
                if (!a.isEmpty() && a.isItemStackDamageable() && !(a.getItem() instanceof HazmatArmorItem)) {
                    armor = true;
                    if (w.rand.nextFloat() < 0.05F) a.damageItem(1, l);
                }
            }
            if (e.ticksExisted % 10 == 0 && l.attackEntityFrom(ToxicCaves.ACID_DAMAGE, armor ? 0.01F : (e instanceof net.minecraft.entity.monster.EntityIronGolem ? 11F : 1F)))
                e.playSound(ACSounds.get("acid_burn"), 1F, 1F);
            if (w.rand.nextInt(40) == 0) e.playSound(ACSounds.get("acid_swim"), 0.4F, 1F + (w.rand.nextFloat() - w.rand.nextFloat()) * 0.4F);
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void randomDisplayTick(IBlockState s, World w, BlockPos pos, Random r) {
            if (r.nextInt(400) == 0) w.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ACSounds.get("acid_idle"), SoundCategory.BLOCKS, 0.5F, r.nextFloat() * 0.4F + 0.8F, false);
            if (r.nextInt(5) == 0 && w.isAirBlock(pos.up())) {
                ToxicCaves.fx(ToxicParticleKinds.ACID_BUBBLE, pos.getX() + r.nextFloat(), pos.getY() + 0.9, pos.getZ() + r.nextFloat(), (r.nextFloat() - 0.5F) * 0.1F, 0.05F + r.nextFloat() * 0.1F, (r.nextFloat() - 0.5F) * 0.1F);
            }
        }
    }

    // ------------------------------------------------------------------ vents
    /** Geothermal vent: smokes above acid (green), water (white), lava (black); fill glass bottles with radon over acid. */
    public static class Vent extends ACBlock {
        private final AxisAlignedBB box;
        public Vent(int width) {
            super(Material.ROCK, SoundType.STONE, 2F, 5F);
            double i = (16 - width) / 32D;
            box = new AxisAlignedBB(i, 0, i, 1 - i, 1, 1 - i);
            layer(BlockRenderLayer.CUTOUT);
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return box.minX == 0; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f.getAxis() == EnumFacing.Axis.Y ? BlockFaceShape.CENTER_BIG : BlockFaceShape.UNDEFINED; }

        /** 0 none, 1 water, 2 lava, 3 acid (GeothermalVentBlock.getSmokeType). */
        public static int smokeType(IBlockAccess w, BlockPos pos) {
            BlockPos p = pos.down();
            for (int i = 0; i < 8; i++, p = p.down()) {
                IBlockState s = w.getBlockState(p);
                if (s.getBlock() instanceof Vent) continue;
                if (s.getBlock() == ToxicBlocks.ACID) return 3;
                if (s.getMaterial() == Material.WATER) return 1;
                if (s.getMaterial() == Material.LAVA) return 2;
                return 0;
            }
            return 0;
        }

        public static boolean isTop(IBlockAccess w, BlockPos pos) {
            IBlockState a = w.getBlockState(pos.up());
            return !a.getMaterial().blocksMovement();
        }

        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Nullable @Override public TileEntity createTileEntity(World w, IBlockState s) { return new VentTile(); }

        @Override
        public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            if (held.getItem() == Items.GLASS_BOTTLE && smokeType(w, pos) == 3 && isTop(w, pos)) {
                if (!w.isRemote) {
                    ItemStack bottle = new ItemStack(ToxicItems.RADON_BOTTLE);
                    if (!p.addItemStackToInventory(bottle)) p.dropItem(bottle, false);
                    if (!p.capabilities.isCreativeMode) held.shrink(1);
                }
                p.playSound(SoundEvents.ITEM_BOTTLE_FILL, 1F, 1F);
                return true;
            }
            return false;
        }
    }

    /** Client-ticking vent smoke (GeothermalVentBlockEntity.particleTick). */
    public static class VentTile extends TileEntity implements ITickable {
        private int type = -1;
        @Override
        public void update() {
            if (!world.isRemote) return;
            if (type < 0 || world.getTotalWorldTime() % 20 == 0) type = Vent.isTop(world, pos) ? Vent.smokeType(world, pos) : 0;
            if (type <= 0) return;
            Random r = world.rand;
            if (r.nextInt(type == 3 ? 2 : 4) == 0) {
                ToxicCaves.fx(type == 3 ? ToxicParticleKinds.ACID_SMOKE : type == 2 ? ToxicParticleKinds.BLACK_SMOKE : ToxicParticleKinds.WHITE_SMOKE,
                        pos.getX() + 0.5 + (r.nextFloat() - 0.5) * 0.25, pos.getY() + 1.0, pos.getZ() + 0.5 + (r.nextFloat() - 0.5) * 0.25,
                        (r.nextFloat() - 0.5) * 0.02, 0.08 + r.nextFloat() * 0.06, (r.nextFloat() - 0.5) * 0.02);
            }
            if (r.nextInt(120) == 0) world.playSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, ACSounds.get("geothermal_vent_bubble"), SoundCategory.BLOCKS, 0.4F, 0.8F + r.nextFloat() * 0.4F, false);
        }
    }

    // ------------------------------------------------------------------ uranium
    public static class UraniumRod extends ACPillar {
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return FULL_BRIGHT; }
        private static final AxisAlignedBB X = new AxisAlignedBB(0, 5 / 16D, 5 / 16D, 1, 11 / 16D, 11 / 16D);
        private static final AxisAlignedBB Y = new AxisAlignedBB(5 / 16D, 0, 5 / 16D, 11 / 16D, 1, 11 / 16D);
        private static final AxisAlignedBB Z = new AxisAlignedBB(5 / 16D, 5 / 16D, 0, 11 / 16D, 11 / 16D, 1);
        public UraniumRod() { super(Material.ROCK, ToxicBlocks.URANIUM_SOUND, 1.5F, 1.5F); light(9); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            switch (s.getValue(AXIS)) { case X: return X; case Z: return Z; default: return Y; }
        }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.TRANSLUCENT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            hum(w, p, r, 80);
            if (r.nextInt(3) == 0) ToxicCaves.fx(ToxicParticleKinds.PROTON, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        }
    }

    public static class UraniumBlock extends ACBlock {
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return FULL_BRIGHT; }
        public UraniumBlock() { super(Material.ROCK, ToxicBlocks.URANIUM_SOUND, 3.5F, 6F); light(4); }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            hum(w, p, r, 80);
            if (r.nextInt(4) == 0) ToxicCaves.fx(ToxicParticleKinds.PROTON, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5);
        }
    }

    // ------------------------------------------------------------------ waste
    public static class UnrefinedWaste extends BlockFalling {
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return FULL_BRIGHT; }
        private static final AxisAlignedBB COLLIDE = new AxisAlignedBB(0.1 / 16, 0.1 / 16, 0.1 / 16, 15.9 / 16, 14 / 16D, 15.9 / 16);
        public UnrefinedWaste() { super(Material.SAND); setSoundType(ToxicBlocks.WASTE_SOUND); setHardness(0.5F); setLightLevel(3 / 15F); }
        @Override public int getDustColor(IBlockState s) { return 0x00EE00; }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return COLLIDE; }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos pos, IBlockState s, Entity e) {
            if (e instanceof EntityLivingBase && !ToxicCaves.resistsRadiation(e)) {
                e.motionX *= 0.9; e.motionZ *= 0.9;
                if (!w.isRemote) ((EntityLivingBase) e).addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 4000));
            }
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            super.randomDisplayTick(s, w, p, r);
            if (r.nextInt(2) == 0) faceParticle(w, p, r, r.nextBoolean() ? ToxicParticleKinds.GAMMAROACH : ToxicParticleKinds.HAZMAT_BREATHE, false);
        }
    }

    public static class WasteDrum extends ACFacingBlock {
        public WasteDrum() { super(Material.IRON, ToxicBlocks.SCRAP_SOUND, 3.5F, 6F, true, false, 16); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer));
        }
    }

    public static class FurnaceComponent extends Block {
        public static final PropertyBool ACTIVE = PropertyBool.create("active");
        public FurnaceComponent() { super(Material.IRON); setSoundType(ToxicBlocks.SCRAP_SOUND); setHardness(5F); setResistance(1000F); setDefaultState(blockState.getBaseState().withProperty(ACTIVE, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ACTIVE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(ACTIVE, m == 1); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(ACTIVE) ? 1 : 0; }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public int getLightValue(IBlockState s, IBlockAccess w, BlockPos p) { return s.getValue(ACTIVE) ? 10 : 0; }
        @Override public void onBlockPlacedBy(World w, BlockPos pos, IBlockState s, EntityLivingBase placer, ItemStack stack) { if (!w.isRemote) NuclearFurnace.tryAssemble(w, pos, placer); }
        @Override public void breakBlock(World w, BlockPos pos, IBlockState s) { super.breakBlock(w, pos, s); if (!w.isRemote && s.getValue(ACTIVE)) NuclearFurnace.onComponentBroken(w, pos); }
        @Override public boolean isOpaqueCube(IBlockState s) { return !s.getValue(ACTIVE); }
        @Override public boolean isFullCube(IBlockState s) { return !s.getValue(ACTIVE); }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return s.getValue(ACTIVE) ? EnumBlockRenderType.INVISIBLE : EnumBlockRenderType.MODEL; }
        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            if (!s.getValue(ACTIVE) || p.isSneaking()) return false;
            for (int x = -1; x <= 0; x++) for (int y = -1; y <= 0; y++) for (int z = -1; z <= 0; z++) {
                BlockPos c = pos.add(x, y, z);
                if (w.getBlockState(c).getBlock() == ToxicBlocks.NUCLEAR_FURNACE) return ToxicBlocks.NUCLEAR_FURNACE.onBlockActivated(w, c, w.getBlockState(c), p, hand, f, hx, hy, hz);
            }
            return false;
        }
    }

    /** Metal barrel (decorative here: facing only, the original's inventory is not ported). Feeds the nuclear furnace. */
    public static class MetalBarrel extends ACFacingBlock {
        public static final PropertyBool OPEN = PropertyBool.create("open");
        public MetalBarrel() { super(Material.IRON, ToxicBlocks.SCRAP_SOUND, 3F, 6F, true, false, 16); setDefaultState(getDefaultState().withProperty(OPEN, false)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, OPEN); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer));
        }
    }

    // ------------------------------------------------------------------ sulfur buds
    /** Sulfur buds/cluster: attach to any face like amethyst; drop sulfur dust. */
    public static class SulfurBud extends ACFacingBlock {
        private final int stage;
        public SulfurBud(int height, int stage) { super(Material.ROCK, ToxicBlocks.SULFUR_SOUND, 1.5F, 1.5F, false, true, height); this.stage = stage; layer(BlockRenderLayer.CUTOUT); }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public Item getItemDropped(IBlockState s, Random r, int fortune) { return stage >= 2 ? ToxicItems.SULFUR_DUST : Item.getItemFromBlock(this); }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return stage == 3 ? 2 + r.nextInt(4) : stage == 2 ? r.nextInt(2) + 1 : 1; }
        @Override public boolean canPlaceBlockOnSide(World w, BlockPos pos, EnumFacing side) { return w.getBlockState(pos.offset(side.getOpposite())).isSideSolid(w, pos.offset(side.getOpposite()), side); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
            EnumFacing f = s.getValue(FACING);
            if (!w.getBlockState(pos.offset(f.getOpposite())).isSideSolid(w, pos.offset(f.getOpposite()), f)) { dropBlockAsItem(w, pos, s, 0); w.setBlockToAir(pos); }
        }
    }

    // ------------------------------------------------------------------ siren
    /** Nuclear siren: wails when a nuclear bomb is ticking within 256 blocks (NuclearSirenBlockEntity). */
    public static class Siren extends ACBlock {
        private static final AxisAlignedBB BOX = new AxisAlignedBB(4 / 16D, 0, 4 / 16D, 12 / 16D, 1, 12 / 16D);
        public Siren() { super(Material.IRON, ToxicBlocks.SCRAP_SOUND, 3F, 6F); layer(BlockRenderLayer.CUTOUT); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Nullable @Override public TileEntity createTileEntity(World w, IBlockState s) { return new SirenTile(); }
    }

    public static class SirenTile extends TileEntity implements ITickable {
        private int cooldown;
        @Override public void update() {
            if (world.isRemote || world.getTotalWorldTime() % 10 != 0) return;
            if (cooldown > 0) { cooldown -= 10; return; }
            for (NuclearBombEntity b : world.getEntitiesWithinAABB(NuclearBombEntity.class, new AxisAlignedBB(pos).grow(256))) {
                world.playSound(null, pos, ACSounds.get("nuclear_siren"), SoundCategory.BLOCKS, 8F, 1F);
                cooldown = 100;
                break;
            }
        }
        public boolean isActive() { return cooldown > 0; }
    }

    // ------------------------------------------------------------------ nuclear bomb
    /** Lit by fire, redstone, flint and steel or explosions; turns into a NuclearBombEntity with a 15 s fuse. */
    public static class NuclearBomb extends ACBlock {
        public NuclearBomb() { super(Material.TNT, ToxicBlocks.BOMB_SOUND, 0.5F, 0.5F); }

        public static void prime(World w, BlockPos pos) {
            if (w.isRemote) return;
            NuclearBombEntity e = new NuclearBombEntity(w, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            w.spawnEntity(e);
            w.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1F, 1F);
        }

        @Override public void onBlockAdded(World w, BlockPos pos, IBlockState s) {
            if (w.isBlockPowered(pos)) { prime(w, pos); w.setBlockToAir(pos); }
        }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
            if (w.isBlockPowered(pos)) { prime(w, pos); w.setBlockToAir(pos); }
        }
        @Override public void onBlockDestroyedByExplosion(World w, BlockPos pos, Explosion ex) { prime(w, pos); }
        @Override public boolean canDropFromExplosion(Explosion e) { return false; }
        @Override public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack held = p.getHeldItem(hand);
            if (held.getItem() == Items.FLINT_AND_STEEL || held.getItem() == Items.FIRE_CHARGE) {
                prime(w, pos);
                w.setBlockState(pos, Blocks.AIR.getDefaultState(), 11);
                if (held.getItem() == Items.FLINT_AND_STEEL) held.damageItem(1, p); else if (!p.capabilities.isCreativeMode) held.shrink(1);
                return true;
            }
            return false;
        }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos pos, IBlockState s, Entity e) {
            if (!w.isRemote && e instanceof net.minecraft.entity.projectile.EntityArrow && e.isBurning()) { prime(w, pos); w.setBlockToAir(pos); }
        }
    }

    // ------------------------------------------------------------------ tremorzilla egg
    public static class TremorzillaEgg extends Block {
        private static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 1, 15 / 16D);
        public TremorzillaEgg() { super(Material.DRAGON_EGG); setSoundType(SoundType.METAL); setHardness(0.5F); setLightLevel(6 / 15F); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX; }
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        // like the original: a tremorzilla egg never hatches on its own; only a nuclear explosion hatches it
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            if (r.nextInt(3) == 0) ToxicCaves.fx(ToxicParticleKinds.PROTON, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5);
        }
    }
}
