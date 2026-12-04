package com.pride.alexscaves.block;

import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Scarlet (pulls) / azure (pushes) magnet: works while powered by redstone, like the original. */
public class MagnetBlock extends ACFacingBlock implements ITileEntityProvider {
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    public final boolean azure;

    public MagnetBlock(boolean azure) {
        super(Material.IRON, ACBlocks.NEODYMIUM_SOUND, 4F, 12F, false, true, 6);
        this.azure = azure;
        setLightLevel(3 / 15F);
        setDefaultState(getDefaultState().withProperty(POWERED, false));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, POWERED); }
    @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 7).withProperty(POWERED, (m & 8) != 0); }
    @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(POWERED) ? 8 : 0); }
    @Override public net.minecraft.util.BlockRenderLayer getBlockLayer() { return net.minecraft.util.BlockRenderLayer.CUTOUT; }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, net.minecraft.block.Block b, BlockPos from) {
        boolean p = w.isBlockPowered(pos);
        if (p != s.getValue(POWERED)) w.setBlockState(pos, s.withProperty(POWERED, p), 3);
    }

    @Override
    public void onBlockAdded(World w, BlockPos pos, IBlockState s) { neighborChanged(s, w, pos, this, pos); }

    @Override
    public TileEntity createNewTileEntity(World w, int meta) { return new MagnetTile(); }
}
