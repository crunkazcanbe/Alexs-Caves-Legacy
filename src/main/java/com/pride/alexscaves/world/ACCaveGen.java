package com.pride.alexscaves.world;

import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;

import java.util.Random;

/**
 * Wraps the dimension's cave generator: after the normal caves, any column inside an Alex's Caves cave biome
 * gets its stone swapped for the biome's rock (limestone / galena, like ACSurfaceRules) and is carved with the
 * biome's cavern shape (DinoBowl lens caverns for Primordial, Ferrocave noisy pillars for Magnetic).
 * Runs inside chunk generation on the ChunkPrimer, so it never touches neighbour chunks (no cascading lag).
 */
public class ACCaveGen extends MapGenBase {
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private final MapGenBase parent;

    public ACCaveGen(MapGenBase parent) { this.parent = parent; }

    @Override
    public void generate(World world, int chunkX, int chunkZ, ChunkPrimer primer) {
        if (parent != null) parent.generate(world, chunkX, chunkZ, primer);
        if (!CaveBiomeMap.dimensionAllowed(world.provider.getDimension())) return;
        long seed = world.getSeed();
        int bx = chunkX << 4, bz = chunkZ << 4;
        CaveBiomeMap.Sample[] samples = new CaveBiomeMap.Sample[256];
        boolean any = false;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            CaveBiomeMap.Sample s = CaveBiomeMap.sampleColumn(seed, bx + x, bz + z);
            samples[x * 16 + z] = s;
            any |= s != null;
        }
        if (!any) return;
        Random rand = new Random(seed ^ (chunkX * 341873128712L + chunkZ * 132897987541L));
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                CaveBiomeMap.Sample s = samples[x * 16 + z];
                if (s == null) continue;
                int wx = bx + x, wz = bz + z;
                int surface = 0;
                for (int y = 255; y > 0; y--) { Material m = primer.getBlockState(x, y, z).getMaterial(); if (m != Material.AIR && !m.isLiquid()) { surface = y; break; } }
                int top = Math.min(ACConfig.caveBiomeTopY, surface - 8);
                if (top < 16) continue;
                // ragged border: fade the biome rock out over the outer 6% of the cell
                float borderNoise = (ACMath.sampleNoise2D(wx, wz, 12F) + 1F) * 0.03F;
                if (s.edge < borderNoise) continue;
                switch (s.biome) {
                    case PRIMORDIAL_CAVES: primordialColumn(primer, x, z, wx, wz, top, s, rand); break;
                    case MAGNETIC_CAVES: magneticColumn(world, primer, x, z, wx, wz, top, s, seed); break;
                    default: com.pride.alexscaves.biome.BiomeModules.column(s.biome, world, primer, x, z, wx, wz, top, s, rand); break;
                }
            }
        }
    }

    public static boolean isStoneLike(IBlockState st) {
        Block b = st.getBlock();
        return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRAVEL || b == Blocks.COAL_ORE || b == Blocks.SANDSTONE
                || b == Blocks.CLAY || b == Blocks.MONSTER_EGG || (st.getMaterial() == Material.ROCK && b != Blocks.BEDROCK && b != Blocks.IRON_ORE
                && b != Blocks.GOLD_ORE && b != Blocks.DIAMOND_ORE && b != Blocks.LAPIS_ORE && b != Blocks.REDSTONE_ORE && b != Blocks.EMERALD_ORE && b != Blocks.MOSSY_COBBLESTONE && b != Blocks.MOB_SPAWNER);
    }

    // ---------------- Primordial Caves ----------------
    /** Bowl grid: one DinoBowl per 64x64 block cell (AC random_spread spacing 4 chunks), radius ~70, lens shaped. */
    private static final int BOWL_SPACING = 64;
    private static final float BOWL_RADIUS = 72F;
    private static final int BOWL_CENTER_Y = 32;
    private static final int BOWL_HEIGHT = 50;

    private void primordialColumn(ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        IBlockState limestone = ACBlocks.LIMESTONE.getDefaultState();
        IBlockState sandstone = Blocks.SANDSTONE.getDefaultState();
        for (int y = 1; y <= top; y++) {
            IBlockState st = primer.getBlockState(x, y, z);
            if (isStoneLike(st)) {
                boolean band = (y % 14 == 0 || (y % 14 == 1 && ((wx * 31 + wz * 17) & 3) == 0)) && ACMath.sampleNoise3D(wx, y, wz, 30F) > -0.6F;
                primer.setBlockState(x, y, z, band ? sandstone : limestone);
            }
        }
        // nearest bowl center: only bowls whose own center lies in this biome
        float bestFrac = Float.MAX_VALUE;
        int cellX = Math.floorDiv(wx, BOWL_SPACING), cellZ = Math.floorDiv(wz, BOWL_SPACING);
        for (int cx = cellX - 2; cx <= cellX + 2; cx++) {
            for (int cz = cellZ - 2; cz <= cellZ + 2; cz++) {
                long h = (cx * 3129871L) ^ (cz * 116129781L) ^ 0x5DEECE66DL;
                h = h * h * 42317861L + h * 11L;
                int ox = cx * BOWL_SPACING + 8 + (int) ((h >> 16) & 47), oz = cz * BOWL_SPACING + 8 + (int) ((h >> 24) & 47);
                double dx = wx - ox, dz = wz - oz;
                float frac = (float) ((dx * dx + dz * dz) / (BOWL_RADIUS * BOWL_RADIUS));
                if (frac < bestFrac) bestFrac = frac;
            }
        }
        // keep a rock rim near the biome edge
        float edgeFade = ACMath.smin((float) s.edge * 5F, 1F, 0.3F);
        if (edgeFade <= 0.05F) return;
        int lowest = -1;
        for (int y = Math.min(top - 3, BOWL_CENTER_Y + BOWL_HEIGHT / 2); y >= 6; y--) {
            float wallNoise = (ACMath.sampleNoise3D(wx, (int) (y * 0.1F), wz, 40F) + 1.0F) * 0.5F;
            float yDist = ACMath.smin(1F - Math.abs(BOWL_CENTER_Y - y) / (BOWL_HEIGHT * 0.5F), 1.0F, 0.3F);
            if (yDist * wallNoise * edgeFade * 1.6F > bestFrac && primer.getBlockState(x, y, z).getBlock() != Blocks.BEDROCK && !primer.getBlockState(x, y, z).getMaterial().isLiquid()) {
                primer.setBlockState(x, y, z, AIR);
                lowest = y;
            }
        }
        if (lowest > 1) {
            IBlockState floor = primer.getBlockState(x, lowest - 1, z);
            if (floor.getMaterial() != Material.AIR && floor.getMaterial() != Material.LAVA && floor.getMaterial() != Material.WATER) {
                primer.setBlockState(x, lowest - 1, z, Blocks.GRASS.getDefaultState());
                int dirt = 1 + rand.nextInt(2);
                boolean coarse = ACMath.sampleNoise2D(wx, wz, 18F) > 0.35F;
                for (int i = 2; i <= dirt + 1 && lowest - i > 1; i++) {
                    primer.setBlockState(x, lowest - i, z, coarse ? Blocks.DIRT.getStateFromMeta(1) : Blocks.DIRT.getDefaultState());
                }
            }
        }
        sealLiquids(primer, x, z, top, sandstone);
    }

    // ---------------- Magnetic Caves ----------------
    /** Ferrocave grid: AC random_spread spacing 6 chunks; caverns radius 45-70, tall (scaled to the 1.12 depth). */
    private static final int FERRO_SPACING = 96;

    private void magneticColumn(World world, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, long seed) {
        IBlockState galena = ACBlocks.GALENA.getDefaultState();
        IBlockState scarlet = ACBlocks.ENERGIZED_GALENA_SCARLET.getDefaultState();
        IBlockState azure = ACBlocks.ENERGIZED_GALENA_AZURE.getDefaultState();
        IBlockState neutral = ACBlocks.ENERGIZED_GALENA_NEUTRAL.getDefaultState();
        for (int y = 1; y <= top; y++) {
            IBlockState st = primer.getBlockState(x, y, z);
            if (isStoneLike(st)) {
                // ACSurfaceRules: simplexCondition(-0.025, 0.025, 90) -> thin energized veins
                float a = ACMath.sampleNoise3D(wx, y, wz, 90F);
                float b = ACMath.sampleNoise3D(wx + 1000, y + 1000, wz + 1000, 90F);
                boolean az = a > -0.025F && a < 0.025F, sc = b > -0.025F && b < 0.025F;
                primer.setBlockState(x, y, z, az && sc ? neutral : sc ? scarlet : az ? azure : galena);
            }
        }
        float edgeFade = ACMath.smin((float) s.edge * 4F, 1F, 0.3F);
        if (edgeFade <= 0.05F) return;
        int cellX = Math.floorDiv(wx, FERRO_SPACING), cellZ = Math.floorDiv(wz, FERRO_SPACING);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) {
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
                Random r = new Random(seed + cx * 341873128712L + cz * 132897987541L + 3);
                int ox = cx * FERRO_SPACING + 16 + r.nextInt(FERRO_SPACING - 32);
                int oz = cz * FERRO_SPACING + 16 + r.nextInt(FERRO_SPACING - 32);
                int oy = 28 + r.nextInt(10);
                float radius = (28 + r.nextInt(16)) * edgeFade;
                int height = 40 + r.nextInt(12);
                double dh = (wx - ox) * (double) (wx - ox) + (wz - oz) * (double) (wz - oz);
                if (dh > radius * radius * 1.3) continue;
                for (int y = Math.min(top - 3, oy + height / 2); y >= Math.max(4, oy - height / 2); y--) {
                    float df1 = (ACMath.sampleNoise3D(wx, y, wz, 30F) + 1.0F) * 0.5F;
                    float df2 = ACMath.sampleNoise3D(wx - 1200, y + 100, wz + 120, 10F) * 0.15F;
                    float orb = ACMath.sampleNoise3D(wx + 400, y + 40, wz - 600, 20F);
                    double smooth = ACMath.smin(df1 + df2, 1.0F, 0.1F);
                    double yDist = ACMath.smin(1F - Math.abs(oy - y) / (height * 0.5F), 1.0F, 0.3F);
                    double target = yDist * (radius * smooth) * radius;
                    if (dh < target && (orb > -0.5F || orb < -0.75F) && primer.getBlockState(x, y, z).getBlock() != Blocks.BEDROCK && !primer.getBlockState(x, y, z).getMaterial().isLiquid()) {
                        primer.setBlockState(x, y, z, AIR);
                    }
                }
            }
        }
        sealLiquids(primer, x, z, top, galena);
    }

    /** AC surroundCornerOfLiquid: liquid touching a carved cell becomes biome rock (no floods). */
    public static void sealLiquids(ChunkPrimer primer, int x, int z, int top, IBlockState with) {
        for (int y = 2; y <= top; y++) {
            if (primer.getBlockState(x, y, z).getMaterial() != Material.AIR) continue;
            IBlockState above = primer.getBlockState(x, y + 1, z);
            if (above.getMaterial().isLiquid()) primer.setBlockState(x, y + 1, z, with);
            for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                int nx = x + d[0], nz = z + d[1];
                if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                if (primer.getBlockState(nx, y, nz).getMaterial() == Material.LAVA && y > 10) primer.setBlockState(nx, y, nz, with);
            }
            if (x > 0 && primer.getBlockState(x - 1, y, z).getMaterial() == Material.WATER) primer.setBlockState(x - 1, y, z, with);
            if (x < 15 && primer.getBlockState(x + 1, y, z).getMaterial() == Material.WATER) primer.setBlockState(x + 1, y, z, with);
            if (z > 0 && primer.getBlockState(x, y, z - 1).getMaterial() == Material.WATER) primer.setBlockState(x, y, z - 1, with);
            if (z < 15 && primer.getBlockState(x, y, z + 1).getMaterial() == Material.WATER) primer.setBlockState(x, y, z + 1, with);
        }
    }
}
