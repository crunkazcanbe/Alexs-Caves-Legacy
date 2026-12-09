package com.pride.alexscaves.item;

import com.pride.alexscaves.entity.MagneticWeaponEntity;
import com.pride.alexscaves.magnet.MagnetUtil;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * Galena Gauntlet: hold use with a metal weapon or tool in the other hand; the gauntlet lifts it out of
 * your hand and it flies at whatever you look at, attacking on its own. Let go and it flies back.
 */
public class GalenaGauntletItem extends Item {
    public GalenaGauntletItem() { setMaxStackSize(1); setMaxDamage(150); }

    private static EnumHand other(EnumHand h) { return h == EnumHand.MAIN_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND; }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        ItemStack stack = p.getHeldItem(hand);
        ItemStack o = p.getHeldItem(other(hand));
        if (liftable(stack, o) || MagneticWeaponEntity.findFor(w, p) != null) {
            if (!p.capabilities.isCreativeMode) stack.damageItem(1, p);
            p.setActiveHand(hand);
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.FAIL, stack);
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase living, int count) {
        if (living.world.isRemote || !(living instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) living;
        EnumHand hand = p.getActiveHand();
        if (living.ticksExisted % 20 == 0) living.world.playSound(null, living.posX, living.posY, living.posZ, ACSounds.get("galena_gauntlet_use_loop"), SoundCategory.PLAYERS, 0.6F, 1F);
        if (MagneticWeaponEntity.findFor(living.world, p) != null) return;
        ItemStack o = p.getHeldItem(other(hand));
        if (liftable(stack, o)) {
            MagneticWeaponEntity e = new MagneticWeaponEntity(living.world, p, o.copy());
            p.setHeldItem(other(hand), ItemStack.EMPTY);
            living.world.spawnEntity(e);
        } else {
            p.stopActiveHand();
        }
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World w, EntityLivingBase e, int timeLeft) {
        if (e instanceof EntityPlayer) ((EntityPlayer) e).getCooldownTracker().setCooldown(this, 5);
        w.playSound(null, e.posX, e.posY, e.posZ, ACSounds.get("galena_gauntlet_stop"), SoundCategory.PLAYERS, 1F, 1F);
    }

    /** Magnetic items; with Crystallization also diamond/quartz items and the desolate dagger (upstream crystallization tag). */
    public static boolean liftable(ItemStack gauntlet, ItemStack o) {
        if (MagnetUtil.isMagneticItem(o)) return true;
        if (!com.pride.alexscaves.enchant.ACEnchants.has(gauntlet, "crystallization") || o.isEmpty()) return false;
        Item i = o.getItem();
        return i == net.minecraft.init.Items.DIAMOND || i == net.minecraft.init.Items.QUARTZ || i == net.minecraft.init.Items.DIAMOND_SWORD
                || i == net.minecraft.init.Items.DIAMOND_PICKAXE || i == net.minecraft.init.Items.DIAMOND_AXE || i == net.minecraft.init.Items.DIAMOND_SHOVEL
                || i == net.minecraft.init.Items.DIAMOND_HOE || "alexscaves:desolate_dagger".equals(String.valueOf(i.getRegistryName()));
    }

    @Override public int getItemEnchantability() { return 1; }
    @Override public boolean isEnchantable(ItemStack s) { return s.getCount() == 1; }

    @Override
    public EnumAction getItemUseAction(ItemStack s) { return EnumAction.NONE; }
    @Override
    public int getMaxItemUseDuration(ItemStack s) { return 72000; }
    @Override
    public boolean getIsRepairable(ItemStack a, ItemStack b) { return b.getItem() == Item.getItemFromBlock(com.pride.alexscaves.registry.ACBlocks.PACKED_GALENA); }
}
