package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

/** Forlorn Hollows item behaviours (1.12 ports of MothDustItem, OccultGemItem, DreadbowItem, ...). */
public final class ForlornItemTypes {
    private ForlornItemTypes() {}

    /** Entity the player looks at within range, or null. */
    @Nullable
    static Entity lookedAt(EntityLivingBase p, double range, @Nullable Entity skip) {
        Vec3d eye = p.getPositionEyes(1F), look = p.getLook(1F), end = eye.add(look.scale(range));
        RayTraceResult block = p.world.rayTraceBlocks(eye, end, false, true, false);
        double max = block == null ? range : block.hitVec.distanceTo(eye);
        Entity best = null;
        for (Entity e : p.world.getEntitiesWithinAABBExcludingEntity(p, p.getEntityBoundingBox().expand(look.x * range, look.y * range, look.z * range).grow(1))) {
            if (e == skip || !e.canBeCollidedWith()) continue;
            RayTraceResult r = e.getEntityBoundingBox().grow(0.3).calculateIntercept(eye, end);
            if (r != null && r.hitVec.distanceTo(eye) < max) { max = r.hitVec.distanceTo(eye); best = e; }
        }
        return best;
    }

    static Vec3d lookHit(EntityLivingBase p, double range) {
        Vec3d eye = p.getPositionEyes(1F), end = eye.add(p.getLook(1F).scale(range));
        Entity e = lookedAt(p, range, null);
        if (e != null) return e.getPositionVector().addVector(0, e.height * 0.5, 0);
        RayTraceResult r = p.world.rayTraceBlocks(eye, end, false, true, false);
        return r == null ? end : r.hitVec;
    }

    public static class Glinting extends Item {
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
    }

    /** Guano: throw it like a snowball. */
    public static class Guano extends Item {
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.NEUTRAL, 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
            if (!w.isRemote) { ForlornProjectiles.Guano g = new ForlornProjectiles.Guano(w, p); g.shoot(p, p.rotationPitch, p.rotationYaw, 0F, 1F, 1F); w.spawnEntity(g); }
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    /** Moth dust: draw back and blow a cloud; whoever it hits becomes the target of every forlorn creature nearby. */
    public static class MothDust extends Item {
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
        @Override public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase living, int left) {
            if (!(living instanceof EntityPlayer)) return;
            EntityPlayer p = (EntityPlayer) living;
            float f = (getMaxItemUseDuration(s) - left) / 20F;
            float strength = Math.min(1F, (f * f + f * 2F) / 3F);
            float dist = strength * 5F;
            Vec3d hit = lookHit(p, dist);
            if (w.isRemote) {
                for (int j = 0; j < Math.ceil(dist * 3); j++) {
                    Vec3d from = p.getPositionEyes(1F).addVector(itemRand.nextFloat() - 0.5, itemRand.nextFloat() - 0.5, itemRand.nextFloat() - 0.5);
                    Vec3d v = hit.addVector(itemRand.nextFloat() - 0.5, itemRand.nextFloat() - 0.5, itemRand.nextFloat() - 0.5).subtract(p.getPositionEyes(1F)).normalize().scale(strength * 0.5);
                    ForlornParticles.mothDust(w, from.x, from.y, from.z, v.x, v.y, v.z);
                }
            } else {
                Entity t = lookedAt(p, dist, null);
                if (t instanceof EntityLivingBase) {
                    for (EntityLiving m : w.getEntitiesWithinAABB(EntityLiving.class, t.getEntityBoundingBox().grow(32))) {
                        if (m != t && (m instanceof ForlornMob || m instanceof GloomothEntity) && !m.isOnSameTeam(t)) { m.setAttackTarget((EntityLivingBase) t); m.setRevengeTarget((EntityLivingBase) t); }
                    }
                }
            }
            if (!p.capabilities.isCreativeMode) s.shrink(1);
        }
    }

