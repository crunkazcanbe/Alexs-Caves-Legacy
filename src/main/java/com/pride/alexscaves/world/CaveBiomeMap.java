package com.pride.alexscaves.world;

import com.pride.alexscaves.ACConfig;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorSimplex;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 1.12 stand-in for Alex's Caves' rare-biome placement (ACBiomeRarity): Voronoi cells on a quarter-block grid,
 * a cell is a cave biome when the sample is close enough to its random point. 1.12 has no 3D biomes, so a
 * position is "in" a cave biome when it is inside such a cell horizontally and below {@link ACConfig#caveBiomeTopY}.
 */
public final class CaveBiomeMap {
    private static final NoiseGeneratorSimplex NOISE_X = new NoiseGeneratorSimplex(new Random(1234L));
    private static final NoiseGeneratorSimplex NOISE_Z = new NoiseGeneratorSimplex(new Random(4321L));
    private static final ThreadLocal<VoronoiGenerator> VORONOI = ThreadLocal.withInitial(() -> new VoronoiGenerator(42L));

    /** Seed used on the client (sent by the server on login). */
    public static long clientSeed;
    public static boolean clientSeedKnown;

    private CaveBiomeMap() {}

    public static double biomeSize() { return ACConfig.caveBiomeMeanWidth * 0.25D; }
    public static double separation() { return biomeSize() + ACConfig.caveBiomeMeanSeparation * 0.25D; }

    public static List<CaveBiome> enabled() {
        List<CaveBiome> list = new ArrayList<>();
        for (CaveBiome b : CaveBiome.values()) {
            boolean on = b.ordinal() >= ACConfig.enabledBiomes.length || ACConfig.enabledBiomes[b.ordinal()];
            if (on) list.add(b);
        }
        return list;
    }

    public static boolean dimensionAllowed(int dim) {
        for (int d : ACConfig.dimensions) if (d == dim) return true;
        return false;
    }

    /** Column sample: which biome cell, how far from its edge (0 = edge, 1 = center), and the cell center. */
    public static final class Sample {
        public final CaveBiome biome;
        public final double edge;
        public final double centerX, centerZ;
        Sample(CaveBiome biome, double edge, double cx, double cz) { this.biome = biome; this.edge = edge; this.centerX = cx; this.centerZ = cz; }
    }

    @Nullable
    public static Sample sampleColumn(long seed, int blockX, int blockZ) {
        List<CaveBiome> biomes = enabled();
        if (biomes.isEmpty()) return null;
        if ((long) blockX * blockX + (long) blockZ * blockZ < (long) ACConfig.distanceFromSpawn * ACConfig.distanceFromSpawn) return null;
        VoronoiGenerator v = VORONOI.get();
        v.setSeed(seed);
        v.setOffsetAmount(ACConfig.caveBiomeSpacingRandomness);
        double sep = separation();
        double sx = (blockX >> 2) / sep, sz = (blockZ >> 2) / sep;
        double ox = ACConfig.caveBiomeWidthRandomness * NOISE_X.getValue(sx, sz);
        double oz = ACConfig.caveBiomeWidthRandomness * NOISE_Z.getValue(sx, sz);
        VoronoiGenerator.VoronoiInfo info = v.get2(sx + ox, sz + oz);
        double limit = biomeSize() / sep;
        if (info.distance() >= limit) return null;
        int id = (int) (((info.hash() + 1D) * 0.5D) * biomes.size());
        id = Math.max(0, Math.min(biomes.size() - 1, id));
        Vec3d c = info.cellPos();
        return new Sample(biomes.get(id), 1D - info.distance() / limit, c.x * sep * 4D, c.z * sep * 4D);
    }

    @Nullable
    public static CaveBiome get(long seed, int x, int y, int z) {
        if (y > ACConfig.caveBiomeTopY) return null;
        Sample s = sampleColumn(seed, x, z);
        return s == null ? null : s.biome;
    }

    @Nullable
    public static CaveBiome get(World world, BlockPos pos) {
        if (!dimensionAllowed(world.provider.getDimension())) return null;
        long seed;
        if (world.isRemote) {
            if (!clientSeedKnown) return null;
            seed = clientSeed;
        } else {
            seed = world.getSeed();
        }
        CaveBiome b = get(seed, pos.getX(), pos.getY(), pos.getZ());
        return b != null && openToSky(world, pos) ? null : b;
    }

    /** Open water / ravine air above (no solid block up to the height map): surface, not cave - no candy fog in oceans. */
    private static boolean openToSky(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) return false;
        int top = world.getHeight(pos.getX(), pos.getZ());
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(pos);
        for (int y = pos.getY() + 1; y < top; y++) {
            m.setY(y);
            net.minecraft.block.material.Material mat = world.getBlockState(m).getMaterial();
            if (mat != net.minecraft.block.material.Material.AIR && !mat.isLiquid()) return false;
        }
        return true;
    }

    /** Finds the nearest cave biome of the given type (spiral search), then climbs toward its middle (max edge value). */
    @Nullable
    public static BlockPos locate(long seed, int fromX, int fromZ, CaveBiome biome, int maxRadius) {
        int step = 32;
        for (int r = 0; r <= maxRadius; r += step) {
            for (int dx = -r; dx <= r; dx += step) {
                for (int dz = -r; dz <= r; dz += step) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int x = fromX + dx, z = fromZ + dz;
                    Sample s = sampleColumn(seed, x, z);
                    if (s == null || s.biome != biome) continue;
                    double best = s.edge;
                    for (int it = 0; it < 200; it++) {
                        boolean moved = false;
                        for (int[] d : new int[][]{{16, 0}, {-16, 0}, {0, 16}, {0, -16}}) {
                            Sample n = sampleColumn(seed, x + d[0], z + d[1]);
                            if (n != null && n.biome == biome && n.edge > best + 1e-6) { best = n.edge; x += d[0]; z += d[1]; moved = true; break; }
                        }
                        if (!moved) break;
                    }
                    return new BlockPos(x, 30, z);
                }
            }
        }
        return null;
    }

    /** Edge value (0 border .. 1 middle) at a column, or -1 outside any cave biome. */
    public static double edgeAt(long seed, int x, int z) { Sample s = sampleColumn(seed, x, z); return s == null ? -1 : s.edge; }
}
