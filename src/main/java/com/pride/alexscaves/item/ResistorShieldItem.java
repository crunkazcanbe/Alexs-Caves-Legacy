package com.pride.alexscaves.item;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Resistor Shield (ResistorShieldItem): blocks like a shield; after 10 ticks of holding it slams, then pulses every
 * 5 ticks, hurting and pushing (scarlet) or pulling (azure) everything within 5 blocks. Sneak + use flips polarity.
 */
public class ResistorShieldItem extends Item {
    public ResistorShieldItem() { setMaxStackSize(1); setMaxDamage(1000); }

    @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BLOCK; }
    @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
    @Override public boolean isShield(ItemStack s, @Nullable EntityLivingBase e) { return true; }
    @Override public int getItemEnchantability() { return 1; }
    @Override public boolean getIsRepairable(ItemStack s, ItemStack r) { return r.getItem() == ACItems.SCARLET_NEODYMIUM_INGOT || r.getItem() == ACItems.AZURE_NEODYMIUM_INGOT; }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        p.setActiveHand(hand);
        if (p.isSneaking()) tag(s).setBoolean("Polarity", !isScarlet(s));
        p.playSound(ACSounds.get("resistor_shield_spin"), 1F, 1F);
        return new ActionResult<>(EnumActionResult.SUCCESS, s);
    }

    @Override
    public void onUsingTick(ItemStack s, EntityLivingBase living, int count) {
        int i = getMaxItemUseDuration(s) - count;
        boolean scarlet = isScarlet(s);
        boolean firstHit = i >= 10 && i <= 12;
        float range = 5F;
        World w = living.world;
        if (w.isRemote) {
            setUseTime(s, i);
            if (i == 10) living.playSound(ACSounds.get("resistor_shield_slam"), 1F, 1F);
            if (i >= 10 && i % 5 == 0) {
                living.playSound(ACSounds.get(scarlet ? "resistor_shield_scarlet_loop" : "resistor_shield_azure_loop"), 0.6F, 1F);
                int max = 5 + living.getRNG().nextInt(5);
                for (int k = 0; k < max; k++) {
                    double ang = (k / (double) max) * Math.PI * 2, d = range * 0.5 + range * 0.5 * living.getRNG().nextFloat();
                    double px = living.posX + Math.sin(ang) * d, pz = living.posZ + Math.cos(ang) * d, py = living.posY + 0.2 + (living.getRNG().nextFloat() - 0.5) * 0.3;
                    // scarlet arcs jump from the ring into the shield, azure arcs leap out of it
                    if (scarlet) AlexsCaves.PROXY.particle(6, px, py, pz, living.posX, living.posY + 0.2, living.posZ);
                    else AlexsCaves.PROXY.particle(7, living.posX, living.posY + 0.2, living.posZ, px, py, pz);
                }
            }
            return;
        }
        if (i >= 10 && i % 5 == 0) {
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, living.getEntityBoundingBox().grow(5, 1, 5))) {
                if (e == living || living.isOnSameTeam(e) || e.getDistance(living) > range) continue;
                e.attackEntityFrom(living instanceof EntityPlayer ? DamageSource.causePlayerDamage((EntityPlayer) living) : DamageSource.causeMobDamage(living), firstHit ? 6 + 3 * com.pride.alexscaves.enchant.ACEnchants.level(s, "heavy_slam") : 2);
                double dx = e.posX - living.posX, dz = e.posZ - living.posZ;
                if (scarlet) e.knockBack(living, firstHit ? 0.5F : 0.2F, -dx, -dz);
                else e.knockBack(living, firstHit ? 0.5F : 0.2F, dx, dz);
            }
        }
        if (i == 10) s.damageItem(1, living);
    }

    @Override
    public void onUpdate(ItemStack s, World w, Entity e, int slot, boolean held) {
        if (getUseTime(s) != 0 && e instanceof EntityLivingBase && ((EntityLivingBase) e).getActiveItemStack() != s) { setUseTime(s, 0); tag(s).setInteger("PrevUseTime", 0); }
        if (w.isRemote) {
            NBTTagCompound t = tag(s);
            t.setInteger("PrevSwitchTime", t.getInteger("SwitchTime"));
            int sw = t.getInteger("SwitchTime");
            if (isScarlet(s) && sw < 5) t.setInteger("SwitchTime", sw + 1);
            if (!isScarlet(s) && sw > 0) t.setInteger("SwitchTime", sw - 1);
        }
    }

    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) { return slotChanged || a.getItem() != b.getItem(); }

    @Override
    public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
        tip.add(TextFormatting.GRAY + I18n.translateToLocal("item.alexscaves.resistor_shield.desc"));
    }

    private static NBTTagCompound tag(ItemStack s) { if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound()); return s.getTagCompound(); }
    public static boolean isScarlet(ItemStack s) { return s.hasTagCompound() && s.getTagCompound().getBoolean("Polarity"); }
    public static void setUseTime(ItemStack s, int t) { NBTTagCompound c = tag(s); c.setInteger("PrevUseTime", c.getInteger("UseTime")); c.setInteger("UseTime", t); }
    public static int getUseTime(ItemStack s) { return s.hasTagCompound() ? s.getTagCompound().getInteger("UseTime") : 0; }
    public static float lerpUse(ItemStack s, float pt) { if (!s.hasTagCompound()) return 0; NBTTagCompound c = s.getTagCompound(); return c.getInteger("PrevUseTime") + pt * (c.getInteger("UseTime") - c.getInteger("PrevUseTime")); }
    public static float lerpSwitch(ItemStack s, float pt) { if (!s.hasTagCompound()) return 0; NBTTagCompound c = s.getTagCompound(); return c.getInteger("PrevSwitchTime") + pt * (c.getInteger("SwitchTime") - c.getInteger("PrevSwitchTime")); }
}
