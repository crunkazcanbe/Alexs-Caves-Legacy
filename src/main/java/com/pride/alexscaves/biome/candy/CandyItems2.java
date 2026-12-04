package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Candy tools/weapons that fire candy projectiles. */
public final class CandyItems2 {
    private CandyItems2() {}

    /** Sugar staff: right-click = 3 spinning peppermints orbit you; sneak = sugar hex at your feet (SugarStaffItem). */
    public static Item SUGAR_STAFF, VANILLA_SCOOP, CHOCOLATE_SCOOP, SWEETBERRY_SCOOP, FROSTMINT_SPEAR, SODA_ROCKET, SHOT_GUM, CANDY_CANE_HOOK;

    static void load() {
        SUGAR_STAFF = ACItems.reg("sugar_staff", new Item() {
            { setMaxStackSize(1); setMaxDamage(100); setFull3D(); }
            @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
                ItemStack s = p.getHeldItem(hand);
                if (!w.isRemote) {
                    if (p.isSneaking()) {
                        SugarHexEntity h = new SugarHexEntity(w);
                        h.owner = p;
                        BlockPos g = new BlockPos(p);
                        while (g.getY() > 1 && w.isAirBlock(g.down())) g = g.down();
                        h.setPosition(p.posX, g.getY(), p.posZ);
                        w.spawnEntity(h);
                        w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("sugar_staff_cast_hex"), SoundCategory.PLAYERS, 1F, 1F);
                        p.getCooldownTracker().setCooldown(this, 100);
                    } else {
                        for (int i = 0; i < 3; i++) {
                            CandyProjectile m = new CandyProjectile(w, p, CandyProjectile.PEPPERMINT);
                            m.orbitAngle = i * 120F; m.life = 80;
                            m.setPosition(p.posX, p.posY + p.height * 0.45, p.posZ);
                            w.spawnEntity(m);
                        }
                        w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("sugar_staff_cast_peppermint"), SoundCategory.PLAYERS, 1F, 1F);
                        p.getCooldownTracker().setCooldown(this, 40);
                    }
                    s.damageItem(1, p);
                }
                p.swingArm(hand);
                return new ActionResult<>(EnumActionResult.SUCCESS, s);
            }
        });
        VANILLA_SCOOP = ACItems.reg("vanilla_ice_cream_scoop", thrower(CandyProjectile.SCOOP_VANILLA, 16));
        CHOCOLATE_SCOOP = ACItems.reg("chocolate_ice_cream_scoop", thrower(CandyProjectile.SCOOP_CHOCOLATE, 16));
        SWEETBERRY_SCOOP = ACItems.reg("sweetberry_ice_cream_scoop", thrower(CandyProjectile.SCOOP_SWEETBERRY, 16));
        SODA_ROCKET = ACItems.reg("purple_soda_bottle_rocket", thrower(CandyProjectile.SODA_ROCKET, 16));
        FROSTMINT_SPEAR = ACItems.reg("frostmint_spear", new Spear());
        SHOT_GUM = ACItems.reg("shot_gum", new ShotGum());
        CANDY_CANE_HOOK = ACItems.reg("candy_cane_hook", new CandyCaneHookItem());
        for (String c : SweetishFishEntity.COLORS) ACItems.reg("sweetish_fish_" + c + "_bucket", new FishBucket(c));
        /* asset names: ACItems.reg("sweetish_fish_red_bucket" ACItems.reg("sweetish_fish_green_bucket" ACItems.reg("sweetish_fish_blue_bucket"
           ACItems.reg("sweetish_fish_yellow_bucket" ACItems.reg("sweetish_fish_pink_bucket" */
    }

    static Item thrower(int kind, int stack) {
        return new Item() {
            { setMaxStackSize(stack); }
            @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
                ItemStack s = p.getHeldItem(hand);
                if (!w.isRemote) {
                    CandyProjectile c = new CandyProjectile(w, p, kind);
                    c.shoot(p, p.rotationPitch, p.rotationYaw, 0F, kind == CandyProjectile.SODA_ROCKET ? 1.2F : 1.0F, 1F);
                    w.spawnEntity(c);
                }
                w.playSound(null, p.posX, p.posY, p.posZ, net.minecraft.init.SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.5F, 0.6F);
                if (!p.capabilities.isCreativeMode) s.shrink(1);
                return new ActionResult<>(EnumActionResult.SUCCESS, s);
            }
        };
    }

    /** Frostmint spear: hold to charge, release to throw (freezes), or stab in melee. */
    static class Spear extends Item {
        Spear() { setMaxStackSize(16); setFull3D(); }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
        @Override public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase e, int left) {
            float f = Math.min(1F, (getMaxItemUseDuration(s) - left) / 20F);
            if (f < 0.1F || !(e instanceof EntityPlayer)) return;
            EntityPlayer p = (EntityPlayer) e;
            if (!w.isRemote) {
                CandyProjectile c = new CandyProjectile(w, p, CandyProjectile.FROSTMINT_SPEAR);
                c.shoot(p, p.rotationPitch, p.rotationYaw, 0F, f * 2.5F, 1F);
                w.spawnEntity(c);
                w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("frostmint_spear_throw"), SoundCategory.PLAYERS, 1F, 1F);
            }
            if (!p.capabilities.isCreativeMode) s.shrink(1);
        }
        @Override public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) { t.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS, 200, 3)); return true; }
    }

    /** Shot Gum: a gumball shotgun, 8 shots per gumball pile reload (ShotGumItem). */
    static class ShotGum extends Item {
        ShotGum() { setMaxStackSize(1); setFull3D(); }
        static int ammo(ItemStack s) { return s.hasTagCompound() ? s.getTagCompound().getInteger("Gumballs") : 0; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            if (!s.hasTagCompound()) s.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            if (ammo(s) > 0) {
                if (!w.isRemote) for (int i = 0; i < 4; i++) {
                    CandyProjectile g = new CandyProjectile(w, p, CandyProjectile.GUMBALL);
                    g.damage = 3F; g.bounces = 2;
                    g.shoot(p, p.rotationPitch, p.rotationYaw, 0F, 1.6F, 10F);
                    w.spawnEntity(g);
                }
                s.getTagCompound().setInteger("Gumballs", ammo(s) - 1);
                w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("shotgum_shoot"), SoundCategory.PLAYERS, 1F, 1F);
                p.getCooldownTracker().setCooldown(this, 12);
            } else {
                boolean ok = p.capabilities.isCreativeMode;
                for (int i = 0; i < p.inventory.getSizeInventory() && !ok; i++) {
                    ItemStack a = p.inventory.getStackInSlot(i);
                    if (a.getItem() == CandyItems.GUMBALL_PILE) { a.shrink(1); ok = true; }
                }
                if (ok) s.getTagCompound().setInteger("Gumballs", 8);
                w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get(ok ? "shotgum_reload" : "shotgum_empty"), SoundCategory.PLAYERS, 1F, 1F);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    /** Releases a sweetish fish of its colour into soda or water. */
    static class FishBucket extends Item {
        final String color;
        FishBucket(String color) { this.color = color; setMaxStackSize(1); }
        @Override public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, net.minecraft.util.EnumFacing f, float x, float y, float z) {
            BlockPos at = pos.offset(f);
            if (!w.isRemote) {
                w.setBlockState(at, CandyBlocks.PURPLE_SODA.getDefaultState(), 11);
                SweetishFishEntity e = new SweetishFishEntity(w);
                e.setColor(java.util.Arrays.asList(SweetishFishEntity.COLORS).indexOf(color));
                e.setLocationAndAngles(at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, p.rotationYaw, 0);
                e.enablePersistence();
                w.spawnEntity(e);
            }
            if (!p.capabilities.isCreativeMode) p.setHeldItem(hand, new ItemStack(net.minecraft.init.Items.BUCKET));
            return EnumActionResult.SUCCESS;
        }
    }
}
