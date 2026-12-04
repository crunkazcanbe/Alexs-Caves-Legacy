package com.pride.alexscaves.world.feature;

import com.pride.alexscaves.block.ACStateBlocks;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/** Pewen and ancient trees, ported from PewenTreeFeature / AncientTreeFeature / GiantAncientTreeFeature. */
public final class ACTrees {
    private ACTrees() {}

    private static final int[][] BRANCH_OFFSETS = {{0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}};

    static boolean canReplace(World w, BlockPos p) {
        IBlockState s = w.getBlockState(p);
        return (s.getMaterial() == Material.AIR || s.getBlock().isReplaceable(w, p) || s.getBlock() == ACBlocks.PEWEN_BRANCH || s.getMaterial() == Material.PLANTS || s.getMaterial() == Material.VINE)
                && !s.getMaterial().isLiquid();
    }

    static boolean isDirt(IBlockState s) { return s.getBlock() == Blocks.GRASS || s.getBlock() == Blocks.DIRT || s.getBlock() == Blocks.MYCELIUM; }

    private static BlockPos branchPos(BlockPos trunk, int rot, int mult) {
        return trunk.add(-BRANCH_OFFSETS[rot][0] * mult, 0, -BRANCH_OFFSETS[rot][1] * mult);
    }

    public static boolean pewenTree(World w, Random r, BlockPos bottom, boolean force) {
        int height = 11 + r.nextInt(10);
        int pen = 3 + r.nextInt(2);
        if (!isDirt(w.getBlockState(bottom.down()))) return false;
        for (int i = 0; i < height; i++) if (!canReplace(w, bottom.up(i))) return false;
        BlockPos top = bottom.up(height - pen);
        for (BlockPos p : BlockPos.getAllInBox(top.add(-2, -1, -2), top.add(2, pen - 1, 2))) if (!canReplace(w, p)) return false;
        int j = height - pen;
        IBlockState log = ACBlocks.PEWEN_LOG.getDefaultState();
        for (int i = 0; i <= height; i++) {
            BlockPos t = bottom.up(i);
            w.setBlockState(t, i == height ? ACBlocks.PEWEN_WOOD.getDefaultState() : log, 2);
            if (i == height) w.setBlockState(t.up(), ACBlocks.PEWEN_PINES.getDefaultState(), 2);
            if (i > j) penumbra(w, t, i - j, pen, r);
            else if (i > j - 1) penumbra(w, t, 1, 1, r);
            else if (r.nextInt(5) == 0) {
                int rot = r.nextInt(7);
                BlockPos o = branchPos(t, rot, 1);
                if (canReplace(w, o)) w.setBlockState(o, branch(rot, true), 2);
            }
        }
        return true;
    }

    private static IBlockState branch(int rot, boolean pines) {
        return ACBlocks.PEWEN_BRANCH.getDefaultState().withProperty(ACStateBlocks.PewenBranch.ROTATION, rot).withProperty(ACStateBlocks.PewenBranch.PINES, pines);
    }

    private static void penumbra(World w, BlockPos trunk, int cur, int max, Random r) {
        int width = max - cur + 1;
        for (int i = 0; i < 8; i++) {
            int len = i % 2 != 0 && width > 1 ? width - 1 : width;
            for (int k = 1; k <= len; k++) {
                BlockPos o = branchPos(trunk, i, k);
                if (canReplace(w, o)) w.setBlockState(o, branch(i, k == len), 2);
            }
        }
    }

