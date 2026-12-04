package com.pride.alexscaves.biome.candy;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Gingerbread door: a one-block-tall door (GingerbreadDoorBlock), opens by hand or redstone. */
public class CandyDoor extends CandyBlock {
    public static final PropertyEnum<BlockDoor.EnumHingePosition> HINGE = PropertyEnum.create("hinge", BlockDoor.EnumHingePosition.class);
    public static final PropertyBool OPEN = CandyBlocks.OPEN;

    public CandyDoor() {
        super(Material.WOOD, CandyBlocks.DENSE_CANDY, 1F, 1.5F, CandyBlocks.FACING4, HINGE, OPEN);
        shape(CandyDoor::box, true);
        horizontalFacingFromPlayer();
        layer(net.minecraft.util.BlockRenderLayer.CUTOUT);
    }

    static AxisAlignedBB box(IBlockState s) {
        EnumFacing f = s.getValue(CandyBlocks.FACING4);
        if (s.getValue(OPEN)) f = s.getValue(HINGE) == BlockDoor.EnumHingePosition.RIGHT ? f.rotateYCCW() : f.rotateY();
        switch (f) {
            case SOUTH: return px(0, 0, 0, 16, 16, 2);
            case NORTH: return px(0, 0, 14, 16, 16, 16);
            case WEST: return px(14, 0, 0, 16, 16, 16);
            default: return px(0, 0, 0, 2, 16, 16);
        }
    }

    @Override
    public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        EnumFacing f = placer.getHorizontalFacing();
        boolean right = f.getAxis() == EnumFacing.Axis.X ? (f == EnumFacing.EAST ? hz < 0.5F : hz > 0.5F) : (f == EnumFacing.SOUTH ? hx > 0.5F : hx < 0.5F);
        return getDefaultState().withProperty(CandyBlocks.FACING4, f).withProperty(HINGE, right ? BlockDoor.EnumHingePosition.RIGHT : BlockDoor.EnumHingePosition.LEFT);
    }

    @Override
    public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        toggle(w, pos, s, !s.getValue(OPEN));
        return true;
    }

    private void toggle(World w, BlockPos pos, IBlockState s, boolean open) {
        if (s.getValue(OPEN) == open) return;
        w.setBlockState(pos, s.withProperty(OPEN, open), 10);
        w.playEvent(null, open ? 1006 : 1012, pos, 0);
    }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
        boolean powered = w.isBlockPowered(pos);
        if (b != this && powered != s.getValue(OPEN) && (powered || b.getDefaultState().canProvidePower())) toggle(w, pos, s, powered);
    }
}
