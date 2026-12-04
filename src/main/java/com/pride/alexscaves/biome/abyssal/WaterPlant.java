package com.pride.alexscaves.biome.abyssal;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * 1.12 stand-in for a waterlogged block: material WATER (so water never flows "into" it, swimming and drowning
 * behave as in water, and neighbouring water draws no faces against it) and it carries BlockLiquid.LEVEL=0 so
 * vanilla liquid code that reads LEVEL off any WATER-material neighbour never crashes (the BOP coral trick).
 * Breaking it leaves a water source. The LEVEL property is hidden from the model via a StateMap ignore.
 */
public class WaterPlant extends Block {
    protected AxisAlignedBB box = FULL_BLOCK_AABB;
    protected AxisAlignedBB collision = NULL_AABB;

    public WaterPlant(SoundType sound, float hardness) {
        super(Material.WATER);
        setSoundType(sound);
        setHardness(hardness);
        setResistance(hardness * 2F);
        setLightOpacity(1);
    }

    public WaterPlant box(double x1, double y1, double z1, double x2, double y2, double z2) { box = new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16); return this; }
    public WaterPlant solid() { collision = null; return this; }
    public WaterPlant light(int l) { setLightLevel(l / 15F); return this; }

    /** Subclasses add their own properties; LEVEL is always there. */
    protected IProperty<?>[] extraProps() { return new IProperty<?>[0]; }

    @Override
    protected BlockStateContainer createBlockState() {
        IProperty<?>[] extra = extraProps();
        IProperty<?>[] all = new IProperty<?>[extra.length + 1];
        all[0] = BlockLiquid.LEVEL;
        System.arraycopy(extra, 0, all, 1, extra.length);
        return new BlockStateContainer(this, all);
    }

    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState(); }
    @Override public int getMetaFromState(IBlockState s) { return 0; }

    @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box; }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return collision == null ? box : collision; }
    @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override public boolean isFullCube(IBlockState s) { return false; }
    @Override public boolean isReplaceable(IBlockAccess w, BlockPos pos) { return false; }
    @Override public boolean isPassable(IBlockAccess w, BlockPos pos) { return collision != null; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }

    @Override
    public Boolean isEntityInsideMaterial(IBlockAccess w, BlockPos pos, IBlockState s, Entity e, double y, Material m, boolean head) { return m == Material.WATER; }
    @Override
    public Boolean isAABBInsideMaterial(World w, BlockPos pos, AxisAlignedBB bb, Material m) { return m == Material.WATER; }
    @Override
    public Boolean isAABBInsideLiquid(World w, BlockPos pos, AxisAlignedBB bb) { return true; }
    @Override
    public float getBlockLiquidHeight(World w, BlockPos pos, IBlockState s, Material m) { return 1F; }

    /** Placeable only into a water source. */
    @Override
    public boolean canPlaceBlockAt(World w, BlockPos pos) {
        IBlockState here = w.getBlockState(pos);
        return here.getBlock() == Blocks.WATER && here.getValue(BlockLiquid.LEVEL) == 0 || here.getBlock() instanceof WaterPlant && here.getBlock() != this;
    }

    @Override
    public boolean removedByPlayer(IBlockState s, World w, BlockPos pos, EntityPlayer p, boolean willHarvest) {
        onBlockHarvested(w, pos, s, p);
        return w.setBlockState(pos, Blocks.WATER.getDefaultState(), w.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World w, BlockPos pos, net.minecraft.world.Explosion e) {
        w.setBlockState(pos, Blocks.WATER.getDefaultState());
        onBlockDestroyedByExplosion(w, pos, e);
    }

    /** Needs a sturdy block to stand on (overridden by wall-attached kinds). */
    protected boolean supported(World w, BlockPos pos, IBlockState s) {
        return w.getBlockState(pos.down()).isSideSolid(w, pos.down(), EnumFacing.UP) || w.getBlockState(pos.down()).getBlock() == this;
    }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
        if (!supported(w, pos, s)) {
            dropBlockAsItem(w, pos, s, 0);
            w.setBlockState(pos, Blocks.WATER.getDefaultState());
        }
    }

    @Override public int quantityDropped(Random r) { return 1; }
}
