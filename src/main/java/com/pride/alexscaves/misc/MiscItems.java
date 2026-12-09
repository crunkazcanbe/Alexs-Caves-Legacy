package com.pride.alexscaves.misc;

import com.pride.alexscaves.biome.abyssal.DeepOneBaseEntity;
import com.pride.alexscaves.biome.abyssal.DeepOneReputation;
import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.registry.ACPotions;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.material.Material;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemRecord;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

public final class MiscItems {
    private MiscItems() {}

    static int enchant(ItemStack s, String id) {
        Enchantment e = Enchantment.REGISTRY.getObject(new ResourceLocation("alexscaves", id));
        return e == null ? 0 : EnchantmentHelper.getEnchantmentLevel(e, s);
    }

    public static class Rare extends Item {
        private final EnumRarity rarity;
        public Rare(EnumRarity r) { rarity = r; }
        @Override public EnumRarity getRarity(ItemStack s) { return rarity; }
    }

    public static class Sherd extends Item {}

    public static class Fragment extends Item {
        public Fragment(String disc) {}
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + I18n.translateToLocal(getUnlocalizedName() + ".desc"));
        }
    }

    /** Music discs (RecordItem): comparator 14, the original's tracks. */
    public static class Disc extends ItemRecord {
        private final String id;
        private final TextFormatting color;
        public Disc(String id, String sound, TextFormatting color) { super("alexscaves_" + id, ACSounds.get(sound)); this.id = id; this.color = color; }
        @SideOnly(Side.CLIENT) @Override public String getRecordNameLocal() { return I18n.translateToLocal("item.alexscaves.music_disc_" + id + ".desc"); }
        @Override public String getItemStackDisplayName(ItemStack s) { return color + I18n.translateToLocal(getUnlocalizedName() + ".name"); }
    }

    public static class StinkyFish extends ItemFood {
        public StinkyFish() { super(1, 0.1F, false); setPotionEffect(new PotionEffect(ACPotions.STUNNED, 100), 1F); }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.RARE; }
    }

    /** Alex's Meal: 40 hunger, nausea (Bad Omen has no 1.12 equivalent: no raids). */
    public static class AlexMeal extends ItemFood {
        public AlexMeal() { super(40, 5F, false); setMaxStackSize(1); setPotionEffect(new PotionEffect(MobEffects.NAUSEA, 200), 1F); }
        @Override public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) {
            super.onItemUseFinish(s, w, e);
            return e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isCreativeMode ? s : new ItemStack(Items.BOWL);
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + "" + TextFormatting.ITALIC + I18n.translateToLocal("item.alexscaves.alex_meal.desc"));
        }
        @SideOnly(Side.CLIENT) @Override public String getItemStackDisplayName(ItemStack s) {
            String n = super.getItemStackDisplayName(s);
            StringBuilder b = new StringBuilder();
            TextFormatting[] rb = {TextFormatting.RED, TextFormatting.GOLD, TextFormatting.YELLOW, TextFormatting.GREEN, TextFormatting.AQUA, TextFormatting.BLUE, TextFormatting.LIGHT_PURPLE};
            int o = (int) ((System.currentTimeMillis() / 150) % 7);
            for (int i = 0; i < n.length(); i++) b.append(rb[(i + o) % rb.length]).append(n.charAt(i));
            return b.toString();
        }
    }

    /**
     * Biome treat: eaten while starving (or in creative) it is not used up but takes on the biome you are in
     * (tinted layer); a biome-tagged treat is an ordinary 1-hunger snack.
     */
    public static class BiomeTreat extends ItemFood {
        public BiomeTreat() { super(20, 0.1F, false); setMaxStackSize(1); }
        public static String biome(ItemStack s) { return s.hasTagCompound() ? s.getTagCompound().getString("CaveBiome") : ""; }
        @Override public int getHealAmount(ItemStack s) { return biome(s).isEmpty() ? 20 : 1; }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.DRINK; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            if (!biome(s).isEmpty() || !p.canEat(false) && !p.capabilities.isCreativeMode) return new ActionResult<>(EnumActionResult.PASS, s);
            p.setActiveHand(h);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
        @Override public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) {
            if (biome(s).isEmpty() && e instanceof EntityPlayer && (((EntityPlayer) e).getFoodStats().getFoodLevel() == 0 || ((EntityPlayer) e).capabilities.isCreativeMode)) {
                BlockPos p = new BlockPos(e);
                CaveBiome cb = CaveBiomeMap.get(w, p);
                ItemStack out = cb != null ? CaveItems.withBiome(this, cb) : new ItemStack(this);
                if (cb == null) {
                    NBTTagCompound t = new NBTTagCompound();
                    t.setString("CaveBiome", String.valueOf(w.getBiome(p).getRegistryName()));
                    out.setTagCompound(t);
                }
                w.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.5F, 1F);
                return out;
            }
            return super.onItemUseFinish(s, w, e);
        }
        @Override public void onUsingTick(ItemStack s, EntityLivingBase e, int count) {
            if (e.world.isRemote) for (int i = 0; i < 2; i++)
                e.world.spawnParticle(EnumParticleTypes.ITEM_CRACK, e.posX + (e.getRNG().nextFloat() - 0.5) * 0.3, e.posY + e.getEyeHeight() - 0.2, e.posZ + (e.getRNG().nextFloat() - 0.5) * 0.3, 0, 0.05, 0, Item.getIdFromItem(this));
        }
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            String b = biome(s);
            if (b.isEmpty()) { tip.add(TextFormatting.GRAY + I18n.translateToLocal("item.alexscaves.biome_treat.desc")); return; }
            CaveBiome cb = CaveItems.biomeOf(s);
            tip.add(TextFormatting.GRAY + (cb != null ? I18n.translateToLocal("biome.alexscaves." + cb.id) : biomeName(b)));
        }
        private static String biomeName(String id) {
            net.minecraft.world.biome.Biome bi = net.minecraft.world.biome.Biome.REGISTRY.getObject(new ResourceLocation(id));
            return bi == null ? id : bi.getBiomeName();
        }
        /** Layer-1 tint: rainbow while untagged, else the cave biome's tablet colour / the overworld biome's grass colour. */
        public static int color(ItemStack s) {
            String b = biome(s);
            if (b.isEmpty()) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000F, 1F, 0.8F);
            if (CaveItems.biomeOf(s) != null) return CaveItems.tabletColor(s);
            net.minecraft.world.biome.Biome bi = net.minecraft.world.biome.Biome.REGISTRY.getObject(new ResourceLocation(b));
            return bi == null ? 0xFFFFFF : bi.getGrassColorAtPos(BlockPos.ORIGIN);
        }
    }

    /** Gazing pearl: shimmers in the colour of your Deep One reputation; the tooltip tells their mood toward you. */
    public static class GazingPearl extends Item {
        public GazingPearl() { setMaxStackSize(1); }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; }
        @Override public void onUpdate(ItemStack s, World w, Entity e, int slot, boolean held) {
            if (w.isRemote) return;
            NBTTagCompound t = s.hasTagCompound() ? s.getTagCompound() : new NBTTagCompound();
            long last = t.getLong("LastReputationTimestamp");
            if (last <= 0 || w.getTotalWorldTime() - last > 100) {
                t.setLong("LastReputationTimestamp", w.getTotalWorldTime());
                t.setBoolean("HasReputation", true);
                t.setInteger("Reputation", DeepOneReputation.get(w).get(e.getUniqueID()));
                s.setTagCompound(t);
            }
        }
        @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) { return slotChanged || a.getItem() != b.getItem(); }
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (s.hasTagCompound() && s.getTagCompound().getBoolean("HasReputation")) {
                int r = s.getTagCompound().getInteger("Reputation");
                String k = r <= -10 ? "aggressive" : r <= 10 ? "stalking" : r <= 30 ? "neutral" : "helpful";
                tip.add(TextFormatting.GRAY + "" + TextFormatting.ITALIC + I18n.translateToLocal("item.alexscaves.gazing_pearl.desc_" + k));
            }
        }
        public static int color(ItemStack s) {
            float shine = (float) (Math.sin(System.currentTimeMillis() / 4000F) + 1F) * 0.5F;
            if (s.hasTagCompound() && s.getTagCompound().getBoolean("HasReputation")) {
                int c = 100 - s.getTagCompound().getInteger("Reputation");
                return java.awt.Color.HSBtoRGB(c / 200F, shine * 0.3F + 0.7F, 1F);
            }
            return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 10000) / 10000F, shine * 0.3F + 0.7F, 1F);
        }
    }

    /**
     * Magic conch (MagicConchItem): blow it for over 25 ticks and 3 deep ones, 2 knights and a mage rise from the water
     * around you and fight for you for a minute (Lasting Morale +20 s/level, Charting Call more of them, Taxing Bellow
     * spends reputation instead of durability). 5 uses, cooldown = the summon time.
     */
    public static class MagicConch extends Item {
        public MagicConch() {
            setMaxStackSize(1); setMaxDamage(5);
            addPropertyOverride(new ResourceLocation("tooting"), (s, w, e) -> e != null && e.isHandActive() && e.getActiveItemStack() == s ? 1F : 0F);
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; }
        @Override public boolean hasEffect(ItemStack s) { return true; }
        @Override public int getItemEnchantability() { return 1; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 1200; }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            p.setActiveHand(h);
            return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(h));
        }
        @Override
        public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase user, int timeLeft) {
            w.playSound(null, user.posX, user.posY, user.posZ, ACSounds.get("magic_conch_cast"), SoundCategory.RECORDS, 16F, 1F);
            if (getMaxItemUseDuration(s) - timeLeft <= 25) return;
            boolean hurtRelations = false;
            if (enchant(s, "taxing_bellow") > 0) { s.setItemDamage(Math.max(0, s.getItemDamage() - 1)); hurtRelations = true; }
            else s.damageItem(1, user);
            int time = 1200 + enchant(s, "lasting_morale") * 400;
            if (!w.isRemote) {
                int charting = enchant(s, "charting_call");
                java.util.Random r = user.getRNG();
                int maxNormal = 3, maxKnights = 2, maxMage = 1;
                if (charting > 0) {
                    maxNormal += r.nextInt(Math.max(charting - 1, 2));
                    maxKnights += r.nextInt(Math.max(charting - 2, 1));
                    maxMage += r.nextInt(Math.max(charting - 3, 1));
                }
                DeepOneBaseEntity last = null;
                String[] kinds = {"deep_one", "deep_one_knight", "deep_one_mage"};
                int[] max = {maxNormal, maxKnights, maxMage};
                for (int k = 0; k < 3; k++) {
                    int n = 0;
                    for (int tries = 0; n < max[k] && tries < 99; tries++) {
                        DeepOneBaseEntity d = summon(kinds[k], user, time);
                        if (d != null) { n++; last = d; }
                    }
                }
                if (hurtRelations && last != null && user instanceof EntityPlayer) last.addReputation((EntityPlayer) user, -2);
            }
            if (user instanceof EntityPlayer) ((EntityPlayer) user).getCooldownTracker().setCooldown(this, time);
        }

        @Nullable
        private static DeepOneBaseEntity summon(String kind, EntityLivingBase summoner, int time) {
            World w = summoner.world;
            java.util.Random r = summoner.getRNG();
            BlockPos p = new BlockPos(summoner).add(r.nextInt(20) - 10, 7, r.nextInt(20) - 10);
            while ((w.getBlockState(p).getMaterial() == Material.WATER || w.isAirBlock(p)) && p.getY() > 0) p = p.down();
            boolean water = w.getBlockState(p).getMaterial() == Material.WATER;
            if (!water && !w.getBlockState(p).isSideSolid(w, p, net.minecraft.util.EnumFacing.UP)) return null;
            Entity e = EntityList.createEntityByIDFromName(new ResourceLocation("alexscaves", kind), w);
            if (!(e instanceof DeepOneBaseEntity)) return null;
            DeepOneBaseEntity d = (DeepOneBaseEntity) e;
            float yaw = r.nextFloat() * 360F;
            d.setLocationAndAngles(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, yaw, -60F);
            d.renderYawOffset = yaw; d.rotationYawHead = yaw;
            d.onInitialSpawn(w.getDifficultyForLocation(p), null);
            if (!d.isNotColliding()) return null;
            d.setSummonedBy(summoner, time);
            w.spawnEntity(d);
            return d;
        }
    }

    /**
     * Sack of Sating: with food in your other hand, use the sack to stuff the whole stack in (1.12 has no
     * click-food-onto-item inventory gesture); it then feeds you 1 hunger every 5 s whenever you can eat.
     */
    public static class SackOfSating extends Item {
        public SackOfSating() {
            setMaxStackSize(1);
            addPropertyOverride(new ResourceLocation("open"), (s, w, e) -> {
                if (w != null && chewing(s, w.getTotalWorldTime()) || e != null && chewing(s, e.world.getTotalWorldTime())) return 1F;
                if (e == null) return 0F;
                ItemStack other = e.getHeldItemMainhand() == s ? e.getHeldItemOffhand() : e.getHeldItemMainhand();
                return other.getItem() instanceof ItemFood ? 0.5F : 0F;
            });
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.RARE; }
        public static int hunger(ItemStack s) { return s.hasTagCompound() ? s.getTagCompound().getInteger("HungerValue") : 0; }
        private static NBTTagCompound tag(ItemStack s) { if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound()); return s.getTagCompound(); }
        public static boolean chewing(ItemStack s, long now) { return s.hasTagCompound() && s.getTagCompound().hasKey("ChewTimestamp") && now - s.getTagCompound().getLong("ChewTimestamp") < 30; }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack sack = p.getHeldItem(h), food = p.getHeldItem(h == EnumHand.MAIN_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND);
            if (!(food.getItem() instanceof ItemFood)) return new ActionResult<>(EnumActionResult.PASS, sack);
            if (!w.isRemote) {
                int add = ((ItemFood) food.getItem()).getHealAmount(food) * food.getCount();
                tag(sack).setInteger("HungerValue", hunger(sack) + add);
                if (food.getItem() == Items.MUSHROOM_STEW || food.getItem() == Items.RABBIT_STEW || food.getItem() == Items.BEETROOT_SOUP || food.getItem() instanceof com.pride.alexscaves.item.ACBowlFood) {
                    ItemStack bowls = new ItemStack(Items.BOWL, food.getCount());
                    if (!p.inventory.addItemStackToInventory(bowls)) p.dropItem(bowls, false);
                }
                food.setCount(0);
                tag(sack).setLong("ChewTimestamp", w.getTotalWorldTime());
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, sack);
        }

        @Override
        public void onUpdate(ItemStack s, World w, Entity e, int slot, boolean held) {
            int h = hunger(s);
            if (!w.isRemote && h > 0 && e instanceof EntityPlayer && !((EntityPlayer) e).capabilities.disableDamage && e.ticksExisted % 100 == 0 && ((EntityPlayer) e).canEat(false)) {
                long last = s.getTagCompound().hasKey("FeedTimestamp") ? s.getTagCompound().getLong("FeedTimestamp") : -1;
                if (last == -1 || w.getTotalWorldTime() - last > 100) {
                    ((EntityPlayer) e).getFoodStats().addStats(1, 0.05F);
                    tag(s).setInteger("HungerValue", h - 1);
                    tag(s).setLong("FeedTimestamp", w.getTotalWorldTime());
                    w.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 0.5F, w.rand.nextFloat() * 0.1F + 0.9F);
                }
            }
            if (!w.isRemote && chewing(s, w.getTotalWorldTime()) && e.ticksExisted % 6 == 0)
                w.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 0.5F, w.rand.nextFloat() * 0.3F + 1.3F);
        }

        @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) { return slotChanged || a.getItem() != b.getItem(); }

        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + I18n.translateToLocalFormatted("item.alexscaves.sack_of_sating.hunger", hunger(s)));
            tip.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("item.alexscaves.sack_of_sating.how"));
        }
    }
}
