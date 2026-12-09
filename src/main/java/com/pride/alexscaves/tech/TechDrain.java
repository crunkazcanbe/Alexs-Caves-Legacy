package com.pride.alexscaves.tech;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.IFluidBlock;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** DrainBlock.drainLogic for 1.12 liquids: take up to 64 connected sources from the pool above, refill them below the drain. */
final class TechDrain {
    private TechDrain() {}
    private static final int MAX_DRAINED = 64, MAX_SPREAD = 10;

    static boolean liquid(IBlockState s) { return s.getMaterial().isLiquid(); }
    static boolean source(World w, BlockPos p, IBlockState s) {
        if (s.getBlock() instanceof BlockLiquid) return s.getValue(BlockLiquid.LEVEL) == 0;
        if (s.getBlock() instanceof IFluidBlock) return ((IFluidBlock) s.getBlock()).canDrain(w, p);
        return false;
    }

    /** @return true while there is still liquid above to drain. */
    static boolean drain(World w, BlockPos pos) {
        BlockPos above = pos.up();
        IBlockState aboveState = w.getBlockState(above);
        if (!liquid(aboveState)) return false;
        IBlockState belowState = w.getBlockState(pos.down());
        if (!w.isAirBlock(pos.down()) && !liquid(belowState)) return false;
        // highest liquid in the column, then the highest connected liquid nearby (findHighestWater)
        BlockPos top = above;
        while (liquid(w.getBlockState(top.up())) && top.getY() < 255) top = top.up();
        top = highest(w, top);
        IBlockState fluid = w.getBlockState(top);
        Block source = fluid.getBlock() instanceof BlockLiquid ? BlockLiquid.getStaticBlock(fluid.getMaterial()) : fluid.getBlock();
        int count = remove(w, top, fluid.getMaterial());
        if (count <= 0) return false;
        w.playSound(null, pos, net.minecraft.init.SoundEvents.ITEM_BUCKET_FILL, net.minecraft.util.SoundCategory.BLOCKS, 1F, 0.8F);
        // lowest open spot under the drain, filled upwards (getFirstEmptyNeighborPosition)
        BlockPos low = pos.down();
        while ((w.isAirBlock(low) || liquid(w.getBlockState(low))) && low.getY() > 0) low = low.down();
        low = low.up();
        IBlockState place = source == Blocks.WATER || source == Blocks.FLOWING_WATER ? Blocks.WATER.getDefaultState()
                : source == Blocks.LAVA || source == Blocks.FLOWING_LAVA ? Blocks.LAVA.getDefaultState() : source.getDefaultState();
        for (int i = 0; i < count; i++) {
            BlockPos set = firstEmpty(w, low, fluid.getMaterial(), 0, new HashSet<>());
            if (set == null) {
                low = low.up();
                if (low.getY() >= pos.getY()) break;
                i--;
            } else w.setBlockState(set, place, 3);
        }
        w.playSound(null, pos.down(), net.minecraft.init.SoundEvents.ITEM_BUCKET_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 0.8F);
        return true;
    }

    private static BlockPos highest(World w, BlockPos start) {
        BlockPos best = start;
        ArrayDeque<BlockPos> q = new ArrayDeque<>(); ArrayDeque<Integer> d = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        q.add(start); d.add(0); seen.add(start);
        while (!q.isEmpty() && seen.size() < 10000) {
            BlockPos p = q.poll(); int j = d.poll();
            if (p.getY() > best.getY()) best = p;
            for (EnumFacing f : new EnumFacing[]{EnumFacing.UP, EnumFacing.EAST, EnumFacing.NORTH, EnumFacing.WEST, EnumFacing.SOUTH}) {
                BlockPos n = p.offset(f);
                if (j < 5 && seen.add(n) && liquid(w.getBlockState(n))) { q.add(n); d.add(j + 1); }
            }
        }
        return best;
    }

    private static int remove(World w, BlockPos start, Material mat) {
        ArrayDeque<BlockPos> q = new ArrayDeque<>(); ArrayDeque<Integer> d = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        q.add(start); d.add(0); seen.add(start);
        int touched = 0, full = 0;
        while (!q.isEmpty() && touched <= MAX_DRAINED) {
            BlockPos p = q.poll(); int j = d.poll();
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial() == mat) {
                if (source(w, p, s)) full++;
                w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                touched++;
            }
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                BlockPos n = p.offset(f);
                if (j < MAX_SPREAD && seen.add(n) && w.getBlockState(n).getMaterial() == mat) { q.add(n); d.add(j + 1); }
            }
        }
        return full;
    }

    private static boolean canMerge(World w, BlockPos p) {
        IBlockState s = w.getBlockState(p);
        return w.isAirBlock(p) || liquid(s) && !source(w, p, s);
    }

    private static BlockPos firstEmpty(World w, BlockPos p, Material mat, int tries, Set<BlockPos> ignored) {
        if (tries >= 20 || !ignored.add(p)) return null;
        if (canMerge(w, p)) return p;
        for (EnumFacing f : new EnumFacing[]{EnumFacing.DOWN, EnumFacing.EAST, EnumFacing.NORTH, EnumFacing.WEST, EnumFacing.SOUTH}) {
            BlockPos n = p.offset(f);
            if (canMerge(w, n)) return n;
            if (w.getBlockState(n).getMaterial() == mat) {
                BlockPos r = firstEmpty(w, n, mat, tries + 1, ignored);
                if (r != null) return r;
            }
            ignored.add(n);
        }
        return null;
    }
}
