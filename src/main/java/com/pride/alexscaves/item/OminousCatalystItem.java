package com.pride.alexscaves.item;

import com.pride.alexscaves.entity.LuxtructosaurusEntity;
import com.pride.alexscaves.entity.SauropodBaseEntity;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ominous Catalyst: use it on a Volcanic Core to wake the Luxtructosaurus. */
public class OminousCatalystItem extends Item {
    @Override
    public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
        if (w.getBlockState(pos).getBlock() != ACBlocks.VOLCANIC_CORE) return EnumActionResult.PASS;
        if (!w.isRemote) {
            w.setBlockState(pos, ACBlocks.PRIMAL_MAGMA.getDefaultState());
            LuxtructosaurusEntity boss = new LuxtructosaurusEntity(w);
            boss.setLocationAndAngles(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, p.rotationYaw + 180, 0);
            boss.enablePersistence();
            w.spawnEntity(boss);
            boss.tryAnimation(SauropodBaseEntity.ANIMATION_SUMMON);
            w.playSound(null, pos, ACSounds.get("luxtructosaurus_summon"), SoundCategory.HOSTILE, 4F, 1F);
            if (!p.capabilities.isCreativeMode) p.getHeldItem(hand).shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}
