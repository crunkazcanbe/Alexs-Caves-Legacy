package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.item.MobBucketItem;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;

import java.util.UUID;

/** Abyssal Chasm items (ACItemRegistry abyssal section). */
public final class AbyssalItems {
    private AbyssalItems() {}

    public static final ItemArmor.ArmorMaterial DIVING = EnumHelper.addArmorMaterial("alexscaves_diving_suit", "alexscaves:diving_suit", 20, new int[]{2, 5, 6, 2}, 25, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0F);

    public static final Item LANTERNFISH_BUCKET = ACItems.reg("lanternfish_bucket", new MobBucketItem("lanternfish"));
    public static final Item LANTERNFISH = ACItems.reg("lanternfish", new ItemFood(1, 0.175F, false));
    public static final Item COOKED_LANTERNFISH = ACItems.reg("cooked_lanternfish", new ItemFood(2, 0.3F, false));
    public static final Item TRIPODFISH_BUCKET = ACItems.reg("tripodfish_bucket", new MobBucketItem("tripodfish"));
    public static final Item TRIPODFISH = ACItems.reg("tripodfish", new ItemFood(2, 0.2F, false));
    public static final Item COOKED_TRIPODFISH = ACItems.reg("cooked_tripodfish", new ItemFood(5, 0.34F, false));
    public static final Item SEA_PIG_BUCKET = ACItems.reg("sea_pig_bucket", new MobBucketItem("sea_pig"));
    public static final Item SEA_PIG = ACItems.reg("sea_pig", new ItemFood(1, 0.2F, false).setPotionEffect(new PotionEffect(MobEffects.HUNGER, 1200), 0.7F));
    public static final Item MARINE_SNOW = ACItems.reg("marine_snow", new MarineSnow());
    public static final Item GOSSAMER_WORM_BUCKET = ACItems.reg("gossamer_worm_bucket", new MobBucketItem("gossamer_worm"));
    public static final Item BIOLUMINESSCENCE = ACItems.reg("bioluminesscence", new Item());
    public static final Item PEARL = ACItems.reg("pearl", new Item());
    public static final Item COOKED_MUSSEL = ACItems.reg("cooked_mussel", new ItemFood(4, 0.3F, false));
    public static final Item DEEP_SEA_SUSHI_ROLL = ACItems.reg("deep_sea_sushi_roll", new ItemFood(7, 0.4F, false));
    public static final Item SEA_GLASS_SHARDS = ACItems.reg("sea_glass_shards", new Item());
    public static final Item SUBMARINE = ACItems.reg("submarine", new SubmarineItem());
    public static final Item DIVING_HELMET = ACItems.reg("diving_helmet", new DivingArmor(EntityEquipmentSlot.HEAD));
    public static final Item DIVING_CHESTPLATE = ACItems.reg("diving_chestplate", new DivingArmor(EntityEquipmentSlot.CHEST));
    public static final Item DIVING_LEGGINGS = ACItems.reg("diving_leggings", new DivingArmor(EntityEquipmentSlot.LEGS));
    public static final Item DIVING_BOOTS = ACItems.reg("diving_boots", new DivingArmor(EntityEquipmentSlot.FEET));
    public static final Item INK_BOMB = ACItems.reg("ink_bomb", new InkBombItem(false));
    public static final Item GLOW_INK_BOMB = ACItems.reg("glow_ink_bomb", new InkBombItem(true));
    public static final Item SEA_STAFF = ACItems.reg("sea_staff", new SeaStaff());
    public static final Item ORTHOLANCE = ACItems.reg("ortholance", new Ortholance());
    public static final Item DEPTH_CHARGE = ACItems.reg("depth_charge", new DepthChargeItem());
    public static final Item IMMORTAL_EMBRYO = ACItems.reg("immortal_embryo", new Item() { { setMaxStackSize(16); } @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; } });

    public static void load() {}

    // ------------------------------------------------------------ diving suit
    public static class DivingArmor extends ItemArmor {
        private static final UUID SWIM = UUID.fromString("845DB27C-C624-495F-8C9F-6020A9A58B77");
        public DivingArmor(EntityEquipmentSlot slot) { super(DIVING, 0, slot); }
        @Override public String getArmorTexture(ItemStack s, Entity e, EntityEquipmentSlot slot, String type) {
            return slot == EntityEquipmentSlot.LEGS ? "alexscaves:textures/armor/diving_suit_1.png" : "alexscaves:textures/armor/diving_suit_0.png";
        }
        @Override public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
            Multimap<String, AttributeModifier> m = HashMultimap.create(super.getAttributeModifiers(slot, stack));
            if (slot == armorType && armorType == EntityEquipmentSlot.LEGS) m.put(EntityLivingBase.SWIM_SPEED.getName(), new AttributeModifier(SWIM, "Swim speed", 0.5D, 0));
            return m;
        }
        /** Helmet: a full air tank, refilled while the head is out of water or inside a submarine. */
        @Override public void onArmorTick(World w, EntityPlayer p, ItemStack s) {
            if (armorType != EntityEquipmentSlot.HEAD || w.isRemote) return;
            if (!p.isInsideOfMaterial(Material.WATER) || p.getRidingEntity() instanceof SubmarineEntity) p.addPotionEffect(new PotionEffect(MobEffects.WATER_BREATHING, 810, 0, false, false));
        }
    }

    // ------------------------------------------------------------ marine snow: underwater bone meal
    public static class MarineSnow extends Item {
        @Override
        public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            IBlockState s = w.getBlockState(pos);
            Block b = s.getBlock();
            boolean wet = w.getBlockState(pos.up()).getMaterial() == Material.WATER || b instanceof WaterPlant;
            if (!wet) return EnumActionResult.PASS;
            boolean done = false;
            if (b == AbyssalBlocks.MUSSEL && s.getValue(AbyssalBlocks.Mussel.MUSSELS) < 5) { w.setBlockState(pos, s.withProperty(AbyssalBlocks.Mussel.MUSSELS, s.getValue(AbyssalBlocks.Mussel.MUSSELS) + 1)); done = true; }
            else if (b == Blocks.GRAVEL || b == Blocks.SAND) { w.setBlockState(pos, AbyssalBlocks.MUCK.getDefaultState()); done = true; }
            else if (b == AbyssalBlocks.TUBE_WORM || b == AbyssalBlocks.PING_PONG_SPONGE) {
                BlockPos up = pos.up();
                while (w.getBlockState(up).getBlock() == b) up = up.up();
                if (w.getBlockState(up).getBlock() == Blocks.WATER) { w.setBlockState(up, b.getDefaultState()); done = true; }
            } else if (b instanceof WaterPlant && w.rand.nextBoolean()) { Block.spawnAsEntity(w, pos, new ItemStack(b)); done = true; }
            if (!done) return EnumActionResult.PASS;
            if (!w.isRemote) w.playEvent(2005, pos, 0);
            if (!p.capabilities.isCreativeMode) p.getHeldItem(hand).shrink(1);
            return EnumActionResult.SUCCESS;
        }
    }

    // ------------------------------------------------------------ submarine
    public static class SubmarineItem extends Item {
        public SubmarineItem() { setMaxStackSize(1); }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; }
        @Override
        public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
            if (!w.isRemote) {
                BlockPos at = w.getBlockState(pos).getMaterial() == Material.WATER ? pos : pos.offset(f);
                SubmarineEntity sub = new SubmarineEntity(w);
                sub.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.rotationYaw, 0);
                if (!w.getCollisionBoxes(sub, sub.getEntityBoundingBox()).isEmpty()) sub.setPosition(sub.posX, sub.posY + 1, sub.posZ);
                w.spawnEntity(sub);
                sub.playSound(ACSounds.get("submarine_place"), 1F, 1F);
                if (!p.capabilities.isCreativeMode) p.getHeldItem(hand).shrink(1);
            }
            return EnumActionResult.SUCCESS;
        }
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            // place into the water the player is looking at (onItemUse needs a solid block)
            net.minecraft.util.math.RayTraceResult r = rayTrace(w, p, true);
            if (r != null && r.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.BLOCK && w.getBlockState(r.getBlockPos()).getMaterial() == Material.WATER) {
                onItemUse(p, w, r.getBlockPos(), hand, r.sideHit, 0, 0, 0);
                return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
            }
            return new ActionResult<>(EnumActionResult.PASS, p.getHeldItem(hand));
        }
    }

    // ------------------------------------------------------------ thrown
    public static class InkBombItem extends Item {
        final boolean glow;
        InkBombItem(boolean glow) { this.glow = glow; setMaxStackSize(16); }
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
            if (!w.isRemote) {
                InkBombEntity e = new InkBombEntity(w, p, glow);
                e.shoot(p, p.rotationPitch, p.rotationYaw, -10F, 0.75F, 1F);
                w.spawnEntity(e);
            }
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    public static class DepthChargeItem extends Item {
        DepthChargeItem() { setMaxStackSize(16); }
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.5F, 0.4F);
            if (!w.isRemote) {
                DepthChargeEntity e = new DepthChargeEntity(w, p);
                e.shoot(p, p.rotationPitch, p.rotationYaw, -10F, 0.65F, 1F);
                w.spawnEntity(e);
            }
            p.getCooldownTracker().setCooldown(this, 20);
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    // ------------------------------------------------------------ sea staff: homing water bolts
    public static class SeaStaff extends Item {
        SeaStaff() { setMaxStackSize(1); setMaxDamage(850); setFull3D(); }
        @Override public int getItemEnchantability() { return 1; }
        /** Seapairing: slowly repairs itself in water or rain while not in use. */
        @Override public void onUpdate(ItemStack s, World w, net.minecraft.entity.Entity e, int slot, boolean held) {
            if (!w.isRemote && s.getItemDamage() > 0 && w.rand.nextFloat() < 0.02F && com.pride.alexscaves.enchant.ACEnchants.has(s, "seapairing")
                    && (e.isWet()) && !(e instanceof EntityLivingBase && ((EntityLivingBase) e).getActiveItemStack() == s)) s.setItemDamage(s.getItemDamage() - 1);
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; }
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            w.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("sea_staff_cast"), SoundCategory.PLAYERS, 1F, 1F);
            if (!w.isRemote) {
                // Triple Splash: 3 bolts (0 / -50 / +50 deg); Enveloping Bubble: 50% bubble the target; Bouncing Bolt: ricochet once;
                // Soak Seeking: stronger homing (upstream SeaStaffItem.use)
                int bolts = com.pride.alexscaves.enchant.ACEnchants.has(s, "triple_splash") ? 3 : 1;
                for (int i = 0; i < bolts; i++) {
                    WaterBoltEntity bolt = new WaterBoltEntity(w, p);
                    bolt.shoot(p, p.rotationPitch, p.rotationYaw + (i == 0 ? 0 : i == 1 ? -50 : 50), 0F, i > 0 ? 1F : 1.6F, 2F);
                    bolt.seek = true;
                    bolt.seekAmount = 0.3F + com.pride.alexscaves.enchant.ACEnchants.level(s, "soak_seeking") * 0.2F;
                    if (com.pride.alexscaves.enchant.ACEnchants.has(s, "enveloping_bubble")) bolt.bubbling = p.getRNG().nextBoolean();
                    bolt.ricochet = com.pride.alexscaves.enchant.ACEnchants.has(s, "bouncing_bolt");
                    w.spawnEntity(bolt);
                }
                s.damageItem(1, p);
            }
            p.getCooldownTracker().setCooldown(this, 2);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    // ------------------------------------------------------------ ortholance: charge, then lunge with a wave
    public static class Ortholance extends Item {
        Ortholance() { setMaxStackSize(1); setMaxDamage(340); setFull3D(); }
        @Override public int getItemEnchantability() { return 1; }
        /** Sea Swing: every melee hit sends a small wave ahead. */
        @Override public boolean hitEntity(ItemStack s, EntityLivingBase target, EntityLivingBase user) {
            s.damageItem(1, user);
            if (com.pride.alexscaves.enchant.ACEnchants.has(s, "sea_swing")) com.pride.alexscaves.enchant.OrtholanceWaves.wave(user, user.getLookVec(), 4, 1, 2F, 0.6F, 0);
            return true;
        }
        @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.UNCOMMON; }
        @Override public EnumAction getItemUseAction(ItemStack s) { return EnumAction.BOW; }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 72000; }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) { p.setActiveHand(hand); return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(hand)); }
        @Override
        public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
            Multimap<String, AttributeModifier> m = super.getAttributeModifiers(slot, stack);
            if (slot == EntityEquipmentSlot.MAINHAND) {
                m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", 8D, 0));
                m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -2.9D, 0));
            }
            return m;
        }
        @Override
        public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase e, int left) {
            int charge = MathHelper.clamp(getMaxItemUseDuration(s) - left, 0, 60);
            if (charge < 8) return;
            Vec3d look = e.getLookVec();
            int flinging = com.pride.alexscaves.enchant.ACEnchants.level(s, "flinging");
            boolean tsunami = com.pride.alexscaves.enchant.ACEnchants.has(s, "tsunami");
            float f = charge / 60F + flinging * 0.1F; // Flinging: launches you further (and higher)
            boolean wet = e.isInWater();
            e.motionX += look.x * (wet ? 1.8 : 0.9) * f; e.motionY += look.y * (wet ? 1.2 : 0.4) * f + flinging * 0.1; e.motionZ += look.z * (wet ? 1.8 : 0.9) * f;
            e.velocityChanged = true;
            w.playSound(null, e.posX, e.posY, e.posZ, ACSounds.get("ortholance_wave"), SoundCategory.PLAYERS, 1F, 1F);
            if (!w.isRemote) {
                // the wave: hit and shove everything in a cone ahead
                int waves = tsunami ? 5 : Math.max(1, charge / 12);
                for (EntityLivingBase t : w.getEntitiesWithinAABB(EntityLivingBase.class, e.getEntityBoundingBox().grow(3 + waves * 1.5))) {
                    if (t == e) continue;
                    Vec3d to = new Vec3d(t.posX - e.posX, t.posY - e.posY, t.posZ - e.posZ);
                    if (to.lengthVector() > 0 && to.normalize().dotProduct(look) > 0.4) {
                        t.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(e), 3F + 5F * f);
                        t.knockBack(e, 1.2F * f + 0.4F, -look.x, -look.z);
                    }
                }
                // Tsunami: one huge wave (upstream: WaveEntity scale 5, 20 ticks); Second Wave: a follow-up wave 8 ticks later
                if (tsunami) com.pride.alexscaves.enchant.OrtholanceWaves.wave(e, look, 12, 5, 6F, 1.6F, 2);
                else if (com.pride.alexscaves.enchant.ACEnchants.has(s, "second_wave")) com.pride.alexscaves.enchant.OrtholanceWaves.wave(e, look, 3 + waves * 1.5, 2, 3F + 5F * f, 0.8F, 8);
                s.damageItem(1, e);
            } else {
                for (int i = 0; i < 30; i++) {
                    double d = i * 0.25;
                    w.spawnParticle(wet ? EnumParticleTypes.WATER_BUBBLE : EnumParticleTypes.WATER_SPLASH, e.posX + look.x * d + (itemRand.nextFloat() - 0.5), e.posY + 1 + look.y * d, e.posZ + look.z * d + (itemRand.nextFloat() - 0.5), look.x * 0.3, 0.05, look.z * 0.3);
                }
            }
        }
    }
}
