package com.pride.alexscaves.item;

import com.pride.alexscaves.entity.ThrownSpearEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/** Limestone spear: charge like a trident and throw. */
public class LimestoneSpearItem extends Item {
    public LimestoneSpearItem() { setMaxStackSize(1); setMaxDamage(100); setFull3D(); }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        p.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World w, EntityLivingBase e, int timeLeft) {
        int used = getMaxItemUseDuration(stack) - timeLeft;
        if (used < 10 || !(e instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) e;
        if (!w.isRemote) {
            ThrownSpearEntity spear = new ThrownSpearEntity(w, p, stack.copy());
            spear.shoot(p, p.rotationPitch, p.rotationYaw, 0F, 2.0F, 1.0F);
            if (p.capabilities.isCreativeMode) spear.pickupStatus = net.minecraft.entity.projectile.EntityArrow.PickupStatus.CREATIVE_ONLY;
            w.spawnEntity(spear);
            if (!p.capabilities.isCreativeMode) p.inventory.deleteStack(stack);
        }
        w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1F, 0.6F);
    }

    @Override
    public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
    @Override
    public int getMaxItemUseDuration(ItemStack s) { return 72000; }
}