    private static IBlockState jungleLog(EnumFacing.Axis axis) {
        BlockLog.EnumAxis a = axis == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : axis == EnumFacing.Axis.Z ? BlockLog.EnumAxis.Z : BlockLog.EnumAxis.Y;
        return Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.JUNGLE).withProperty(BlockLog.LOG_AXIS, a);
    }

    public static boolean ancientTree(World w, Random r, BlockPos bottom, boolean force) {
        int height = 3 + r.nextInt(4);
        if (!isDirt(w.getBlockState(bottom.down()))) return false;
        for (int i = 0; i < height + 4; i++) if (!canReplace(w, bottom.up(i))) return false;
        for (EnumFacing d : EnumFacing.HORIZONTALS) {
            int root = r.nextInt(2);
            for (int i = 0; i < root; i++) w.setBlockState(bottom.up(i).offset(d), jungleLog(EnumFacing.Axis.Y), 2);
            BlockPos canopy = bottom.up(height);
            int out = 1 + r.nextInt(2), up = 1;
            for (int i = 1; i <= out; i++) w.setBlockState(canopy.offset(d, i), jungleLog(d.getAxis()), 2);
            for (int i = 1; i <= up + 1; i++) w.setBlockState(canopy.offset(d, out + 1).up(i), jungleLog(EnumFacing.Axis.Y), 2);
            leafOrb(w, canopy.offset(d, out).up(up + 2), r, 2 + r.nextInt(2), 4 + r.nextInt(2), 2 + r.nextInt(2));
        }
        for (int i = 0; i <= height; i++) w.setBlockState(bottom.up(i), jungleLog(EnumFacing.Axis.Y), 2);
        return true;
    }

    /** Giant ancient tree: a thick 2x2 trunk version with a much larger canopy. */
    public static boolean giantAncientTree(World w, Random r, BlockPos bottom) {
        int height = 10 + r.nextInt(8);
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) if (!isDirt(w.getBlockState(bottom.add(dx, -1, dz)))) return false;
        for (int i = 0; i < height + 6; i++) if (!canReplace(w, bottom.up(i)) || !canReplace(w, bottom.add(1, i, 1))) return false;
        for (int i = 0; i <= height; i++) for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) w.setBlockState(bottom.add(dx, i, dz), jungleLog(EnumFacing.Axis.Y), 2);
        for (EnumFacing d : EnumFacing.HORIZONTALS) {
            BlockPos base = bottom.add(d.getFrontOffsetX() > 0 ? 1 : 0, 0, d.getFrontOffsetZ() > 0 ? 1 : 0);
            for (int i = 0; i < 1 + r.nextInt(3); i++) w.setBlockState(base.up(i).offset(d), jungleLog(EnumFacing.Axis.Y), 2);
            BlockPos canopy = base.up(height - r.nextInt(3));
            int out = 2 + r.nextInt(3);
            for (int i = 1; i <= out; i++) w.setBlockState(canopy.offset(d, i).up(i / 2), jungleLog(d.getAxis()), 2);
            leafOrb(w, canopy.offset(d, out).up(out / 2 + 2), r, 3 + r.nextInt(2), 5 + r.nextInt(2), 3 + r.nextInt(2));
        }
        leafOrb(w, bottom.up(height + 2), r, 4, 5, 4);
        return true;
    }

    static void leafOrb(World w, BlockPos c, Random r, int rx, int ry, int rz) {
        double eq = (rx + ry + rz) / 3.0D;
        IBlockState leaves = ACBlocks.ANCIENT_LEAVES.getDefaultState();
        for (int x = -rx; x <= rx; x++) for (int y = -ry / 3; y <= ry; y++) for (int z = -rz; z <= rz; z++) {
            BlockPos f = c.add(x, y, z);
            if (f.distanceSq(c) <= eq * eq - r.nextFloat() * 7 && canReplace(w, f)) {
                w.setBlockState(f, leaves, 2);
                if (r.nextInt(5) == 0) {
                    EnumFacing d = EnumFacing.random(r);
                    BlockPos s = f.offset(d);
                    if (w.isAirBlock(s)) w.setBlockState(s, ACBlocks.TREE_STAR.getDefaultState().withProperty(ACStateBlocks.TreeStar.FACING, d), 2);
                }
            }
        }
    }
}
