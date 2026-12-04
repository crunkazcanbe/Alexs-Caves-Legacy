package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.World;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

/**
 * The original's NBT structures (gingerbread houses, licowitch tower, soda bottles, lollipop tops, chocolate bars),
 * converted by tools/convert_nbt_candy.py. Placement is clipped to a box so a big structure is built piece by
 * piece as each chunk populates (no cascading chunk loads).
 */
public final class CandyTemplate {
    private static final Map<String, CandyTemplate> CACHE = new HashMap<>();
    public final int sx, sy, sz;
    private final IBlockState[] palette;
    private final int[] blocks; // x, y, z, state
    private final String[] markers;

    private CandyTemplate(NBTTagCompound t) {
        NBTTagList size = t.getTagList("size", 3);
        sx = size.getIntAt(0); sy = size.getIntAt(1); sz = size.getIntAt(2);
        NBTTagList pal = t.getTagList("palette", 10);
        palette = new IBlockState[pal.tagCount()];
        for (int i = 0; i < palette.length; i++) {
            IBlockState s = NBTUtil.readBlockState(pal.getCompoundTagAt(i));
            palette[i] = s == null ? Blocks.AIR.getDefaultState() : s;
        }
        NBTTagList bl = t.getTagList("blocks", 10);
        blocks = new int[bl.tagCount() * 4];
        markers = new String[bl.tagCount()];
        for (int i = 0; i < bl.tagCount(); i++) {
            NBTTagCompound b = bl.getCompoundTagAt(i);
            NBTTagList pos = b.getTagList("pos", 3);
            blocks[i * 4] = pos.getIntAt(0); blocks[i * 4 + 1] = pos.getIntAt(1); blocks[i * 4 + 2] = pos.getIntAt(2);
            blocks[i * 4 + 3] = b.getInteger("state");
            if (b.hasKey("marker")) markers[i] = b.getString("marker");
        }
    }

    public static CandyTemplate get(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            try (InputStream in = CandyTemplate.class.getResourceAsStream("/assets/" + AlexsCaves.MODID + "/structures/" + n + ".nbt")) {
                return new CandyTemplate(CompressedStreamTools.readCompressed(in));
            } catch (Exception e) {
                AlexsCaves.LOGGER.error("Missing structure {}", n, e);
                return null;
            }
        });
    }

    /** Footprint after rotation (x, z). */
    public int sizeX(Rotation r) { return r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90 ? sz : sx; }
    public int sizeZ(Rotation r) { return r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90 ? sx : sz; }

    /** Template-local -> world offset with rotation about the template's min corner (result stays inside [0,size)). */
    public BlockPos transform(int x, int y, int z, Rotation r) {
        switch (r) {
            case CLOCKWISE_90: return new BlockPos(sz - 1 - z, y, x);
            case CLOCKWISE_180: return new BlockPos(sx - 1 - x, y, sz - 1 - z);
            case COUNTERCLOCKWISE_90: return new BlockPos(z, y, sx - 1 - x);
            default: return new BlockPos(x, y, z);
        }
    }

    /**
     * Place with min corner at origin, rotated, only inside clip. remap may return null to skip a block; markers
     * get (metadata, worldPos). Air in the template is placed (carves the room) unless skipAir.
     */
    public void place(World w, BlockPos origin, Rotation rot, StructureBoundingBox clip, boolean skipAir, UnaryOperator<IBlockState> remap, BiConsumer<String, BlockPos> marker) {
        for (int i = 0; i < markers.length; i++) {
            BlockPos p = origin.add(transform(blocks[i * 4], blocks[i * 4 + 1], blocks[i * 4 + 2], rot));
            if (clip != null && !clip.isVecInside(p)) continue;
            if (markers[i] != null) continue;
            IBlockState s = palette[blocks[i * 4 + 3]];
            if (skipAir && s.getBlock() == Blocks.AIR) continue;
            if (remap != null) s = remap.apply(s);
            if (s == null) continue;
            w.setBlockState(p, s.withRotation(rot), 2);
        }
        if (marker != null) for (int i = 0; i < markers.length; i++) {
            if (markers[i] == null) continue;
            BlockPos p = origin.add(transform(blocks[i * 4], blocks[i * 4 + 1], blocks[i * 4 + 2], rot));
            if (clip == null || clip.isVecInside(p)) marker.accept(markers[i], p);
        }
    }

    public Iterable<BlockPos> footprint(BlockPos origin, Rotation rot) {
        return BlockPos.getAllInBox(origin, origin.add(sizeX(rot) - 1, 0, sizeZ(rot) - 1));
    }
}
