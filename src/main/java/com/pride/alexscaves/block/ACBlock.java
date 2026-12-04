package com.pride.alexscaves.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Plain full block with a configurable render layer (cutout / translucent for amber and thatch). */
public class ACBlock extends Block {
    private BlockRenderLayer layer = BlockRenderLayer.SOLID;

    public ACBlock(Material m, SoundType sound, float hardness, float resistance) {
        super(m);
        setSoundType(sound);
        setHardness(hardness);
        setResistance(resistance);
    }

    public ACBlock layer(BlockRenderLayer l) { this.layer = l; return this; }
    public ACBlock light(int level) { setLightLevel(level / 15F); return this; }
    /** Full-bright faces (stands in for the glowing look; light emission itself stays the original's). */
    public boolean emissive;
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public int getPackedLightmapCoords(net.minecraft.block.state.IBlockState s, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos p) { return emissive ? 0xF000F0 : super.getPackedLightmapCoords(s, w, p); }


    @SideOnly(Side.CLIENT)
    @Override
    public BlockRenderLayer getBlockLayer() { return layer; }

    @Override
    public boolean isOpaqueCube(IBlockState state) { return layer == BlockRenderLayer.SOLID; }

    @Override
    public boolean isFullCube(IBlockState state) { return true; }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        if (layer == BlockRenderLayer.TRANSLUCENT && world.getBlockState(pos.offset(side)).getBlock() == this) return false;
        return super.shouldSideBeRendered(state, world, pos, side);
    }
}
