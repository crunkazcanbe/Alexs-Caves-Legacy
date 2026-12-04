package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.block.ACPlant;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/** Sweet puffs, lollipop bunches and licoroot sprouts: grow on any solid candy floor; the sprout bonemeals into a licoroot tree. */
public class CandyPlant extends ACPlant implements IGrowable {
    private boolean sapling;

    public CandyPlant(SoundType s, int light) {
        super(Material.PLANTS);
        setSoundType(s);
        if (light > 0) light(light);
    }

    public CandyPlant sapling() { sapling = true; setTickRandomly(true); return this; }

    @Override protected boolean canSustainBush(IBlockState s) { return s.isFullCube() && s.getMaterial().isSolid(); }
    @Override public boolean canBlockStay(World w, BlockPos pos, IBlockState s) { return w.getBlockState(pos.down()).isSideSolid(w, pos.down(), EnumFacing.UP); }

    @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
        super.updateTick(w, pos, s, r);
        if (sapling && !w.isRemote && r.nextInt(7) == 0) grow(w, r, pos, s);
    }

    @Override public boolean canGrow(World w, BlockPos p, IBlockState s, boolean client) { return sapling; }
    @Override public boolean canUseBonemeal(World w, Random r, BlockPos p, IBlockState s) { return sapling && r.nextFloat() < 0.45F; }
    @Override public void grow(World w, Random r, BlockPos pos, IBlockState s) {
        w.setBlockToAir(pos);
        if (!CandyFeatures.licorootTree(w, r, pos)) w.setBlockState(pos, s, 4);
    }
}
