package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.registry.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/** Toxic Caves items (ACItemRegistry names). */
public final class ToxicItems {
    private ToxicItems() {}

    public static final Item ACID_BUCKET = ACItems.reg("acid_bucket", new ItemBucket(ToxicBlocks.ACID).setContainerItem(Items.BUCKET));
    public static final Item RADGILL_BUCKET = ACItems.reg("radgill_bucket", new RadgillBucket());
    public static final Item RADGILL = ACItems.reg("radgill", new ItemFood(2, 0.2F, false).setPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 2000), 1F));
    public static final Item COOKED_RADGILL = ACItems.reg("cooked_radgill", new ItemFood(5, 0.3F, false).setPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 1000), 0.1F));
    public static final Item URANIUM = ACItems.reg("uranium", new Radioactive(0.001F));
    public static final Item URANIUM_SHARD = ACItems.reg("uranium_shard", new Radioactive(0.001F));
    public static final Item SULFUR_DUST = ACItems.reg("sulfur_dust", new Item());
    public static final Item RADON_BOTTLE = ACItems.reg("radon_bottle", new Item().setMaxStackSize(16).setContainerItem(Items.GLASS_BOTTLE));
    public static final Item CINDER_BRICK = ACItems.reg("cinder_brick", new CinderBrickItem());
    public static final Item SPELUNKIE = ACItems.reg("spelunkie", new CleansingFood(2, 0.1F, false));
    public static final Item SLAM = ACItems.reg("slam", new CleansingFood(4, 0.5F, true));
    public static final Item GREEN_SOYLENT = ACItems.reg("green_soylent", new CleansingFood(3, 0.35F, true));
    public static final Item TOXIC_PASTE = ACItems.reg("toxic_paste", new Item());
    public static final Item POLYMER_PLATE = ACItems.reg("polymer_plate", new Item());
    public static final Item HAZMAT_MASK = ACItems.reg("hazmat_mask", new HazmatArmorItem(EntityEquipmentSlot.HEAD));
    public static final Item HAZMAT_CHESTPLATE = ACItems.reg("hazmat_chestplate", new HazmatArmorItem(EntityEquipmentSlot.CHEST));
    public static final Item HAZMAT_LEGGINGS = ACItems.reg("hazmat_leggings", new HazmatArmorItem(EntityEquipmentSlot.LEGS));
    public static final Item HAZMAT_BOOTS = ACItems.reg("hazmat_boots", new HazmatArmorItem(EntityEquipmentSlot.FEET));
    public static final Item FISSILE_CORE = ACItems.reg("fissile_core", new Radioactive(0.001F) { @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; } });
    public static final Item CHARRED_REMNANT = ACItems.reg("charred_remnant", new Radioactive(0.0005F));
    public static final Item REMOTE_DETONATOR = ACItems.reg("remote_detonator", new RemoteDetonatorItem());
    public static final Item RAYGUN = ACItems.reg("raygun", new RaygunItem());

    static void load() {}

    /** RadioactiveItem: a small chance each tick to irradiate whoever carries it (hazmat lowers it). */
    public static class Radioactive extends Item {
        private final float chance;
        public Radioactive(float chance) { this.chance = chance; }
        @Override
        public void onUpdate(ItemStack stack, World w, Entity e, int slot, boolean held) {
            if (w.isRemote || !(e instanceof EntityLivingBase) || ToxicCaves.resistsRadiation(e)) return;
            EntityLivingBase l = (EntityLivingBase) e;
            float c = chance * stack.getCount() * (1F - ToxicCaves.hazmatWorn(l) * 0.25F);
            if (w.rand.nextFloat() < c && !(l instanceof EntityPlayer && ((EntityPlayer) l).capabilities.isCreativeMode)) {
                PotionEffect cur = l.getActivePotionEffect(ToxicCaves.IRRADIATED);
                l.addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, Math.max(1800, cur == null ? 0 : cur.getDuration()), 0));
            }
        }
    }

    /** RadiationRemovingFoodItem. */
    public static class CleansingFood extends ItemFood {
        public CleansingFood(int food, float sat, boolean meat) { super(food, sat, meat); setAlwaysEdible(); }
        @Override protected void onFoodEaten(ItemStack s, World w, EntityPlayer p) {
            super.onFoodEaten(s, w, p);
            p.removePotionEffect(ToxicCaves.IRRADIATED);
            if (this == SLAM) p.addPotionEffect(new PotionEffect(net.minecraft.init.MobEffects.STRENGTH, 400));
        }
        @Override public int getMaxItemUseDuration(ItemStack s) { return this == SPELUNKIE ? 16 : 32; }
    }

    /** Thrown cinder brick (ThrownProjectileItem). */
    public static class CinderBrickItem extends Item {
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.NEUTRAL, 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
            if (!w.isRemote) {
                com.pride.alexscaves.biome.toxic.entity.CinderBrickEntity b = new com.pride.alexscaves.biome.toxic.entity.CinderBrickEntity(w, p);
                b.shoot(p, p.rotationPitch - 20F, p.rotationYaw, 0F, 0.65F, 0.9F);
                w.spawnEntity(b);
            }
            p.getCooldownTracker().setCooldown(this, 15);
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            p.addStat(StatList.getObjectUseStats(this));
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    /** Radgill in a bucket of acid. */
    public static class RadgillBucket extends Item {
        public RadgillBucket() { setMaxStackSize(1); }
        @Override
        public EnumActionResult onItemUse(EntityPlayer p, World w, net.minecraft.util.math.BlockPos pos, EnumHand hand, net.minecraft.util.EnumFacing f, float hx, float hy, float hz) {
            net.minecraft.util.math.BlockPos at = w.getBlockState(pos).getBlock().isReplaceable(w, pos) ? pos : pos.offset(f);
            if (!w.isRemote) {
                w.setBlockState(at, ToxicBlocks.ACID.getDefaultState());
                com.pride.alexscaves.biome.toxic.entity.RadgillEntity e = new com.pride.alexscaves.biome.toxic.entity.RadgillEntity(w);
                e.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.rand.nextFloat() * 360F, 0);
                e.enablePersistence();
                w.spawnEntity(e);
                if (!p.capabilities.isCreativeMode) p.setHeldItem(hand, new ItemStack(Items.BUCKET));
            }
            return EnumActionResult.SUCCESS;
        }
    }
}
