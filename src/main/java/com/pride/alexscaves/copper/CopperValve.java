package com.pride.alexscaves.copper;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ITickable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * CopperValveBlock: a hand wheel on a pipe stub. Right-click winds it down (creaks, 20 ticks) and it gives a redstone
 * signal of 15 while fully turned (strong into the block it is mounted on); right-click again winds it back up.
 * The wheel itself is drawn by CopperValveRenderer with the original CopperValveModel.
 */
public class CopperValve extends Block {
    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    public static final PropertyBool TURNED = PropertyBool.create("turned");
    private static final AxisAlignedBB[] BOX = {
            new AxisAlignedBB(1 / 16D, 5 / 16D, 1 / 16D, 15 / 16D, 1, 15 / 16D),   // down
            new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 11 / 16D, 15 / 16D),  // up
            new AxisAlignedBB(1 / 16D, 1 / 16D, 4 / 16D, 15 / 16D, 15 / 16D, 1),   // north
            new AxisAlignedBB(1 / 16D, 1 / 16D, 0, 15 / 16D, 15 / 16D, 12 / 16D),  // south
            new AxisAlignedBB(4 / 16D, 1 / 16D, 1 / 16D, 1, 15 / 16D, 15 / 16D),   // west
            new AxisAlignedBB(0, 1 / 16D, 1 / 16D, 12 / 16D, 15 / 16D, 15 / 16D)}; // east

    public CopperValve() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setHardness(3F);
        setResistance(12F);
        setHarvestLevel("pickaxe", 1);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(TURNED, false));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, TURNED); }
    @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7)).withProperty(TURNED, (m & 8) != 0); }
    @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getIndex() | (s.getValue(TURNED) ? 8 : 0); }
    @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
    @Override public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }

    @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @Override public boolean isFullCube(IBlockState s) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.ENTITYBLOCK_ANIMATED; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return BOX[s.getValue(FACING).getIndex()]; }

    @Override
    public boolean canPlaceBlockOnSide(World w, BlockPos pos, EnumFacing side) {
        BlockPos on = pos.offset(side.getOpposite());
        return w.getBlockState(on).isSideSolid(w, on, side);
    }

    @Override
    public IBlockState getStateForPlacement(World w, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, facing).withProperty(TURNED, w.isBlockPowered(pos));
    }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
        EnumFacing f = s.getValue(FACING);
        BlockPos on = pos.offset(f.getOpposite());
        if (!w.getBlockState(on).isSideSolid(w, on, f)) { dropBlockAsItem(w, pos, s, 0); w.setBlockToAir(pos); }
    }

    @Override
    public boolean onBlockActivated(World w, BlockPos pos, IBlockState s, EntityPlayer p, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if (p.isSneaking()) return false;
        TileEntity te = w.getTileEntity(pos);
        if (!(te instanceof Tile)) return false;
        Tile t = (Tile) te;
        if (!w.isRemote) t.setMovingDown(!s.getValue(TURNED) && !t.movingDown);
        return true;
    }

    @Override
    public void breakBlock(World w, BlockPos pos, IBlockState s) {
        super.breakBlock(w, pos, s);
        w.notifyNeighborsOfStateChange(pos, this, false);
        w.notifyNeighborsOfStateChange(pos.offset(s.getValue(FACING).getOpposite()), this, false);
    }

    @Override public boolean canProvidePower(IBlockState s) { return true; }
    @Override public int getWeakPower(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return s.getValue(TURNED) ? 15 : 0; }
    @Override public int getStrongPower(IBlockState s, IBlockAccess w, BlockPos p, EnumFacing side) { return s.getValue(TURNED) && s.getValue(FACING) == side ? 15 : 0; }

    @Override public boolean hasTileEntity(IBlockState s) { return true; }
    @Nullable @Override public TileEntity createTileEntity(World w, IBlockState s) { return new Tile(); }

    /** CopperValveBlockEntity: downProgress 0..10, 0.5 per tick. */
    public static class Tile extends TileEntity implements ITickable {
        public boolean movingDown;
        public float downProgress, prevDownProgress;
        private boolean init;

        void setMovingDown(boolean b) {
            movingDown = b;
            markDirty();
            IBlockState s = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, s, s, 3);
        }

        @Override
        public void update() {
            IBlockState s = world.getBlockState(pos);
            if (!(s.getBlock() instanceof CopperValve)) return;
            if (!init) { init = true; if (s.getValue(TURNED) && !movingDown && downProgress == 0) { movingDown = true; prevDownProgress = downProgress = 10F; } }
            prevDownProgress = downProgress;
            if (movingDown && downProgress < 10F) {
                if (downProgress == 0 && world.isRemote) sound("copper_valve_creak_on");
                downProgress += 0.5F;
            } else if (!movingDown && downProgress > 0F) {
                if (downProgress == 10F && world.isRemote) sound("copper_valve_creak_off");
                downProgress -= 0.5F;
            }
            if (world.isRemote) return;
            boolean turned = movingDown && downProgress >= 10F;
            if (turned != s.getValue(TURNED)) {
                world.setBlockState(pos, s.withProperty(TURNED, turned), 3);
                world.notifyNeighborsOfStateChange(pos, s.getBlock(), false);
                world.notifyNeighborsOfStateChange(pos.offset(s.getValue(FACING).getOpposite()), s.getBlock(), false);
            }
        }

        private void sound(String name) {
            world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ACSounds.get(name), SoundCategory.BLOCKS, 1F, world.rand.nextFloat() * 0.4F + 0.8F, false);
        }

        public float getDownAmount(float pt) { return (prevDownProgress + (downProgress - prevDownProgress) * pt) * 0.1F; }

        @Override public boolean shouldRefresh(World w, BlockPos p, IBlockState o, IBlockState n) { return o.getBlock() != n.getBlock(); }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound t) { super.writeToNBT(t); t.setBoolean("MovingDown", movingDown); t.setFloat("Down", downProgress); return t; }
        @Override public void readFromNBT(NBTTagCompound t) { super.readFromNBT(t); movingDown = t.getBoolean("MovingDown"); downProgress = prevDownProgress = t.getFloat("Down"); init = true; }
        @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
        @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
        @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { movingDown = pkt.getNbtCompound().getBoolean("MovingDown"); }
        @Override public AxisAlignedBB getRenderBoundingBox() { return new AxisAlignedBB(pos).grow(1); }
    }
}
