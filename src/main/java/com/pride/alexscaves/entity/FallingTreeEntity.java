package com.pride.alexscaves.entity;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

import java.util.ArrayList;
import java.util.List;

/**
 * FallingTreeBlockEntity: a tree pushed over by a Relicheirus. The blocks swing down around the trunk base
 * over one second, then break where they land (dropping their items).
 */
public class FallingTreeEntity extends Entity implements IEntityAdditionalSpawnData {
    public final List<IBlockState> states = new ArrayList<>();
    public final List<BlockPos> offsets = new ArrayList<>();
    public EnumFacing fallDir = EnumFacing.NORTH;
    public float fall, prevFall;

    public FallingTreeEntity(World w) { super(w); setSize(1F, 1F); noClip = true; }

    public FallingTreeEntity(World w, BlockPos base, EnumFacing dir, List<BlockPos> blocks) {
        this(w);
        setPosition(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        fallDir = dir;
        for (BlockPos p : blocks) { states.add(w.getBlockState(p)); offsets.add(p.subtract(base)); }
    }

    @Override protected void entityInit() {}

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevFall = fall;
        // accelerate like a real topple
        fall = Math.min(1F, fall + 0.01F + fall * 0.09F);
        if (fall >= 1F && prevFall >= 1F) {
            if (!world.isRemote) land();
            setDead();
        }
    }

    /** Rotated landing position of a block: the trunk's up axis becomes the fall direction. */
    public BlockPos landPos(BlockPos off) {
        int up = off.getY();
        int side = fallDir.rotateY().getFrontOffsetX() * off.getX() + fallDir.rotateY().getFrontOffsetZ() * off.getZ();
        int along = fallDir.getFrontOffsetX() * off.getX() + fallDir.getFrontOffsetZ() * off.getZ();
        EnumFacing r = fallDir.rotateY();
        return new BlockPos(posX, posY, posZ).add(fallDir.getFrontOffsetX() * up + r.getFrontOffsetX() * side, along, fallDir.getFrontOffsetZ() * up + r.getFrontOffsetZ() * side);
    }

    private void land() {
        for (int i = 0; i < states.size(); i++) {
            if (offsets.get(i).equals(BlockPos.ORIGIN)) continue;
            BlockPos p = landPos(offsets.get(i));
            while (world.isAirBlock(p) && p.getY() > 1) p = p.down();
            p = p.up();
            IBlockState st = states.get(i);
            NonNullList<net.minecraft.item.ItemStack> drops = NonNullList.create();
            try { st.getBlock().getDrops(drops, world, p, st, 0); } catch (RuntimeException ignored) {}
            for (net.minecraft.item.ItemStack s : drops) Block.spawnAsEntity(world, p, s);
            if (i % 6 == 0) world.playEvent(2001, p, Block.getStateId(st));
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound t) {
        fallDir = EnumFacing.getHorizontal(t.getInteger("Dir"));
        fall = t.getFloat("Fall");
        NBTTagList l = t.getTagList("Blocks", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < l.tagCount(); i++) {
            NBTTagCompound c = l.getCompoundTagAt(i);
            states.add(Block.getStateById(c.getInteger("S")));
            offsets.add(BlockPos.fromLong(c.getLong("P")));
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound t) {
        t.setInteger("Dir", fallDir.getHorizontalIndex());
        t.setFloat("Fall", fall);
        NBTTagList l = new NBTTagList();
        for (int i = 0; i < states.size(); i++) {
            NBTTagCompound c = new NBTTagCompound();
            c.setInteger("S", Block.getStateId(states.get(i)));
            c.setLong("P", offsets.get(i).toLong());
            l.appendTag(c);
        }
        t.setTag("Blocks", l);
    }

    @Override
    public void writeSpawnData(ByteBuf b) {
        b.writeByte(fallDir.getHorizontalIndex());
        b.writeShort(states.size());
        for (int i = 0; i < states.size(); i++) { b.writeInt(Block.getStateId(states.get(i))); b.writeLong(offsets.get(i).toLong()); }
    }

    @Override
    public void readSpawnData(ByteBuf b) {
        fallDir = EnumFacing.getHorizontal(b.readByte());
        int n = b.readShort();
        for (int i = 0; i < n; i++) { states.add(Block.getStateById(b.readInt())); offsets.add(BlockPos.fromLong(b.readLong())); }
    }

    @Override public boolean isInRangeToRenderDist(double d) { return d < 128 * 128; }

    /** The original registry id (falling_tree_block); falling_tree stays registered for old saves. */
    public static class TreeBlock extends FallingTreeEntity {
        public TreeBlock(World w) { super(w); }
        public TreeBlock(World w, BlockPos base, EnumFacing dir, List<BlockPos> blocks) { super(w, base, dir, blocks); }
    }
}
