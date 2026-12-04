package com.pride.alexscaves.item;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

import java.util.function.Supplier;

/** Prehistoric mixtures: bowl foods (stack 1) that give the bowl back. */
public class ACBowlFood extends ItemFood {
    private final Supplier<PotionEffect> effect;

    public ACBowlFood(int food, float sat, Supplier<PotionEffect> effect) {
        super(food, sat, false);
        this.effect = effect;
        setMaxStackSize(1);
    }

    @Override
    protected void onFoodEaten(ItemStack stack, World w, EntityPlayer p) {
        if (!w.isRemote && effect != null) p.addPotionEffect(effect.get());
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, World w, EntityLivingBase e) {
        super.onItemUseFinish(stack, w, e);
        return new ItemStack(Items.BOWL);
    }
}
