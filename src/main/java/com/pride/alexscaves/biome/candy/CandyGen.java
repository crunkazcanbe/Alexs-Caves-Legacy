package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.world.ACCaveGen;
import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiomeMap;
import com.pride.alexscaves.world.VoronoiGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;

import java.util.Random;

/**
 * Candy Cavity terrain (ACSurfaceRules.createCandyCavityRules + CakeCaveStructurePiece): cake rock with chocolate
 * bands, one huge domed "cake cave" per 6-chunk cell whose floor is stepped plateaus of frosted chocolate, purple
 * soda rivers with chocolate banks and rock-candy roads. The original spans y -48..+40; here the same noise is
 * evaluated in original coordinates and squeezed into y 5..54 ({@link #toOrigY}); 0.66 keeps two thirds of the original's
 * height so the domes stay tall pink vistas (was 0.55 = flat, cramped caves).
 */
public final class CandyGen {
    private CandyGen() {}

    /** Vertical squeeze: 1.12 y = BASE + (origY + 48) * SCALE. */
    static final int BASE = 5;
    static final float SCALE = 0.66F;
    private static final int SPACING = 96, RADIUS = 100, HEIGHT = 105;
    private static final float RIVER_WIDTH_SQ = 1000, RIVER_BANK_WIDTH_SQ = 3000, SCALE_RIVER = 1000;
    private static final ThreadLocal<VoronoiGenerator> ROADS = ThreadLocal.withInitial(() -> { VoronoiGenerator v = new VoronoiGenerator(0); v.setOffsetAmount(1.0); v.setDistanceType(VoronoiGenerator.DistanceType.euclidean); return v; });

    static double toOrigY(int y) { return (y - BASE) / SCALE - 48; }
    static int toY(double origY) { return (int) Math.round(BASE + (origY + 48) * SCALE); }

    static float canyonStep(float h, int scaleTo) {
        int c = (int) (h * scaleTo * scaleTo);
        return MathHelper.clamp(Math.round(c / (float) scaleTo) / (float) scaleTo, 0F, 1F);
    }

    /** CakeCaveStructurePiece.calculatePlateauHeight, original coordinates. */
    public static double plateauOrig(int x, int z, int curvedTop, boolean terrainNoise) {
        float plateauNoise = (0.5F + ACMath.sampleNoise2D(x, z, 100)) * 0.5F;
        double slight = terrainNoise ? ACMath.sampleNoise2D(x + 9000, z - 9000, 150) + ACMath.sampleNoise2D(x + 18000, z + 9000, 60) : 0;
        float sq = MathHelper.sqrt(Math.max(0F, plateauNoise));
        return -48 + canyonStep(sq, 5) * 48 + canyonStep(sq, 10) * curvedTop + slight;
    }

    /** Floor height (first air above ground) in 1.12 coordinates. */
    public static int floorY(int x, int z) { return toY(plateauOrig(x, z, 7, true)); }

    static double riveriness(int x, int z) {
        int rx = x + (int) (350.0F * ACMath.sampleNoise2D(x + 1200, z - 1200, 150.0F));
        int rz = z + (int) (350.0F * ACMath.sampleNoise2D(x - 1200, z + 1200, 150.0F));
        float n = Math.abs(ACMath.sampleNoise2D(rx + 68200, rz - 2248, 1000.0F));
        return Math.pow(n * SCALE_RIVER, 2F);
    }

