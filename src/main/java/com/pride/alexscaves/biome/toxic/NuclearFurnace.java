package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.entity.NuclearExplosionEntity;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.*;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Nuclear furnace: build a 2x2x2 cube of nuclear furnace components and it assembles (the corner becomes this block).
 * Smelts any furnace recipe 10x faster while uranium rods fission; every rod adds waste that must be drained into
 * metal barrels (they come out as waste drums) or criticality climbs: smoke, fire, and at 100 % a meltdown nuke.
 */
public class NuclearFurnace extends Block {
    public static final int GUI_ID = 20;
    public static final int MAX_WASTE = 1000, WASTE_PER_BARREL = MAX_WASTE / 10, MAX_BARRELING_TIME = 100;
    public static final float SPEED_REDUCTION = 0.1F;
    public static final int MAX_FISSION_TIME = (int) Math.ceil(100 * 64 * SPEED_REDUCTION);

    public NuclearFurnace() { super(Material.IRON); setSoundType(ToxicBlocks.BOMB_SOUND); setHardness(5F); setResistance(1001F); }

    @Override public boolean hasTileEntity(IBlockState s) { return true; }
    @Nullable @Override public TileEntity createTileEntity(World w, IBlockState s) { return new Tile(); }
    @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override public boolean isFullCube(IBlockState s) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.ENTITYBLOCK_ANIMATED; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.SOLID; }
    @Override public Item getItemDropped(IBlockState s, Random r, int f) { return Item.getItemFromBlock(ToxicBlocks.NUCLEAR_FURNACE_COMPONENT); }

    static boolean isCorner(IBlockAccess w, BlockPos c, boolean checkMiddle, boolean active) {
        for (int x = 0; x <= 1; x++) for (int y = 0; y <= 1; y++) for (int z = 0; z <= 1; z++) {
            if (!checkMiddle && x == 0 && y == 0 && z == 0) continue;
            IBlockState s = w.getBlockState(c.add(x, y, z));
            if (s.getBlock() != ToxicBlocks.NUCLEAR_FURNACE_COMPONENT || s.getValue(ToxicBlockTypes.FurnaceComponent.ACTIVE) != active) return false;
        }
        return true;
    }

    static void setNeighbors(World w, BlockPos c, boolean active) {
        for (int x = 0; x <= 1; x++) for (int y = 0; y <= 1; y++) for (int z = 0; z <= 1; z++) {
            BlockPos p = c.add(x, y, z);
            if (w.getBlockState(p).getBlock() == ToxicBlocks.NUCLEAR_FURNACE_COMPONENT) w.setBlockState(p, ToxicBlocks.NUCLEAR_FURNACE_COMPONENT.getDefaultState().withProperty(ToxicBlockTypes.FurnaceComponent.ACTIVE, active), 3);
        }
    }

    /** Called when a component is placed: assemble if it completes a cube. */
    public static void tryAssemble(World w, BlockPos placed, @Nullable EntityLivingBase placer) {
        for (int x = -1; x <= 0; x++) for (int y = -1; y <= 0; y++) for (int z = -1; z <= 0; z++) {
            BlockPos c = placed.add(x, y, z);
            if (isCorner(w, c, true, false)) {
                // corner first (its component is still inactive, so replacing it doesn't trigger disassembly), then the
                // other seven go active; flag 2 = no neighbour updates mid-assembly (the furnace would see a half cube)
                w.setBlockState(c, ToxicBlocks.NUCLEAR_FURNACE.getDefaultState(), 2);
                for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = 0; dz <= 1; dz++) {
                    BlockPos p = c.add(dx, dy, dz);
                    if (w.getBlockState(p).getBlock() == ToxicBlocks.NUCLEAR_FURNACE_COMPONENT) w.setBlockState(p, ToxicBlocks.NUCLEAR_FURNACE_COMPONENT.getDefaultState().withProperty(ToxicBlockTypes.FurnaceComponent.ACTIVE, true), 2);
                }
                TileEntity te = w.getTileEntity(c);
                if (te instanceof Tile) ((Tile) te).facing = placer == null ? EnumFacing.NORTH : placer.getHorizontalFacing().getOpposite();
                return;
            }
        }
    }

    /** Called when a component breaks: disassemble its furnace. */
    public static void onComponentBroken(World w, BlockPos pos) {
        for (int x = -1; x <= 0; x++) for (int y = -1; y <= 0; y++) for (int z = -1; z <= 0; z++) {
            BlockPos c = pos.add(x, y, z);
            if (w.getBlockState(c).getBlock() == ToxicBlocks.NUCLEAR_FURNACE) { w.destroyBlock(c, true); return; }
        }
    }

    @Override
    public void breakBlock(World w, BlockPos pos, IBlockState s) {
        TileEntity te = w.getTileEntity(pos);
        if (te instanceof Tile) {
            Tile t = (Tile) te;
            if (t.getCriticality() >= 2) t.destroyWhileCritical(false);
            InventoryHelper.dropInventoryItems(w, pos, t);
        }
        super.breakBlock(w, pos, s);
        if (!w.isRemote) setNeighbors(w, pos, false);
    }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
        if (!w.isRemote && !isCorner(w, pos, false, true)) w.destroyBlock(pos, true);
    }

    @Override
    public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
        if (p.isSneaking()) return false;
        if (!w.isRemote) p.openGui(AlexsCaves.INSTANCE, GUI_ID, w, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    // ================================================================== tile
    public static class Tile extends TileEntity implements ITickable, ISidedInventory {
        private final NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
        public int age, barrelTime, currentWaste, fissionTime, cookTime, maxCookTime;
        public EnumFacing facing = EnumFacing.NORTH;
        private float storedXp;

        public boolean isUndergoingFission() { return fissionTime > 0; }
        public float getWasteScale() { return currentWaste / (float) MAX_WASTE; }
        public int getCriticality() { float f = getWasteScale(); return f >= 0.8F ? 3 : f >= 0.6F ? 2 : f >= 0.35F ? 1 : 0; }
        private double ex() { return pos.getX() + 1; }
        private double ey() { return pos.getY() + 1; }
        private double ez() { return pos.getZ() + 1; }

        @Override
        public void update() {
            age++;
            Random r = world.rand;
            int crit = getCriticality();
            if (world.isRemote) {
                if (crit >= 3) world.spawnParticle(r.nextInt(3) == 0 ? EnumParticleTypes.LAVA : EnumParticleTypes.SMOKE_LARGE, true, ex(), ey() + 1, ez(), (r.nextFloat() - 0.5F) * 0.2F, 0.1F + r.nextFloat() * 0.2F, (r.nextFloat() - 0.5F) * 0.2F);
                else if (crit == 2) world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, true, ex(), ey(), ez(), (r.nextFloat() - 0.5F) * 0.1F, r.nextFloat() * 0.1F, (r.nextFloat() - 0.5F) * 0.1F);
                else if (isUndergoingFission() && r.nextFloat() < crit * 0.35F + 0.15F) ToxicCaves.fx(ToxicParticleKinds.HAZMAT_BREATHE, ex(), ey() + 1, ez(), (r.nextFloat() - 0.5F) * 0.07F, r.nextFloat() * 0.05F, (r.nextFloat() - 0.5F) * 0.07F);
                if (isUndergoingFission() && age % 40 == 0) world.playSound(ex(), ey(), ez(), ACSounds.get(crit >= 3 ? "nuclear_furnace_active_supercritical" : crit == 2 ? "nuclear_furnace_active_critical" : crit == 1 ? "nuclear_furnace_active_subcritical" : "nuclear_furnace_active"), SoundCategory.BLOCKS, 1F, 1F, false);
                return;
            }
            if (crit >= 3 && r.nextFloat() < 0.2) spreadFire(6);
            else if (crit == 2 && r.nextFloat() < 0.05) spreadFire(2);
            boolean dirty = false;
            ItemStack cook = items.get(0), rod = items.get(1), barrel = items.get(2);
            ItemStack result = cook.isEmpty() ? ItemStack.EMPTY : FurnaceRecipes.instance().getSmeltingResult(cook);
            if (!result.isEmpty()) {
                maxCookTime = Math.max((int) Math.ceil(200 * SPEED_REDUCTION), 5);
                if (canFit(result, 3)) {
                    if (fissionTime <= 0) {
                        if (rod.getItem() == Item.getItemFromBlock(ToxicBlocks.URANIUM_ROD)) {
                            fissionTime = MAX_FISSION_TIME;
                            rod.shrink(1);
                            currentWaste += WASTE_PER_BARREL;
                        }
                        cookTime = 0;
                    } else if (cookTime < maxCookTime) cookTime++;
                    else {
                        cookTime = 0;
                        storedXp += FurnaceRecipes.instance().getSmeltingExperience(result);
                        cook.shrink(1);
                        if (items.get(3).isEmpty()) items.set(3, result.copy()); else items.get(3).grow(result.getCount());
                    }
                    dirty = true;
                } else cookTime = 0;
            } else cookTime = 0;
            if (fissionTime > 0) { fissionTime--; dirty = true; }
            ItemStack drum = new ItemStack(ToxicBlocks.WASTE_DRUM);
            if (currentWaste >= WASTE_PER_BARREL && barrel.getItem() == Item.getItemFromBlock(ToxicBlocks.METAL_BARREL) && canFit(drum, 4)) {
                if (barrelTime < MAX_BARRELING_TIME) barrelTime++;
                else {
                    barrelTime = 0;
                    barrel.shrink(1);
                    currentWaste -= WASTE_PER_BARREL;
                    if (items.get(4).isEmpty()) items.set(4, drum); else items.get(4).grow(1);
                }
                dirty = true;
            } else barrelTime = 0;
            if (dirty) { markDirty(); IBlockState s = world.getBlockState(pos); world.notifyBlockUpdate(pos, s, s, 2); }
            if (currentWaste >= MAX_WASTE) destroyWhileCritical(true);
        }

        private boolean canFit(ItemStack put, int slot) {
            ItemStack in = items.get(slot);
            return in.isEmpty() || (in.isItemEqual(put) && ItemStack.areItemStackTagsEqual(in, put) && in.getCount() + put.getCount() <= in.getMaxStackSize());
        }

        private void spreadFire(int range) {
            Random r = world.rand;
            for (int i = 0; i < 5; i++) {
                BlockPos p = pos.add(1 + range - r.nextInt(range * 2), 1 + range - r.nextInt(range * 2), 1 + range - r.nextInt(range * 2));
                if (world.isAirBlock(p) && Blocks.FIRE.canPlaceBlockAt(world, p)) { world.setBlockState(p, Blocks.FIRE.getDefaultState()); break; }
            }
        }

        public void destroyWhileCritical(boolean nuke) {
            int wasteBlocks = MAX_WASTE / WASTE_PER_BARREL;
            currentWaste = 0;
            double x = ex(), y = ey(), z = ez();
            for (int i = 0; i <= 1; i++) for (int j = 0; j <= 1; j++) for (int k = 0; k <= 1; k++) if (i + j + k > 0) world.destroyBlock(pos.add(i, j, k), false);
            Random r = world.rand;
            for (int i = 0; i < wasteBlocks; i++) {
                EntityFallingBlock fb = new EntityFallingBlock(world, x + r.nextFloat() * 6 - 3, y + r.nextFloat() * 3, z + r.nextFloat() * 6 - 3, ToxicBlocks.UNREFINED_WASTE.getDefaultState());
                fb.fallTime = 1;
                double dx = fb.posX - x, dy = fb.posY - y, dz = fb.posZ - z, l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4;
                fb.motionX = dx / l * 0.75; fb.motionY = dy / l * 0.75; fb.motionZ = dz / l * 0.75;
                world.spawnEntity(fb);
            }
            if (nuke) {
                world.setBlockToAir(pos);
                NuclearExplosionEntity e = new NuclearExplosionEntity(world);
                e.setPosition(x, y - 1.5, z);
                e.setSize(0.75F);
                world.spawnEntity(e);
            } else {
                EntityAreaEffectCloud c = new EntityAreaEffectCloud(world, x, y - 1, z);
                c.setParticle(EnumParticleTypes.SPELL_MOB);
                c.setColor(0x77D60E);
                c.addEffect(new PotionEffect(ToxicCaves.IRRADIATED, 9600, getCriticality()));
                c.setRadius(8F);
                c.setDuration(12000);
                c.setWaitTime(3);
                c.setRadiusPerTick(-8F / 12000F);
                world.spawnEntity(c);
            }
        }

        void popXp(EntityPlayer p) {
            int i = MathHelper.floor(storedXp);
            if (world.rand.nextFloat() < storedXp - i) i++;
            storedXp = 0;
            while (i > 0) { int k = EntityXPOrb.getXPSplit(i); i -= k; world.spawnEntity(new EntityXPOrb(world, p.posX, p.posY + 0.5, p.posZ, k)); }
        }

        @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos, pos.add(2, 2, 2)); }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound t) {
            super.writeToNBT(t);
            ItemStackHelper.saveAllItems(t, items);
            t.setInteger("Waste", currentWaste); t.setInteger("Barrel", barrelTime); t.setInteger("Fission", fissionTime);
            t.setInteger("Cook", cookTime); t.setInteger("MaxCook", maxCookTime); t.setInteger("Facing", facing.getHorizontalIndex()); t.setFloat("Xp", storedXp);
            return t;
        }

        @Override
        public void readFromNBT(NBTTagCompound t) {
            super.readFromNBT(t);
            items.clear();
            ItemStackHelper.loadAllItems(t, items);
            currentWaste = t.getInteger("Waste"); barrelTime = t.getInteger("Barrel"); fissionTime = t.getInteger("Fission");
            cookTime = t.getInteger("Cook"); maxCookTime = t.getInteger("MaxCook"); facing = EnumFacing.getHorizontal(t.getInteger("Facing")); storedXp = t.getFloat("Xp");
        }

        @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
        @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 1, getUpdateTag()); }
        @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { readFromNBT(pkt.getNbtCompound()); }

        // --- inventory
        @Override public int getSizeInventory() { return 5; }
        @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
        @Override public ItemStack getStackInSlot(int i) { return items.get(i); }
        @Override public ItemStack decrStackSize(int i, int n) { return ItemStackHelper.getAndSplit(items, i, n); }
        @Override public ItemStack removeStackFromSlot(int i) { return ItemStackHelper.getAndRemove(items, i); }
        @Override public void setInventorySlotContents(int i, ItemStack s) { items.set(i, s); if (s.getCount() > getInventoryStackLimit()) s.setCount(getInventoryStackLimit()); markDirty(); }
        @Override public int getInventoryStackLimit() { return 64; }
        @Override public boolean isUsableByPlayer(EntityPlayer p) { return world.getTileEntity(pos) == this && p.getDistanceSq(pos.add(1, 1, 1)) <= 64; }
        @Override public void openInventory(EntityPlayer p) {}
        @Override public void closeInventory(EntityPlayer p) {}
        @Override public boolean isItemValidForSlot(int i, ItemStack s) {
            if (i == 1) return s.getItem() == Item.getItemFromBlock(ToxicBlocks.URANIUM_ROD);
            if (i == 2) return s.getItem() == Item.getItemFromBlock(ToxicBlocks.METAL_BARREL);
            return i == 0;
        }
        @Override public int getField(int id) { switch (id) { case 0: return currentWaste; case 1: return barrelTime; case 2: return fissionTime; case 3: return cookTime; default: return maxCookTime; } }
        @Override public void setField(int id, int v) { switch (id) { case 0: currentWaste = v; break; case 1: barrelTime = v; break; case 2: fissionTime = v; break; case 3: cookTime = v; break; default: maxCookTime = v; } }
        @Override public int getFieldCount() { return 5; }
        @Override public void clear() { items.clear(); }
        @Override public String getName() { return "tile.alexscaves.nuclear_furnace.name"; }
        @Override public boolean hasCustomName() { return false; }
        @Override public int[] getSlotsForFace(EnumFacing f) { return f == EnumFacing.UP ? new int[]{0} : f == EnumFacing.DOWN ? new int[]{3, 4} : new int[]{1, 2}; }
        @Override public boolean canInsertItem(int i, ItemStack s, EnumFacing f) { return isItemValidForSlot(i, s); }
        @Override public boolean canExtractItem(int i, ItemStack s, EnumFacing f) { return i == 3 || i == 4; }
    }

    // ================================================================== container
    public static class Menu extends Container {
        final Tile tile;
        private final int[] last = new int[5];

        public Menu(InventoryPlayer inv, Tile t) {
            this.tile = t;
            addSlotToContainer(new Slot(t, 0, 67, 17));
            addSlotToContainer(new Slot(t, 1, 67, 53) { @Override public boolean isItemValid(ItemStack s) { return t.isItemValidForSlot(1, s); } });
            addSlotToContainer(new Slot(t, 2, 37, 53) { @Override public boolean isItemValid(ItemStack s) { return t.isItemValidForSlot(2, s); } });
            addSlotToContainer(new Slot(t, 3, 127, 35) {
                @Override public boolean isItemValid(ItemStack s) { return false; }
                @Override public ItemStack onTake(EntityPlayer p, ItemStack s) { if (!p.world.isRemote) t.popXp(p); return super.onTake(p, s); }
            });
            addSlotToContainer(new Slot(t, 4, 37, 17) { @Override public boolean isItemValid(ItemStack s) { return false; } });
            for (int i = 0; i < 3; i++) for (int j = 0; j < 9; j++) addSlotToContainer(new Slot(inv, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
            for (int k = 0; k < 9; k++) addSlotToContainer(new Slot(inv, k, 8 + k * 18, 142));
        }

        @Override public boolean canInteractWith(EntityPlayer p) { return tile.isUsableByPlayer(p); }

        @Override
        public void detectAndSendChanges() {
            super.detectAndSendChanges();
            for (IContainerListener l : listeners) for (int i = 0; i < 5; i++) if (last[i] != tile.getField(i)) l.sendWindowProperty(this, i, tile.getField(i));
            for (int i = 0; i < 5; i++) last[i] = tile.getField(i);
        }

        @Override public void updateProgressBar(int id, int v) { tile.setField(id, v); }

        @Override
        public ItemStack transferStackInSlot(EntityPlayer p, int index) {
            Slot slot = inventorySlots.get(index);
            if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
            ItemStack s = slot.getStack(), copy = s.copy();
            if (index < 5) {
                if (!mergeItemStack(s, 5, 41, true)) return ItemStack.EMPTY;
            } else if (tile.isItemValidForSlot(1, s)) {
                if (!mergeItemStack(s, 1, 2, false)) return ItemStack.EMPTY;
            } else if (tile.isItemValidForSlot(2, s)) {
                if (!mergeItemStack(s, 2, 3, false)) return ItemStack.EMPTY;
            } else if (!FurnaceRecipes.instance().getSmeltingResult(s).isEmpty()) {
                if (!mergeItemStack(s, 0, 1, false)) return ItemStack.EMPTY;
            } else return ItemStack.EMPTY;
            if (s.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
            return copy;
        }
    }

    public static class Gui implements IGuiHandler {
        @Nullable @Override
        public Object getServerGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
            TileEntity te = w.getTileEntity(new BlockPos(x, y, z));
            return id == GUI_ID && te instanceof Tile ? new Menu(p.inventory, (Tile) te) : null;
        }
        @Nullable @Override
        public Object getClientGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
            TileEntity te = w.getTileEntity(new BlockPos(x, y, z));
            return id == GUI_ID && te instanceof Tile ? new com.pride.alexscaves.biome.toxic.client.NuclearFurnaceScreen(new Menu(p.inventory, (Tile) te)) : null;
        }
    }
}
