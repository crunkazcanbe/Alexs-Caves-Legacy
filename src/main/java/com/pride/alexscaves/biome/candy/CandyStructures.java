package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import com.pride.alexscaves.world.VoronoiGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Candy Cavity structures (GingerbreadTown, LicowitchTower, SodaBottle, DonutArch). Each sits in a random_spread
 * grid cell like the original structure sets; layouts are deterministic from the seed, so every populating chunk
 * builds just its own 16x16 slice of every structure that overlaps it.
 */
public final class CandyStructures {
    private CandyStructures() {}

    static final CaveBiome B = CaveBiome.CANDY_CAVITY;
    private static final Map<Long, List<Piece>> TOWNS = new LinkedHashMap<Long, List<Piece>>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, List<Piece>> e) { return size() > 48; }
    };

    /** One placed part of a structure: a template (or a road when template == null). */
    static final class Piece {
        final String template; final BlockPos origin; final Rotation rot; final EnumFacing dir; final int length, branches;
        final int minX, minZ, maxX, maxZ;
        Piece(String template, BlockPos origin, Rotation rot, int sx, int sz) {
            this.template = template; this.origin = origin; this.rot = rot; dir = rot.rotate(EnumFacing.NORTH); length = 0; branches = 0;
            minX = origin.getX(); minZ = origin.getZ(); maxX = minX + sx - 1; maxZ = minZ + sz - 1;
        }
        Piece(BlockPos origin, int length, int branches, EnumFacing dir) {
            template = null; this.origin = origin; rot = Rotation.NONE; this.dir = dir; this.length = length; this.branches = branches;
            BlockPos end = origin.offset(dir, length);
            minX = Math.min(origin.getX(), end.getX()); maxX = Math.max(origin.getX(), end.getX());
            minZ = Math.min(origin.getZ(), end.getZ()); maxZ = Math.max(origin.getZ(), end.getZ());
        }
        boolean intersects(Piece o, int grow) { return maxX + grow >= o.minX && minX - grow <= o.maxX && maxZ + grow >= o.minZ && minZ - grow <= o.maxZ; }
        boolean intersects(StructureBoundingBox b) { return maxX >= b.minX && minX <= b.maxX && maxZ >= b.minZ && minZ <= b.maxZ; }
    }

    /** random_spread: the chunk of the structure start in grid cell (cx, cz), or null. */
    static int[] start(long seed, int cx, int cz, int spacing, int separation, long salt) {
        Random r = new Random(cx * 341873128712L + cz * 132897987541L + seed + salt);
        int range = spacing - separation;
        return new int[]{cx * spacing + r.nextInt(range), cz * spacing + r.nextInt(range)};
    }

    static boolean candyAround(long seed, int x, int z, int r) {
        for (int[] o : new int[][]{{0, 0}, {r, 0}, {-r, 0}, {0, r}, {0, -r}})
            if (CaveBiomeMap.get(seed, x + o[0], 30, z + o[1]) != B) return false;
        return true;
    }

    public static void place(World w, StructureBoundingBox box) {
        long seed = w.getSeed();
        int chunkX = box.minX >> 4, chunkZ = box.minZ >> 4;
        // gingerbread towns (spacing 13, separation 11) reach ~70 blocks from their center: check the 3x3 cells around
        forCells(chunkX, chunkZ, 13, 1, (cx, cz) -> {
            int[] s = start(seed, cx, cz, 13, 11, 92463117L);
            int x = s[0] << 4, z = s[1] << 4;
            if (Math.abs(x - box.minX) > 120 || Math.abs(z - box.minZ) > 120 || !candyAround(seed, x, z, 20) || nearTower(seed, s[0], s[1], 10)) return;
            List<Piece> town;
            synchronized (TOWNS) { town = TOWNS.computeIfAbsent(((long) cx << 32) ^ (cz & 0xffffffffL), k -> buildTown(seed, x, z, cx, cz)); }
            for (Piece p : town) if (p.intersects(box)) placePiece(w, p, box, "alexscaves:chests/gingerbread_town", "gingerbread_man");
        });
        // licowitch tower (spacing 21, separation 16)
        forCells(chunkX, chunkZ, 21, 1, (cx, cz) -> {
            int[] s = start(seed, cx, cz, 21, 16, 23916271L);
            int x = s[0] << 4, z = s[1] << 4;
            if (Math.abs(x - box.minX) > 48 || Math.abs(z - box.minZ) > 48 || !candyAround(seed, x, z, 20)) return;
            Rotation rot = Rotation.values()[new Random(seed ^ x * 31L ^ z).nextInt(4)];
            CandyTemplate t = CandyTemplate.get("licowitch_tower");
            if (t == null) return;
            Piece p = new Piece("licowitch_tower", new BlockPos(x - t.sizeX(rot) / 2, CandyGen.floorY(x, z), z - t.sizeZ(rot) / 2), rot, t.sizeX(rot), t.sizeZ(rot));
            if (p.intersects(box)) placePiece(w, p, box, "alexscaves:chests/licowitch_tower", "licowitch");
        });
        // soda bottles (spacing 8, separation 3)
        forCells(chunkX, chunkZ, 8, 1, (cx, cz) -> {
            int[] s = start(seed, cx, cz, 8, 3, 11224949L);
            int x = s[0] << 4, z = s[1] << 4;
            if (Math.abs(x - box.minX) > 40 || Math.abs(z - box.minZ) > 40 || !candyAround(seed, x, z, 20)) return;
            Random r = new Random(seed ^ x * 7L ^ z * 13L);
            String name = r.nextBoolean() ? "soda_bottle" : "soda_bottle_side";
            Rotation rot = Rotation.values()[r.nextInt(4)];
            CandyTemplate t = CandyTemplate.get(name);
            if (t == null) return;
            BlockPos origin = new BlockPos(x - t.sizeX(rot) / 2, CandyGen.floorY(x, z) - 3, z - t.sizeZ(rot) / 2);
            t.place(w, origin, rot, box, true, st -> {
                Block b = st.getBlock();
                return b == Blocks.CONCRETE ? CandyBlocks.PURPLE_SODA.getDefaultState() : st;
            }, null);
        });
        // donut arches (spacing 11, separation 7)
        forCells(chunkX, chunkZ, 11, 1, (cx, cz) -> {
            int[] s = start(seed, cx, cz, 11, 7, 22331293834L);
            int x = (s[0] << 4) + 8, z = (s[1] << 4) + 8;
            if (Math.abs(x - box.minX) > 40 || Math.abs(z - box.minZ) > 40 || !candyAround(seed, x, z, 24)) return;
            Random r = new Random(seed ^ x * 11L ^ z * 3L);
            donut(w, box, new BlockPos(x, CandyGen.floorY(x, z) + 2 + r.nextInt(4), z), CandyFeatures.HORIZONTAL[r.nextInt(4)], 18 + r.nextInt(5), r.nextInt(3));
        });
    }

    interface CellFn { void at(int cx, int cz); }

    private static void forCells(int chunkX, int chunkZ, int spacing, int range, CellFn fn) {
        int cellX = Math.floorDiv(chunkX, spacing), cellZ = Math.floorDiv(chunkZ, spacing);
        for (int cx = cellX - range; cx <= cellX + range; cx++) for (int cz = cellZ - range; cz <= cellZ + range; cz++) fn.at(cx, cz);
    }

    private static boolean nearTower(long seed, int chunkX, int chunkZ, int chunks) {
        int cellX = Math.floorDiv(chunkX, 21), cellZ = Math.floorDiv(chunkZ, 21);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
            int[] s = start(seed, cx, cz, 21, 16, 23916271L);
            if (Math.abs(s[0] - chunkX) <= chunks && Math.abs(s[1] - chunkZ) <= chunks && candyAround(seed, s[0] << 4, s[1] << 4, 20)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ gingerbread town (GingerbreadTownStructure.buildTown + GingerbreadRoadPiece)
    private static List<Piece> buildTown(long seed, int x, int z, int cx, int cz) {
        Random r = new Random(seed + cx * 4987142L + cz * 5947611L);
        List<Piece> all = new ArrayList<>();
        Rotation rot = Rotation.values()[r.nextInt(4)];
        CandyTemplate center = CandyTemplate.get("gingerbread_town_center");
        Piece road = new Piece(new BlockPos(x, 0, z), 30, 5, rot.rotate(EnumFacing.NORTH));
        all.add(road);
        if (center != null) all.add(new Piece("gingerbread_town_center", new BlockPos(x - center.sizeX(rot) / 2, 0, z - center.sizeZ(rot) / 2), rot, center.sizeX(rot), center.sizeZ(rot)));
        List<Piece> pending = new ArrayList<>();
        addChildren(road, all, pending, r);
        while (!pending.isEmpty()) addChildren(pending.remove(r.nextInt(pending.size())), all, pending, r);
        return all;
    }

    private static void addChildren(Piece road, List<Piece> all, List<Piece> pending, Random r) {
        if (road.template != null || road.branches <= 0) return;
        for (int c = 0; c < road.branches; c++) {
            EnumFacing childDir = road.dir;
            for (int t = 0; t < 256 && childDir.getAxis() == road.dir.getAxis(); t++) childDir = CandyFeatures.HORIZONTAL[r.nextInt(4)];
            int i = Math.max(road.length / 5, 2);
            int j = i + r.nextInt(Math.max(road.length - i, 1));
            BlockPos at = road.origin.offset(road.dir, j + 1);
            Piece child;
            boolean isRoad = false;
            if (r.nextFloat() < 0.5F) {
                String name = "gingerbread_house_" + r.nextInt(10);
                CandyTemplate t = CandyTemplate.get(name);
                if (t == null) continue;
                Rotation rot = childDir == EnumFacing.EAST ? Rotation.CLOCKWISE_90 : childDir == EnumFacing.WEST ? Rotation.COUNTERCLOCKWISE_90 : childDir == EnumFacing.SOUTH ? Rotation.CLOCKWISE_180 : Rotation.NONE;
                int sx = t.sizeX(rot), sz = t.sizeZ(rot);
                BlockPos hc = at.add(-childDir.getFrontOffsetX() * (sx / 2 + 1), 0, -childDir.getFrontOffsetZ() * (sz / 2 + 1));
                child = new Piece(name, hc.add(-sx / 2, 0, -sz / 2), rot, sx, sz);
            } else {
                child = new Piece(at, Math.max(4, road.length / 2), road.branches - 1, childDir);
                isRoad = true;
            }
            boolean hit = false;
            for (Piece o : all) if (o != road && child.intersects(o, isRoad && o.template == null && o.dir == child.dir ? 2 : 0)) { hit = true; break; }
            if (!hit) { all.add(child); pending.add(child); }
        }
    }

    // ------------------------------------------------------------------ placing pieces
    private static void placePiece(World w, Piece p, StructureBoundingBox box, String loot, String resident) {
        if (p.template == null) { placeRoad(w, p, box); return; }
        CandyTemplate t = CandyTemplate.get(p.template);
        if (t == null) return;
        int cx = p.minX + (p.maxX - p.minX) / 2, cz = p.minZ + (p.maxZ - p.minZ) / 2;
        boolean tower = p.template.startsWith("licowitch");
        int y = CandyGen.floorY(cx, cz) - (tower ? 0 : 1);
        BlockPos origin = new BlockPos(p.minX, y, p.minZ);
        t.place(w, origin, p.rot, box, false, s -> s, (marker, pos) -> {
            w.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            TileEntity te = w.getTileEntity(pos.down());
            if (te instanceof TileEntityLockableLoot) {
                String table = marker.equals("secret_loot_chest") ? "alexscaves:chests/secret_licowitch_tower" : loot;
                ((TileEntityLockableLoot) te).setLootTable(new ResourceLocation(table), w.rand.nextLong());
            }
        });
        // supports under the floor so the house never floats over a soda river or a plateau step
        for (int x = Math.max(p.minX, box.minX); x <= Math.min(p.maxX, box.maxX); x++) for (int z = Math.max(p.minZ, box.minZ); z <= Math.min(p.maxZ, box.maxZ); z++) {
            BlockPos base = new BlockPos(x, y, z);
            if (w.isAirBlock(base)) continue;
            int max = 3 + w.rand.nextInt(3);
            BlockPos g = base.down();
            for (int d = 0; d < max && g.getY() > 1 && (w.isAirBlock(g) || w.getBlockState(g).getMaterial().isLiquid() || !w.getBlockState(g).isFullCube()); d++, g = g.down()) {
                IBlockState fill = d < max * 0.4F ? CandyBlocks.BLOCK_OF_CHOCOLATE.getDefaultState() : CandyBlocks.CAKE_LAYER.getDefaultState();
                if (d == 0 && !tower && !w.getBlockState(base).isFullCube()) fill = CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE.getDefaultState();
                w.setBlockState(g, fill, 2);
            }
        }
        if (!tower) {
            // path from the house to its road
            BlockPos c = new BlockPos(cx, 0, cz);
            int len = Math.max(p.maxX - p.minX, p.maxZ - p.minZ) / 2 + 1;
            for (int i = 0; i <= len; i++) {
                BlockPos q = c.offset(p.dir, i);
                if (!box.isVecInside(new BlockPos(q.getX(), 60, q.getZ()))) continue;
                BlockPos road = new BlockPos(q.getX(), CandyGen.floorY(q.getX(), q.getZ()) - 1, q.getZ());
                if (isTownReplaceable(w.getBlockState(road))) w.setBlockState(road, CandyBlocks.GINGERBREAD_BRICKS.getDefaultState(), 2);
            }
        }
        // the town's gingerbread men / the tower's licowitch, spawned when the center column populates
        if (box.isVecInside(new BlockPos(cx, 60, cz)) && (p.template.equals("gingerbread_town_center") || tower)) {
            for (int i = 0; i < (tower ? 1 : 3); i++) spawn(w, resident, new BlockPos(cx + w.rand.nextInt(5) - 2, y + 1, cz + w.rand.nextInt(5) - 2));
        }
    }

    static boolean isTownReplaceable(IBlockState s) {
        Block b = s.getBlock();
        return b == CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE || b == CandyBlocks.BLOCK_OF_CHOCOLATE || b == CandyBlocks.CAKE_LAYER || b instanceof com.pride.alexscaves.block.ACBlock && b.getRegistryName().getResourcePath().startsWith("rock_candy");
    }

    private static void placeRoad(World w, Piece p, StructureBoundingBox box) {
        BlockPos b = p.origin;
        int prev = -1;
        for (int i = 0; i < p.length; i++, b = b.offset(p.dir)) {
            int y = CandyGen.floorY(b.getX(), b.getZ()) - 1;
            BlockPos set = new BlockPos(b.getX(), y, b.getZ());
            if (w.getBlockState(set.up()).isFullCube()) set = set.up();
            if (box.isVecInside(set)) {
                IBlockState rep = w.getBlockState(set);
                boolean ok = false;
                if (isTownReplaceable(rep)) ok = true;
                else if (rep.getMaterial().isReplaceable()) { ok = true; set = set.down(); }
                if (ok) {
                    w.setBlockState(set, CandyBlocks.GINGERBREAD_BRICKS.getDefaultState(), 2);
                    if (prev > set.getY() && i > 0) w.setBlockState(set.up(), CandyBlocks.GINGERBREAD_BRICK_SLAB.getDefaultState(), 2);
                }
            }
            prev = set.getY();
        }
    }

    static void spawn(World w, String name, BlockPos at) {
        net.minecraft.entity.Entity e = EntityList.createEntityByIDFromName(new ResourceLocation("alexscaves", name), w);
        if (!(e instanceof EntityLiving)) return;
        EntityLiving l = (EntityLiving) e;
        for (int i = 0; i < 6 && !w.isAirBlock(at); i++) at = at.up();
        l.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.rand.nextFloat() * 360F, 0);
        l.onInitialSpawn(w.getDifficultyForLocation(at), null);
        l.enablePersistence();
        w.spawnEntity(l);
    }

    // ------------------------------------------------------------------ donut arch (DonutArchStructurePiece)
    private static final ThreadLocal<VoronoiGenerator> SPRINKLE_V = ThreadLocal.withInitial(() -> { VoronoiGenerator v = new VoronoiGenerator(0); v.setOffsetAmount(1.0); v.setDistanceType(VoronoiGenerator.DistanceType.euclidean); return v; });

    private static void donut(World w, StructureBoundingBox box, BlockPos center, EnumFacing dir, int width, int frostingType) {
        IBlockState frosting = (frostingType == 1 ? CandyBlocks.BLOCK_OF_VANILLA_FROSTING : frostingType == 2 ? CandyBlocks.BLOCK_OF_CHOCOLATE_FROSTING : CandyBlocks.BLOCK_OF_FROSTING).getDefaultState();
        IBlockState dough = CandyBlocks.DOUGH_BLOCK.getDefaultState();
        Block[] sprinkles = {CandyBlocks.RED_ROCK_CANDY, CandyBlocks.PURPLE_ROCK_CANDY, CandyBlocks.YELLOW_ROCK_CANDY, CandyBlocks.LIGHT_BLUE_ROCK_CANDY, CandyBlocks.LIME_ROCK_CANDY, CandyBlocks.ORANGE_ROCK_CANDY, CandyBlocks.WHITE_ROCK_CANDY};
        VoronoiGenerator v = SPRINKLE_V.get();
        v.setSeed(w.getSeed());
        boolean axisX = dir.getAxis() == EnumFacing.Axis.X;
        double outer = width * width, inner = Math.pow(width * 0.6, 2);
        for (int x = box.minX; x <= box.maxX; x++) for (int z = box.minZ; z <= box.maxZ; z++) {
            if (CaveBiomeMap.get(w.getSeed(), x, 30, z) != B) continue;
            for (int y = Math.max(2, center.getY() - width - 1); y <= Math.min(250, center.getY() + width + 1); y++) {
                double fwdN = (ACMath.sampleNoise2D(axisX ? z : x, y, 20) + 1.0D) * 0.5D;
                double length = (15 - 4 * fwdN) * 0.7;
                double frostN = (ACMath.sampleNoise2D(axisX ? z : x, y, 10) + 1.0D) * 0.5D;
                double px = x + 0.5 - (axisX ? center.getX() : x + 0.5), py = y + 0.5 - center.getY(), pz = z + 0.5 - (axisX ? z + 0.5 : center.getZ());
                double distSides = px * px + py * py + pz * pz;
                double fwd = Math.abs(axisX ? center.getZ() - z : center.getX() - x);
                if (fwd >= length) continue;
                double depth;
                switch (dir) {
                    case NORTH: depth = center.getX() - x; break;
                    case EAST: depth = z - center.getZ(); break;
                    case SOUTH: depth = x - center.getX(); break;
                    default: depth = center.getZ() - z;
                }
                boolean frosted = depth >= 2 + frostN * 4;
                double shrink = frosted ? 0 : 25;
                double c = fwd / length;
                float sm = ACMath.smin((float) (c * c), 1.0F, 0.3F);
                if (distSides < (outer - shrink) * (1F - sm) && distSides > (inner + shrink) * (sm + 0.5F)) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (w.getBlockState(p).getBlock() == Blocks.BEDROCK) continue;
                    IBlockState s = dough;
                    if (frosted) {
                        s = frosting;
                        VoronoiGenerator.VoronoiInfo info = v.get3(x * 0.3F, y * 0.3F, z * 0.3F);
                        if (info.distance() < 0.5F && Math.abs(ACMath.sampleNoise3D(x + 3334, y - 200, z + 22223, 1.0F)) < 0.1)
                            s = sprinkles[MathHelper.clamp((int) ((info.hash() + 1.0F) * 0.5F * sprinkles.length), 0, sprinkles.length - 1)].getDefaultState();
                    }
                    w.setBlockState(p, s, 2);
                }
            }
        }
    }
}
