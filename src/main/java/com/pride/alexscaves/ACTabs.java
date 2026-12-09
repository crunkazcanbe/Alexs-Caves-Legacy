package com.pride.alexscaves;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The six original creative tabs (Magnetic, Primordial, Toxic, Abyssal, Forlorn, Candy) with the original contents and
 * order. The layout is generated from upstream ACCreativeTabRegistry into assets/alexscaves/creative_tabs.txt
 * (tools/upstream_registry.py); entries: item ids, cave_tablet/cave_codex/cave_map{biome=..}, spawn_egg_x,
 * minecraft:potion|splash_potion|lingering_potion{type}, minecraft:enchanted_book{enchant} and "jellybeans".
 */
public final class ACTabs {
    public static final String[] IDS = {"magnetic_caves", "primordial_caves", "toxic_caves", "abyssal_chasm", "forlorn_hollows", "candy_cavity"};
    private static final Map<String, List<String>> LAYOUT = new LinkedHashMap<>();
    public static final Map<String, CreativeTabs> TABS = new LinkedHashMap<>();
    private static final String[] ICONS = {"scarlet_magnet", "flytrap", "waste_drum", "submarine", "peering_coprolith", "large_peppermint"};

    static {
        for (int i = 0; i < IDS.length; i++) {
            final String id = IDS[i], icon = ICONS[i];
            TABS.put(id, new CreativeTabs("alexscaves." + id) {
                @Override public ItemStack getTabIconItem() {
                    Item it = Item.REGISTRY.getObject(new ResourceLocation(AlexsCaves.MODID, icon));
                    return new ItemStack(it == null ? Items.STICK : it);
                }
                @SideOnly(Side.CLIENT)
                @Override public void displayAllRelevantItems(NonNullList<ItemStack> list) { list.addAll(contents(this)); }
            });
        }
    }

    private ACTabs() {}

    /** The tab every alexscaves item reports (search tab / JEI only need "some" tab; the real tabs list their own layout). */
    public static CreativeTabs main() { return TABS.get(IDS[0]); }

    private static synchronized Map<String, List<String>> layout() {
        if (LAYOUT.isEmpty()) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(ACTabs.class.getResourceAsStream("/assets/alexscaves/creative_tabs.txt"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int sp = line.indexOf(' ');
                    LAYOUT.computeIfAbsent(line.substring(0, sp), k -> new ArrayList<>()).add(line.substring(sp + 1).trim());
                }
            } catch (Exception ex) { AlexsCaves.LOGGER.error("creative_tabs.txt", ex); }
        }
        return LAYOUT;
    }

    /** Stacks for one tab, original order. Entries whose item does not exist in this port are skipped (and listed by /alexscaves dump). */
    public static NonNullList<ItemStack> contents(CreativeTabs tab) {
        NonNullList<ItemStack> out = NonNullList.create();
        String id = tab.getTabLabel().substring("alexscaves.".length());
        for (String e : layout().getOrDefault(id, new ArrayList<>())) out.addAll(resolve(e));
        return out;
    }

    /** All layout entries of one tab with the stacks they resolve to (empty list = missing in this port). */
    public static Map<String, List<ItemStack>> resolvedLayout(String tab) {
        Map<String, List<ItemStack>> m = new LinkedHashMap<>();
        for (String e : layout().getOrDefault(tab, new ArrayList<>())) m.put(e, resolve(e));
        return m;
    }

    static List<ItemStack> resolve(String e) {
        List<ItemStack> out = new ArrayList<>();
        String arg = null;
        int b = e.indexOf('{');
        if (b > 0) { arg = e.substring(b + 1, e.length() - 1); e = e.substring(0, b); }
        if (e.equals("jellybeans")) {
            Item jb = item("jelly_bean");
            if (jb != null) { NonNullList<ItemStack> l = NonNullList.create(); jb.getSubItems(CreativeTabs.SEARCH, l); out.addAll(l); }
            return out;
        }
        if (e.startsWith("minecraft:")) {
            if (e.equals("minecraft:enchanted_book")) {
                Enchantment en = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(AlexsCaves.MODID, arg));
                if (en != null) out.add(ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(en, en.getMaxLevel())));
            } else {
                PotionType pt = ForgeRegistries.POTION_TYPES.getValue(new ResourceLocation(AlexsCaves.MODID, arg));
                Item it = Item.REGISTRY.getObject(new ResourceLocation(e));
                if (pt != null && it != null) out.add(PotionUtils.addPotionToItemStack(new ItemStack(it), pt));
            }
            return out;
        }
        if (e.startsWith("spawn_egg_")) {
            ResourceLocation ent = new ResourceLocation(AlexsCaves.MODID, e.substring("spawn_egg_".length()));
            if (ForgeRegistries.ENTITIES.containsKey(ent)) {
                ItemStack s = new ItemStack(Items.SPAWN_EGG);
                net.minecraft.item.ItemMonsterPlacer.applyEntityIdToItemStack(s, ent);
                out.add(s);
            }
            return out;
        }
        Item it = item(e);
        if (it == null) return out;
        if (arg != null && arg.startsWith("biome=")) {
            ItemStack s = new ItemStack(it);
            NBTTagCompound t = new NBTTagCompound();
            t.setString("CaveBiome", "alexscaves:" + arg.substring(6));
            s.setTagCompound(t);
            out.add(s);
            return out;
        }
        out.add(new ItemStack(it));
        return out;
    }

    private static Item item(String id) { return Item.REGISTRY.getObject(new ResourceLocation(AlexsCaves.MODID, id)); }

}
