package com.pride.alexscaves.world.feature;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * The original's NBT structures converted to JSON by tools/convert_structures.py and placed at populate time:
 * caveman houses in Primordial Caves (feature rarity 1/6 per chunk, like placed_feature/caveman_house) and underground
 * cabins in ordinary caves (random_spread spacing 10 / separation 2 chunks, salt 99), with the cave biome's cabin loot.
 * Positions missing from a structure are structure voids (terrain kept); listed air carves the interior.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACStructures {
    private ACStructures() {}

    public static final class Structure {
        final int sx, sy, sz;
        final IBlockState[] palette;
        final int[][] blocks;
        final int[][] loot;
        Structure(int sx, int sy, int sz, IBlockState[] palette, int[][] blocks, int[][] loot) { this.sx = sx; this.sy = sy; this.sz = sz; this.palette = palette; this.blocks = blocks; this.loot = loot; }
    }

    private static final Map<String, Structure> CACHE = new HashMap<>();

    public static Structure get(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            try (InputStream in = AlexsCaves.class.getResourceAsStream("/assets/alexscaves/structures/" + n + ".json")) {
                JsonObject j = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonArray size = j.getAsJsonArray("size"), pal = j.getAsJsonArray("palette"), bl = j.getAsJsonArray("blocks"), lo = j.getAsJsonArray("loot");
                IBlockState[] palette = new IBlockState[pal.size()];
                for (int i = 0; i < pal.size(); i++) palette[i] = parse(pal.get(i).getAsString());
                int[][] blocks = new int[bl.size()][4];
                for (int i = 0; i < bl.size(); i++) { JsonArray a = bl.get(i).getAsJsonArray(); for (int k = 0; k < 4; k++) blocks[i][k] = a.get(k).getAsInt(); }
                int[][] loot = new int[lo.size()][3];
                for (int i = 0; i < lo.size(); i++) { JsonArray a = lo.get(i).getAsJsonArray(); for (int k = 0; k < 3; k++) loot[i][k] = a.get(k).getAsInt(); }
                return new Structure(size.get(0).getAsInt(), size.get(1).getAsInt(), size.get(2).getAsInt(), palette, blocks, loot);
            } catch (Exception e) {
                AlexsCaves.LOGGER.error("Could not load structure {}", n, e);
                return null;
            }
        });
    }

    /** "modid:block[prop=value,...]" -> state; unknown blocks become air, unknown properties are ignored. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static IBlockState parse(String s) {
        int b = s.indexOf('[');
        Block block = Block.getBlockFromName(b < 0 ? s : s.substring(0, b));
        if (block == null) return Blocks.AIR.getDefaultState();
        IBlockState st = block.getDefaultState();
        if (b >= 0) {
            for (String kv : s.substring(b + 1, s.length() - 1).split(",")) {
                String[] p = kv.split("=");
                IProperty prop = block.getBlockState().getProperty(p[0]);
                if (prop == null) continue;
                com.google.common.base.Optional v = prop.parseValue(p[1]);
                if (v.isPresent()) st = st.withProperty(prop, (Comparable) v.get());
            }
        }
        return st;
    }

    /** Places with the structure's (0,0,0) corner at origin after rotating around its footprint; returns false if missing. */
    public static boolean place(World w, BlockPos origin, Structure s, Rotation rot, ResourceLocation lootTable, Random r) {
        if (s == null) return false;
        for (int[] b : s.blocks) {
            BlockPos p = origin.add(rotate(b[0], b[2], s, rot)[0], b[1], rotate(b[0], b[2], s, rot)[1]);
            IBlockState st = s.palette[b[3]].withRotation(rot);
            if (w.getBlockState(p).getBlock() == Blocks.BEDROCK) continue;
            w.setBlockState(p, st, 2);
        }
        for (int[] l : s.loot) {
            int[] xz = rotate(l[0], l[2], s, rot);
            TileEntity te = w.getTileEntity(origin.add(xz[0], l[1], xz[1]));
            if (te instanceof TileEntityChest) ((TileEntityChest) te).setLootTable(lootTable, r.nextLong());
        }
        return true;
    }

    private static int[] rotate(int x, int z, Structure s, Rotation rot) {
        switch (rot) {
            case CLOCKWISE_90: return new int[]{s.sz - 1 - z, x};
            case CLOCKWISE_180: return new int[]{s.sx - 1 - x, s.sz - 1 - z};
            case COUNTERCLOCKWISE_90: return new int[]{z, s.sx - 1 - x};
            default: return new int[]{x, z};
        }
    }

    // ------------------------------------------------------------------ world generation
    @SubscribeEvent
    public static void populate(PopulateChunkEvent.Post e) {
        World w = e.getWorld();
        if (!CaveBiomeMap.dimensionAllowed(w.provider.getDimension())) return;
        int cx = e.getChunkX(), cz = e.getChunkZ();
        Random r = new Random(w.getSeed() ^ (cx * 341873128712L + cz * 132897987541L) ^ 0xCAB1L);
        int bx = (cx << 4) + 8, bz = (cz << 4) + 8;
        CaveBiomeMap.Sample sample = CaveBiomeMap.sampleColumn(w.getSeed(), bx + 8, bz + 8);
        if (sample != null && sample.biome == CaveBiome.PRIMORDIAL_CAVES && r.nextInt(6) == 0) cavemanHouse(w, r, bx, bz);
        if (isCabinChunk(w.getSeed(), cx, cz)) cabin(w, r, bx, bz, sample == null ? null : sample.biome);
    }

    /** random_spread spacing 10, separation 2, salt 99: one candidate chunk per 10x10 region. */
    static boolean isCabinChunk(long seed, int cx, int cz) {
        int rx = Math.floorDiv(cx, 10), rz = Math.floorDiv(cz, 10);
        Random r = new Random(rx * 341873128712L + rz * 132897987541L + seed + 99);
        return cx == rx * 10 + r.nextInt(8) && cz == rz * 10 + r.nextInt(8);
    }

    private static void cavemanHouse(World w, Random r, int bx, int bz) {
        BlockPos floor = ACDecorator.floor(w, r, bx, bz);
        if (floor == null || !ACDecorator.inBiome(w, floor, CaveBiome.PRIMORDIAL_CAVES)) return;
        Structure s = get("caveman_house_" + r.nextInt(7));
        if (s == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        boolean swap = rot == Rotation.CLOCKWISE_90 || rot == Rotation.COUNTERCLOCKWISE_90;
        int w2 = (swap ? s.sz : s.sx) / 2, d2 = (swap ? s.sx : s.sz) / 2;
        // layer 0 is the house floor: it replaces the ground block under the chosen spot
        place(w, floor.add(-w2, -1, -d2), s, rot, new ResourceLocation(AlexsCaves.MODID, "chests/caveman_house"), r);
    }

    private static void cabin(World w, Random r, int bx, int bz, CaveBiome biome) {
        int x = bx + r.nextInt(16), z = bz + r.nextInt(16);
        int surface = w.getHeight(x, z);
        if (surface < 30) return;
        // lowest cave floor from the bottom (UndergroundRuinsFeature scans up for solid-below-air)
        BlockPos at = null;
        for (int y = 8; y < Math.min(surface - 12, 50); y++) {
            BlockPos p = new BlockPos(x, y, z);
            if (w.getBlockState(p).getMaterial().isSolid() && w.isAirBlock(p.up()) && w.isAirBlock(p.up(2))) { at = p; break; }
        }
        if (at == null) at = new BlockPos(x, 14 + r.nextInt(20), z); // no cave here: the cabin carves its own room
        Structure s = get("underground_cabin_" + r.nextInt(7));
        if (s == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        String loot = biome == null ? "chests/underground_cabin" : "chests/underground_cabin_" + biome.id;
        place(w, at.add(-s.sx / 2, 0, -s.sz / 2), s, rot, new ResourceLocation(AlexsCaves.MODID, loot), r);
    }
}
