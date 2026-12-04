package com.pride.alexscaves.block;

import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;

public class ACStairs extends BlockStairs {
    public ACStairs(IBlockState base) {
        super(base);
        useNeighborBrightness = true;
    }
}