    /** Fertilizer (from guano): four bone meal applications at once. */
    public static class Fertilizer extends Item {
        @Override public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            ItemStack s = p.getHeldItem(hand);
            boolean any = false;
            for (int i = 0; i < 4; i++) {
                ItemStack fake = new ItemStack(Items.DYE, 1, 15);
                if (ItemDye.applyBonemeal(fake, w, pos, p, hand)) any = true; else break;
            }
            if (!any) return EnumActionResult.PASS;
            if (!w.isRemote) w.playEvent(2005, pos, 0);
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            return EnumActionResult.SUCCESS;
        }
    }

    /** Occult gem: right-click a beholder to bind; use anywhere in the same dimension to see through it. */
    public static class OccultGem extends Item {
        public OccultGem() { setMaxStackSize(64); }
        static boolean bound(ItemStack s) { return s.hasTagCompound() && s.getTagCompound().hasKey("BeholderPos"); }
        @Override public boolean hasEffect(ItemStack s) { return bound(s); }
        @Override public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            if (!(w.getBlockState(pos).getBlock() instanceof ForlornBlockTypes.Beholder)) return EnumActionResult.PASS;
            w.playSound(null, pos, SoundEvents.ENTITY_ENDEREYE_DEATH, SoundCategory.PLAYERS, 1F, 1F);
            ItemStack s = p.getHeldItem(hand);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong("BeholderPos", pos.toLong());
            tag.setInteger("BeholderDimension", w.provider.getDimension());
            if (!p.capabilities.isCreativeMode && s.getCount() == 1) s.setTagCompound(tag);
            else {
                ItemStack one = new ItemStack(this);
                one.setTagCompound(tag);
                if (!p.capabilities.isCreativeMode) s.shrink(1);
                if (!p.inventory.addItemStackToInventory(one)) p.dropItem(one, false);
            }
            return EnumActionResult.SUCCESS;
        }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            if (!bound(s)) return new ActionResult<>(EnumActionResult.PASS, s);
            if (!w.isRemote && s.getTagCompound().getInteger("BeholderDimension") == w.provider.getDimension()) {
                BlockPos pos = BlockPos.fromLong(s.getTagCompound().getLong("BeholderPos"));
                ((WorldServer) w).getChunkProvider().loadChunk(pos.getX() >> 4, pos.getZ() >> 4);
                net.minecraft.tileentity.TileEntity te = w.getTileEntity(pos);
                if (te instanceof BeholderTile) ((BeholderTile) te).startObserving(p);
                else { s.getTagCompound().removeTag("BeholderPos"); p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.occult_gem.desc_unbound"), true); }
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
        @SideOnly(Side.CLIENT) @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (bound(s)) { BlockPos p = BlockPos.fromLong(s.getTagCompound().getLong("BeholderPos")); tip.add(net.minecraft.util.text.TextFormatting.GRAY + "Beholder: " + p.getX() + ", " + p.getY() + ", " + p.getZ()); }
        }
    }

    /** Totem of possession: hit a mob to bind it; hold right-click while looking at it to steer it where you look. */
    public static class TotemOfPossession extends Item {
        public TotemOfPossession() { setMaxStackSize(1); setMaxDamage(1000); }
        @Override public int getItemEnchantability() { return 1; }
        @Override public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase e, int left) { Entity c = bound(w, s); if (c != null) c.setGlowing(false); }
        static Entity bound(World w, ItemStack s) { return s.hasTagCompound() && s.getTagCompound().hasKey("BoundId") ? w.getEntityByID(s.getTagCompound().getInteger("BoundId")) : null; }
        @Override public boolean hitEntity(ItemStack s, EntityLivingBase target, EntityLivingBase attacker) {
            if (!(target instanceof EntityPlayer) && !(target instanceof ForsakenEntity)) {
                NBTTagCompound t = s.hasTagCompound() ? s.getTagCompound() : new NBTTagCompound();
                t.setInteger("BoundId", target.getEntityId());
                s.setTagCompound(t);
                attacker.world.playSound(null, attacker.posX, attacker.posY, attacker.posZ, ACSounds.get("totem_of_possession_use"), SoundCategory.PLAYERS, 1F, 1.3F);
            }
            return true;
        }
        @Override public boolean hasEffect(ItemStack s) { return s.hasTagCompound() && s.getTagCompound().hasKey("BoundId"); }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BLOCK; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            Entity c = bound(w, s);
            // Sightless: steer it without looking at it
            if (c != null && c.isEntityAlive() && (lookedAt(p, 32, null) == c || com.pride.alexscaves.enchant.ACEnchants.has(s, "sightless"))) {
                p.playSound(ACSounds.get("totem_of_possession_use"), 1F, 1F);
                p.setActiveHand(hand);
                return new ActionResult<>(EnumActionResult.SUCCESS, s);
            }
            return new ActionResult<>(EnumActionResult.PASS, s);
        }
        @Override public void onUsingTick(ItemStack s, EntityLivingBase user, int left) {
            Entity c = bound(user.world, s);
            boolean broken = s.getItemDamage() >= s.getMaxDamage() - 1;
            if (c == null || !c.isEntityAlive() || broken) {
                // Detonating Death: the possessed mob explodes (no block damage) when it dies or the totem runs out
                if (c != null && !user.world.isRemote && com.pride.alexscaves.enchant.ACEnchants.has(s, "detonating_death"))
                    user.world.newExplosion(user, c.posX, c.posY, c.posZ, 2F + (float) Math.floor(c.width), false, false);
                if (c != null) c.setGlowing(false);
                if (s.hasTagCompound()) s.getTagCompound().removeTag("BoundId");
                user.stopActiveHand();
                return;
            }
            int i = getMaxItemUseDuration(s) - left;
            float time = i < 15 ? i / 15F : 1F;
            Vec3d to = lookHit(user, 32F * time);
            if (user.world.isRemote) {
                for (int k = 0; k < 1 + c.width * 2; k++) user.world.spawnParticle(EnumParticleTypes.REDSTONE, c.posX + (itemRand.nextFloat() - 0.5) * c.width, c.posY + itemRand.nextFloat() * c.height, c.posZ + (itemRand.nextFloat() - 0.5) * c.width, 0, 0, 0);
                return;
            }
            if (i % 2 == 0 && !(user instanceof EntityPlayer && ((EntityPlayer) user).capabilities.isCreativeMode)) s.damageItem(1, user);
            if (c instanceof EntityLiving) {
                // Rapid Possession: faster control
                ((EntityLiving) c).getNavigator().tryMoveToXYZ(to.x, to.y, to.z, time * (1.25F + 0.35F * com.pride.alexscaves.enchant.ACEnchants.level(s, "rapid_possession")));
                if (com.pride.alexscaves.enchant.ACEnchants.has(s, "sightless")) c.setGlowing(true);
                boolean astral = com.pride.alexscaves.enchant.ACEnchants.has(s, "astral_transferring");
                for (EntityLivingBase e : user.world.getEntitiesWithinAABB(EntityLivingBase.class, c.getEntityBoundingBox().grow(3))) {
                    if (e != c && e != user && !e.isOnSameTeam(c)) {
                        ((EntityLiving) c).setAttackTarget(e); ((EntityLiving) c).setRevengeTarget(e);
                        // Astral Transferring: jump into a stronger mob it fights
                        if (astral && i % 4 == 0 && e instanceof EntityLiving && !(e instanceof ForsakenEntity) && e.getHealth() > ((EntityLiving) c).getHealth()) {
                            c.setGlowing(false);
                            s.getTagCompound().setInteger("BoundId", e.getEntityId());
                            user.world.playSound(null, user.posX, user.posY, user.posZ, ACSounds.get("totem_of_possession_use"), SoundCategory.PLAYERS, 1F, 1F);
                            break;
                        }
                    }
                }
            }
        }
    }

    /** Desolate dagger: every hit summons a spectral dagger that orbits the victim and stabs it again. */
    public static class DesolateDagger extends ItemSword {
        public DesolateDagger() { super(ToolMaterial.DIAMOND); setMaxDamage(360); }
        @Override public float getAttackDamage() { return 3F; }
        @Override public boolean hitEntity(ItemStack s, EntityLivingBase target, EntityLivingBase attacker) {
            super.hitEntity(s, target, attacker);
            if (!attacker.world.isRemote && attacker instanceof EntityPlayer) {
                // Impending Stab: orbits twice as long, stabs harder; Double Stab: two daggers; Sated Blade: stabs feed you
                int impending = com.pride.alexscaves.enchant.ACEnchants.level(s, "impending_stab");
                for (int k = 0; k < 1 + com.pride.alexscaves.enchant.ACEnchants.level(s, "double_stab"); k++) {
                    ForlornProjectiles.DesolateDagger d = new ForlornProjectiles.DesolateDagger(attacker.world, (EntityPlayer) attacker, target);
                    d.orbitFor = (impending > 0 ? 40 : 20) + itemRand.nextInt(10);
                    d.damage = 2F + impending * 2F;
                    d.sated = com.pride.alexscaves.enchant.ACEnchants.level(s, "sated_blade");
                    attacker.world.spawnEntity(d);
                }
            }
            return true;
        }
        @Override public boolean getIsRepairable(ItemStack a, ItemStack b) { return b.getItem() == ForlornItems.PURE_DARKNESS; }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
    }

    public static class BurrowingArrowItem extends ItemArrow {
        @Override public EntityArrow createArrow(World w, ItemStack s, EntityLivingBase shooter) { return new ForlornProjectiles.BurrowingArrow(w, shooter); }
    }

    /** Hood + Cloak of Darkness: charge in the dark, press the ability key (R) to become Darkness Incarnate and fly. */
    public static class DarknessArmor extends ItemArmor {
        public DarknessArmor(EntityEquipmentSlot slot) { super(ForlornItems.DARKNESS, 0, slot); }
        @Override public String getArmorTexture(ItemStack s, Entity e, EntityEquipmentSlot slot, String type) { return "alexscaves:textures/armor/darkness_armor.png"; }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
        @Override public void onArmorTick(World w, EntityPlayer p, ItemStack s) { if (armorType == EntityEquipmentSlot.CHEST) DarknessIncarnate.tickCloak(w, p, s); }
        @SideOnly(Side.CLIENT) @Override public ModelBiped getArmorModel(EntityLivingBase e, ItemStack s, EntityEquipmentSlot slot, ModelBiped def) { return ForlornClient.darknessArmorModel(e, slot, def); }
        @SideOnly(Side.CLIENT) @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (armorType == EntityEquipmentSlot.CHEST) tip.add(net.minecraft.util.text.TextFormatting.DARK_PURPLE + "Charge: " + (int) (DarknessIncarnate.charge(s) * 100) + "%  (wear both, stay in the dark, press R)");
        }
    }

    /** Darkened apple: food that extends an active Darkness Incarnate by 30 s. */
    public static class DarkenedApple extends ItemFood {
        public DarkenedApple() { super(4, 0.35F, false); setAlwaysEdible(); }
        @Override protected void onFoodEaten(ItemStack s, World w, EntityPlayer p) {
            net.minecraft.potion.PotionEffect e = p.getActivePotionEffect(DarknessIncarnate.POTION);
            if (e != null && !w.isRemote) p.addPotionEffect(new net.minecraft.potion.PotionEffect(DarknessIncarnate.POTION, e.getDuration() + 600, e.getAmplifier(), false, false));
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
    }

    /** Dreadbow: charge for 2 s, then a storm of 30 dark arrows rains down from above where you aim. */
    public static class Dreadbow extends Item {
        public Dreadbow() {
            setMaxStackSize(1); setMaxDamage(500);
            addPropertyOverride(new ResourceLocation("pulling"), (s, w, e) -> e != null && e.isHandActive() && e.getActiveItemStack() == s ? 1F : 0F);
            addPropertyOverride(new ResourceLocation("pull"), (s, w, e) -> e == null || e.getActiveItemStack() != s ? 0F : (s.getMaxItemUseDuration() - e.getItemInUseCount()) / (float) maxLoad(s));
        }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
        @Override public int getItemEnchantability() { return 1; }
        /** Dark Nock: loads faster (40 - 8/level ticks); Relentless Darkness: 5. */
        static int maxLoad(ItemStack s) {
            return com.pride.alexscaves.enchant.ACEnchants.has(s, "relentless_darkness") ? 5 : 40 - 8 * com.pride.alexscaves.enchant.ACEnchants.level(s, "dark_nock");
        }
        static boolean respite(ItemStack s, EntityLivingBase e) { return com.pride.alexscaves.enchant.ACEnchants.has(s, "shaded_respite") && !DarknessIncarnate.inLight(e, 11); }
        @Override public void onUsingTick(ItemStack s, EntityLivingBase e, int left) {
            if (e.world.isRemote) { Vec3d at = e.getPositionVector().addVector((itemRand.nextFloat() - 0.5) * 2.5, 0, (itemRand.nextFloat() - 0.5) * 2.5); ForlornParticles.magicTo(e.world, at.x, at.y, at.z, e.posX, e.posY + e.height * 0.5, e.posZ); return; }
            // Relentless Darkness: a constant stream of dark arrows straight ahead while held (no rain)
            if (!(e instanceof EntityPlayer) || !com.pride.alexscaves.enchant.ACEnchants.has(s, "relentless_darkness") || left % 3 != 0) return;
            EntityPlayer p = (EntityPlayer) e;
            boolean respite = respite(s, p);
            ItemStack ammo = findAmmo(p);
            if (ammo.isEmpty() && !respite && !p.capabilities.isCreativeMode) return;
            p.world.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("dreadbow_release"), SoundCategory.PLAYERS, 1F, 1F);
            boolean dark = ammo.isEmpty() || ammo.getItem() == Items.ARROW;
            int n = dark ? 1 + itemRand.nextInt(2) : 1;
            float rnd = 0.5F;
            Vec3d look = p.getLookVec();
            for (int j = 0; j < n; j++) {
                EntityArrow arrow;
                if (dark) { ForlornProjectiles.DarkArrow d = new ForlornProjectiles.DarkArrow(p.world, p); d.setShadowDamage(2F); arrow = d; }
                else { arrow = ((ItemArrow) ammo.getItem()).createArrow(p.world, ammo, p); arrow.pickupStatus = j == 0 ? EntityArrow.PickupStatus.ALLOWED : EntityArrow.PickupStatus.CREATIVE_ONLY; }
                arrow.setPosition(arrow.posX + itemRand.nextFloat() - 0.5, arrow.posY + itemRand.nextFloat() - 0.5, arrow.posZ + itemRand.nextFloat() - 0.5);
                arrow.shoot(look.x, look.y, look.z, 4F + 3F * itemRand.nextFloat(), rnd);
                rnd += 2F;
                p.world.spawnEntity(arrow);
            }
            if (!p.capabilities.isCreativeMode) { if (!respite) s.damageItem(1, p); if (!ammo.isEmpty() && (!respite || ammo.getItem() != Items.ARROW)) ammo.shrink(1); }
        }
        static float power(int ticks, ItemStack s) { float f = ticks / (float) maxLoad(s); return Math.min(1F, (f * f + f * 2F) / 3F); }
        static float power(int ticks) { float f = ticks / 40F; return Math.min(1F, (f * f + f * 2F) / 3F); }
        @Override public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase living, int left) {
            if (!(living instanceof EntityPlayer) || com.pride.alexscaves.enchant.ACEnchants.has(s, "relentless_darkness")) return;
            EntityPlayer p = (EntityPlayer) living;
            int used = getMaxItemUseDuration(s) - left;
            float f = power(used, s);
            if (f <= 0.1F) return;
            boolean precise = com.pride.alexscaves.enchant.ACEnchants.has(s, "precise_volley");   // no spread, 2 damage per dark arrow
            boolean respite = respite(s, p);                                                      // in the dark: free shots, no wear
            int tp = com.pride.alexscaves.enchant.ACEnchants.level(s, "twilight_perfection");
            boolean perfect = tp > 0 && used >= maxLoad(s) && used < maxLoad(s) + 4 + (tp - 1) * 3; // release right as it loads: double damage
            ItemStack ammo = findAmmo(p);
            if (ammo.isEmpty() && !respite && !p.capabilities.isCreativeMode) return;
            p.playSound(ACSounds.get("dreadbow_release"), 1F, 1F);
            if (w.isRemote) return;
            Vec3d hit = lookHit(p, 128 * f);
            BlockPos sky = new BlockPos(hit.x, hit.y + 1.5, hit.z);
            for (int k = 0; k < 15 && w.isAirBlock(sky.up()); k++) sky = sky.up();
            boolean dark = ammo.isEmpty() || ammo.getItem() == Items.ARROW;
            int n = (int) Math.ceil((dark ? 30 : 8) * f);
            for (int j = 0; j < n; j++) {
                EntityArrow arrow;
                if (dark) { ForlornProjectiles.DarkArrow d = new ForlornProjectiles.DarkArrow(w, p); d.setShadowDamage((precise ? 2F : 3F) * (perfect ? 2F : 1F)); arrow = d; }
                else { arrow = ((ItemArrow) ammo.getItem()).createArrow(w, ammo, p); arrow.pickupStatus = j == 0 ? EntityArrow.PickupStatus.ALLOWED : EntityArrow.PickupStatus.CREATIVE_ONLY; if (perfect) arrow.setDamage(arrow.getDamage() * 2); }
                Vec3d from = new Vec3d(sky).addVector(0.5 + itemRand.nextFloat() * 16 - 8, itemRand.nextFloat() * 4 - 2, 0.5 + itemRand.nextFloat() * 16 - 8);
                if (!w.isAirBlock(new BlockPos(from))) from = new Vec3d(sky).addVector(0.5, 0.5, 0.5);
                arrow.setPosition(from.x, from.y, from.z);
                Vec3d d = hit.subtract(from);
                float rnd = precise ? 0F : itemRand.nextFloat() < 0.25F ? itemRand.nextFloat() : (dark ? 20F : 5F) + itemRand.nextFloat() * 10F;
                arrow.shoot(d.x, d.y, d.z, 0.5F + 1.5F * itemRand.nextFloat(), rnd);
                w.spawnEntity(arrow);
            }
            if (dark) w.playSound(null, hit.x, hit.y, hit.z, ACSounds.get("dreadbow_rain"), SoundCategory.PLAYERS, 12F, 1F);
            if (!p.capabilities.isCreativeMode) { if (!respite) s.damageItem(1, p); if (!ammo.isEmpty() && (!respite || ammo.getItem() != Items.ARROW)) ammo.shrink(1); }
        }
        private static ItemStack findAmmo(EntityPlayer p) {
            for (int i = 0; i < p.inventory.getSizeInventory(); i++) { ItemStack s = p.inventory.getStackInSlot(i); if (s.getItem() instanceof ItemArrow) return s; }
            return ItemStack.EMPTY;
        }
    }

}
