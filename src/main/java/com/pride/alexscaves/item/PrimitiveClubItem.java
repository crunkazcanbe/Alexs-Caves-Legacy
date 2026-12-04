package com.pride.alexscaves.item;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.pride.alexscaves.registry.ACPotions;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;

/** Primitive club: slow, heavy; 80% chance to stun what it hits (dizzy stars). */
public class PrimitiveClubItem extends Item {
    public PrimitiveClubItem() { setMaxStackSize(1); setMaxDamage(150); setFull3D(); }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        stack.damageItem(1, attacker);
        if (!target.world.isRemote) {
            boolean stunned = target.getRNG().nextFloat() < 0.8F;
            if (stunned) target.addPotionEffect(new PotionEffect(ACPotions.STUNNED, 150 + target.getRNG().nextInt(150), 0, false, false));
            target.world.playSound(null, attacker.posX, attacker.posY, attacker.posZ, ACSounds.get(stunned ? "primitive_club_hit" : "primitive_club_miss"), SoundCategory.PLAYERS, 1F, 1F);
        }
        return true;
    }

    @Override
    public int getItemEnchantability() { return 1; }

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> m = HashMultimap.create();
        if (slot == EntityEquipmentSlot.MAINHAND) {
            m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Tool modifier", 8.0D, 0));
            m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Tool modifier", -3.75D, 0));
        }
        return m;
    }

    @Override
    public boolean getIsRepairable(ItemStack a, ItemStack b) { return b.getItem() == com.pride.alexscaves.registry.ACItems.HEAVY_BONE; }
}
