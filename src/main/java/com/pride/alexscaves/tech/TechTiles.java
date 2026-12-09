package com.pride.alexscaves.tech;

import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.UUID;

/** Tile entities of the tech blocks (HologramProjectorBlockEntity, QuarryBlockEntity, SirenLightBlockEntity). */
public final class TechTiles {
    private TechTiles() {}

    abstract static class Synced extends TileEntity {
        @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
        @Nullable @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
        @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { readFromNBT(pkt.getNbtCompound()); }
        void sync() { markDirty(); if (world != null) { IBlockState s = world.getBlockState(pos); world.notifyBlockUpdate(pos, s, s, 3); } }
        @Override public boolean shouldRefresh(World w, BlockPos p, IBlockState o, IBlockState n) { return o.getBlock() != n.getBlock(); }
    }

    // ------------------------------------------------------------------ hologram projector
    public static class Projector extends Synced implements ITickable {
        public int tickCount;
        public NBTTagCompound entityTag;
        private Entity display;
        private String displayKey, prevKey;
        private float switchProgress, prevSwitchProgress, rotation, prevRotation;

        public void setEntity(NBTTagCompound tag, float playerRot) { entityTag = tag; rotation = playerRot; display = null; sync(); }
        public boolean isPlayer() { return entityTag != null && "minecraft:player".equals(entityTag.getString("id")); }
        @Nullable public UUID playerUUID() { return isPlayer() && entityTag.hasUniqueId("UUID") ? entityTag.getUniqueId("UUID") : null; }
        public String playerName() { return entityTag == null ? "" : entityTag.getString("Name"); }

        @Override public void update() {
            tickCount++;
            prevSwitchProgress = switchProgress; prevRotation = rotation;
            String key = entityTag == null ? null : entityTag.toString();
            if (key != null && !key.equals(prevKey)) {
                if (switchProgress < 10F) switchProgress++;
                else prevKey = key;
            }
            int signal = world.isBlockIndirectlyGettingPowered(pos);
            if (signal > 0) rotation += signal;
        }

        @SideOnly(Side.CLIENT) @Nullable
        public Entity getDisplayEntity() {
            if (entityTag == null || isPlayer()) return null;
            String key = entityTag.toString();
            if (display == null || !key.equals(displayKey)) {
                displayKey = key;
                try { display = EntityList.createEntityFromNBT(entityTag, world); } catch (Exception e) { display = null; }
            }
            return display;
        }
        public float switchAmount(float pt) { return (prevSwitchProgress + (switchProgress - prevSwitchProgress) * pt) * 0.1F; }
        public float rotation(float pt) { return prevRotation + (rotation - prevRotation) * pt; }

