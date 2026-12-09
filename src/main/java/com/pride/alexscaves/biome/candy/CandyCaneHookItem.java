package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/** Candy cane hook: fire a grappling hook; right-click again to reel yourself in. Hooking a gum worm lets you ride it. */
public class CandyCaneHookItem extends Item {
    public CandyCaneHookItem() { setMaxStackSize(1); setMaxDamage(256); setFull3D(); }
    @Override public int getItemEnchantability() { return 1; }

    static CandyCaneHookEntity active(World w, EntityPlayer p) {
        for (CandyCaneHookEntity h : w.getEntitiesWithinAABB(CandyCaneHookEntity.class, p.getEntityBoundingBox().grow(64))) if (h.getOwner() == p) return h;
        return null;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (!w.isRemote) {
            if (p.getRidingEntity() instanceof GumWormEntity) { p.dismountRidingEntity(); return new ActionResult<>(EnumActionResult.SUCCESS, s); }
            CandyCaneHookEntity h = active(w, p);
            if (h == null) {
                h = new CandyCaneHookEntity(w, p, s);
                w.spawnEntity(h);
                w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("candy_cane_hook_launch"), SoundCategory.NEUTRAL, 0.5F, 0.6F);
            } else if (!h.reeling) {
                h.reeling = true;
                s.damageItem(1, p);
                w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("candy_cane_hook_reel"), SoundCategory.NEUTRAL, 1F, 0.6F);
            } else h.setDead();
        }
        p.swingArm(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, s);
    }
}
