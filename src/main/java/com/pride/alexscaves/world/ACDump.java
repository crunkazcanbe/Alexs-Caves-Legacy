package com.pride.alexscaves.world;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.File;
import java.io.PrintWriter;

/** /alexscaves dump: writes every alexscaves registry entry + creative tab contents (in display order) to alexscaves_dump.txt. */
final class ACDump {
    private ACDump() {}

    static File write(File dir) throws Exception {
        File f = new File(dir, "alexscaves_dump.txt");
        try (PrintWriter w = new PrintWriter(f, "UTF-8")) {
            for (Block b : ForgeRegistries.BLOCKS) if (ours(b.getRegistryName())) w.println("block " + b.getRegistryName().getResourcePath());
            for (Item i : ForgeRegistries.ITEMS) if (ours(i.getRegistryName())) w.println("item " + i.getRegistryName().getResourcePath());
            for (net.minecraftforge.fml.common.registry.EntityEntry e : ForgeRegistries.ENTITIES) if (ours(e.getRegistryName())) w.println("entity " + e.getRegistryName().getResourcePath());
            for (SoundEvent s : ForgeRegistries.SOUND_EVENTS) if (ours(s.getRegistryName())) w.println("sound " + s.getRegistryName().getResourcePath());
            for (Enchantment e : ForgeRegistries.ENCHANTMENTS) if (ours(e.getRegistryName())) w.println("enchantment " + e.getRegistryName().getResourcePath());
            for (Potion p : ForgeRegistries.POTIONS) if (ours(p.getRegistryName())) w.println("effect " + p.getRegistryName().getResourcePath());
            for (PotionType p : ForgeRegistries.POTION_TYPES) if (ours(p.getRegistryName())) w.println("potion " + p.getRegistryName().getResourcePath());
            for (net.minecraft.world.biome.Biome b : ForgeRegistries.BIOMES) if (ours(b.getRegistryName())) w.println("biome " + b.getRegistryName().getResourcePath());
            for (CaveBiome b : CaveBiome.values()) w.println("cavebiome " + b.id);
            for (String tab : com.pride.alexscaves.ACTabs.IDS) {
                for (java.util.Map.Entry<String, java.util.List<ItemStack>> e : com.pride.alexscaves.ACTabs.resolvedLayout(tab).entrySet()) {
                    if (e.getValue().isEmpty()) w.println("tabmissing " + tab + " " + e.getKey());
                    for (ItemStack s : e.getValue()) w.println("tab " + tab + " " + e.getKey() + " -> " + s.getItem().getRegistryName() + "@" + s.getMetadata() + (s.hasTagCompound() ? s.getTagCompound().toString() : ""));
                }
            }
            // alexscaves items no tab lists (should be technical / vanilla-equivalent only)
            java.util.Set<Item> listed = new java.util.HashSet<>();
            for (String tab : com.pride.alexscaves.ACTabs.IDS) for (java.util.List<ItemStack> l : com.pride.alexscaves.ACTabs.resolvedLayout(tab).values()) for (ItemStack s : l) listed.add(s.getItem());
            for (Item i : ForgeRegistries.ITEMS) if (ours(i.getRegistryName()) && !listed.contains(i)) w.println("untabbed " + i.getRegistryName().getResourcePath());
        }
        return f;
    }

    private static boolean ours(ResourceLocation r) { return r != null && r.getResourceDomain().equals("alexscaves"); }
}
