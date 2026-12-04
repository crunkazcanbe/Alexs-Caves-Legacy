package com.pride.alexscaves.block;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Spelunkery Table: holds a cave tablet + paper for the translation minigame (SpelunkeryTableScreen). */
public final class SpelunkeryTable {
    private SpelunkeryTable() {}
    public static final int GUI_ID = 0;

    public static class TableBlock extends ACBlock {
        public TableBlock() { super(Material.WOOD, SoundType.WOOD, 2.5F, 2.5F); }
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, EnumHand h, EnumFacing f, float hx, float hy, float hz) {
            if (!w.isRemote) pl.openGui(AlexsCaves.INSTANCE, GUI_ID, w, p.getX(), p.getY(), p.getZ());
            return true;
        }
    }

    /** Two slots (tablet, paper) + player inventory, items handed back on close like a crafting table. */
    public static class TableContainer extends Container {
        public final InventoryBasic slots = new InventoryBasic("spelunkery_table", false, 3);
        private final EntityPlayer player;
        private final BlockPos pos;

        public TableContainer(InventoryPlayer inv, BlockPos pos) {
            this.player = inv.player; this.pos = pos;
            addSlotToContainer(new Slot(slots, 0, 50, 143) { @Override public boolean isItemValid(ItemStack s) { return s.getItem() == ACItems.CAVE_TABLET && CaveItems.biomeOf(s) != null; } @Override public int getSlotStackLimit() { return 1; } });
            addSlotToContainer(new Slot(slots, 1, 70, 143) { @Override public boolean isItemValid(ItemStack s) { return s.getItem() == Items.PAPER; } });
            addSlotToContainer(new Slot(slots, 2, 142, 143) { @Override public boolean isItemValid(ItemStack s) { return false; } });
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlotToContainer(new Slot(inv, c + r * 9 + 9, 24 + c * 18, 174 + r * 18));
            for (int c = 0; c < 9; c++) addSlotToContainer(new Slot(inv, c, 24 + c * 18, 232));
        }

        public boolean ready() { return !slots.getStackInSlot(0).isEmpty() && slots.getStackInSlot(0).getItem() == ACItems.CAVE_TABLET && slots.getStackInSlot(1).getItem() == Items.PAPER; }

        /** Server: minigame result. Success turns tablet + one paper into a codex; failure crumbles the tablet. */
        public void finish(boolean success) {
            if (!ready()) return;
            ItemStack tablet = slots.getStackInSlot(0);
            if (!slots.getStackInSlot(2).isEmpty()) return;
            if (success) {
                slots.setInventorySlotContents(2, CaveItems.withBiome(ACItems.CAVE_CODEX, CaveItems.biomeOf(tablet)));
                slots.decrStackSize(1, 1);
            }
            slots.setInventorySlotContents(0, ItemStack.EMPTY);
            detectAndSendChanges();
        }

        @Override public boolean canInteractWith(EntityPlayer p) { return p.getDistanceSq(pos) < 64; }

        @Override public void onContainerClosed(EntityPlayer p) {
            super.onContainerClosed(p);
            if (!p.world.isRemote) clearContainer(p, p.world, slots);
        }

        @Override public ItemStack transferStackInSlot(EntityPlayer p, int index) {
            Slot slot = inventorySlots.get(index);
            if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
            ItemStack s = slot.getStack(), copy = s.copy();
            if (index < 3) { if (!mergeItemStack(s, 3, 39, true)) return ItemStack.EMPTY; }
            else if (s.getItem() == ACItems.CAVE_TABLET) { if (!mergeItemStack(s, 0, 1, false)) return ItemStack.EMPTY; }
            else if (s.getItem() == Items.PAPER) { if (!mergeItemStack(s, 1, 2, false)) return ItemStack.EMPTY; }
            else return ItemStack.EMPTY;
            if (s.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
            return copy;
        }
    }
}
