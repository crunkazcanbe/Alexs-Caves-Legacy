package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import com.pride.alexscaves.world.feature.ACDecorator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Candy Cavity features (the biome's feature list) + its structures, run on chunk populate. */
public final class CandyFeatures {
    private CandyFeatures() {}

    static final EnumFacing[] HORIZONTAL = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
    static final CaveBiome B = CaveBiome.CANDY_CAVITY;

    static boolean replaceable(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.getMaterial().isReplaceable() && !s.getMaterial().isLiquid() || s.getBlock().isAir(s, w, p); }
    static boolean is(World w, BlockPos p, Block b) { return w.getBlockState(p).getBlock() == b; }
    static boolean frosted(World w, BlockPos p) { return is(w, p, CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE); }
    static boolean cakeOrChoc(World w, BlockPos p) { Block b = w.getBlockState(p).getBlock(); return b == CandyBlocks.CAKE_LAYER || b == CandyBlocks.BLOCK_OF_CHOCOLATE; }
    static void set(World w, BlockPos p, IBlockState s) { w.setBlockState(p, s, 2); }

    public static void decorate(World w, Random r, int bx, int bz) {
        StructureBoundingBox box = new StructureBoundingBox(bx, 1, bz, bx + 15, 255, bz + 15);
        CandyStructures.place(w, box);
        if (r.nextInt(28) == 0) candyRuins(w, r, bx, bz, box);
        if (r.nextInt(12) == 0) gobstopperGeode(w, r, bx, bz);
        for (int i = 0; i < 24; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) sweetPuff(w, r, p); }
        for (int i = 0; i < 2; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) sprinklesPile(w, r, p); }
        if (r.nextInt(2) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) peppermintPatch(w, r, p); }
        { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) sundropPatch(w, r, p); }
        int scoops = (int) Math.max(0, (ACMath.sampleNoise2D(bx, bz, 300F) + 0.3F) * 4);
        for (int i = 0; i < scoops; i++) {
            BlockPos p = ACDecorator.floor(w, r, bx, bz);
            Block ice = new Block[]{CandyBlocks.VANILLA_ICE_CREAM, CandyBlocks.CHOCOLATE_ICE_CREAM, CandyBlocks.SWEETBERRY_ICE_CREAM}[r.nextInt(3)];
            if (ACDecorator.inBiome(w, p, B)) iceCreamScoop(w, r, p.down(), ice);
        }
        for (int i = 0; i < r.nextInt(3); i++) { BlockPos p = ACDecorator.ceiling(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) ceilingIceCreamCone(w, r, p); }
        for (int i = 0; i < 4; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) lollipop(w, r, p.down(), box); }
        if (r.nextInt(2) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) licorootTreeWithSprouts(w, r, p); }
        int canes = (int) Math.max(0, (ACMath.sampleNoise2D(bx + 77, bz - 77, 65F) + 0.2F) * 6);
        for (int i = 0; i < canes; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) candyCane(w, r, p.down()); }
        if (r.nextInt(10) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) spilledIceCreamCone(w, r, p); }
        for (int i = 0; i < 20; i++) cookieShelf(w, r, randomAir(w, r, bx, bz));
        for (int i = 0; i < 50; i++) encrustedPeppermint(w, r, randomAir(w, r, bx, bz));
        for (int i = 0; i < 10; i++) floatingGummyRing(w, r, randomAir(w, r, bx, bz));
        for (int i = 0; i < 3; i++) ceilingFrostmint(w, r, randomAir(w, r, bx, bz));
    }

    static BlockPos randomAir(World w, Random r, int bx, int bz) {
        BlockPos p = new BlockPos(bx + r.nextInt(16), 6 + r.nextInt(52), bz + r.nextInt(16));
        return w.isAirBlock(p) && ACDecorator.inBiome(w, p, B) ? p : null;
    }

    // ------------------------------------------------------------------ ground scatter
    private static BlockPos dropToFrosted(World w, BlockPos offset) {
        while (w.isAirBlock(offset) && offset.getY() > 1) offset = offset.down();
        return frosted(w, offset) && w.isAirBlock(offset.up()) ? offset.up() : null;
    }

    static void sweetPuff(World w, Random r, BlockPos below) {
        for (int i = 0; i < 3 + r.nextInt(3); i++) {
            BlockPos p = dropToFrosted(w, below.add(r.nextInt(8) - 4, 1, r.nextInt(8) - 4));
            if (p != null) set(w, p, (r.nextFloat() < 0.15F ? CandyBlocks.LOLLIPOP_BUNCH : CandyBlocks.SWEET_PUFF).getDefaultState());
        }
    }

    static void sprinklesPile(World w, Random r, BlockPos below) {
        for (int i = 0; i < 6 + r.nextInt(7); i++) {
            BlockPos p = dropToFrosted(w, below.add(r.nextInt(8) - 4, 1, r.nextInt(8) - 4));
            if (p != null) set(w, p, CandyBlocks.SPRINKLES.getDefaultState().withProperty(CandyBlocks.AMOUNT, 1 + r.nextInt(4)));
        }
    }

    static void peppermintPatch(World w, Random r, BlockPos below) {
        for (int i = 0; i < 4 + r.nextInt(6); i++) {
            BlockPos p = dropToFrosted(w, below.add(r.nextInt(6) - 3, 1, r.nextInt(6) - 3));
            if (p == null) continue;
            float f = r.nextFloat();
            set(w, p, f < 0.1F ? CandyBlocks.LICOROOT_SPROUT.getDefaultState()
                    : (f < 0.6F ? CandyBlocks.SMALL_PEPPERMINT : CandyBlocks.LARGE_PEPPERMINT).getDefaultState().withProperty(CandyBlocks.FACING6, EnumFacing.UP));
        }
    }

    static void sundropPatch(World w, Random r, BlockPos below) {
        for (int i = 0; i < 3 + r.nextInt(4); i++) {
            BlockPos p = dropToFrosted(w, below.add(r.nextInt(12) - 6, 1, r.nextInt(12) - 6));
            if (p != null) set(w, p, CandyBlocks.SUNDROP.getDefaultState().withProperty(CandyBlocks.FACING6, EnumFacing.UP));
        }
    }

    static void candyCane(World w, Random r, BlockPos genAt) {
        if (!frosted(w, genAt)) return;
        genAt = genAt.up();
        EnumFacing dir = HORIZONTAL[r.nextInt(4)];
        int h = 3 + r.nextInt(3);
        for (int i = 0; i <= h; i++) if (!replaceable(w, genAt.offset(dir, i).up(h))) return;
        for (int i = 0; i < h; i++) if (!replaceable(w, genAt.up(i))) return;
        for (int i = 0; i <= h; i++) set(w, genAt.up(i), CandyBlocks.CANDY_CANE_POLE.getDefaultState());
        set(w, genAt.up(h).offset(dir), CandyBlocks.CANDY_CANE_POLE.getDefaultState());
        for (int i = 0; i < 6 + r.nextInt(7); i++) {
            BlockPos p = dropToFrosted(w, genAt.add(r.nextInt(8) - 4, 2, r.nextInt(8) - 4));
            if (p != null) set(w, p, CandyBlocks.CANDY_CANE.getDefaultState().withProperty(CandyBlocks.FACING4, HORIZONTAL[r.nextInt(4)]).withProperty(CandyBlocks.AMOUNT, 1 + r.nextInt(4)));
        }
    }

    // ------------------------------------------------------------------ ice cream
    static void iceCreamScoop(World w, Random r, BlockPos genAt, Block ice) {
        IBlockState below = w.getBlockState(genAt);
        int pileHeight = 6 + r.nextInt(3), pileWidth = 2 + r.nextInt(3);
        if (below.getBlock() instanceof CandyBlocks.IceCream) { pileHeight -= 2; }
        else if (!frosted(w, genAt)) return;
        long seed = MathHelper.getPositionRandom(new BlockPos(genAt.getX(), 0, genAt.getZ()));
        int xo = (int) MathHelper.clamp((((seed & 15L) / 15.0F) - 0.5D) * 6, -3, 3);
        int zo = (int) MathHelper.clamp((((seed >> 8 & 15L) / 15.0F) - 0.5D) * 6, -3, 3);
        genAt = genAt.add(xo, 2, zo);
        double fat = Math.pow(pileWidth, 2.5D);
        for (int x = -pileWidth; x <= pileWidth; x++) for (int z = -pileWidth; z <= pileWidth; z++) {
            int yAdd = pileHeight, minFall = -3 - r.nextInt(5);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(genAt.getX() + x, genAt.getY() + yAdd, genAt.getZ() + z);
            boolean placed = false;
            while (yAdd > 0 || replaceable(w, pos.down()) && pos.getY() > 1 && yAdd > minFall) {
                pos.setPos(genAt.getX() + x, genAt.getY() + yAdd, genAt.getZ() + z);
                double dx = x, dz = z, dy = yAdd >= 0 ? yAdd : 0;
                double dist = dx * dx + dy * dy + dz * dz;
                IBlockState rep = w.getBlockState(pos);
                if ((replaceable(w, pos) || rep.getBlock() == CandyBlocks.GIANT_SWEETBERRY) && dist < fat) { set(w, pos, ice.getDefaultState()); placed = true; }
                yAdd--;
            }
            if (placed && w.getBlockState(pos).getBlock() == ice) {
                IBlockState b = w.getBlockState(pos.down());
                set(w, pos, ice.getDefaultState().withProperty(CandyBlocks.ICE_TYPE, b.getBlock() == ice ? 0 : b.isSideSolid(w, pos.down(), EnumFacing.UP) ? 1 : 2));
            }
        }
        // fix the type of every scoop block (stacked = 0)
        for (BlockPos p : BlockPos.getAllInBox(genAt.add(-pileWidth, -8, -pileWidth), genAt.add(pileWidth, pileHeight, pileWidth))) {
            IBlockState s = w.getBlockState(p);
            if (s.getBlock() != ice) continue;
            IBlockState b = w.getBlockState(p.down());
            set(w, p, s.withProperty(CandyBlocks.ICE_TYPE, b.getBlock() == ice ? 0 : b.isSideSolid(w, p.down(), EnumFacing.UP) ? 1 : 2));
        }
        if (r.nextFloat() < 0.5F) {
            BlockPos p = genAt.up(pileHeight + 1);
            while (p.getY() > genAt.getY() && w.isAirBlock(p.down())) p = p.down();
            if (w.isAirBlock(p)) set(w, p, CandyBlocks.GIANT_SWEETBERRY.getDefaultState().withProperty(CandyBlocks.ROTATION8, r.nextInt(7)));
        }
    }

    static void ceilingIceCreamCone(World w, Random r, BlockPos blockpos) {
        int type = r.nextInt(3);
        Block ice = type == 1 ? CandyBlocks.CHOCOLATE_ICE_CREAM : type == 2 ? CandyBlocks.SWEETBERRY_ICE_CREAM : CandyBlocks.VANILLA_ICE_CREAM;
        if (!cakeOrChoc(w, blockpos.up())) return;
        int radius = 3 + r.nextInt(3);
        int len = radius + 6 + r.nextInt(6);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 5; y > -len; y--) {
            boolean stair = false;
            int shrink = radius <= 1 ? 2 : len / 3;
            if (((y - 1) % shrink == 0 || len - y < 2) && y < 0 || y == -1) stair = true;
            if (y == -1) radius--;
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                pos.setPos(blockpos.getX() + x, blockpos.getY() + y, blockpos.getZ() + z);
                double d = x * x + z * z;
                if (d >= radius * radius || !replaceable(w, pos)) continue;
                if (y >= 0) {
                    if (y != 5 || r.nextBoolean()) set(w, pos, ice.getDefaultState().withProperty(CandyBlocks.ICE_TYPE, 2));
                } else if (Math.sqrt(d) >= radius - 1.0D) {
                    if (stair && radius > 1) {
                        float angle = 180 - (float) (MathHelper.atan2(x, z) * (180F / Math.PI));
                        EnumFacing f = EnumFacing.fromAngle(angle);
                        BlockStairs.EnumShape shape = Math.abs((((angle % 90) + 90) % 90) - 45) < 10 ? BlockStairs.EnumShape.OUTER_LEFT : BlockStairs.EnumShape.STRAIGHT;
                        set(w, pos, CandyBlocks.WAFER_COOKIE_STAIRS.getDefaultState().withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.TOP).withProperty(BlockStairs.SHAPE, shape).withProperty(BlockStairs.FACING, f));
                    } else set(w, pos, CandyBlocks.WAFER_COOKIE_BLOCK.getDefaultState());
                }
            }
            if (stair) radius--;
            if (radius < 0) break;
        }
    }

    static void spilledIceCreamCone(World w, Random r, BlockPos genAt) {
        if (!frosted(w, genAt.down())) return;
        int type = r.nextInt(3);
        Block ice = type == 2 ? CandyBlocks.SWEETBERRY_ICE_CREAM : type == 1 ? CandyBlocks.CHOCOLATE_ICE_CREAM : CandyBlocks.VANILLA_ICE_CREAM;
        EnumFacing dir = HORIZONTAL[r.nextInt(4)];
        int shape = 0;
        if (r.nextFloat() < 0.33F && replaceable(w, genAt.offset(dir)) && replaceable(w, genAt.offset(dir, 2))) shape = 1;
        else if (r.nextFloat() < 0.66F && replaceable(w, genAt.offset(dir)) && replaceable(w, genAt.offset(dir).up()) && replaceable(w, genAt.offset(dir, 2).up())) shape = 2;
        set(w, genAt, ice.getDefaultState().withProperty(CandyBlocks.ICE_TYPE, 1));
        IBlockState stairs = CandyBlocks.WAFER_COOKIE_STAIRS.getDefaultState();
        switch (shape) {
            case 0: set(w, genAt.up(), CandyBlocks.WAFER_COOKIE_BLOCK.getDefaultState()); set(w, genAt.up(2), CandyBlocks.WAFER_COOKIE_WALL.getDefaultState()); break;
            case 1: set(w, genAt.offset(dir), CandyBlocks.WAFER_COOKIE_BLOCK.getDefaultState()); set(w, genAt.offset(dir, 2), stairs.withProperty(BlockStairs.FACING, dir.getOpposite())); break;
            default:
                set(w, genAt.offset(dir), stairs.withProperty(BlockStairs.FACING, dir.getOpposite()).withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.TOP));
                set(w, genAt.offset(dir).up(), stairs.withProperty(BlockStairs.FACING, dir));
                set(w, genAt.offset(dir, 2).up(), stairs.withProperty(BlockStairs.FACING, dir.getOpposite()).withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.TOP));
        }
    }

    // ------------------------------------------------------------------ walls / ceilings
    static void cookieShelf(World w, Random r, BlockPos pos) {
        if (pos == null) return;
        if (tryCookie(w, r, pos)) {
            if (r.nextBoolean()) tryCookie(w, r, pos.up(2 + r.nextInt(3)));
            if (r.nextBoolean()) tryCookie(w, r, pos.down(2 + r.nextInt(3)));
        }
    }

    private static boolean tryCookie(World w, Random r, BlockPos pos) {
        if (!w.isAirBlock(pos)) return false;
        List<EnumFacing> dirs = new ArrayList<>();
        for (EnumFacing f : HORIZONTAL) if (sameChunk(pos, pos.offset(f)) && cakeOrChoc(w, pos.offset(f))) dirs.add(f.getOpposite());
        if (dirs.isEmpty()) return false;
        EnumFacing d = dirs.get(dirs.size() <= 1 ? 0 : r.nextInt(dirs.size() - 1));
        int rad = 4 + r.nextInt(3);
        BlockPos c = pos.offset(d.getOpposite(), rad / 3);
        double rsq = Math.pow(rad, 1.5F);
        for (BlockPos p : BlockPos.getAllInBox(c.add(-rad, 0, -rad), c.add(rad, 0, rad))) {
            if (p.distanceSq(c) <= rsq && Math.abs(p.getX() - c.getX()) != rad && Math.abs(p.getZ() - c.getZ()) != rad && w.getBlockState(p).getBlock() != Blocks.BEDROCK)
                set(w, p, CandyBlocks.COOKIE_BLOCK.getDefaultState());
        }
        return true;
    }

    static boolean sameChunk(BlockPos a, BlockPos b) { return a.getX() >> 4 == b.getX() >> 4 && a.getZ() >> 4 == b.getZ() >> 4; }

    static void encrustedPeppermint(World w, Random r, BlockPos pos) {
        if (pos == null) return;
        List<EnumFacing> dirs = new ArrayList<>();
        for (EnumFacing f : EnumFacing.values()) if (sameChunk(pos, pos.offset(f)) && is(w, pos.offset(f), CandyBlocks.CAKE_LAYER)) dirs.add(f.getOpposite());
        if (dirs.isEmpty()) return;
        EnumFacing d = dirs.get(dirs.size() <= 1 ? 0 : r.nextInt(dirs.size() - 1));
        set(w, pos, (r.nextFloat() > 0.7F ? CandyBlocks.LARGE_PEPPERMINT : CandyBlocks.SMALL_PEPPERMINT).getDefaultState().withProperty(CandyBlocks.FACING6, d));
    }

    static boolean aboveSoda(World w, BlockPos p) {
        BlockPos.MutableBlockPos s = new BlockPos.MutableBlockPos(p);
        for (; s.getY() > 1; s.move(EnumFacing.DOWN)) {
            IBlockState st = w.getBlockState(s);
            if (st.getBlock() == CandyBlocks.PURPLE_SODA) return true;
            if (!st.getBlock().isAir(st, w, s)) return false;
        }
        return false;
    }

    static void floatingGummyRing(World w, Random r, BlockPos pos) {
        if (pos == null || !aboveSoda(w, pos)) return;
        BlockPos.MutableBlockPos s = new BlockPos.MutableBlockPos(pos);
        while (s.getY() > 1 && w.getBlockState(s).getBlock() != CandyBlocks.PURPLE_SODA) s.move(EnumFacing.DOWN);
        boolean sunk = r.nextBoolean();
        if (sunk) while (s.getY() > 1 && w.getBlockState(s).getBlock() == CandyBlocks.PURPLE_SODA) s.move(EnumFacing.DOWN);
        s.move(EnumFacing.UP);
        // ponytail: 1.12 has no fluid-logging, so a "sunk" ring replaces the soda block it sits in
        if (!sunk && !w.isAirBlock(s)) return;
        Block ring = CandyBlocks.GUMMY_RINGS[r.nextInt(4)];
        set(w, s, ring.getDefaultState().withProperty(CandyBlocks.FACING6, EnumFacing.UP).withProperty(CandyBlocks.FLOATING, !sunk));
    }

    static void ceilingFrostmint(World w, Random r, BlockPos origin) {
        if (origin == null || !aboveSoda(w, origin)) return;
        BlockPos.MutableBlockPos s = new BlockPos.MutableBlockPos(origin);
        while (s.getY() < 250 && w.isAirBlock(s)) s.move(EnumFacing.UP);
        if (s.getY() >= 250) return;
        BlockPos top = s.toImmutable();
        for (int l = 0; l < 3; l++) {
            int i = 1 + r.nextInt(2), j = 1 + r.nextInt(2), k = 1 + r.nextInt(2);
            float f = (i + j + k) * 0.333F + 0.5F;
            double rad = f * f;
            for (BlockPos p : BlockPos.getAllInBox(top.add(-i, -j, -k), top.add(i, j, k))) {
                double d = p.distanceSq(top);
                if (d <= rad && r.nextFloat() < 0.75F && cakeOrChoc(w, p)) set(w, p, (d <= rad / 2 ? CandyBlocks.CYAN_ROCK_CANDY : CandyBlocks.WHITE_ROCK_CANDY).getDefaultState());
            }
        }
        for (int n = 0; n < r.nextInt(5); n++) {
            BlockPos o = top.add(r.nextInt(2) - 1, 1, r.nextInt(2) - 1);
            int len = 0, max = 2 + r.nextInt(4);
            while (len <= max) {
                o = o.down();
                if (!w.isAirBlock(o) && !is(w, o, CandyBlocks.FROSTMINT) && len > 1) break;
                if (w.isAirBlock(o)) set(w, o, CandyBlocks.FROSTMINT.getDefaultState().withProperty(CandyBlocks.FROST_TYPE, len == max && r.nextBoolean() ? CandyBlocks.SlabKind.TOP : CandyBlocks.SlabKind.DOUBLE));
                len++;
            }
        }
    }

    // ------------------------------------------------------------------ trees / lollipops
    private static boolean licorootReplaceable(World w, BlockPos p) {
        Block b = w.getBlockState(p).getBlock();
        return (replaceable(w, p) || b == CandyBlocks.LICOROOT_SPROUT || b == CandyBlocks.BLOCK_OF_CHOCOLATE || b == CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE || b == CandyBlocks.LICOROOT_VINE) && b != Blocks.BEDROCK;
    }

    /** LicorootTreeFeature: thick black trunk with branches that spiral up/down and drip vines. */
    public static boolean licorootTree(World w, Random r, BlockPos ground) {
        int center = 3 + r.nextInt(4);
        int h = center + 3 + r.nextInt(5);
        Block below = w.getBlockState(ground.down()).getBlock();
        if (below != CandyBlocks.BLOCK_OF_FROSTED_CHOCOLATE && below != CandyBlocks.BLOCK_OF_CHOCOLATE && below != CandyBlocks.CAKE_LAYER) return false;
        for (int i = 0; i < h; i++) if (!licorootReplaceable(w, ground.up(i))) return false;
        for (BlockPos p : BlockPos.getAllInBox(ground.up(h).add(-2, -1, -2), ground.up(h).add(2, 1, 2))) if (!licorootReplaceable(w, p)) return false;
        BlockPos centerPos = ground.up(center);
        for (EnumFacing d : HORIZONTAL) if (r.nextBoolean()) {
            BlockPos t = centerPos.offset(d).down();
            for (int n = 0; licorootReplaceable(w, t) && n < center + 2; n++) { set(w, t, CandyBlocks.LICOROOT.getDefaultState()); t = t.down(); }
        }
        BlockPos p = ground;
        for (int i = 0; i < h; i++) { set(w, p, CandyBlocks.LICOROOT.getDefaultState()); p = p.up(); }
        boolean any = false;
        for (EnumFacing d : HORIZONTAL) if (r.nextBoolean()) { branch(w, p.down(1 + r.nextInt(2)), r, r.nextInt(6) + 6, d, r.nextInt(2) == 0, r.nextBoolean()); any = true; }
        if (!any) branch(w, p.down(1 + r.nextInt(2)), r, r.nextInt(6) + 6, HORIZONTAL[r.nextInt(3)], r.nextInt(2) == 0, r.nextBoolean());
        return true;
    }

    private static void branch(World w, BlockPos start, Random r, int length, EnumFacing orig, boolean up, boolean propagate) {
        EnumFacing[] dirs = {orig, up ? EnumFacing.UP : EnumFacing.DOWN, orig.rotateY(), up ? EnumFacing.UP : EnumFacing.DOWN};
        int ord = 0, moves = 0, need = (int) Math.floor(length / 4F), i = 0;
        EnumFacing move = dirs[0];
        BlockPos p = start.offset(move);
        boolean split = false;
        while (i < length && licorootReplaceable(w, p)) {
            if (propagate && move.getAxis().isVertical() && !split && r.nextFloat() < 0.6F) { split = true; branch(w, p, r, Math.max(2, length - 2), orig, !up, false); }
            int j = need + (ord == 0 ? 1 : 0);
            if (r.nextFloat() < 0.8F && moves >= j) { moves = 0; ord = (ord + 1) % 4; move = dirs[ord]; }
            else {
                moves++;
                dropVines(w, p, r);
                set(w, p, CandyBlocks.LICOROOT.getDefaultState().withProperty(BlockRotatedPillar.AXIS, move.getAxis()));
            }
            i++;
            p = p.offset(move);
        }
    }

    private static void dropVines(World w, BlockPos from, Random r) {
        if (r.nextFloat() >= 0.8F) return;
        BlockPos v = from.down();
        int len = 1 + r.nextInt(4), i = 0;
        IBlockState vine = CandyBlocks.LICOROOT_VINE.getDefaultState().withProperty(CandyBlocks.FACING6, EnumFacing.DOWN);
        while (i < len && w.isAirBlock(v)) { set(w, v, vine.withProperty(CandyBlocks.END, false)); v = v.down(); i++; }
        if (i > 0) set(w, v.up(), vine.withProperty(CandyBlocks.END, true));
    }

    static void licorootTreeWithSprouts(World w, Random r, BlockPos pos) {
        if (!licorootTree(w, r, pos)) return;
        for (int i = 0; i < 3 + r.nextInt(4); i++) {
            BlockPos p = pos.add(r.nextInt(12) - 6, r.nextInt(12), r.nextInt(12) - 6);
            while (w.isAirBlock(p) && p.getY() > 1) p = p.down();
            if (frosted(w, p) && replaceable(w, p.up())) set(w, p.up(), CandyBlocks.LICOROOT_SPROUT.getDefaultState());
        }
    }

    private static final Block[][] LOLLIPOP_PALETTES = {
            {CandyBlocks.LIGHT_BLUE_ROCK_CANDY, CandyBlocks.GREEN_ROCK_CANDY, CandyBlocks.ORANGE_ROCK_CANDY, CandyBlocks.RED_ROCK_CANDY},
            {CandyBlocks.YELLOW_ROCK_CANDY, CandyBlocks.PINK_ROCK_CANDY, CandyBlocks.BLUE_ROCK_CANDY, CandyBlocks.RED_ROCK_CANDY},
            {CandyBlocks.WHITE_ROCK_CANDY, CandyBlocks.CYAN_ROCK_CANDY, CandyBlocks.GREEN_ROCK_CANDY, CandyBlocks.YELLOW_ROCK_CANDY},
            {CandyBlocks.PINK_ROCK_CANDY, CandyBlocks.MAGENTA_ROCK_CANDY, CandyBlocks.LIGHT_BLUE_ROCK_CANDY, CandyBlocks.BLUE_ROCK_CANDY},
            {CandyBlocks.RED_ROCK_CANDY, CandyBlocks.PINK_ROCK_CANDY, CandyBlocks.MAGENTA_ROCK_CANDY, CandyBlocks.PURPLE_ROCK_CANDY},
            {CandyBlocks.WHITE_ROCK_CANDY, CandyBlocks.PINK_ROCK_CANDY, CandyBlocks.MAGENTA_ROCK_CANDY, CandyBlocks.PURPLE_ROCK_CANDY},
            {CandyBlocks.WHITE_ROCK_CANDY, CandyBlocks.YELLOW_ROCK_CANDY, CandyBlocks.ORANGE_ROCK_CANDY, CandyBlocks.RED_ROCK_CANDY},
            {CandyBlocks.WHITE_ROCK_CANDY, CandyBlocks.CYAN_ROCK_CANDY, CandyBlocks.LIGHT_BLUE_ROCK_CANDY, CandyBlocks.BLUE_ROCK_CANDY}};

    /** Recolours the template's black/gray/light gray/white rock candy into a random palette (LollipopProcessor). */
    static java.util.function.UnaryOperator<IBlockState> lollipopColors(Random r) {
        Block[] pal = LOLLIPOP_PALETTES[r.nextInt(LOLLIPOP_PALETTES.length)];
        return s -> {
            Block b = s.getBlock();
            if (b == Blocks.AIR) return null;
            if (b == CandyBlocks.BLACK_ROCK_CANDY) return pal[0].getDefaultState();
            if (b == CandyBlocks.GRAY_ROCK_CANDY) return pal[1].getDefaultState();
            if (b == CandyBlocks.LIGHT_GRAY_ROCK_CANDY) return pal[2].getDefaultState();
            if (b == CandyBlocks.WHITE_ROCK_CANDY) return pal[3].getDefaultState();
            return s;
        };
    }

    static void lollipop(World w, Random r, BlockPos genAt, StructureBoundingBox box) {
        if (!frosted(w, genAt)) return;
        boolean big = r.nextFloat() < 0.4F;
        genAt = genAt.up();
        int pole = 3 + r.nextInt(3) + (big ? 4 + r.nextInt(2) : 0);
        for (int i = 1; i <= pole + (big ? 10 : 6); i++) if (!replaceable(w, genAt.up(i))) return;
        CandyTemplate t = CandyTemplate.get(big ? "big_lollipop_top_" + r.nextInt(4) : "small_lollipop_top_" + r.nextInt(4));
        if (t == null) return;
        for (int i = 0; i < pole; i++) set(w, genAt.up(i), CandyBlocks.STRIPPED_CANDY_CANE_BLOCK.getDefaultState());
        Rotation rot = Rotation.values()[r.nextInt(4)];
        BlockPos origin = genAt.up(pole).add(-Math.round(t.sizeX(rot) / 2F - 1), 0, -(int) Math.ceil(t.sizeZ(rot) / 2F - 1));
        t.place(w, origin, rot, box, true, lollipopColors(r), null);
    }

    // ------------------------------------------------------------------ geode / ruins
    private static Block[] GRADIENT() { return new Block[]{CandyBlocks.RED_ROCK_CANDY, CandyBlocks.PURPLE_ROCK_CANDY, CandyBlocks.CYAN_ROCK_CANDY, CandyBlocks.LIME_ROCK_CANDY, CandyBlocks.YELLOW_ROCK_CANDY, CandyBlocks.ORANGE_ROCK_CANDY}; }

    /** GobstopperGeode: a layered rainbow jawbreaker sphere-cube buried in the walls with one bitten-out octant. */
    static void gobstopperGeode(World w, Random r, int bx, int bz) {
        BlockPos pos = new BlockPos(bx + 8, 10 + r.nextInt(40), bz + 8);
        if (w.isAirBlock(pos) || !ACDecorator.inBiome(w, pos, B)) return;
        boolean qx = r.nextBoolean(), qy = pos.getY() < 25, qz = r.nextBoolean();
        int width = 7;
        Block[] grad = GRADIENT();
        for (int x = -width; x <= width; x++) for (int y = -width; y <= width; y++) for (int z = -width; z <= width; z++) {
            BlockPos p = pos.add(x, y, z);
            if ((qx ? x > 0 : x < 0) && (qy ? y > 0 : y < 0) && (qz ? z > 0 : z < 0) || is(w, p, Blocks.BEDROCK)) continue;
            int shell = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
            int taxi = Math.abs(x) + Math.abs(y) + Math.abs(z);
            float noise = Math.abs(ACMath.sampleNoise3D(p.getX() + 231, p.getY() + 221, p.getZ() + 3211, 3.0F));
            if (shell < width) set(w, p, grad[MathHelper.clamp((int) ((shell / (float) width) * grad.length), 0, grad.length - 1)].getDefaultState());
            else if (r.nextFloat() < 0.95F && noise < 0.9 && taxi < width * 3 - 1 && !(Math.abs(x) == Math.abs(y) && Math.abs(x) == width || Math.abs(x) == Math.abs(z) && Math.abs(x) == width || Math.abs(y) == Math.abs(z) && Math.abs(y) == width)) {
                Block ext = CandyBlocks.WHITE_ROCK_CANDY;
                if (r.nextFloat() < 0.035F) { float c = r.nextFloat(); ext = c < 0.33F ? CandyBlocks.LIGHT_BLUE_ROCK_CANDY : c < 0.66F ? CandyBlocks.PINK_ROCK_CANDY : CandyBlocks.YELLOW_ROCK_CANDY; }
                set(w, p, ext.getDefaultState());
            }
        }
    }

    /** CandyRuinsFeature: a half-sunk giant chocolate bar (chocolate_bar_0/1), sunk 5 blocks into the floor. */
    static void candyRuins(World w, Random r, int bx, int bz, StructureBoundingBox box) {
        int x = bx + 4 + r.nextInt(8), z = bz + 4 + r.nextInt(8);
        if (CaveBiomeMap.get(w.getSeed(), x, 30, z) != B) return;
        CandyTemplate t = CandyTemplate.get("chocolate_bar_" + r.nextInt(2));
        if (t == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        int y = CandyGen.floorY(x, z) - 5;
        t.place(w, new BlockPos(x - t.sizeX(rot) / 2, y, z - t.sizeZ(rot) / 2), rot, box, true, null, null);
    }
}
