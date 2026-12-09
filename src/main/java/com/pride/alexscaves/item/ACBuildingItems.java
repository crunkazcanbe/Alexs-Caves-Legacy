package com.pride.alexscaves.item;

import com.pride.alexscaves.entity.PewenBoatEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Items that place the pewen sign / boat (the vanilla ItemSign / ItemBoat hardcode their blocks/entities). */
public final class ACBuildingItems {
    private ACBuildingItems() {}

    public static class Sign extends Item {
        private final Block standing, wall;
        public Sign(Block standing, Block wall) { this.standing = standing; this.wall = wall; setMaxStackSize(16); }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World w, BlockPos pos, EnumHand hand, EnumFacing facing, float hx, float hy, float hz) {
            boolean replace = w.getBlockState(pos).getBlock().isReplaceable(w, pos);
            if (facing == EnumFacing.DOWN || !w.getBlockState(pos).getMaterial().isSolid() && !replace) return EnumActionResult.FAIL;
            if (!replace) pos = pos.offset(facing);
            ItemStack stack = player.getHeldItem(hand);
            if (!player.canPlayerEdit(pos, facing, stack) || !standing.canPlaceBlockAt(w, pos)) return EnumActionResult.FAIL;
            if (w.isRemote) return EnumActionResult.SUCCESS;
            if (facing == EnumFacing.UP) {
                int rot = MathHelper.floor((player.rotationYaw + 180F) * 16F / 360F + 0.5D) & 15;
                w.setBlockState(pos, standing.getDefaultState().withProperty(BlockStandingSign.ROTATION, rot), 11);
            } else {
                w.setBlockState(pos, wall.getDefaultState().withProperty(BlockWallSign.FACING, facing), 11);
            }
            TileEntity te = w.getTileEntity(pos);
            if (te instanceof TileEntitySign && !ItemBlock.setTileEntityNBT(w, player, pos, stack)) player.openEditSign((TileEntitySign) te);
            if (player instanceof EntityPlayerMP) net.minecraft.advancements.CriteriaTriggers.PLACED_BLOCK.trigger((EntityPlayerMP) player, pos, stack);
            stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }
    }

    public static class Boat extends Item {
        private final boolean thornwood, chest;
        public Boat() { this(false); }
        public Boat(boolean thornwood) { this(thornwood, false); }
        public Boat(boolean thornwood, boolean chest) { this.thornwood = thornwood; this.chest = chest; setMaxStackSize(1); }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack stack = p.getHeldItem(hand);
            Vec3d eye = p.getPositionEyes(1F);
            Vec3d end = eye.add(p.getLookVec().scale(5D));
            RayTraceResult hit = w.rayTraceBlocks(eye, end, true);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return new ActionResult<>(EnumActionResult.PASS, stack);
            boolean water = w.getBlockState(hit.getBlockPos()).getMaterial() == net.minecraft.block.material.Material.WATER;
            double by = water ? hit.hitVec.y - 0.12D : hit.hitVec.y;
            // original ids: ac_boat / ac_chest_boat (pewen_boat / thornwood_boat entities stay registered for old saves)
            PewenBoatEntity boat = chest ? new com.pride.alexscaves.misc.MiscBoats.ChestBoat(w, hit.hitVec.x, by, hit.hitVec.z, thornwood)
                    : new com.pride.alexscaves.misc.MiscBoats.Boat(w, hit.hitVec.x, by, hit.hitVec.z, thornwood);
            boat.rotationYaw = p.rotationYaw;
            if (!w.getCollisionBoxes(boat, boat.getEntityBoundingBox().grow(-0.1D)).isEmpty()) return new ActionResult<>(EnumActionResult.FAIL, stack);
            if (!w.isRemote) w.spawnEntity(boat);
            if (!p.capabilities.isCreativeMode) stack.shrink(1);
            p.addStat(StatList.getObjectUseStats(this));
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
    }
}
