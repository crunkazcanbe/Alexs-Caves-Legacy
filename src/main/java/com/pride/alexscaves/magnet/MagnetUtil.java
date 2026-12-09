package com.pride.alexscaves.magnet;

import com.pride.alexscaves.entity.IMagneticMob;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.item.ItemSword;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraft.block.Block;

/** 1.12 version of Alex's Caves MagnetUtil: what metal things magnets and the galena gauntlet move. */
public final class MagnetUtil {
    private MagnetUtil() {}

    public static boolean isMagneticItem(ItemStack s) {
        if (s.isEmpty()) return false;
        Item i = s.getItem();
        if (i == Items.IRON_INGOT || i == Items.IRON_NUGGET || i == Items.GOLD_INGOT || i == Items.GOLD_NUGGET || i == Items.BUCKET
                || i == Items.WATER_BUCKET || i == Items.LAVA_BUCKET || i == Items.SHEARS || i == Items.COMPASS || i == Items.CLOCK
                || i == Items.MINECART || i == Items.CAULDRON || i == Items.IRON_DOOR || i == Items.CHAINMAIL_HELMET || i == Items.FLINT_AND_STEEL) return true;
        if (i == ACItems.SCARLET_NEODYMIUM_INGOT || i == ACItems.AZURE_NEODYMIUM_INGOT || i == ACItems.RAW_SCARLET_NEODYMIUM || i == ACItems.RAW_AZURE_NEODYMIUM
                || i == ACItems.FERROUSLIME_BALL || i == ACItems.TELECORE || i == ACItems.HEAVYWEIGHT || i == ACItems.NOTOR_GIZMO) return true;
        if (i instanceof ItemArmor) {
            ItemArmor.ArmorMaterial m = ((ItemArmor) i).getArmorMaterial();
            return m == ItemArmor.ArmorMaterial.IRON || m == ItemArmor.ArmorMaterial.CHAIN || m == ItemArmor.ArmorMaterial.GOLD;
        }
        if (i instanceof ItemTool) { String m = ((ItemTool) i).getToolMaterialName(); return "IRON".equals(m) || "GOLD".equals(m); }
        if (i instanceof ItemSword) { String m = ((ItemSword) i).getToolMaterialName(); return "IRON".equals(m) || "GOLD".equals(m); }
        Block b = Block.getBlockFromItem(i);
        return isMagneticBlock(b);
    }

    public static boolean isMagneticBlock(Block b) {
        return b == Blocks.IRON_BLOCK || b == Blocks.IRON_BARS || b == Blocks.IRON_TRAPDOOR || b == Blocks.ANVIL || b == Blocks.HOPPER
                || b == Blocks.RAIL || b == Blocks.GOLDEN_RAIL || b == Blocks.DETECTOR_RAIL || b == Blocks.ACTIVATOR_RAIL || b == Blocks.CAULDRON
                || b == com.pride.alexscaves.registry.ACBlocks.SCRAP_METAL || b == com.pride.alexscaves.registry.ACBlocks.SCRAP_METAL_PLATE
                || b == com.pride.alexscaves.registry.ACBlocks.METAL_SWARF || b == com.pride.alexscaves.registry.ACBlocks.BLOCK_OF_SCARLET_NEODYMIUM
                || b == com.pride.alexscaves.registry.ACBlocks.BLOCK_OF_AZURE_NEODYMIUM;
    }

    /** Living things count as magnetic when they wear at least one piece of metal armor. */
    public static boolean isDynamicallyMagnetic(EntityLivingBase e) {
        if (e instanceof IMagneticMob || e.isPotionActive(com.pride.alexscaves.potion.ACEffects.MAGNETIZING)) return true;
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}) {
            if (isMagneticItem(e.getItemStackFromSlot(slot))) return true;
        }
        return false;
    }

    public static boolean isPulledByMagnets(Entity e) {
        if (e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) return false;
        if (e instanceof EntityItem) return isMagneticItem(((EntityItem) e).getItem());
        if (e instanceof EntityLivingBase) return isDynamicallyMagnetic((EntityLivingBase) e);
        if (e instanceof EntityFallingBlock) return ((EntityFallingBlock) e).getBlock() != null && isMagneticBlock(((EntityFallingBlock) e).getBlock().getBlock());
        return e instanceof EntityMinecart;
    }
}
