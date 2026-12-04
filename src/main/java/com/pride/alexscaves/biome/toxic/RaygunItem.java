package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/** Raygun: hold use to fire a 25-block irradiating beam; 1000 charge, reload with uranium rods. */
public class RaygunItem extends Item {
    public static final int MAX_CHARGE = 1000;

    public RaygunItem() { setMaxStackSize(1); }

    public static int getCharge(ItemStack s) { return s.hasTagCompound() ? s.getTagCompound().getInteger("ChargeUsed") : 0; }
    public static void setCharge(ItemStack s, int c) { if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound()); s.getTagCompound().setInteger("ChargeUsed", c); }
    public static boolean hasCharge(ItemStack s) { return getCharge(s) < MAX_CHARGE; }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (hasCharge(s)) {
            p.setActiveHand(hand);
            p.playSound(ACSounds.get("raygun_start"), 1F, 1F);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
        boolean ok = p.capabilities.isCreativeMode;
        Item rod = Item.getItemFromBlock(ToxicBlocks.URANIUM_ROD);
        if (!ok) for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack a = p.inventory.getStackInSlot(i);
            if (a.getItem() == rod) { a.shrink(1); ok = true; break; }
        }
        if (ok) setCharge(s, 0);
        w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get(ok ? "raygun_reload" : "raygun_empty"), SoundCategory.PLAYERS, 1F, 1F);
        return new ActionResult<>(EnumActionResult.FAIL, s);
    }

    @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.NONE; }
    @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
    @Override public boolean showDurabilityBar(ItemStack s) { return getCharge(s) > 0; }
    @Override public double getDurabilityForDisplay(ItemStack s) { return getCharge(s) / (double) MAX_CHARGE; }
    @Override public int getRGBDurabilityForDisplay(ItemStack s) { return 0x77D60E; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) { return slotChanged || a.getItem() != b.getItem(); }

    /** Beam end point for a user holding the gun for `usedTicks` (shared by the server hit test and the client beam). */
    public static RayTraceResult trace(EntityLivingBase user, int usedTicks) {
        float time = usedTicks < 15 ? usedTicks / 15F : 1F;
        float maxDist = 25F * time;
        Vec3d eye = user.getPositionEyes(1F);
        Vec3d look = user.getLook(1F);
        Vec3d end = eye.add(look.scale(maxDist));
        RayTraceResult block = user.world.rayTraceBlocks(eye, end, false, true, false);
        if (block != null) end = block.hitVec;
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        List<Entity> list = user.world.getEntitiesInAABBexcluding(user, new AxisAlignedBB(eye, end).grow(1), e -> e != null && e.canBeCollidedWith() && !e.isRidingOrBeingRiddenBy(user));
        Vec3d hitAt = null;
        for (Entity e : list) {
            RayTraceResult r = e.getEntityBoundingBox().grow(0.3).calculateIntercept(eye, end);
            if (r != null && eye.distanceTo(r.hitVec) < bestD) { bestD = eye.distanceTo(r.hitVec); best = e; hitAt = r.hitVec; }
        }
        if (best != null) return new RayTraceResult(best, hitAt);
        return block != null ? block : new RayTraceResult(RayTraceResult.Type.MISS, end, EnumFacing.UP, new net.minecraft.util.math.BlockPos(end));
    }

    @Override
    public void onUsingTick(ItemStack s, EntityLivingBase user, int count) {
        int i = getMaxItemUseDuration(s) - count;
        if (!hasCharge(s)) {
            user.stopActiveHand();
            user.world.playSound(null, user.posX, user.posY, user.posZ, ACSounds.get("raygun_empty"), SoundCategory.PLAYERS, 1F, 1F);
            return;
        }
        World w = user.world;
        if (w.isRemote) return;
        if (i >= 15 && i % 2 == 0 && !(user instanceof EntityPlayer && ((EntityPlayer) user).capabilities.isCreativeMode)) setCharge(s, Math.min(getCharge(s) + 1, MAX_CHARGE));
        if (i % 20 == 0) w.playSound(null, user.posX, user.posY, user.posZ, ACSounds.get("raygun_loop"), SoundCategory.PLAYERS, 0.8F, 1F);
        if ((i - 15) % 3 != 0) return;
        Vec3d at = trace(user, i).hitVec;
        for (Entity e : w.getEntitiesWithinAABBExcludingEntity(user, new AxisAlignedBB(at.addVector(-1, -1, -1), at.addVector(1, 1, 1)))) {
            if (!(e instanceof EntityLivingBase) || e.isOnSameTeam(user) || e.isRidingOrBeingRiddenBy(user)) continue;
            boolean hit = e instanceof com.pride.alexscaves.biome.toxic.entity.TremorzillaEntity || e.attackEntityFrom(new EntityDamageSource("raygun_0", user), 1.5F);
            if (hit && !ToxicCaves.resistsRadiation(e)) ((EntityLivingBase) e).addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 800, 0));
        }
    }
}
