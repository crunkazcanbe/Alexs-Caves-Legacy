package com.pride.alexscaves.biome.abyssal;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads the original 1.20 structure .nbt files (data/alexscaves/structures) and places them in 1.12: block names
 * and properties are mapped onto this port's blocks (and the closest 1.12 vanilla blocks), unknown blocks are
 * skipped. Air inside an underwater structure becomes water.
 */
public final class NbtStructure {
    private static final Map<String, NbtStructure> CACHE = new HashMap<>();
    public final int sx, sy, sz;
    private final IBlockState[] palette;
    private final int[][] blocks; // x, y, z, paletteIndex

    private NbtStructure(int sx, int sy, int sz, IBlockState[] palette, int[][] blocks) {
        this.sx = sx; this.sy = sy; this.sz = sz; this.palette = palette; this.blocks = blocks;
    }

    @Nullable
    public static synchronized NbtStructure get(String name) {
        if (CACHE.containsKey(name)) return CACHE.get(name);
        NbtStructure s = null;
        try (InputStream in = NbtStructure.class.getResourceAsStream("/data/alexscaves/structures/" + name + ".nbt")) {
            if (in != null) s = read(CompressedStreamTools.readCompressed(in));
        } catch (Exception e) {
            com.pride.alexscaves.AlexsCaves.LOGGER.warn("Could not read structure {}", name, e);
        }
        CACHE.put(name, s);
        return s;
    }

    private static NbtStructure read(NBTTagCompound t) {
        NBTTagList size = t.getTagList("size", 3);
        NBTTagList pal = t.getTagList("palette", 10);
        IBlockState[] palette = new IBlockState[pal.tagCount()];
        for (int i = 0; i < pal.tagCount(); i++) palette[i] = map(pal.getCompoundTagAt(i));
        NBTTagList bl = t.getTagList("blocks", 10);
        int[][] blocks = new int[bl.tagCount()][];
        for (int i = 0; i < bl.tagCount(); i++) {
            NBTTagCompound b = bl.getCompoundTagAt(i);
            NBTTagList pos = b.getTagList("pos", 3);
            blocks[i] = new int[]{pos.getIntAt(0), pos.getIntAt(1), pos.getIntAt(2), b.getInteger("state")};
        }
        return new NbtStructure(size.getIntAt(0), size.getIntAt(1), size.getIntAt(2), palette, blocks);
    }

    private static final Map<String, String> RENAME = new HashMap<>();
    static {
        RENAME.put("minecraft:dark_prismarine_stairs", "alexscaves:abyssmarine_brick_stairs");
        RENAME.put("minecraft:prismarine_stairs", "alexscaves:abyssmarine_stairs");
        RENAME.put("alexscaves:abyssmarine_wall", "alexscaves:abyssmarine_pillar");
        RENAME.put("alexscaves:abyssmarine_brick_wall", "alexscaves:abyssmarine_pillar");
        RENAME.put("alexscaves:smooth_bone_wall", "alexscaves:thin_bone");
        RENAME.put("minecraft:wet_sponge", "minecraft:sponge");
        RENAME.put("minecraft:chain", "minecraft:iron_bars");
    }

    /** null = leave whatever is there (unknown / coral etc.). */
    @Nullable
    private static IBlockState map(NBTTagCompound p) {
        String name = p.getString("Name");
        if (name.equals("minecraft:air") || name.equals("minecraft:cave_air")) return Blocks.AIR.getDefaultState();
        if (name.equals("minecraft:water")) return Blocks.WATER.getDefaultState();
        if (name.equals("minecraft:structure_void") || name.contains("coral") || name.equals("minecraft:structure_block") || name.equals("minecraft:jigsaw")) return null;
        if (name.equals("minecraft:dark_prismarine")) return Blocks.PRISMARINE.getStateFromMeta(2);
        if (name.equals("minecraft:prismarine_bricks")) return Blocks.PRISMARINE.getStateFromMeta(1);
        name = RENAME.getOrDefault(name, name);
        Block b = Block.REGISTRY.getObject(new ResourceLocation(name));
        if (b == Blocks.AIR) return null;
        IBlockState s = b.getDefaultState();
        if (name.equals("minecraft:sponge")) return Blocks.SPONGE.getStateFromMeta(1);
        NBTTagCompound props = p.getCompoundTag("Properties");
        for (String k : props.getKeySet()) {
            IProperty<?> prop = b.getBlockState().getProperty(k);
            if (prop != null) s = with(s, prop, props.getString(k));
        }
        return s;
    }

    private static <T extends Comparable<T>> IBlockState with(IBlockState s, IProperty<T> prop, String value) {
        return prop.parseValue(value).transform(v -> s.withProperty(prop, v)).or(s);
    }

    /** Places with the structure's min corner at {@code origin}; air becomes water when {@code underwater}. */
    public void place(World w, BlockPos origin, Rotation rot, boolean underwater) {
        for (int[] b : blocks) {
            IBlockState s = palette[b[3]];
            if (s == null) continue;
            BlockPos local = rotate(b[0], b[1], b[2], rot);
            BlockPos at = origin.add(local);
            if (at.getY() < 2 || at.getY() > 250 || w.getBlockState(at).getBlockHardness(w, at) < 0) continue;
            if (s.getBlock() == Blocks.AIR) { if (underwater) w.setBlockState(at, Blocks.WATER.getDefaultState(), 2); continue; }
            w.setBlockState(at, s.withRotation(rot).withMirror(Mirror.NONE), 2);
        }
    }

    private BlockPos rotate(int x, int y, int z, Rotation r) {
        switch (r) {
            case CLOCKWISE_90: return new BlockPos(sz - 1 - z, y, x);
            case CLOCKWISE_180: return new BlockPos(sx - 1 - x, y, sz - 1 - z);
            case COUNTERCLOCKWISE_90: return new BlockPos(z, y, sx - 1 - x);
            default: return new BlockPos(x, y, z);
        }
    }
}
