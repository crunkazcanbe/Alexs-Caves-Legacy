package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.item.ACBowlFood;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemFood;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.common.util.EnumHelper;

/** Forlorn Hollows items (ids from the original ACItemRegistry). */
public final class ForlornItems {
    private ForlornItems() {}

    public static final ItemArmor.ArmorMaterial DARKNESS = EnumHelper.addArmorMaterial("alexscaves_darkness", "alexscaves:darkness", 15, new int[]{4, 5, 1, 1}, 40, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0.5F);

    public static final Item GUANO = ACItems.reg("guano", new ForlornItemTypes.Guano());
    public static final Item MOTH_DUST = ACItems.reg("moth_dust", new ForlornItemTypes.MothDust());
    public static final Item FERTILIZER = ACItems.reg("fertilizer", new ForlornItemTypes.Fertilizer());
    public static final Item DARK_TATTERS = ACItems.reg("dark_tatters", new Item());
    public static final Item OCCULT_GEM = ACItems.reg("occult_gem", new ForlornItemTypes.OccultGem());
    public static final Item TOTEM_OF_POSSESSION = ACItems.reg("totem_of_possession", new ForlornItemTypes.TotemOfPossession());
    public static final Item DESOLATE_DAGGER = ACItems.reg("desolate_dagger", new ForlornItemTypes.DesolateDagger());
    public static final Item CORRODENT_TEETH = ACItems.reg("corrodent_teeth", new Item());
    public static final Item BURROWING_ARROW = ACItems.reg("burrowing_arrow", new ForlornItemTypes.BurrowingArrowItem());
    public static final Item VESPER_WING = ACItems.reg("vesper_wing", new ItemFood(3, 0.2F, false).setPotionEffect(new PotionEffect(MobEffects.HUNGER, 1200), 1F));
    public static final Item VESPER_STEW = ACItems.reg("vesper_stew", new ACBowlFood(5, 0.3F, () -> new PotionEffect(MobEffects.NIGHT_VISION, 2400)));
    public static final Item PURE_DARKNESS = ACItems.reg("pure_darkness", new ForlornItemTypes.Glinting());
    public static final Item SHADOW_SILK = ACItems.reg("shadow_silk", new Item());
    public static final Item HOOD_OF_DARKNESS = ACItems.reg("hood_of_darkness", new ForlornItemTypes.DarknessArmor(EntityEquipmentSlot.HEAD));
    public static final Item CLOAK_OF_DARKNESS = ACItems.reg("cloak_of_darkness", new ForlornItemTypes.DarknessArmor(EntityEquipmentSlot.CHEST));
    public static final Item DARKENED_APPLE = ACItems.reg("darkened_apple", new ForlornItemTypes.DarkenedApple());
    public static final Item DREADBOW = ACItems.reg("dreadbow", new ForlornItemTypes.Dreadbow());
    public static final Item THORNWOOD_DOOR = ACItems.reg("thornwood_door", new ItemDoor(ForlornBlocks.THORNWOOD_DOOR));
    public static final Item THORNWOOD_SIGN = ACItems.reg("thornwood_sign", new com.pride.alexscaves.item.ACBuildingItems.Sign(ForlornBlocks.THORNWOOD_SIGN, ForlornBlocks.THORNWOOD_WALL_SIGN));
    public static final Item THORNWOOD_BOAT = ACItems.reg("thornwood_boat", new com.pride.alexscaves.item.ACBuildingItems.Boat(true));
    static { ForlornBlocks.THORNWOOD_SIGN.item = () -> THORNWOOD_SIGN; ForlornBlocks.THORNWOOD_WALL_SIGN.item = () -> THORNWOOD_SIGN; }

    static void load() {}
}
