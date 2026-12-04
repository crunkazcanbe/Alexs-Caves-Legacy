package com.pride.alexscaves.item;

import com.pride.alexscaves.registry.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/** Primordial armor (caveman hide); textures from the original armor layer. */
public class PrimordialArmorItem extends ItemArmor {
    public PrimordialArmorItem(EntityEquipmentSlot slot) { super(ACItems.PRIMORDIAL, 0, slot); }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return slot == EntityEquipmentSlot.LEGS ? "alexscaves:textures/armor/primordial_armor_1.png" : "alexscaves:textures/armor/primordial_armor_0.png";
    }
}
