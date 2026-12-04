package com.pride.alexscaves.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;

/** 1.20-style slab (type=bottom/top/double) so the original blockstate files work unchanged. */
public class ACSlab extends Block {
    public enum Type implements IStringSerializable {
        TOP, BOTTOM, DOUBLE;
        public String getName() { return name().toLowerCase(); }
    }

    public static final PropertyEnum<Type> TYPE = PropertyEnum.create("type", Type.class);
    private static final AxisAlignedBB BOTTOM = new AxisAlignedBB(0, 0, 0, 1, 0.5, 1);
    private static final AxisAlignedBB TOP = new AxisAlignedBB(0, 0.5, 0, 1, 1, 1);

    public ACSlab(Material m, SoundType s, float hardness, float resistance) {
        super(m);
        setSoundType(s);
        setHardness(hardness);
        setResistance(resistance);
        setDefaultState(blockState.getBaseState().withProperty(TYPE, Type.BOTTOM));
        useNeighborBrightness = true;
    }

    @Override
    protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TYPE); }
    @Override
    public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(TYPE, Type.values()[meta % 3]); }
    @Override
    public int getMetaFromState(IBlockState s) { return s.getValue(TYPE).ordinal(); }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
        Type t = s.getValue(TYPE);
        return t == Type.DOUBLE ? FULL_BLOCK_AABB : t == Type.TOP ? TOP : BOTTOM;
    }

    @Override
    public boolean isOpaqueCube(IBlockState s) { return s.getValue(TYPE) == Type.DOUBLE; }
    @Override
    public boolean isFullCube(IBlockState s) { return s.getValue(TYPE) == Type.DOUBLE; }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) {
        Type t = s.getValue(TYPE);
        if (t == Type.DOUBLE) return BlockFaceShape.SOLID;
        if (f == EnumFacing.UP && t == Type.TOP) return BlockFaceShape.SOLID;
        if (f == EnumFacing.DOWN && t == Type.BOTTOM) return BlockFaceShape.SOLID;
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public boolean doesSideBlockRendering(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing f) {
        Type t = s.getValue(TYPE);
        return t == Type.DOUBLE || (f == EnumFacing.UP && t == Type.TOP) || (f == EnumFacing.DOWN && t == Type.BOTTOM);
    }

    @Override
    public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState here = w.getBlockState(pos);
        if (here.getBlock() == this) return here.withProperty(TYPE, Type.DOUBLE);
        if (facing == EnumFacing.DOWN || (facing != EnumFacing.UP && hy > 0.5F)) return getDefaultState().withProperty(TYPE, Type.TOP);
        return getDefaultState();
    }

    @Override
    public boolean isReplaceable(IBlockAccess w, BlockPos pos) {
        return false;
    }

    @Override
    public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing facing, float hx, float hy, float hz) {
        ItemStack held = p.getHeldItem(hand);
        Type t = s.getValue(TYPE);
        if (t != Type.DOUBLE && !held.isEmpty() && held.getItem() == net.minecraft.item.Item.getItemFromBlock(this)
                && ((t == Type.BOTTOM && facing == EnumFacing.UP) || (t == Type.TOP && facing == EnumFacing.DOWN))) {
            if (!w.isRemote) {
                w.setBlockState(pos, s.withProperty(TYPE, Type.DOUBLE));
                SoundType st = getSoundType(s, w, pos, p);
                w.playSound(null, pos, st.getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, (st.getVolume() + 1F) / 2F, st.getPitch() * 0.8F);
                if (!p.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }
        return false;
    }

    @Override
    public int quantityDropped(IBlockState s, int fortune, Random r) { return s.getValue(TYPE) == Type.DOUBLE ? 2 : 1; }
    @Override
    public int damageDropped(IBlockState s) { return 0; }
}
