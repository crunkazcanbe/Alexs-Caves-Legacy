package com.pride.alexscaves.tech;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.registries.IForgeRegistryEntry;

import javax.annotation.Nullable;

/**
 * The 1.20 smithing table "armor + polarity template + material" as a shapeless crafting recipe (1.12 has no smithing
 * table). Result: the armor with Trim {pattern: "alexscaves:polarity", material: ...}; TrimLayer draws the upstream
 * polarity trim texture tinted with the material colour (vanilla trim palettes).
 */
public class TrimRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    public static final String[] MATERIALS = {"iron", "gold", "diamond", "emerald", "redstone", "lapis", "quartz", "copper"};
    public static final int[] COLORS = {0xECECEC, 0xDEB12D, 0x6EECD2, 0x11A036, 0xBD2008, 0x416E97, 0xE3D4C4, 0xB4684D};

    @Nullable static String material(ItemStack s) {
        if (s.getItem() == Items.IRON_INGOT) return "iron";
        if (s.getItem() == Items.GOLD_INGOT) return "gold";
        if (s.getItem() == Items.DIAMOND) return "diamond";
        if (s.getItem() == Items.EMERALD) return "emerald";
        if (s.getItem() == Items.REDSTONE) return "redstone";
        if (s.getItem() == Items.DYE && s.getMetadata() == 4) return "lapis";
        if (s.getItem() == Items.QUARTZ) return "quartz";
        for (int id : OreDictionary.getOreIDs(s)) if (OreDictionary.getOreName(id).equals("ingotCopper")) return "copper";
        return null;
    }

    public static int color(String material) {
        for (int i = 0; i < MATERIALS.length; i++) if (MATERIALS[i].equals(material)) return COLORS[i];
        return 0xECECEC;
    }

    private static ItemStack[] find(InventoryCrafting inv) {
        ItemStack armor = ItemStack.EMPTY, template = ItemStack.EMPTY, mat = ItemStack.EMPTY;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof ItemArmor && armor.isEmpty()) armor = s;
            else if (s.getItem() == TechItems.POLARITY_ARMOR_TRIM_SMITHING_TEMPLATE && template.isEmpty()) template = s;
            else if (material(s) != null && mat.isEmpty()) mat = s;
            else return null;
        }
        return armor.isEmpty() || template.isEmpty() || mat.isEmpty() ? null : new ItemStack[]{armor, template, mat};
    }

    @Override public boolean matches(InventoryCrafting inv, World w) { return find(inv) != null; }

    @Override public ItemStack getCraftingResult(InventoryCrafting inv) {
        ItemStack[] f = find(inv);
        if (f == null) return ItemStack.EMPTY;
        ItemStack out = f[0].copy();
        out.setCount(1);
        NBTTagCompound trim = new NBTTagCompound();
        trim.setString("pattern", "alexscaves:polarity");
        trim.setString("material", material(f[2]));
        if (!out.hasTagCompound()) out.setTagCompound(new NBTTagCompound());
        out.getTagCompound().setTag("Trim", trim);
        return out;
    }

    @Override public boolean canFit(int w, int h) { return w * h >= 3; }
    @Override public ItemStack getRecipeOutput() { return ItemStack.EMPTY; }
    @Override public boolean isDynamic() { return true; }
}
