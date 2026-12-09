package com.pride.alexscaves.tech;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * AbstractMovingBlockEntity: a set of block states (offsets from the entity's block) flying as one entity, synced as NBT.
 * MovingMetal (magnets) re-places itself once it stops being pushed; Crushed (sauropod stomps) falls, crumbles and drops.
 */
public abstract class MovingBlocksEntity extends Entity {
    private static final DataParameter<NBTTagCompound> DATA = EntityDataManager.createKey(MovingBlocksEntity.class, DataSerializers.COMPOUND_TAG);
    public final List<IBlockState> states = new ArrayList<>();
    public final List<BlockPos> offsets = new ArrayList<>();
    public final List<NBTTagCompound> tiles = new ArrayList<>();
    protected int placementCooldown = 40;
    private int minOx, minOy, minOz;

    public MovingBlocksEntity(World w) { super(w); setSize(0.99F, 0.99F); }

    @Override protected void entityInit() { dataManager.register(DATA, new NBTTagCompound()); }

    public void setBlocks(World w, BlockPos origin, List<BlockPos> blocks) {
        NBTTagList list = new NBTTagList();
        for (BlockPos p : blocks) {
            NBTTagCompound t = new NBTTagCompound();
            t.setTag("State", NBTUtil.writeBlockState(new NBTTagCompound(), w.getBlockState(p)));
            BlockPos o = p.subtract(origin);
            t.setInteger("X", o.getX()); t.setInteger("Y", o.getY()); t.setInteger("Z", o.getZ());
            TileEntity te = w.getTileEntity(p);
            if (te != null) t.setTag("Tile", te.writeToNBT(new NBTTagCompound()));
            list.appendTag(t);
        }
        NBTTagCompound all = new NBTTagCompound();
        all.setTag("BlockData", list);
        dataManager.set(DATA, all);
        rebuild(all);
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) { super.notifyDataManagerChange(key); if (DATA.equals(key)) rebuild(dataManager.get(DATA)); }

    private void rebuild(NBTTagCompound all) {
        states.clear(); offsets.clear(); tiles.clear();
        NBTTagList list = all.getTagList("BlockData", 10);
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound t = list.getCompoundTagAt(i);
            states.add(NBTUtil.readBlockState(t.getCompoundTag("State")));
            BlockPos o = new BlockPos(t.getInteger("X"), t.getInteger("Y"), t.getInteger("Z"));
            offsets.add(o);
            tiles.add(t.hasKey("Tile") ? t.getCompoundTag("Tile") : null);
            minX = Math.min(minX, o.getX()); minY = Math.min(minY, o.getY()); minZ = Math.min(minZ, o.getZ());
            maxX = Math.max(maxX, o.getX()); maxY = Math.max(maxY, o.getY()); maxZ = Math.max(maxZ, o.getZ());
        }
        minOx = minX; minOy = minY; minOz = minZ;
        setPosition(posX, posY, posZ);
    }

    @Override public void setPosition(double x, double y, double z) {
        if (states == null || states.isEmpty()) { super.setPosition(x, y, z); return; }
        posX = x; posY = y; posZ = z;
        int maxX = 0, maxY = 0, maxZ = 0;
        for (BlockPos o : offsets) { maxX = Math.max(maxX, o.getX()); maxY = Math.max(maxY, o.getY()); maxZ = Math.max(maxZ, o.getZ()); }
        setEntityBoundingBox(new AxisAlignedBB(x - 0.5 + minOx, y - 0.5 + minOy, z - 0.5 + minOz, x + 0.5 + maxX, y + 0.5 + maxY, z + 0.5 + maxZ));
    }

    /** Entity position = centre of the origin block, not the centre of the (multi-block) box. */
    @Override public void resetPositionToBB() {
        if (states == null || states.isEmpty()) { super.resetPositionToBB(); return; }
        AxisAlignedBB b = getEntityBoundingBox();
        posX = b.minX + 0.5 - minOx; posY = b.minY + 0.5 - minOy; posZ = b.minZ + 0.5 - minOz;
    }

    public void setPlacementCooldown(int c) { placementCooldown = c; }
    public boolean canBePlaced() { return true; }
    public abstract boolean movesEntities();

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (movesEntities() && (motionX != 0 || motionY != 0 || motionZ != 0)) {
            for (Entity e : world.getEntitiesWithinAABBExcludingEntity(this, getEntityBoundingBox().grow(0, 0.01, 0))) {
                if (e.noClip || e instanceof MovingBlocksEntity) continue;
                e.move(MoverType.SHULKER, motionX, motionY, motionZ);
                if (motionY >= 0) e.motionY += 0.08;
            }
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        if (!world.isRemote && canBePlaced()) {
            if (placementCooldown > 0) placementCooldown--;
            else {
                BlockPos pos = new BlockPos(posX, posY, posZ);
                boolean clear = true;
                for (BlockPos o : offsets) {
                    BlockPos set = pos.add(o);
                    IBlockState at = world.getBlockState(set);
                    if (world.isAirBlock(set)) continue;
                    if (at.getMaterial().isReplaceable()) { world.destroyBlock(set, true); continue; }
                    clear = false;
                }
                if (clear) {
                    for (int i = 0; i < states.size(); i++) {
                        BlockPos set = pos.add(offsets.get(i));
                        world.setBlockState(set, states.get(i), 3);
                        NBTTagCompound tag = tiles.get(i);
                        TileEntity te = tag == null ? null : world.getTileEntity(set);
                        if (te != null) {
                            NBTTagCompound copy = tag.copy();
                            copy.setInteger("x", set.getX()); copy.setInteger("y", set.getY()); copy.setInteger("z", set.getZ());
                            try { te.readFromNBT(copy); } catch (Exception ignored) {}
                            te.markDirty();
                        }
                    }
                    setDead();
                } else placementCooldown = 5 + rand.nextInt(10);
            }
        }
        motionX *= 0.98; motionY *= 0.98; motionZ *= 0.98;
    }

    protected void dropAt(BlockPos p, IBlockState s) {
        if (world.isRemote) return;
        Block b = s.getBlock();
        b.dropBlockAsItem(world, p, s, 0);
    }

    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public AxisAlignedBB getCollisionBoundingBox() { return movesEntities() ? getEntityBoundingBox() : null; }
    @Override public boolean canBePushed() { return false; }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 128 * 128; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) { if (t.hasKey("BlockDataContainer")) { dataManager.set(DATA, t.getCompoundTag("BlockDataContainer")); rebuild(t.getCompoundTag("BlockDataContainer")); } }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { t.setTag("BlockDataContainer", dataManager.get(DATA)); }

    /** Magnet-carried blocks: solid to stand on, carries what stands on it. */
    public static class MovingMetal extends MovingBlocksEntity {
        public MovingMetal(World w) { super(w); }
        @Override public boolean movesEntities() { return true; }
    }

    /** Blocks smashed loose by a sauropod stomp: drop, crumble (crush progress) and break into their drops. */
    public static class Crushed extends MovingBlocksEntity {
        public float crush, prevCrush, dropChance = 1F;
        private boolean dropped;
        public Crushed(World w) { super(w); }
        @Override public boolean movesEntities() { return false; }
        @Override public boolean canBePlaced() { return false; }
        @Override public void onUpdate() {
            super.onUpdate();
            prevCrush = crush;
            if (crush >= 1F) {
                if (!world.isRemote && !dropped) {
                    BlockPos pos = new BlockPos(posX, getEntityBoundingBox().maxY, posZ);
                    for (int i = 0; i < states.size(); i++) {
                        if (rand.nextFloat() >= dropChance) continue;
                        BlockPos at = pos.add(offsets.get(i));
                        while (world.isAirBlock(at) && at.getY() > 0) at = at.down();
                        dropAt(at.up(), states.get(i));
                    }
                    dropped = true;
                }
                setDead();
            }
            if (onGround) crush = Math.min(crush + 0.334F, 1F);
            else motionY -= 1F;
        }
        @Override protected void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); crush = t.getFloat("CrushProgress"); }
        @Override protected void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setFloat("CrushProgress", crush); }
    }
}