        @Override public void readFromNBT(NBTTagCompound t) {
            super.readFromNBT(t);
            entityTag = t.hasKey("EntityTag") ? t.getCompoundTag("EntityTag") : null;
            rotation = t.getFloat("Rotation");
        }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound t) {
            super.writeToNBT(t);
            if (entityTag != null) t.setTag("EntityTag", entityTag);
            t.setFloat("Rotation", rotation);
            return t;
        }
        @SideOnly(Side.CLIENT) @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos).grow(3, 4, 3).offset(0, 3, 0); }
        @SideOnly(Side.CLIENT) @Override public double getMaxRenderDistanceSquared() { return 128 * 128; }
    }

    // ------------------------------------------------------------------ quarry
    public static class QuarryTile extends Synced implements ITickable {
        private static final int FURTHEST = 20;
        public BlockPos bl, br, tl, tr;
        public boolean hasArea;
        public AxisAlignedBB miningBox;
        public int spinFor;
        private int checkTimer;
        private float rotation, prevRotation;
        private QuarrySmasherEntity smasher;

        @Override public void update() {
            prevRotation = rotation;
            IBlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof TechBlocks.Quarry)) return;
            if (checkTimer-- < 0) {
                checkTimer = 20 + world.rand.nextInt(20);
                if (searchTorches(state.getValue(TechBlocks.Quarry.FACING))) {
                    hasArea = true;
                    miningBox = new AxisAlignedBB(bl, br).union(new AxisAlignedBB(tl, tr));
                    if (!world.isRemote && smasher == null) {
                        QuarrySmasherEntity closest = null;
                        for (QuarrySmasherEntity q : world.getEntitiesWithinAABB(QuarrySmasherEntity.class, miningBox.grow(0, 100, 0))) {
                            if (closest == null || q.getDistanceSq(pos) < closest.getDistanceSq(pos)) closest = q;
                        }
                        smasher = closest;
                    }
                } else hasArea = false;
            }
            if (world.isRemote) {
                if (hasArea) {
                    lightning(bl, br); lightning(bl, tl); lightning(br, tr); lightning(tl, tr);
                }
            } else if (smasher != null) {
                smasher.setQuarryPos(pos);
                if (smasher.isDead) smasher = null;
                else if (hasArea && findMinable(pos.getY() + 3) != null) smasher.setInactive(false);
                else { smasher.setInactive(true); smasher = null; }
            }
            if (spinFor > 0) { spinFor--; rotation += Math.min(10, spinFor) * 0.1F; }
        }

        private boolean searchTorches(EnumFacing facing) {
            BlockPos behind = pos.offset(facing.getOpposite());
            EnumFacing left = facing.getOpposite().rotateYCCW(), right = facing.getOpposite().rotateY();
            bl = walk(behind, left, 0); if (bl == null) return false;
            br = walk(behind.offset(right), right, 0); if (br == null) return false;
            tl = walk(bl.offset(facing.getOpposite()), facing.getOpposite(), 0); if (tl == null) return false;
            tr = walk(br.offset(facing.getOpposite()), facing.getOpposite(), 0); if (tr == null) return false;
            return straight(tr, tl) && straight(tr, br) && straight(tl, bl) && straight(br, bl);
        }
        private static boolean straight(BlockPos a, BlockPos b) { return a.getX() == b.getX() || a.getZ() == b.getZ(); }
        private BlockPos walk(BlockPos start, EnumFacing dir, int unused) {
            BlockPos p = start;
            int dist = 0;
            while (dist < FURTHEST && !isMinable(world, p) && world.isBlockLoaded(p)) { p = p.offset(dir); dist++; }
            return world.getBlockState(p).getBlock() == ACBlocks.MAGNETIC_LIGHT ? p : null;
        }

        private void lightning(BlockPos a, BlockPos b) {
            if (a == null || b == null || world.rand.nextInt(4) != 0) return;
            boolean flip = world.rand.nextBoolean();
            BlockPos f = flip ? a : b, t = flip ? b : a;
            TechContent.FX.quarryBorder(f.getX() + 0.5, f.getY() + 0.4, f.getZ() + 0.5, t.getX() + 0.5, t.getY() + 0.4, t.getZ() + 0.5);
        }

        @Nullable public BlockPos findMinable(double yStart) {
            if (miningBox == null) return null;
            BlockPos highest = null;
            for (int x = (int) (miningBox.minX + 1); x < (int) miningBox.maxX; x++) {
                for (int z = (int) (miningBox.minZ + 1); z < (int) miningBox.maxZ; z++) {
                    BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, (int) yStart, z);
                    while (m.getY() > 1 && !isMinable(world, m)) m.move(EnumFacing.DOWN);
                    if (isMinable(world, m) && (highest == null || highest.getY() < m.getY())) highest = m.toImmutable();
                }
            }
            return highest;
        }

        public static boolean isMinable(World w, BlockPos p) {
            IBlockState s = w.getBlockState(p);
            return !w.isAirBlock(p) && !s.getMaterial().isReplaceable() && !s.getMaterial().isLiquid() && s.getBlockHardness(w, p) >= 0 && !TechBlocks.unmovable(w, p, s);
        }

        public float grindRotation(float pt) { return prevRotation + (rotation - prevRotation) * pt; }
        @SideOnly(Side.CLIENT) @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos).grow(1); }
    }

    // ------------------------------------------------------------------ siren light
    public static class Siren extends Synced implements ITickable {
        private float onProgress, prevOnProgress, sirenRotation, prevSirenRotation;
        private int color = -1;
        private boolean init;

        @Override public void update() {
            IBlockState s = world.getBlockState(pos);
            if (!(s.getBlock() instanceof TechBlocks.SirenLight)) return;
            boolean powered = s.getValue(TechBlocks.SirenLight.POWERED);
            if (!init) { init = true; if (powered) prevOnProgress = onProgress = 10F; }
            prevOnProgress = onProgress; prevSirenRotation = sirenRotation;
            if (powered && onProgress < 10F) onProgress++;
            else if (!powered && onProgress > 0F) onProgress--;
            if (powered) sirenRotation += onProgress * 2F + 0.25F;
        }
        public boolean setColor(int c) { if (color == c) return false; color = c; sync(); return true; }
        public int getColor() { return color < 0 ? 0x00FF00 : color; }
        public float onProgress(float pt) { return (prevOnProgress + (onProgress - prevOnProgress) * pt) * 0.1F; }
        public float sirenRotation(float pt) { return prevSirenRotation + (sirenRotation - prevSirenRotation) * pt; }
        @Override public void readFromNBT(NBTTagCompound t) { super.readFromNBT(t); color = t.hasKey("Color") ? t.getInteger("Color") : -1; }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound t) { super.writeToNBT(t); t.setInteger("Color", color); return t; }
        @SideOnly(Side.CLIENT) @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos).grow(3); }
        @SideOnly(Side.CLIENT) @Override public double getMaxRenderDistanceSquared() { return 128 * 128; }
    }
}
