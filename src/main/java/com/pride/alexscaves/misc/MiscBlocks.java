package com.pride.alexscaves.misc;

import com.pride.alexscaves.block.ACBlock;
import com.pride.alexscaves.biome.abyssal.AbyssalBlocks;
import com.pride.alexscaves.entity.LuxtructosaurusEntity;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class MiscBlocks {
    private MiscBlocks() {}

    // ------------------------------------------------------------------ dinosaur chop (DinosaurChopBlock)
    /** Placed chop: 4 bites (3 / 7 hunger each, like cake), leaves a thin bone; raw chops cook over fire or magma. */
    public static class Chop extends Block implements ITileEntityProvider {
        public static final PropertyDirection FACING = PropertyDirection.create("facing");
        public static final PropertyInteger BITES = PropertyInteger.create("bites", 0, 3);
        private final boolean cooked;
        public Chop(boolean cooked) {
            super(Material.CAKE);
            this.cooked = cooked;
            setSoundType(SoundType.SLIME); setHardness(1F); setResistance(1F); setTickRandomly(!cooked);
            setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(BITES, 0));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, BITES); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex(); }
        @Override public IBlockState getActualState(IBlockState s, IBlockAccess w, BlockPos p) {
            TileEntity te = w.getTileEntity(p);
            return s.withProperty(BITES, te instanceof ChopTile ? ((ChopTile) te).bites : 0);
        }
        @Override public TileEntity createNewTileEntity(World w, int meta) { return new ChopTile(); }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            s = getActualState(s, w, p);
            int bites = s.getValue(BITES);
            double lo = 4 * bites / 16D, hi = 1 - lo;
            switch (s.getValue(FACING)) {
                case UP: return new AxisAlignedBB(0, 0, 0, 1, hi, 1);
                case DOWN: return new AxisAlignedBB(0, lo, 0, 1, 1, 1);
                case NORTH: return new AxisAlignedBB(0, 0, lo, 1, 1, 1);
                case SOUTH: return new AxisAlignedBB(0, 0, 0, 1, 1, hi);
                case EAST: return new AxisAlignedBB(0, 0, 0, hi, 1, 1);
                default: return new AxisAlignedBB(lo, 0, 0, 1, 1, 1);
            }
        }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return cooked ? ACItems.COOKED_DINOSAUR_CHOP : ACItems.DINOSAUR_CHOP; }
        @Override public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, IBlockAccess w, BlockPos p, IBlockState s, int f) {
            TileEntity te = w.getTileEntity(p);
            if (!(te instanceof ChopTile) || ((ChopTile) te).bites == 0) drops.add(new ItemStack(getItemDropped(s, new Random(), f)));
        }
        @Override public boolean removedByPlayer(IBlockState s, World w, BlockPos p, EntityPlayer pl, boolean willHarvest) {
            if (willHarvest) return true; // keep the tile for getDrops (bites)
            return super.removedByPlayer(s, w, p, pl, false);
        }
        @Override public void harvestBlock(World w, EntityPlayer pl, BlockPos p, IBlockState s, @Nullable TileEntity te, ItemStack tool) {
            super.harvestBlock(w, pl, p, s, te, tool);
            w.setBlockToAir(p);
        }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(getItemDropped(s, w.rand, 0)); }
        @Override public boolean hasComparatorInputOverride(IBlockState s) { return true; }
        @Override public int getComparatorInputOverride(IBlockState s, World w, BlockPos p) { return (7 - getActualState(s, w, p).getValue(BITES)) * 2; }
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, EnumHand h, EnumFacing f, float x, float y, float z) {
            if (!pl.canEat(false)) return false;
            if (!w.isRemote) {
                pl.getFoodStats().addStats(cooked ? 7 : 3, cooked ? 0.35F : 0.2F);
                w.playSound(null, p, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 0.8F, 0.9F + w.rand.nextFloat() * 0.2F);
                ChopTile te = (ChopTile) w.getTileEntity(p);
                if (te.bites < 3) te.setBites(te.bites + 1);
                else w.setBlockState(p, AbyssalBlocks.THIN_BONE.getDefaultState().withProperty(net.minecraft.block.BlockRotatedPillar.AXIS, s.getValue(FACING).getAxis()), 3);
            }
            return true;
        }
        /** Raw chop over fire (or a magma/fire block below a gap) cooks: 1 in 4 random ticks. */
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) {
            if (cooked || r.nextInt(4) != 0) return;
            BlockPos q = p.down();
            while (w.isAirBlock(q) && q.getY() > 0) q = q.down();
            Block b = w.getBlockState(q).getBlock();
            if (b == Blocks.FIRE || b == Blocks.MAGMA || b == Blocks.LIT_FURNACE || b == ACBlocks.PRIMAL_MAGMA || w.getBlockState(q).getMaterial() == Material.LAVA) {
                TileEntity te = w.getTileEntity(p);
                int bites = te instanceof ChopTile ? ((ChopTile) te).bites : 0;
                w.setBlockState(p, ACMisc.COOKED_DINOSAUR_CHOP.getDefaultState().withProperty(FACING, s.getValue(FACING)), 3);
                TileEntity n = w.getTileEntity(p);
                if (n instanceof ChopTile) ((ChopTile) n).setBites(bites);
            }
        }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.MODEL; }
    }

    public static class ChopTile extends TileEntity {
        public int bites;
        void setBites(int b) {
            bites = b;
            markDirty();
            IBlockState s = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, s, s, 3);
        }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound t) { super.writeToNBT(t); t.setInteger("Bites", bites); return t; }
        @Override public void readFromNBT(NBTTagCompound t) { super.readFromNBT(t); bites = t.getInteger("Bites"); }
        @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
        @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
        @Override public void onDataPacket(NetworkManager n, SPacketUpdateTileEntity pkt) {
            readFromNBT(pkt.getNbtCompound());
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
        @Override public boolean shouldRefresh(World w, BlockPos p, IBlockState o, IBlockState n) { return o.getBlock() != n.getBlock(); }
    }

    // ------------------------------------------------------------------ ambersol + its invisible light column
    /** Ambersol fills the open column below it with invisible light (AmbersolBlock.fillWithLights). */
    public static class Ambersol extends ACBlock {
        public Ambersol(SoundType s) { super(Material.GLASS, s, 0.3F, 2F); setTickRandomly(true); light(15); }
        static void fill(World w, BlockPos p) {
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(p.getX(), p.getY() - 1, p.getZ());
            while (q.getY() > 0) {
                IBlockState s = w.getBlockState(q);
                if (s.getBlock() != ACMisc.AMBERSOL_LIGHT && !(s.getBlock().isAir(s, w, q))) break;
                if (s.getBlock() != ACMisc.AMBERSOL_LIGHT) w.setBlockState(q, ACMisc.AMBERSOL_LIGHT.getDefaultState(), 2);
                q.move(EnumFacing.DOWN);
            }
        }
        @Override public void onBlockAdded(World w, BlockPos p, IBlockState s) { if (!w.isRemote) w.scheduleUpdate(p, this, 2); }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) { if (!w.isRemote) fill(w, p); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) { if (from.equals(p.down())) w.scheduleUpdate(p, this, 2); }
    }

    /** Invisible, non-solid light 15 (AmbersolLightBlock); vanishes when the ambersol above the column is gone. */
    public static class AmbersolLight extends Block {
        public AmbersolLight() { super(Material.AIR); setLightLevel(1F); setBlockUnbreakable(); setResistance(3600000F); }
        @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.INVISIBLE; }
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public boolean canCollideCheck(IBlockState s, boolean hitIfLiquid) { return false; }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return true; }
        @Override public boolean isAir(IBlockState s, IBlockAccess w, BlockPos p) { return true; }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return net.minecraft.init.Items.AIR; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) {
            if (!from.equals(p.up())) return;
            Block above = w.getBlockState(p.up()).getBlock();
            if (above != this && above != ACBlocks.AMBERSOL) w.setBlockToAir(p); // cascades down the column
        }
    }

    // ------------------------------------------------------------------ bioluminescent wall torch
    /** Wall variant of the bioluminescent torch (own registry id like the original); drops / picks the torch. */
    public static class BioWallTorch extends AbyssalBlocks.BioTorch {
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return Item.getItemFromBlock(AbyssalBlocks.BIOLUMINESCENT_TORCH); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(AbyssalBlocks.BIOLUMINESCENT_TORCH); }
    }

    // ------------------------------------------------------------------ fissure primal magma
    /**
     * Luxtructosaurus fissures (FissurePrimalMagmaBlock): primal magma you sink into and burn in; once the boss is gone
     * each fissure refills itself and REGEN_HEIGHT blocks above with the surrounding ground (or flood basalt).
     */
    public static class Fissure extends Block {
        public static final PropertyInteger REGEN_HEIGHT = PropertyInteger.create("regen_height", 0, 4);
        private static final AxisAlignedBB SINK = new AxisAlignedBB(0, 0, 0, 1, 0.9, 1);
        public Fissure() {
            super(Material.ROCK);
            setSoundType(SoundType.STONE); setHardness(0.5F); setLightLevel(5F / 15F); setTickRandomly(true);
            setDefaultState(blockState.getBaseState().withProperty(REGEN_HEIGHT, 0));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, REGEN_HEIGHT); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(REGEN_HEIGHT, Math.min(4, m)); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(REGEN_HEIGHT); }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return SINK; }
        @Override public boolean isOpaqueCube(IBlockState s) { return true; }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return Item.getItemFromBlock(ACBlocks.PRIMAL_MAGMA); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(ACBlocks.PRIMAL_MAGMA); }
        @SideOnly(Side.CLIENT) @Override public int getPackedLightmapCoords(IBlockState s, IBlockAccess w, BlockPos p) { return 0xF000F0; }
        @Override public boolean isBurning(IBlockAccess w, BlockPos p) { return true; }
        @Override public void onEntityWalk(World w, BlockPos p, Entity e) {
            if (!e.isSneaking() && e instanceof EntityLivingBase && !e.isImmuneToFire()) { e.attackEntityFrom(DamageSource.HOT_FLOOR, 1F); e.setFire(6); }
        }
        @Override public void onEntityCollidedWithBlock(World w, BlockPos p, IBlockState s, Entity e) {
            if (e instanceof LuxtructosaurusEntity) return;
            e.motionX *= 0.9; e.motionY *= 0.1; e.motionZ *= 0.9;
            if (!(e instanceof EntityItem)) { e.attackEntityFrom(DamageSource.HOT_FLOOR, 1F); e.setFire(6); }
        }
        static boolean bossActive(World w, BlockPos p) {
            return !w.getEntitiesWithinAABB(LuxtructosaurusEntity.class, new AxisAlignedBB(p).grow(128)).isEmpty();
        }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) { w.scheduleUpdate(p, this, 2); }
        @Override public void onBlockAdded(World w, BlockPos p, IBlockState s) { w.scheduleUpdate(p, this, 40); }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) {
            if (w.isRemote || bossActive(w, p)) return;
            int h = s.getValue(REGEN_HEIGHT);
            for (int i = 0; i <= h; i++) {
                BlockPos q = p.up(i);
                if (i != 0 && !w.isAirBlock(q)) continue;
                List<IBlockState> around = new ArrayList<>();
                for (EnumFacing f : EnumFacing.values()) {
                    IBlockState o = w.getBlockState(q.offset(f));
                    if (o.getBlock() != this && o.getBlock() != ACBlocks.PRIMAL_MAGMA && o.isFullCube() && o.getMaterial().isSolid() && !o.getBlock().hasTileEntity(o)) around.add(o);
                }
                IBlockState put = ACBlocks.FLOOD_BASALT.getDefaultState();
                for (Block pref : new Block[]{Blocks.GRASS, Blocks.DIRT})
                    for (IBlockState o : around) if (o.getBlock() == pref && put.getBlock() == ACBlocks.FLOOD_BASALT) put = o;
                if (put.getBlock() == ACBlocks.FLOOD_BASALT && !around.isEmpty()) put = around.get(r.nextInt(around.size()));
                w.setBlockState(q, put, 3);
            }
            if (r.nextInt(2) == 0) w.playSound(null, p, com.pride.alexscaves.registry.ACSounds.get("primal_magma_fissure_close"), SoundCategory.BLOCKS, 1F, 1F);
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            double x = p.getX() + 0.5 + r.nextFloat() - 0.5, y = p.getY() + 1, z = p.getZ() + 0.5 + r.nextFloat() - 0.5;
            if (r.nextFloat() <= 0.33F) w.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, y, z, (r.nextFloat() - 0.5) * 0.1, 0.15, (r.nextFloat() - 0.5) * 0.1);
            if (r.nextFloat() < 0.1F) {
                w.spawnParticle(EnumParticleTypes.LAVA, x, y, z, 0, 0, 0);
                w.playSound(x, y, z, SoundEvents.BLOCK_LAVA_POP, SoundCategory.BLOCKS, 0.2F + r.nextFloat() * 0.2F, 0.75F + r.nextFloat() * 0.25F, false);
            }
        }
    }
}
