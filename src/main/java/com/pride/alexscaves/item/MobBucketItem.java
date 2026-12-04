package com.pride.alexscaves.item;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Bucket of trilocaris: empties water + releases the creature. */
public class MobBucketItem extends Item {
    private final String entity;

    public MobBucketItem(String entity) { this.entity = entity; setMaxStackSize(1); }

    @Override
    public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
        BlockPos at = w.getBlockState(pos).getBlock().isReplaceable(w, pos) ? pos : pos.offset(f);
        if (!w.isRemote) {
            w.setBlockState(at, Blocks.FLOWING_WATER.getDefaultState());
            Entity e = EntityList.createEntityByIDFromName(new ResourceLocation("alexscaves", entity), w);
            if (e != null) {
                e.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.rand.nextFloat() * 360F, 0);
                if (e instanceof EntityLiving) ((EntityLiving) e).enablePersistence();
                w.spawnEntity(e);
            }
            if (!p.capabilities.isCreativeMode) p.setHeldItem(hand, new ItemStack(Items.BUCKET));
        }
        return EnumActionResult.SUCCESS;
    }
}
