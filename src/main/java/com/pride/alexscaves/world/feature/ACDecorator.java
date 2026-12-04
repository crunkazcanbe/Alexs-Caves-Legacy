package com.pride.alexscaves.world.feature;

import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.block.ACFacingBlock;
import com.pride.alexscaves.block.ACStateBlocks;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/** Per-chunk decoration of cave biomes (the 1.20 biome features, re-implemented for 1.12 populate). */
public final class ACDecorator {
    private ACDecorator() {}

    public static void decorate(World w, Random r, int chunkX, int chunkZ) {
        if (!CaveBiomeMap.dimensionAllowed(w.provider.getDimension())) return;
        int bx = (chunkX << 4) + 8, bz = (chunkZ << 4) + 8;
        CaveBiomeMap.Sample s = CaveBiomeMap.sampleColumn(w.getSeed(), bx + 8, bz + 8);
        if (s == null) return;
        if (s.biome == CaveBiome.PRIMORDIAL_CAVES) primordial(w, r, bx, bz);
        else if (s.biome == CaveBiome.MAGNETIC_CAVES) magnetic(w, r, bx, bz);
        else com.pride.alexscaves.biome.BiomeModules.decorate(s.biome, w, r, bx, bz);
    }

    /** Random (x,z) in the populate window, then the first floor (air above solid) scanning down from a random height. */
    public static BlockPos floor(World w, Random r, int bx, int bz) {
        int x = bx + r.nextInt(16), z = bz + r.nextInt(16);
        int y = 8 + r.nextInt(Math.max(1, ACConfig.caveBiomeTopY - 8));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        boolean seenAir = false;
        for (; p.getY() > 3; p.move(EnumFacing.DOWN)) {
            boolean air = w.isAirBlock(p);
            if (air) seenAir = true;
            else if (seenAir && w.getBlockState(p).getMaterial().isSolid()) return p.up().toImmutable();
        }
        return null;
    }

    public static BlockPos ceiling(World w, Random r, int bx, int bz) {
        int x = bx + r.nextInt(16), z = bz + r.nextInt(16);
        int y = 6 + r.nextInt(Math.max(1, ACConfig.caveBiomeTopY - 10));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        boolean seenAir = false;
        for (; p.getY() < ACConfig.caveBiomeTopY + 2; p.move(EnumFacing.UP)) {
            boolean air = w.isAirBlock(p);
            if (air) seenAir = true;
            else if (seenAir && w.getBlockState(p).getMaterial().isSolid()) return p.down().toImmutable();
        }
        return null;
    }

    public static boolean inBiome(World w, BlockPos p, CaveBiome b) {
        return p != null && CaveBiomeMap.get(w.getSeed(), p.getX(), p.getY(), p.getZ()) == b;
    }

