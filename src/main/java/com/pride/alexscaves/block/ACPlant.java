package com.pride.alexscaves.block;

import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Cross/flat plant that also grows on limestone, moss and primordial dirt. */
public class ACPlant extends BlockBush {
    private AxisAlignedBB box = new AxisAlignedBB(0.125, 0, 0.125, 0.875, 0.8, 0.875);

    public ACPlant() { this(Material.PLANTS); }

    public ACPlant(Material m) {
        super(m);
        setSoundType(SoundType.PLANT);
        setHardness(0F);
    }

    public ACPlant box(double x1, double y1, double z1, double x2, double y2, double z2) { box = new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); return this; }
    public ACPlant light(int l) { setLightLevel(l / 15F); return this; }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box; }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b == Blocks.MYCELIUM || b == ACBlocks.LIMESTONE || b == ACBlocks.SMOOTH_LIMESTONE || b == Blocks.SAND || b == Blocks.GRAVEL || b == Blocks.STONE;
    }

    @Override
    public boolean canBlockStay(World w, BlockPos pos, IBlockState s) {
        return canSustainBush(w.getBlockState(pos.down()));
    }

    @Override
    public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public Block.EnumOffsetType getOffsetType() { return Block.EnumOffsetType.NONE; }
}
