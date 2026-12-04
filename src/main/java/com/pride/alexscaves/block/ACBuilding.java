package com.pride.alexscaves.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockButtonWood;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWall;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Random;
import java.util.function.Supplier;

/** Building blocks of the original (walls, pewen door/trapdoor/button/plate/gate/sign, flower pots) on 1.12 vanilla bases. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = com.pride.alexscaves.AlexsCaves.MODID)
public final class ACBuilding {
    private ACBuilding() {}

    /** Right-click an empty vanilla flower pot with one of our plants -> our potted block. */
    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void pot(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        World w = e.getWorld();
        if (w.getBlockState(e.getPos()).getBlock() != net.minecraft.init.Blocks.FLOWER_POT) return;
        TileEntity te = w.getTileEntity(e.getPos());
        if (!(te instanceof net.minecraft.tileentity.TileEntityFlowerPot) || !((net.minecraft.tileentity.TileEntityFlowerPot) te).getFlowerItemStack().isEmpty()) return;
        ItemStack held = e.getItemStack();
        Block plant = Block.getBlockFromItem(held.getItem());
        for (Block b : com.pride.alexscaves.registry.ACBlocks.BLOCKS) {
            if (b instanceof Pot && ((Pot) b).plant.get() == plant) {
                if (!w.isRemote) {
                    w.setBlockState(e.getPos(), b.getDefaultState(), 3);
                    if (!e.getEntityPlayer().capabilities.isCreativeMode) held.shrink(1);
                }
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
                return;
            }
        }
    }

    /** BlockWall keeps its unused VARIANT property (the state mapper ignores it); one item, own name. */
    public static class Wall extends BlockWall {
        public Wall(Block model) { super(model); }
        @Override public String getLocalizedName() { return I18n.translateToLocal(getUnlocalizedName() + ".name"); }
        @Override public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> list) { list.add(new ItemStack(this)); }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public boolean canPlaceTorchOnTop(IBlockState s, IBlockAccess w, BlockPos p) { return true; }
    }

    public static class Door extends BlockDoor {
        public Supplier<Item> item;
        public Door() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(3F); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return s.getValue(HALF) == EnumDoorHalf.UPPER ? Items.AIR : item.get(); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(item.get()); }
        @Override public String getLocalizedName() { return I18n.translateToLocal(getUnlocalizedName() + ".name"); }
    }

    public static class TrapDoor extends BlockTrapDoor {
        public TrapDoor() { super(Material.WOOD); setSoundType(SoundType.WOOD); setHardness(3F); }
    }

    public static class Button extends BlockButtonWood {
        public Button() { setHardness(0.5F); }
    }

    public static class Plate extends BlockPressurePlate {
        public Plate() { super(Material.WOOD, Sensitivity.EVERYTHING); setSoundType(SoundType.WOOD); setHardness(0.5F); }
    }

    public static class Gate extends BlockFenceGate {
        public Gate() { super(BlockPlanks.EnumType.OAK); setSoundType(SoundType.WOOD); setHardness(2F); setResistance(3F); }
    }

    /** Sign tile with its own texture (TESR swaps the vanilla sign texture). */
    public static class SignTile extends TileEntitySign {}

    public static class StandingSign extends BlockStandingSign {
        public Supplier<Item> item;
        public StandingSign() { setSoundType(SoundType.WOOD); setHardness(1F); }
        @Override public TileEntity createNewTileEntity(World w, int meta) { return new SignTile(); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return item.get(); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(item.get()); }
    }

    public static class WallSign extends BlockWallSign {
        public Supplier<Item> item;
        public WallSign() { setSoundType(SoundType.WOOD); setHardness(1F); }
        @Override public TileEntity createNewTileEntity(World w, int meta) { return new SignTile(); }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return item.get(); }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(item.get()); }
    }

    /** Flower pot holding one of our plants (1.12 BlockFlowerPot only knows vanilla plants). Click to take the plant back. */
    public static class Pot extends Block {
        private static final AxisAlignedBB BOX = new AxisAlignedBB(0.3125, 0, 0.3125, 0.6875, 0.375, 0.6875);
        public final Supplier<Block> plant;
        public Pot(Supplier<Block> plant) { super(Material.CIRCUITS); this.plant = plant; setHardness(0F); setSoundType(SoundType.STONE); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
        @Override public Item getItemDropped(IBlockState s, Random r, int f) { return Items.FLOWER_POT; }
        @Override public void getDrops(NonNullList<ItemStack> drops, IBlockAccess w, BlockPos p, IBlockState s, int f) {
            drops.add(new ItemStack(Items.FLOWER_POT));
            drops.add(new ItemStack(plant.get()));
        }
        @Override public ItemStack getItem(World w, BlockPos p, IBlockState s) { return new ItemStack(plant.get()); }
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return super.canPlaceBlockAt(w, p) && w.getBlockState(p.down()).isTopSolid(); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) {
            if (!w.getBlockState(p.down()).isTopSolid()) { dropBlockAsItem(w, p, s, 0); w.setBlockToAir(p); }
        }
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, EnumHand h, EnumFacing f, float hx, float hy, float hz) {
            if (!pl.getHeldItem(h).isEmpty()) return false;
            if (!w.isRemote) {
                pl.setHeldItem(h, new ItemStack(plant.get()));
                w.setBlockState(p, net.minecraft.init.Blocks.FLOWER_POT.getDefaultState().withProperty(BlockFlowerPot.CONTENTS, BlockFlowerPot.EnumFlowerType.EMPTY), 3);
            }
            return true;
        }
    }
}
