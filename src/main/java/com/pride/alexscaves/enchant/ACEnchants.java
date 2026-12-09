package com.pride.alexscaves.enchant;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The 51 Alex's Caves weapon enchantments (upstream ACEnchantmentRegistry / ACWeaponEnchantment): same ids, rarity,
 * max level, cost curve, incompatibilities. Each applies only to its one AC item. Weapons read them via {@link #level}.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACEnchants {
    public static final Map<String, Enchantment> ALL = new LinkedHashMap<>();
    private static final Map<String, EnumEnchantmentType> TYPES = new LinkedHashMap<>();

    private ACEnchants() {}

    private static EnumEnchantmentType type(String item) {
        return TYPES.computeIfAbsent(item, k -> EnumHelper.addEnchantmentType("ALEXSCAVES_" + k.toUpperCase(),
                i -> i != null && i.getRegistryName() != null && i.getRegistryName().getResourceDomain().equals(AlexsCaves.MODID) && i.getRegistryName().getResourcePath().equals(k)));
    }

    public static final class ACWeaponEnchantment extends Enchantment {
        private final int levels, minXP;

        ACWeaponEnchantment(String name, Rarity rarity, String item, int levels, int minXP, EntityEquipmentSlot... slots) {
            super(rarity, type(item), slots);
            this.levels = levels;
            this.minXP = minXP;
            setName(AlexsCaves.MODID + "." + name);
            setRegistryName(new ResourceLocation(AlexsCaves.MODID, name));
        }

        @Override public int getMinEnchantability(int i) { return 1 + (i - 1) * minXP; }
        @Override public int getMaxEnchantability(int i) { return super.getMinEnchantability(i) + 30; }
        @Override public int getMaxLevel() { return levels; }
        @Override protected boolean canApplyTogether(Enchantment e) { return this != e && compatible(this, e) && compatible(e, this); }
        // upstream: isTradeable / isAllowedOnBooks follow the "enchantments_in_loot" config (default false); discoverable true
        @Override public boolean isAllowedOnBooks() { return com.pride.alexscaves.ACConfig.enchantmentsInLoot; }
    }

    private static final EntityEquipmentSlot MAIN = EntityEquipmentSlot.MAINHAND, OFF = EntityEquipmentSlot.OFFHAND;
    private static final Enchantment.Rarity C = Enchantment.Rarity.COMMON, U = Enchantment.Rarity.UNCOMMON, R = Enchantment.Rarity.RARE, V = Enchantment.Rarity.VERY_RARE;

    private static void add(String name, Enchantment.Rarity r, String item, int levels, int minXP, EntityEquipmentSlot... slots) {
        ALL.put(name, new ACWeaponEnchantment(name, r, item, levels, minXP, slots));
    }

    static {
        add("field_extension", C, "galena_gauntlet", 4, 6, MAIN, OFF);
        add("crystallization", R, "galena_gauntlet", 1, 15, MAIN, OFF);
        add("ferrous_haste", R, "galena_gauntlet", 1, 15, MAIN, OFF);
        add("arrow_inducting", R, "resistor_shield", 1, 18, MAIN, OFF);
        add("heavy_slam", C, "resistor_shield", 3, 6, MAIN, OFF);
        add("swiftwood", R, "primitive_club", 3, 8, MAIN);
        add("bonking", V, "primitive_club", 1, 18, MAIN);
        add("dazing_sweep", R, "primitive_club", 2, 10, MAIN);
        add("plummeting_flight", R, "extinction_spear", 3, 13, MAIN);
        add("herd_phalanx", R, "extinction_spear", 3, 13, MAIN);
        add("chomping_spirit", R, "extinction_spear", 2, 10, MAIN);
        add("energy_efficiency", C, "raygun", 3, 5, MAIN);
        add("solar", C, "raygun", 1, 14, MAIN);
        add("x_ray", C, "raygun", 1, 12, MAIN);
        add("gamma_ray", R, "raygun", 1, 18, MAIN);
        add("second_wave", R, "ortholance", 1, 12, MAIN);
        add("flinging", C, "ortholance", 3, 8, MAIN);
        add("sea_swing", R, "ortholance", 1, 10, MAIN);
        add("tsunami", V, "ortholance", 1, 20, MAIN);
        add("charting_call", C, "magic_conch", 4, 7, MAIN);
        add("lasting_morale", R, "magic_conch", 3, 8, MAIN);
        add("taxing_bellow", R, "magic_conch", 1, 19, MAIN);
        add("enveloping_bubble", R, "sea_staff", 1, 13, MAIN);
        add("bouncing_bolt", R, "sea_staff", 1, 13, MAIN);
        add("seapairing", V, "sea_staff", 1, 10, MAIN);
        add("triple_splash", R, "sea_staff", 1, 15, MAIN);
        add("soak_seeking", C, "sea_staff", 3, 5, MAIN);
        add("detonating_death", R, "totem_of_possession", 1, 11, MAIN);
        add("rapid_possession", C, "totem_of_possession", 3, 5, MAIN);
        add("sightless", R, "totem_of_possession", 1, 13, MAIN);
        add("astral_transferring", R, "totem_of_possession", 1, 12, MAIN);
        add("impending_stab", C, "desolate_dagger", 3, 6, MAIN);
        add("sated_blade", C, "desolate_dagger", 2, 11, MAIN);
        add("double_stab", R, "desolate_dagger", 1, 12, MAIN);
        add("precise_volley", R, "dreadbow", 1, 18, MAIN);
        add("dark_nock", R, "dreadbow", 3, 10, MAIN);
        add("relentless_darkness", V, "dreadbow", 1, 20, MAIN);
        add("twilight_perfection", R, "dreadbow", 3, 7, MAIN);
        add("shaded_respite", V, "dreadbow", 1, 9, MAIN);
        add("targeted_ricochet", R, "shot_gum", 1, 16, MAIN);
        add("triple_split", R, "shot_gum", 1, 12, MAIN);
        add("bouncy_ball", C, "shot_gum", 3, 7, MAIN);
        add("explosive_flavor", V, "shot_gum", 1, 16, MAIN);
        add("far_flung", C, "candy_cane_hook", 3, 6, MAIN);
        add("sharp_cane", C, "candy_cane_hook", 2, 8, MAIN);
        add("straight_hook", R, "candy_cane_hook", 1, 12, MAIN);
        add("spell_lasting", C, "sugar_staff", 3, 8, MAIN);
        add("peppermint_punting", R, "sugar_staff", 1, 12, MAIN);
        add("humungous_hex", U, "sugar_staff", 2, 9, MAIN);
        add("multiple_mint", U, "sugar_staff", 2, 9, MAIN);
        add("seekcandy", R, "sugar_staff", 1, 16, MAIN);
    }

    /** Upstream ACEnchantmentRegistry.areCompatible (checked both ways). */
    static boolean compatible(Enchantment a, Enchantment b) {
        return !(pair(a, b, "x_ray", "gamma_ray") || pair(a, b, "second_wave", "tsunami") || pair(a, b, "bouncing_bolt", "triple_splash")
                || pair(a, b, "detonating_death", "astral_transferring") || pair(a, b, "impending_stab", "double_stab")
                || pair(a, b, "targeted_ricochet", "triple_split")
                || (a == ALL.get("taxing_bellow") && (b == Enchantments.UNBREAKING || b == Enchantments.MENDING))
                || (a == ALL.get("relentless_darkness") && (b == ALL.get("precise_volley") || b == ALL.get("dark_nock") || b == ALL.get("twilight_perfection"))));
    }

    private static boolean pair(Enchantment a, Enchantment b, String x, String y) {
        return (a == ALL.get(x) && b == ALL.get(y)) || (a == ALL.get(y) && b == ALL.get(x));
    }

    /** Level of an Alex's Caves enchantment on a stack (0 if absent). */
    public static int level(ItemStack stack, String name) {
        Enchantment e = ALL.get(name);
        return e == null || stack == null || stack.isEmpty() ? 0 : EnchantmentHelper.getEnchantmentLevel(e, stack);
    }

    public static boolean has(ItemStack stack, String name) { return level(stack, name) > 0; }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Enchantment> e) {
        for (Enchantment en : ALL.values()) e.getRegistry().register(en);
    }

    /** Upstream items: enchantment value 1, enchantable when unstacked. */
    public static boolean enchantable(ItemStack s) { return s.getCount() == 1; }
    public static final int ENCHANTABILITY = 1;

}
