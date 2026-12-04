package com.pride.alexscaves.block;

import com.pride.alexscaves.world.feature.ACTrees;
import net.minecraft.block.IGrowable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

public class ACSapling extends ACPlant implements IGrowable {
    private final boolean pewen;

    public ACSapling(boolean pewen) {
        this.pewen = pewen;
        setTickRandomly(true);
        box(2, 0, 2, 14, 12, 14);
    }

    @Override
    public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
        super.updateTick(w, pos, s, r);
        if (!w.isRemote && w.getLightFromNeighbors(pos.up()) >= 9 && r.nextInt(7) == 0) grow(w, r, pos, s);
    }

    public boolean canGrow(World w, BlockPos p, IBlockState s, boolean client) { return true; }
    public boolean canUseBonemeal(World w, Random r, BlockPos p, IBlockState s) { return r.nextFloat() < 0.45F; }

    public void grow(World w, Random r, BlockPos pos, IBlockState s) {
        w.setBlockToAir(pos);
        boolean ok = pewen ? ACTrees.pewenTree(w, r, pos, true) : ACTrees.ancientTree(w, r, pos, true);
        if (!ok) w.setBlockState(pos, s, 4);
    }
}
