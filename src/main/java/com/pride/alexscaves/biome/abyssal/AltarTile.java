package com.pride.alexscaves.biome.abyssal;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Abyssal altar: holds one item. A pearl left here is fetched by nearby Deep Ones, who leave a gift in its
 * place and light the altar (and the connected abyssmarine bricks) up.
 */
public class AltarTile extends TileEntity implements ITickable {
    private static final Map<World, Set<BlockPos>> LOADED = new WeakHashMap<>();

    public ItemStack item = ItemStack.EMPTY;
    @Nullable public UUID placer;
    /** Client display: slide-in animation 5..0 and item angle. */
    public float slide, prevSlide;
    public float itemAngle;

    static Set<BlockPos> loaded(World w) { return LOADED.computeIfAbsent(w, k -> Collections.synchronizedSet(new HashSet<>())); }

    @Override public void onLoad() { if (!world.isRemote) loaded(world).add(pos); }
    @Override public void invalidate() { super.invalidate(); if (world != null) loaded(world).remove(pos); }
    @Override public void onChunkUnload() { if (world != null) loaded(world).remove(pos); }

    public boolean isPearl() { return item.getItem() == AbyssalItems.PEARL; }

    public static boolean hasPearl(World w, BlockPos p) {
        TileEntity te = w.getTileEntity(p);
        return te instanceof AltarTile && ((AltarTile) te).isPearl() && !w.getBlockState(p).getValue(AbyssalBlocks.ACTIVE);
    }

    @Nullable
    public static BlockPos nearestWithPearl(World w, BlockPos from, int range) {
        BlockPos best = null;
        double bd = range * range;
        synchronized (loaded(w)) {
            for (BlockPos p : loaded(w)) {
                double d = p.distanceSq(from);
                if (d < bd && hasPearl(w, p)) { bd = d; best = p; }
            }
        }
        return best;
    }

    public void playerUse(EntityPlayer p) {
        ItemStack held = p.getHeldItemMainhand();
        if (item.isEmpty()) {
            if (held.isEmpty()) return;
            item = held.splitStack(1);
            if (p.capabilities.isCreativeMode) held.grow(1);
            placer = p.getUniqueID();
        } else {
            if (!p.inventory.addItemStackToInventory(item)) p.dropItem(item, false);
            item = ItemStack.EMPTY;
            placer = null;
            setActive(false);
        }
        itemAngle = (p.rotationYaw + 180F) % 360F;
        sync();
    }

    /** A Deep One takes the pearl (altar goes dark). */
    public ItemStack deepOneTake() {
        ItemStack s = item;
        item = ItemStack.EMPTY;
        setActive(false);
        sync();
        return s;
    }

    /** A Deep One leaves its gift and the altar lights up. */
    public void deepOneGive(ItemStack gift) {
        item = gift;
        setActive(true);
        world.playSound(null, pos, com.pride.alexscaves.registry.ACSounds.get("abyssmarine_glow_on"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
        sync();
    }

    private void setActive(boolean on) {
        IBlockState s = world.getBlockState(pos);
        if (s.getBlock() != AbyssalBlocks.ABYSSAL_ALTAR || s.getValue(AbyssalBlocks.ACTIVE) == on) return;
        world.setBlockState(pos, s.withProperty(AbyssalBlocks.ACTIVE, on), 3);
        AbyssalBlocks.spreadGlow(world, pos, on);
        if (!on) world.playSound(null, pos, com.pride.alexscaves.registry.ACSounds.get("abyssmarine_glow_off"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
    }

    private void sync() {
        markDirty();
        IBlockState s = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, s, s, 3);
    }

    @Override
    public void update() {
        if (world.isRemote) { prevSlide = slide; if (slide > 0) slide--; }
    }

    @Override public boolean shouldRefresh(World w, BlockPos p, IBlockState o, IBlockState n) { return o.getBlock() != n.getBlock(); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound t) {
        super.writeToNBT(t);
        t.setTag("Item", item.writeToNBT(new NBTTagCompound()));
        if (placer != null) t.setUniqueId("Placer", placer);
        t.setFloat("Angle", itemAngle);
        return t;
    }

    @Override
    public void readFromNBT(NBTTagCompound t) {
        super.readFromNBT(t);
        ItemStack before = item;
        item = new ItemStack(t.getCompoundTag("Item"));
        placer = t.hasUniqueId("Placer") ? t.getUniqueId("Placer") : null;
        itemAngle = t.getFloat("Angle");
        if (world != null && world.isRemote && !ItemStack.areItemStacksEqual(before, item)) { slide = prevSlide = 5; }
    }

    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { readFromNBT(pkt.getNbtCompound()); }
    @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos, pos.add(1, 2, 1)); }
}