    // ------------------------------------------------------------------ Primordial Caves
    private static void primordial(World w, Random r, int bx, int bz) {
        CaveBiome b = CaveBiome.PRIMORDIAL_CAVES;
        for (int i = 0; i < 48; i++) { // primordial_caves_grass
            BlockPos p = floor(w, r, bx, bz);
            if (!inBiome(w, p, b) || w.getBlockState(p.down()).getBlock() != Blocks.GRASS) continue;
            int roll = r.nextInt(10);
            if (roll < 6) w.setBlockState(p, Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, r.nextInt(4) == 0 ? BlockTallGrass.EnumType.FERN : BlockTallGrass.EnumType.GRASS), 2);
            else if (roll < 8 && w.isAirBlock(p.up())) ACStateBlocks.CurlyFern.place(w, p, EnumFacing.getHorizontal(r.nextInt(4)), ACBlocks.CURLY_FERN);
            else if (roll < 9) w.setBlockState(p, ACBlocks.FIDDLEHEAD.getDefaultState(), 2);
            else w.setBlockState(p, ACBlocks.TREE_STAR.getDefaultState(), 2);
        }
        for (int i = 0; i < 3; i++) { // pewen_tree
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) ACTrees.pewenTree(w, r, p, false);
        }
        for (int i = 0; i < 2; i++) { // ancient_tree
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) ACTrees.ancientTree(w, r, p, false);
        }
        if (r.nextInt(6) == 0) { BlockPos p = floor(w, r, bx, bz); if (inBiome(w, p, b)) ACTrees.giantAncientTree(w, r, p); }
        for (int i = 0; i < 3; i++) { // cycad
            BlockPos p = floor(w, r, bx, bz);
            if (!inBiome(w, p, b) || !ACTrees.isDirt(w.getBlockState(p.down()))) continue;
            int h = 1 + r.nextInt(3);
            for (int k = 0; k < h && w.isAirBlock(p.up(k)); k++) w.setBlockState(p.up(k), ACBlocks.CYCAD.getDefaultState(), 2);
        }
        if (r.nextInt(2) == 0) { // flytrap
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b) && ACTrees.isDirt(w.getBlockState(p.down()))) w.setBlockState(p, ACBlocks.FLYTRAP.getDefaultState(), 2);
        }
        for (int i = 0; i < 10; i++) { // archaic_vine
            BlockPos p = ceiling(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            int len = 2 + r.nextInt(10);
            for (int k = 0; k < len; k++) {
                BlockPos q = p.down(k);
                if (!w.isAirBlock(q) || !w.isAirBlock(q.down())) { if (k > 0) w.setBlockState(p.down(k - 1), ACBlocks.ARCHAIC_VINE.getDefaultState(), 2); break; }
                w.setBlockState(q, (k == len - 1 ? ACBlocks.ARCHAIC_VINE : ACBlocks.ARCHAIC_VINE_PLANT).getDefaultState(), 2);
            }
        }
        for (int i = 0; i < 2; i++) { // ambersol: glowing amber "suns" hanging from the ceiling
            BlockPos p = ceiling(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            int rad = 1 + r.nextInt(2);
            for (BlockPos q : BlockPos.getAllInBox(p.add(-rad, -rad, -rad), p.add(rad, 0, rad))) {
                if (q.distanceSq(p) <= rad * rad + r.nextFloat() && (w.isAirBlock(q) || w.getBlockState(q).getBlock() == ACBlocks.LIMESTONE)) w.setBlockState(q, (q.distanceSq(p) < 1.1 ? ACBlocks.AMBERSOL : ACBlocks.AMBER).getDefaultState(), 2);
            }
        }
        if (r.nextInt(4) == 0) { // primordial_forest_rock / volcano_boulder
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) boulder(w, r, p, r.nextInt(3) == 0 ? ACBlocks.FLOOD_BASALT.getDefaultState() : Blocks.MOSSY_COBBLESTONE.getDefaultState(), 1 + r.nextInt(2));
        }
        if (r.nextInt(18) == 0) { // amber_monolith
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) { int h = 3 + r.nextInt(3); for (int k = 0; k < h; k++) w.setBlockState(p.up(k), ACBlocks.AMBER_MONOLITH.getDefaultState(), 2); }
        }
        if (r.nextInt(45) == 0) { // small volcano: basalt cone, primal magma crater, volcanic core inside
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) volcano(w, r, p);
        }
        if (r.nextInt(10) == 0) { // primordial_caves_lake
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b)) lake(w, r, p.down());
        }
        if (r.nextInt(7) == 0) { // cave paintings on limestone walls
            for (int t = 0; t < 30; t++) {
                BlockPos p = floor(w, r, bx, bz);
                if (p == null) break;
                EnumFacing d = EnumFacing.getHorizontal(r.nextInt(4));
                BlockPos wall = p.up(1 + r.nextInt(2)).offset(d);
                if (w.getBlockState(wall).getBlock() == ACBlocks.LIMESTONE && w.isAirBlock(wall.offset(d.getOpposite()))) {
                    Block painting = ACBlocks.CAVE_PAINTINGS[r.nextInt(ACBlocks.CAVE_PAINTINGS.length)];
                    w.setBlockState(wall, painting.getDefaultState().withProperty(ACFacingBlock.FACING, d.getOpposite()), 2);
                    break;
                }
            }
        }
        if (r.nextInt(14) == 0) { // dinosaur nests
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b) && ACTrees.isDirt(w.getBlockState(p.down()))) {
                Block[] eggs = {ACBlocks.SUBTERRANODON_EGG, ACBlocks.VALLUMRAPTOR_EGG, ACBlocks.GROTTOCERATOPS_EGG, ACBlocks.TREMORSAURUS_EGG, ACBlocks.RELICHEIRUS_EGG};
                Block egg = eggs[r.nextInt(eggs.length)];
                for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -1, -1), p.add(1, -1, 1))) if (w.getBlockState(q).getMaterial().isSolid()) w.setBlockState(q, Blocks.HAY_BLOCK.getDefaultState(), 2);
                w.setBlockState(p, egg.getDefaultState(), 2);
            }
        }
    }

    private static void volcano(World w, Random r, BlockPos base) {
        int h = 6 + r.nextInt(4);
        for (int y = 0; y < h; y++) {
            double rad = (h - y) * 0.8 + 1;
            for (int x = (int) -rad; x <= rad; x++) for (int z = (int) -rad; z <= rad; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > rad + r.nextFloat() * 0.5) continue;
                BlockPos q = base.add(x, y, z);
                if (!w.isAirBlock(q) && w.getBlockState(q).getMaterial() != Material.PLANTS && w.getBlockState(q).getMaterial() != Material.VINE) continue;
                boolean crater = y >= h - 2 && d < 1.6;
                w.setBlockState(q, crater ? (y == h - 1 ? ACBlocks.PRIMAL_MAGMA.getDefaultState() : ACBlocks.PRIMAL_MAGMA.getDefaultState()) : ACBlocks.FLOOD_BASALT.getDefaultState(), 2);
            }
        }
        w.setBlockState(base.up(h / 2), ACBlocks.VOLCANIC_CORE.getDefaultState(), 2);
    }

    private static void boulder(World w, Random r, BlockPos c, IBlockState st, int rad) {
        for (BlockPos q : BlockPos.getAllInBox(c.add(-rad, -rad, -rad), c.add(rad, rad, rad))) {
            if (q.distanceSq(c) <= rad * rad + r.nextFloat() * 2 && (w.isAirBlock(q) || w.getBlockState(q).getMaterial() == Material.PLANTS || w.getBlockState(q).getMaterial() == Material.VINE)) w.setBlockState(q, st, 2);
        }
    }

    private static void lake(World w, Random r, BlockPos c) {
        int rx = 3 + r.nextInt(3), rz = 3 + r.nextInt(3);
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            double d = (x * x) / (double) (rx * rx) + (z * z) / (double) (rz * rz);
            if (d > 1) continue;
            BlockPos top = c.add(x, 0, z);
            int depth = d < 0.4 ? 2 : 1;
            boolean sealed = true;
            for (int k = 0; k < depth; k++) {
                BlockPos q = top.down(k);
                for (EnumFacing f : EnumFacing.HORIZONTALS) { BlockPos n = q.offset(f); if (w.isAirBlock(n) && !(Math.abs(x + f.getFrontOffsetX()) <= rx && Math.abs(z + f.getFrontOffsetZ()) <= rz)) sealed = false; }
                if (!w.getBlockState(q.down()).getMaterial().isSolid()) sealed = false;
            }
            if (!sealed) continue;
            for (int k = 0; k < depth; k++) w.setBlockState(top.down(k), Blocks.WATER.getDefaultState(), 2);
            w.setBlockToAir(top.up());
            if (w.getBlockState(top.down(depth)).getBlock() == Blocks.DIRT || w.getBlockState(top.down(depth)).getBlock() == Blocks.GRASS) w.setBlockState(top.down(depth), Blocks.SAND.getDefaultState(), 2);
        }
    }

    // ------------------------------------------------------------------ Magnetic Caves
    private static void magnetic(World w, Random r, int bx, int bz) {
        CaveBiome b = CaveBiome.MAGNETIC_CAVES;
        for (int i = 0; i < 4; i++) { // scarlet / azure magnetic nodes on floors and ceilings
            boolean ceiling = r.nextBoolean();
            BlockPos p = ceiling ? ceiling(w, r, bx, bz) : floor(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            boolean azure = r.nextBoolean();
            magneticNode(w, r, p, ceiling ? EnumFacing.DOWN : EnumFacing.UP, azure);
        }
        for (int i = 0; i < 10; i++) { // galena spires up and down
            boolean ceiling = r.nextBoolean();
            BlockPos p = ceiling ? ceiling(w, r, bx, bz) : floor(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            int h = 1 + r.nextInt(4);
            for (int k = 0; k < h; k++) {
                BlockPos q = ceiling ? p.down(k) : p.up(k);
                if (!w.isAirBlock(q)) break;
                w.setBlockState(q, ACBlocks.GALENA_SPIRE.getDefaultState().withProperty(ACStateBlocks.Spire.DOWN, ceiling), 2);
            }
        }
        for (int i = 0; i < 3; i++) { // tesla_bulb hanging from spires
            BlockPos p = ceiling(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            int h = r.nextInt(3);
            for (int k = 0; k < h; k++) if (w.isAirBlock(p.down(k))) w.setBlockState(p.down(k), ACBlocks.GALENA_SPIRE.getDefaultState().withProperty(ACStateBlocks.Spire.DOWN, true), 2);
            if (w.isAirBlock(p.down(h))) w.setBlockState(p.down(h), ACBlocks.TESLA_BULB.getDefaultState().withProperty(ACStateBlocks.Spire.DOWN, true), 2);
        }
        for (int i = 0; i < 2; i++) { // metal_swarf piles
            BlockPos p = floor(w, r, bx, bz);
            if (!inBiome(w, p, b)) continue;
            for (BlockPos q : BlockPos.getAllInBox(p.add(-2, -1, -2), p.add(2, 0, 2))) {
                if (r.nextInt(3) != 0 && w.getBlockState(q).getBlock() == ACBlocks.GALENA && w.isAirBlock(q.up())) w.setBlockState(q, ACBlocks.METAL_SWARF.getDefaultState(), 2);
            }
        }
        for (int i = 0; i < 6; i++) { // galena_iron_ore
            BlockPos p = new BlockPos(bx + r.nextInt(16), 6 + r.nextInt(Math.max(1, ACConfig.caveBiomeTopY - 6)), bz + r.nextInt(16));
            for (int k = 0; k < 6; k++) {
                BlockPos q = p.add(r.nextInt(3) - 1, r.nextInt(3) - 1, r.nextInt(3) - 1);
                if (w.getBlockState(q).getBlock() == ACBlocks.GALENA) w.setBlockState(q, ACBlocks.GALENA_IRON_ORE.getDefaultState(), 2);
            }
        }
        if (r.nextInt(4) == 0) { // floating galena orbs
            for (int t = 0; t < 10; t++) {
                BlockPos p = new BlockPos(bx + 4 + r.nextInt(8), 14 + r.nextInt(Math.max(1, ACConfig.caveBiomeTopY - 20)), bz + 4 + r.nextInt(8));
                if (!inBiome(w, p, b) || !w.isAirBlock(p) || !w.isAirBlock(p.down(4)) || !w.isAirBlock(p.up(4))) continue;
                int rad = 2 + r.nextInt(2);
                double eq = rad;
                for (BlockPos q : BlockPos.getAllInBox(p.add(-rad, -rad, -rad), p.add(rad, rad, rad))) {
                    if (q.distanceSq(p) <= eq * eq + r.nextFloat() * 2 && w.isAirBlock(q)) w.setBlockState(q, (r.nextInt(6) == 0 ? ACBlocks.ENERGIZED_GALENA_NEUTRAL : ACBlocks.GALENA).getDefaultState(), 2);
                }
                break;
            }
        }
        if (r.nextInt(3) == 0) { // magnetic lights on walls
            BlockPos p = floor(w, r, bx, bz);
            if (inBiome(w, p, b) && w.isAirBlock(p)) w.setBlockState(p, ACBlocks.MAGNETIC_LIGHT.getDefaultState().withProperty(ACFacingBlock.FACING, EnumFacing.UP), 2);
        }
    }

    /** MagneticNodeFeature: a cluster of neodymium pillars (3-5 tall) tipped with glowing nodes. */
    static void magneticNode(World w, Random r, BlockPos pos, EnumFacing dir, boolean azure) {
        Block pillar = azure ? ACBlocks.AZURE_NEODYMIUM_PILLAR : ACBlocks.SCARLET_NEODYMIUM_PILLAR;
        Block node = azure ? ACBlocks.AZURE_NEODYMIUM_NODE : ACBlocks.SCARLET_NEODYMIUM_NODE;
        int center = 3 + r.nextInt(3);
        pillar(w, r, pos, pillar, node, dir, center);
        for (int k = 0; k < 2 + r.nextInt(3); k++) {
            BlockPos at = pos.add(r.nextInt(4) - 2, 0, r.nextInt(4) - 2);
            int manhattan = Math.abs(at.getX() - pos.getX()) + Math.abs(at.getZ() - pos.getZ());
            if (manhattan > 0) pillar(w, r, at, pillar, node, dir, Math.max(center - manhattan - r.nextInt(2), 1) + 2);
        }
    }

    private static void pillar(World w, Random r, BlockPos pos, Block pillar, Block node, EnumFacing dir, int h) {
        BlockPos begin = pos;
        int j = 0;
        while (j < 5 && w.isAirBlock(begin)) { j++; begin = begin.offset(dir.getOpposite()); }
        BlockPos stop = pos.offset(dir, h);
        int guard = 0;
        while (!begin.equals(stop) && guard++ < 16) {
            begin = begin.offset(dir);
            if (w.isAirBlock(begin)) w.setBlockState(begin, pillar.getDefaultState().withProperty(ACFacingBlock.FACING, dir), 2);
            if (r.nextInt(3) == 0) {
                EnumFacing off = EnumFacing.random(r);
                if (off.getAxis() != dir.getAxis() && w.isAirBlock(begin.offset(off))) w.setBlockState(begin.offset(off), node.getDefaultState().withProperty(ACFacingBlock.FACING, off), 2);
            }
        }
        if (w.isAirBlock(begin.offset(dir))) w.setBlockState(begin.offset(dir), node.getDefaultState().withProperty(ACFacingBlock.FACING, dir), 2);
    }
}
