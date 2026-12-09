package com.pride.alexscaves.item;

import com.google.common.collect.Multimap;
import com.pride.alexscaves.entity.DinosaurSpiritEntity;
import com.pride.alexscaves.entity.ExtinctionSpearEntity;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * ExtinctionSpearItem (from the Luxtructosaurus' tectonic shards): melee 8 with a Tremorsaurus spirit bite and
 * fire; while drawn three Grottoceratops spirit heads circle you; thrown it summons a Subterranodon spirit.
 */
public class ExtinctionSpearItem extends Item {
    public ExtinctionSpearItem() { setMaxStackSize(1); setMaxDamage(1300); setFull3D(); }

    @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
    @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
    @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
    @Override public int getItemEnchantability() { return 1; }
    @Override public boolean isEnchantable(ItemStack s) { return s.getCount() == 1; }
    @Override public boolean getIsRepairable(ItemStack s, ItemStack repair) { return repair.getItem() == ACItems.TECTONIC_SHARD || super.getIsRepairable(s, repair); }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        p.setActiveHand(hand);
        if (!w.isRemote) {
            w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("extinction_spear_summon"), SoundCategory.PLAYERS, 1F, 1F);
            int heads = 3 + com.pride.alexscaves.enchant.ACEnchants.level(p.getHeldItem(hand), "herd_phalanx"); // Herd Phalanx: more grotto heads
            for (int i = 0; i < heads; i++) {
                DinosaurSpiritEntity s = new DinosaurSpiritEntity(w);
                s.setPosition(p.posX, p.posY, p.posZ);
                s.setType(DinosaurSpiritEntity.Type.GROTTOCERATOPS);
                s.setPlayer(p);
                s.setRotateOffset(i * 360F / heads);
                w.spawnEntity(s);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World w, EntityLivingBase e, int timeLeft) {
        if (!(e instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) e;
        float f = ItemBow.getArrowVelocity(getMaxItemUseDuration(stack) - timeLeft);
        if (f > 0.1F && !w.isRemote) {
            stack.damageItem(1, p);
            ExtinctionSpearEntity spear = new ExtinctionSpearEntity(w, p, stack.copy());
            spear.shoot(p, p.rotationPitch, p.rotationYaw, 0F, f * 3.5F, 1F);
            if (p.capabilities.isCreativeMode) spear.pickupStatus = net.minecraft.entity.projectile.EntityArrow.PickupStatus.CREATIVE_ONLY;
            w.spawnEntity(spear);
            w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("extinction_spear_throw"), SoundCategory.PLAYERS, 1F, 1F);
            if (!p.capabilities.isCreativeMode) p.inventory.deleteStack(stack);
            p.addStat(StatList.getObjectUseStats(this));
        }
        if (!w.isRemote) for (DinosaurSpiritEntity s : w.getEntitiesWithinAABB(DinosaurSpiritEntity.class, p.getEntityBoundingBox().grow(30)))
            if (p.getUniqueID().equals(s.getPlayerId()) && s.getType() == DinosaurSpiritEntity.Type.GROTTOCERATOPS) s.setFading(true);
    }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        target.setFire(5);
        stack.damageItem(1, attacker);
        if (attacker instanceof EntityPlayer && !attacker.world.isRemote) {
            DinosaurSpiritEntity s = new DinosaurSpiritEntity(attacker.world);
            s.setPosition((attacker.posX + target.posX) / 2, attacker.posY + 1, (attacker.posZ + target.posZ) / 2);
            s.setType(DinosaurSpiritEntity.Type.TREMORSAURUS);
            s.setEnchantmentLevel(com.pride.alexscaves.enchant.ACEnchants.level(stack, "chomping_spirit"));
            s.setPlayer((EntityPlayer) attacker);
            s.setTarget(target);
            s.lookAt(target);
            s.setDelaySpawn(5);
            attacker.world.spawnEntity(s);
        }
        return true;
    }

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> m = super.getAttributeModifiers(slot, stack);
        if (slot == EntityEquipmentSlot.MAINHAND) {
            m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Tool modifier", 8D, 0));
            m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Tool modifier", -3D, 0));
        }
        return m;
    }
}
