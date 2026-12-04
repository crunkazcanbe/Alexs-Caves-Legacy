package com.pride.alexscaves.biome.candy;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * The original's "edible block items": right-click a block to place it, right-click the air to eat it
 * (ACFoods values, most with a small Sugar Rush chance).
 */
public class CandyFood extends ItemBlock {
    final int food; final float sat, rush; int useTicks = 32;

    public CandyFood(Block b, int food, float sat, float rushChance) { super(b); this.food = food; this.sat = sat; this.rush = rushChance; }

    public CandyFood fast() { useTicks = 16; return this; }

    @Override public int getMaxItemUseDuration(ItemStack s) { return useTicks; }
    @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.EAT; }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        if (p.canEat(false)) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
        return new ActionResult<>(EnumActionResult.FAIL, p.getHeldItem(hand));
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) { return eat(s, w, e, food, sat, rush); }

    static ItemStack eat(ItemStack s, World w, EntityLivingBase e, int food, float sat, float rush) {
        if (e instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) e;
            p.getFoodStats().addStats(food, sat);
            w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.5F, w.rand.nextFloat() * 0.1F + 0.9F);
            if (!w.isRemote && rush > 0 && w.rand.nextFloat() < rush) p.addPotionEffect(new PotionEffect(CandyCavity.SUGAR_RUSH, 200));
            if (!p.capabilities.isCreativeMode) s.shrink(1);
        }
        return s;
    }

    /** Plain (non-block) candy food with the same rules. */
    public static class Plain extends Item {
        final int food; final float sat, rush; int useTicks = 32; boolean drink; Item container;
        public Plain(int food, float sat, float rush) { this.food = food; this.sat = sat; this.rush = rush; }
        public Plain drink(Item container) { drink = true; this.container = container; return this; }
        public Plain fast() { useTicks = 16; return this; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return useTicks; }
        @Override public EnumAction getItemUseAction(ItemStack s) { return drink ? EnumAction.DRINK : EnumAction.EAT; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            if (drink || p.canEat(false)) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
            return new ActionResult<>(EnumActionResult.FAIL, p.getHeldItem(hand));
        }
        @Override public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) {
            ItemStack r = eat(s, w, e, food, sat, rush);
            if (container != null && e instanceof EntityPlayer && !((EntityPlayer) e).capabilities.isCreativeMode) {
                if (r.isEmpty()) return new ItemStack(container);
                if (!((EntityPlayer) e).inventory.addItemStackToInventory(new ItemStack(container))) ((EntityPlayer) e).dropItem(new ItemStack(container), false);
            }
            return r;
        }
    }
}