    public static void column(World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        IBlockState cake = CandyBlocks.CAKE_LAYER.getDefaultState();
        IBlockState choc = CandyBlocks.BLOCK_OF_CHOCOLATE.getDefaultState();
        IBlockState frosted = CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE.getDefaultState();
        // rock swap: cake layers with chocolate bands every 10 original blocks (createBands(20, 2, 10))
        for (int y = 1; y <= top; y++) {
            if (!ACCaveGen.isStoneLike(primer.getBlockState(x, y, z))) continue;
            int oy = (int) Math.floor(toOrigY(y));
            int rel = Math.floorMod(62 - oy, 10);
            boolean band = rel < 2 + (((62 - oy) / 10) % 3 == 0 ? 1 : 0) && ACMath.sampleNoise2D(wx, wz + oy * 7, 40F) > -0.7F && oy < 62 - 10;
            primer.setBlockState(x, y, z, band ? choc : cake);
        }
        float edgeFade = Math.min(1F, (float) s.edge * 4F);
        if (edgeFade <= 0.05F) return;
        // nearest cake cave center (random_spread spacing 6 chunks)
        long seed = w.getSeed();
        double best = Double.MAX_VALUE; int ccx = 0, ccz = 0;
        int cellX = Math.floorDiv(wx, SPACING), cellZ = Math.floorDiv(wz, SPACING);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
            Random r = new Random(seed + cx * 341873128712L + cz * 132897987541L + 3L);
            int ox = cx * SPACING + r.nextInt(SPACING - 16), oz = cz * SPACING + r.nextInt(SPACING - 16);
            double d = (wx - ox) * (double) (wx - ox) + (wz - oz) * (double) (wz - oz);
            if (d < best) { best = d; ccx = ox; ccz = oz; }
        }
        double plateau = plateauOrig(wx, wz, 7, true);
        double ceilingNoise = 1.0F + (1.0F + ACMath.sampleNoise2D(wx + 9000, wz - 9000, 120)) * 10 + (1.0F + ACMath.sampleNoise2D(wx + 3000, wz + 2000, 40)) * 4;
        double wallNoise = 0.9F + ACMath.sampleNoise2D(wx + 9000, wz - 9000, 120) * 0.1F;
        double ceilingOrig = -48 + HEIGHT * 0.85F - ceilingNoise;
        double radius = RADIUS * edgeFade;
        int lowest = -1;
        for (int y = Math.min(top - 3, toY(ceilingOrig) + 1); y >= BASE - 2; y--) {
            double oy = toOrigY(y);
            if (oy < (int) plateau || oy >= ceilingOrig) continue;
            float yDome = (float) Math.pow(Math.abs(-48 - oy) / (float) HEIGHT, 4);
            double yDist = ACMath.smin(1F - yDome, 1.0F, 0.2F);
            if (best < yDist * (radius * wallNoise) * radius) {
                Block b = primer.getBlockState(x, y, z).getBlock();
                if (b == Blocks.BEDROCK) continue;
                primer.setBlockState(x, y, z, Blocks.AIR.getDefaultState());
                lowest = y;
            }
        }
        if (lowest > 2) decorateFloor(primer, x, z, wx, wz, lowest, seed, frosted, choc, rand);
        ACCaveGen.sealLiquids(primer, x, z, top, cake);
    }

    private static final Block[] ROAD_BLOCKS() {
        return new Block[]{CandyBlocks.RED_ROCK_CANDY, CandyBlocks.PURPLE_ROCK_CANDY, CandyBlocks.YELLOW_ROCK_CANDY, CandyBlocks.LIGHT_BLUE_ROCK_CANDY, CandyBlocks.ORANGE_ROCK_CANDY, CandyBlocks.LIME_ROCK_CANDY};
    }

    /** CakeCaveStructurePiece.decorateFloor: frosted chocolate floor, soda rivers with chocolate banks, rock candy roads. */
    private static void decorateFloor(ChunkPrimer primer, int x, int z, int wx, int wz, int lowest, long seed, IBlockState frosted, IBlockState choc, Random rand) {
        int floor = lowest - 1;
        int underDownFor = 1 + rand.nextInt(2);
        float roadNoise = Math.abs(ACMath.sampleNoise2D(wx + 1200, wz + 10222, 100.0F));
        float roadNoiseSq = (float) Math.pow(roadNoise, 3.0F);
        double riv = riveriness(wx, wz);
        boolean river = false;
        if (riv < RIVER_WIDTH_SQ) {
            int depth = 2 + (int) ((1F - Math.sqrt(riv / RIVER_WIDTH_SQ)) * 4.5F) + (int) (ACMath.sampleNoise2D(wx + 123, wz + 120, 10.0F));
            for (int i = 0; i < depth && floor - i > 2; i++) primer.setBlockState(x, floor - i, z, CandyBlocks.PURPLE_SODA.getDefaultState());
            if (floor - depth > 1) primer.setBlockState(x, floor - depth, z, choc);
            river = true;
        } else if (riv < RIVER_BANK_WIDTH_SQ) {
            for (int i = 0; i < 2 + rand.nextInt(2) && floor - i > 1; i++) primer.setBlockState(x, floor - i, z, choc);
            return;
        }
        IBlockState topBlock = frosted, under = choc;
        boolean road = false;
        if (roadNoiseSq < 0.001D) {
            VoronoiGenerator v = ROADS.get();
            v.setSeed(seed);
            VoronoiGenerator.VoronoiInfo info = v.get2(wx * 0.025F, wz * 0.025F);
            Block[] rb = ROAD_BLOCKS();
            double nd = info.distance() * rb.length;
            double border = nd % 1.0F;
            boolean edge = roadNoiseSq >= 0.001D - 0.00075D;
            if (river) { topBlock = (edge ? CandyBlocks.GINGERBREAD_BLOCK : CandyBlocks.GINGERBREAD_BRICKS).getDefaultState(); underDownFor = 0; }
            else if ((border > 0.45F && border < 0.65F) || edge) { topBlock = CandyBlocks.WHITE_ROCK_CANDY.getDefaultState(); underDownFor = 0; }
            else { topBlock = rb[MathHelper.clamp((int) Math.round(nd), 0, rb.length - 1)].getDefaultState(); underDownFor = 1; }
            under = CandyBlocks.WHITE_ROCK_CANDY.getDefaultState();
            road = true;
        }
        if (!river || road) primer.setBlockState(x, floor, z, topBlock);
        if (!river) for (int i = 1; i <= underDownFor && floor - i > 1; i++) primer.setBlockState(x, floor - i, z, under);
    }

    static boolean isPillarY(IBlockState s) { return !(s.getBlock() instanceof BlockRotatedPillar) || s.getValue(BlockRotatedPillar.AXIS) == EnumFacing.Axis.Y; }
    static boolean air(IBlockState s) { return s.getMaterial() == Material.AIR; }
}
