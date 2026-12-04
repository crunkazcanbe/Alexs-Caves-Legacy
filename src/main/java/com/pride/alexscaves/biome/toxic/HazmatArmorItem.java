package com.pride.alexscaves.biome.toxic;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.EnumHelper;

/** Hazmat suit: each piece blocks 25 % of radiation; acid can't corrode it. */
public class HazmatArmorItem extends ItemArmor {
    public static final ArmorMaterial HAZMAT = EnumHelper.addArmorMaterial("alexscaves_hazmat", "alexscaves:hazmat_suit", 20, new int[]{2, 4, 5, 2}, 9, SoundEvents.ITEM_ARMOR_EQUIP_GENERIC, 0F);

    public HazmatArmorItem(EntityEquipmentSlot slot) { super(HAZMAT, 0, slot); }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return slot == EntityEquipmentSlot.LEGS ? "alexscaves:textures/armor/hazmat_suit_1.png" : "alexscaves:textures/armor/hazmat_suit_0.png";
    }
}
