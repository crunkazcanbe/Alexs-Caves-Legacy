package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.feature.ACDecorator;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;

import java.util.Map;
import java.util.Random;

/** Forlorn Hollows features (ThornwoodTree, ThornwoodRoots, GuanoPile, PeeringCoprolith, ForlornRuins, underweed...). */
public final class ForlornFeatures {
    private ForlornFeatures() {}

    private static final CaveBiome B = CaveBiome.FORLORN_HOLLOWS;
    private static final EnumFacing[] HORIZ = EnumFacing.HORIZONTALS;
    private static final String[] RUINS = {"forlorn_hut_0", "forlorn_hut_1", "forlorn_hut_2", "forlorn_hut_3", "forlorn_hut_4", "forlorn_hut_5", "forlorn_hut_6", "forlorn_idol"};
    private static final String[] POSTS = {"forlorn_post_0", "forlorn_post_1", "forlorn_post_2", "forlorn_post_3"};

    static void decorate(World w, Random r, int bx, int bz) {
        // ores (coprolith_coal_ore 25 / guanostone_redstone_ore 6 in a 384-tall world -> scaled)
        for (int i = 0; i < 8; i++) ore(w, r, bx, bz, ForlornBlocks.COPROLITH, ForlornBlocks.COPROLITH_COAL_ORE, 10, 4 + r.nextInt(55));
        for (int i = 0; i < 3; i++) ore(w, r, bx, bz, ForlornBlocks.GUANOSTONE, ForlornBlocks.GUANOSTONE_REDSTONE_ORE, 7, 3 + r.nextInt(20));
        for (int i = 0; i < 20; i++) peeringCoprolith(w, r, bx + r.nextInt(16), 4 + r.nextInt(55), bz + r.nextInt(16));
        if (r.nextInt(4) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) template(w, r, p, POSTS[r.nextInt(POSTS.length)], 0); }
        if (r.nextInt(8) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B) && isMud(w, p.down())) template(w, r, p, RUINS[r.nextInt(RUINS.length)], -1); }
        if (r.nextInt(2) == 0) { BlockPos p = ACDecorator.ceiling(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) roots(w, r, p.up()); }
        int trees = 1 + r.nextInt(3);
        for (int i = 0; i < trees; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B) && thornwoodTree(w, r, p, true)) branchesAround(w, r, p); }
        for (int i = 0; i < 1 + r.nextInt(2); i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B)) guanoPile(w, r, p); }
        for (int i = 0; i < 14; i++) { // underweed random_patch (20 tries, spread 5/3)
            BlockPos c = ACDecorator.floor(w, r, bx, bz);
            if (!ACDecorator.inBiome(w, c, B)) continue;
            for (int k = 0; k < 20; k++) {
                BlockPos p = c.add(r.nextInt(11) - 5, r.nextInt(7) - 3, r.nextInt(11) - 5);
                if (w.isAirBlock(p) && ForlornBlocks.UNDERWEED.canPlaceBlockAt(w, p)) w.setBlockState(p, ForlornBlocks.UNDERWEED.getDefaultState(), 2);
            }
        }
        for (int i = 0; i < 6; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B) && Blocks.BROWN_MUSHROOM.canPlaceBlockAt(w, p)) w.setBlockState(p, Blocks.BROWN_MUSHROOM.getDefaultState(), 2); }
        for (int i = 0; i < 2; i++) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B) && r.nextInt(3) == 0) w.setBlockState(p, ForlornBlocks.MOTH_BALL.getDefaultState().withProperty(ForlornBlockTypes.MothBall.BALLS, 1 + r.nextInt(5)), 2); }
        if (r.nextInt(12) == 0) { BlockPos p = ACDecorator.floor(w, r, bx, bz); if (ACDecorator.inBiome(w, p, B) && isMud(w, p.down())) w.setBlockState(p, ForlornBlocks.BEHOLDER.getDefaultState(), 2); }
    }

    static boolean isMud(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.getBlock() == Blocks.DIRT; }

    private static void ore(World w, Random r, int bx, int bz, net.minecraft.block.Block in, net.minecraft.block.Block ore, int size, int y) {
        BlockPos c = new BlockPos(bx + r.nextInt(16), y, bz + r.nextInt(16));
        for (int i = 0; i < size; i++) {
            BlockPos p = c.add(r.nextInt(3) - 1, r.nextInt(3) - 1, r.nextInt(3) - 1);
            c = p;
            if (w.getBlockState(p).getBlock() == in) w.setBlockState(p, ore.getDefaultState(), 2);
        }
    }

    /** PeeringCoprolithFeature: blob of peering/porous coprolith, only where it touches air. */
    private static void peeringCoprolith(World w, Random r, int x, int y, int z) {
        double rad = 1.5 + r.nextDouble() * 1.5;
        BlockPos c = new BlockPos(x, y, z);
        for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-2, -2, -2), c.add(2, 2, 2))) {
            if (p.distanceSq(c) > rad * rad) continue;
            net.minecraft.block.Block b = w.getBlockState(p).getBlock();
            if (b != ForlornBlocks.COPROLITH && b != ForlornBlocks.GUANOSTONE) continue;
            boolean air = false;
            for (EnumFacing f : EnumFacing.values()) air |= w.isAirBlock(p.offset(f));
            if (air) w.setBlockState(p.toImmutable(), (r.nextBoolean() ? ForlornBlocks.PEERING_COPROLITH : ForlornBlocks.POROUS_COPROLITH).getDefaultState(), 2);
        }
    }

    /** GuanoPileFeature: a mound of guano layers under a vesper roost. */
    private static void guanoPile(World w, Random r, BlockPos bottom) {
        int centerH = 1 + r.nextInt(3), radius = 3 + r.nextInt(4);
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            BlockPos side = bottom.add(x, 0, z);
            for (int k = 0; k < 4 && !w.isAirBlock(side); k++) side = side.up();
            for (int k = 0; k < 6 && w.isAirBlock(side.down()); k++) side = side.down();
            double dist = x * x + z * z;
            float extra = (com.pride.alexscaves.world.ACMath.sampleNoise2D(side.getX(), side.getZ(), 6F) + 1F) * 2F;
            double rsq = radius * (radius - extra);
            if (dist > rsq || !w.isAirBlock(side) || !w.getBlockState(side.down()).isFullCube()) continue;
            double inv = 1 - dist / rsq;
            for (int y = 1; y <= Math.ceil(centerH * inv); y++) {
                int layers = y < centerH ? 8 : MathHelper.clamp((int) Math.round(8 * inv * inv) - r.nextInt(2), 1, 8);
                BlockPos at = side.up(y - 1);
                if (!w.isAirBlock(at)) break;
                w.setBlockState(at, ForlornBlocks.GUANO_LAYER.getDefaultState().withProperty(ForlornBlockTypes.GuanoLayer.LAYERS, layers), 2);
                if (layers < 8) break;
            }
        }
    }

    // ------------------------------------------------------------- thornwood (ThornwoodTreeFeature)
    private static IBlockState wood(EnumFacing.Axis a) { return ForlornBlocks.THORNWOOD_WOOD.getDefaultState().withProperty(net.minecraft.block.BlockRotatedPillar.AXIS, a); }
    private static IBlockState log(EnumFacing.Axis a) { return ForlornBlocks.THORNWOOD_LOG.getDefaultState().withProperty(net.minecraft.block.BlockRotatedPillar.AXIS, a); }
    private static IBlockState branch(EnumFacing f) { return ForlornBlocks.THORNWOOD_BRANCH.getDefaultState().withProperty(ForlornBlockTypes.Branch.FACING, f); }

    private static boolean replaceable(World w, BlockPos p) {
        IBlockState s = w.getBlockState(p);
        return w.isAirBlock(p) || s.getBlock().isReplaceable(w, p) || s.getBlock() == ForlornBlocks.THORNWOOD_BRANCH || s.getBlock() == Blocks.DIRT;
    }

    public static boolean thornwoodTree(World w, Random r, BlockPos ground, boolean worldgen) {
        int above = r.nextInt(5);
        int height = above + 4 + r.nextInt(5);
        net.minecraft.block.Block below = w.getBlockState(ground.down()).getBlock();
        if (below != Blocks.DIRT && below != Blocks.GRASS && below != ForlornBlocks.GUANOSTONE && below != ForlornBlocks.COPROLITH) return false;
        for (int i = 0; i < height; i++) if (!replaceable(w, ground.up(i))) return false;
        BlockPos topP = ground.up(height);
        for (BlockPos p : BlockPos.getAllInBoxMutable(topP.add(-2, -1, -2), topP.add(2, 1, 2))) if (!replaceable(w, p)) return false;
        BlockPos center = ground.up(above);
        if (above > 0) {
            int roots = 0;
            for (EnumFacing d : HORIZ) if (roots++ <= 3) root(w, center.offset(d), 0.25F, r, d, above + 1 + r.nextInt(6));
        }
        BlockPos.MutableBlockPos t = new BlockPos.MutableBlockPos(center.down());
        int tall = height - above;
        for (int i = 1; i <= tall; i++) {
            t.move(EnumFacing.UP);
            if (r.nextInt(5) == 0) {
                w.setBlockState(t, wood(EnumFacing.Axis.Y), 2);
                t.move(HORIZ[r.nextInt(4)]);
                w.setBlockState(t, wood(EnumFacing.Axis.Y), 2);
            } else w.setBlockState(t, i == tall ? wood(EnumFacing.Axis.Y) : log(EnumFacing.Axis.Y), 2);
            decorateLog(w, t.toImmutable(), r, true);
        }
        BlockPos canopy = t.toImmutable();
        for (EnumFacing d : HORIZ) {
            BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos(canopy);
            int len = 1 + r.nextInt(3);
            for (int j = 1; j <= len; j++) {
                boolean up = false;
                c.move(d);
                if (r.nextInt(2) != 0) { up = true; w.setBlockState(c, wood(d.getAxis()), 2); c.move(EnumFacing.UP); }
                if (j == len && replaceable(w, c)) w.setBlockState(c, branch(up ? EnumFacing.UP : d), 2);
                else w.setBlockState(c, (j == len - 1 || up ? wood(d.getAxis()) : log(d.getAxis())), 2);
            }
        }
        return true;
    }

    private static void decorateLog(World w, BlockPos from, Random r, boolean logBranches) {
        if (r.nextFloat() >= 0.65F) return;
        EnumFacing d = EnumFacing.values()[r.nextInt(6)];
        BlockPos b = from.offset(d);
        if (!replaceable(w, b)) return;
        if (logBranches && r.nextFloat() < 0.4F) { w.setBlockState(b, wood(d.getAxis()), 2); b = b.offset(d); }
        if (replaceable(w, b)) w.setBlockState(b, branch(d), 2);
    }

    private static void root(World w, BlockPos from, float bend, Random r, EnumFacing d, int length) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(from);
        for (int i = 0; i < length; i++) {
            if (w.getBlockState(at).getBlock() == Blocks.BEDROCK) return;
            if (r.nextFloat() < bend) {
                if (w.getBlockState(at).getBlock() != ForlornBlocks.THORNWOOD_WOOD) w.setBlockState(at, wood(d.getAxis()), 2);
                at.move(EnumFacing.DOWN); at.move(d);
                w.setBlockState(at, wood(EnumFacing.Axis.Y), 2);
            } else {
                at.move(EnumFacing.DOWN);
                w.setBlockState(at, i == 0 ? wood(EnumFacing.Axis.Y) : log(EnumFacing.Axis.Y), 2);
            }
            decorateLog(w, at.toImmutable(), r, false);
        }
        BlockPos tip = at.down();
        if (replaceable(w, tip)) w.setBlockState(tip, branch(EnumFacing.DOWN), 2);
    }

    /** ThornwoodRootsFeature: roots hanging from the ceiling. */
    private static void roots(World w, Random r, BlockPos ceil) {
        if (w.isAirBlock(ceil)) return;
        w.setBlockState(ceil, wood(EnumFacing.Axis.Y), 2);
        root(w, ceil, 0F, r, EnumFacing.DOWN, 1 + r.nextInt(2));
        for (EnumFacing d : HORIZ) root(w, ceil, 0.4F, r, d, 2 + r.nextInt(5));
    }

    /** ThornwoodTreeWithBranchesFeature: loose branches scattered around the tree. */
    private static void branchesAround(World w, Random r, BlockPos pos) {
        for (int i = 0; i < 5 + r.nextInt(10); i++) {
            BlockPos p = pos.add(r.nextInt(12) - 6, r.nextInt(12), r.nextInt(12) - 6);
            for (int k = 0; k < 16 && w.isAirBlock(p); k++) p = p.down();
            if (w.getBlockState(p).isFullCube() && w.isAirBlock(p.up())) w.setBlockState(p.up(), branch(EnumFacing.UP), 2);
        }
    }

    // ------------------------------------------------------------- templates (UndergroundRuinsFeature)
    /** Places a converted 1.20 structure template centred on pos; data markers "loot_chest" fill the chest below. */
    static void template(World w, Random r, BlockPos pos, String name, int sinkBy) {
        if (!(w instanceof WorldServer)) return;
        Template t = ((WorldServer) w).getStructureTemplateManager().get(w.getMinecraftServer(), new ResourceLocation("alexscaves", name));
        if (t == null || t.getSize().getX() == 0) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        BlockPos size = t.transformedSize(rot);
        BlockPos origin = pos.add(-size.getX() / 2, sinkBy, -size.getZ() / 2);
        ChunkPos cp = new ChunkPos(pos);
        PlacementSettings ps = new PlacementSettings().setRotation(rot).setMirror(Mirror.NONE).setIgnoreEntities(true).setRandom(r)
                .setBoundingBox(new StructureBoundingBox(cp.getXStart() - 8, 0, cp.getZStart() - 8, cp.getXEnd() + 8, 255, cp.getZEnd() + 8));
        BlockPos zero = t.getZeroPositionWithTransform(origin, Mirror.NONE, rot);
        t.addBlocksToWorld(w, zero, ps, 2);
        for (Map.Entry<BlockPos, String> e : t.getDataBlocks(zero, ps).entrySet()) {
            w.setBlockToAir(e.getKey());
            if ("loot_chest".equals(e.getValue())) {
                TileEntity te = w.getTileEntity(e.getKey().down());
                if (te instanceof TileEntityChest) ((TileEntityChest) te).setLootTable(new ResourceLocation("alexscaves", "chests/forlorn_ruins"), r.nextLong());
            }
        }
        // processBoundingBox: prop the bottom layer up with mud so nothing floats
        if (sinkBy < 0) {
            for (int x = 0; x < size.getX(); x++) for (int z = 0; z < size.getZ(); z++) {
                BlockPos p = origin.add(x, 0, z);
                if (w.isAirBlock(p)) continue;
                BlockPos g = p.down();
                for (int k = 0; k < 12 && (w.isAirBlock(g) || w.getBlockState(g).getMaterial().isLiquid()); k++) { w.setBlockState(g, ForlornHollows.floorState(), 2); g = g.down(); }
            }
        }
    }
}
