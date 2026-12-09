package com.pride.alexscaves.registry;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.item.*;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemFood;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACItems {
    public static final List<Item> ITEMS = new ArrayList<>();
    public static final ItemArmor.ArmorMaterial PRIMORDIAL = EnumHelper.addArmorMaterial("alexscaves_primordial", "alexscaves:primordial", 20, new int[]{2, 5, 6, 2}, 15, net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0.5F);

    // Magnetic
    public static final Item RAW_SCARLET_NEODYMIUM = reg("raw_scarlet_neodymium", new Item());
    public static final Item RAW_AZURE_NEODYMIUM = reg("raw_azure_neodymium", new Item());
    public static final Item SCARLET_NEODYMIUM_INGOT = reg("scarlet_neodymium_ingot", new Item());
    public static final Item AZURE_NEODYMIUM_INGOT = reg("azure_neodymium_ingot", new Item());
    public static final Item TELECORE = reg("telecore", new Item());
    public static final Item NOTOR_GIZMO = reg("notor_gizmo", new Item());
    public static final Item HEAVYWEIGHT = reg("heavyweight", new Item());
    public static final Item FERROUSLIME_BALL = reg("ferrouslime_ball", new Item());
    public static final Item RESISTOR_SHIELD = reg("resistor_shield", new ResistorShieldItem());
    public static final Item SEEKING_ARROW = reg("seeking_arrow", new SeekingArrowItem());
    public static final Item GALENA_GAUNTLET = reg("galena_gauntlet", new GalenaGauntletItem());
    // Primordial
    public static final Item TRILOCARIS_BUCKET = reg("trilocaris_bucket", new MobBucketItem("trilocaris"));
    public static final Item TRILOCARIS_TAIL = reg("trilocaris_tail", new ItemFood(2, 0.3F, true));
    public static final Item COOKED_TRILOCARIS_TAIL = reg("cooked_trilocaris_tail", new ItemFood(5, 0.5F, true));
    public static final Item PINE_NUTS = reg("pine_nuts", new ItemFood(2, 0.175F, false));
    public static final Item PEWEN_SAP = reg("pewen_sap", new Item());
    public static final Item AMBER_CURIOSITY = reg("amber_curiosity", new Item());
    public static final Item DINOSAUR_NUGGET = reg("dinosaur_nugget", new ItemFood(3, 0.3F, true));
    public static final Item DINOSAUR_CHOP = reg("dinosaur_chop", new ItemFood(6, 0.6F, true));
    public static final Item COOKED_DINOSAUR_CHOP = reg("cooked_dinosaur_chop", new ItemFood(12, 0.9F, true));
    public static final Item SERENE_SALAD = reg("serene_salad", new ACBowlFood(5, 0.35F, null));
    public static final Item SEETHING_STEW = reg("seething_stew", new ACBowlFood(6, 0.6F, () -> new PotionEffect(com.pride.alexscaves.potion.ACEffects.RAGE, 2200)));
    public static final Item PRIMORDIAL_SOUP = reg("primordial_soup", new ACBowlFood(6, 0.6F, () -> new PotionEffect(MobEffects.HASTE, 800)));
    public static final Item TOUGH_HIDE = reg("tough_hide", new Item());
    public static final Item HEAVY_BONE = reg("heavy_bone", new Item());
    public static final Item PRIMITIVE_CLUB = reg("primitive_club", new PrimitiveClubItem());
    public static final Item PRIMORDIAL_HELMET = reg("primordial_helmet", new PrimordialArmorItem(EntityEquipmentSlot.HEAD));
    public static final Item PRIMORDIAL_TUNIC = reg("primordial_tunic", new PrimordialArmorItem(EntityEquipmentSlot.CHEST));
    public static final Item PRIMORDIAL_PANTS = reg("primordial_pants", new PrimordialArmorItem(EntityEquipmentSlot.LEGS));
    public static final Item LIMESTONE_SPEAR = reg("limestone_spear", new LimestoneSpearItem());
    public static final Item TECTONIC_SHARD = reg("tectonic_shard", new Item());
    public static final Item EXTINCTION_SPEAR = reg("extinction_spear", new ExtinctionSpearItem());
    public static final Item PEWEN_DOOR = reg("pewen_door", new net.minecraft.item.ItemDoor(com.pride.alexscaves.registry.ACBlocks.PEWEN_DOOR));
    public static final Item PEWEN_SIGN = reg("pewen_sign", new ACBuildingItems.Sign(ACBlocks.PEWEN_SIGN, ACBlocks.PEWEN_WALL_SIGN));
    public static final Item PEWEN_BOAT = reg("pewen_boat", new ACBuildingItems.Boat());
    public static final Item CAVE_BOOK = reg("cave_book", new CaveItems.Book());
    public static final Item CAVE_TABLET = reg("cave_tablet", new CaveItems.BiomeItem(false));
    public static final Item CAVE_CODEX = reg("cave_codex", new CaveItems.BiomeItem(true));
    public static final Item CAVE_MAP = reg("cave_map", new CaveItems.CaveMap());
    public static final Item OMINOUS_CATALYST = reg("ominous_catalyst", new OminousCatalystItem());

    private ACItems() {}

    public static Item reg(String name, Item i) {
        i.setRegistryName(new ResourceLocation(AlexsCaves.MODID, name));
        i.setUnlocalizedName(AlexsCaves.MODID + "." + name);
        i.setCreativeTab(AlexsCaves.TAB);
        ITEMS.add(i);
        return i;
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Item> e) {
        com.pride.alexscaves.biome.BiomeModules.items();
        for (Item i : ITEMS) e.getRegistry().register(i);
    }
}
