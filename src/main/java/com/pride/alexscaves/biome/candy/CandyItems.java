package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACItems;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.fml.common.registry.GameRegistry;

/** Candy Cavity items (ACItemRegistry candy section) incl. the edible block items. */
public final class CandyItems {
    private CandyItems() {}

    public static final ItemArmor.ArmorMaterial GINGERBREAD = EnumHelper.addArmorMaterial("alexscaves_gingerbread", "alexscaves:gingerbread", 9, new int[]{1, 3, 4, 1}, 18, net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0F);
    public static final ItemArmor.ArmorMaterial RAINBOUNCE = EnumHelper.addArmorMaterial("alexscaves_rainbounce", "alexscaves:rainbounce", 20, new int[]{2, 5, 6, 2}, 20, net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0F);

    public static final Item PURPLE_SODA_BUCKET = ACItems.reg("purple_soda_bucket", new SodaBucket());
    public static final Item PURPLE_SODA_BOTTLE = ACItems.reg("purple_soda_bottle", new CandyFood.Plain(2, 0.1F, 0.01F).drink(Items.GLASS_BOTTLE).setMaxStackSize(16));
    public static final Item SWEETISH_FISH_RED = ACItems.reg("sweetish_fish_red", new CandyFood.Plain(2, 0.2F, 0.01F));
    public static final Item SWEETISH_FISH_GREEN = ACItems.reg("sweetish_fish_green", new CandyFood.Plain(2, 0.2F, 0.01F));
    public static final Item SWEETISH_FISH_BLUE = ACItems.reg("sweetish_fish_blue", new CandyFood.Plain(2, 0.2F, 0.01F));
    public static final Item SWEETISH_FISH_YELLOW = ACItems.reg("sweetish_fish_yellow", new CandyFood.Plain(2, 0.2F, 0.01F));
    public static final Item SWEETISH_FISH_PINK = ACItems.reg("sweetish_fish_pink", new CandyFood.Plain(2, 0.2F, 0.01F));
    public static final Item GELATIN_RED = ACItems.reg("gelatin_red", new CandyFood.Plain(3, 0.25F, 0.01F));
    public static final Item GELATIN_GREEN = ACItems.reg("gelatin_green", new CandyFood.Plain(3, 0.25F, 0.01F));
    public static final Item GELATIN_BLUE = ACItems.reg("gelatin_blue", new CandyFood.Plain(3, 0.25F, 0.01F));
    public static final Item GELATIN_YELLOW = ACItems.reg("gelatin_yellow", new CandyFood.Plain(3, 0.25F, 0.01F));
    public static final Item GELATIN_PINK = ACItems.reg("gelatin_pink", new CandyFood.Plain(3, 0.25F, 0.01F));
    public static final Item HOT_CHOCOLATE_BOTTLE = ACItems.reg("hot_chocolate_bottle", new CandyFood.Plain(4, 0.25F, 0.02F).drink(Items.GLASS_BOTTLE).setMaxStackSize(16));
    public static final Item SUNDAE = ACItems.reg("sundae", new CandyFood.Plain(12, 0.35F, 0.2F) {
        @Override public ItemStack onItemUseFinish(ItemStack s, World w, net.minecraft.entity.EntityLivingBase e) {
            if (!w.isRemote && w.rand.nextFloat() < 0.2F) e.addPotionEffect(new PotionEffect(CandyCavity.SUGAR_RUSH, 400));
            ItemStack r = CandyFood.eat(s, w, e, 12, 0.35F, 0);
            return r.isEmpty() ? new ItemStack(Items.BOWL) : r;
        }
    }.setMaxStackSize(1));
    public static final Item PEPPERMINT_POWDER = ACItems.reg("peppermint_powder", new CandyFood.Plain(1, 0.1F, 0.01F).fast());
    public static final Item GUMBALL_PILE = ACItems.reg("gumball_pile", new CandyFood.Plain(3, 0.2F, 0.01F));
    public static final Item CARAMEL = ACItems.reg("caramel", new CandyFood.Plain(2, 0.3F, 0.04F));
    public static final Item CARAMEL_APPLE = ACItems.reg("caramel_apple", new CandyFood.Plain(6, 0.2F, 0.05F));
    public static final Item GINGERBREAD_CRUMBS = ACItems.reg("gingerbread_crumbs", new CandyFood.Plain(1, 0.1F, 0.01F));
    public static final Item JELLY_BEAN = ACItems.reg("jelly_bean", new CandyFood.Plain(1, 0.05F, 0) {
        { setMaxStackSize(16); }
        // upstream JellyBeanItem extends PotionItem: eating gives the full potion effect
        @Override public ItemStack onItemUseFinish(ItemStack s, World w, net.minecraft.entity.EntityLivingBase e) {
            if (!w.isRemote) for (PotionEffect pe : net.minecraft.potion.PotionUtils.getEffectsFromStack(s)) {
                if (pe.getPotion().isInstant()) pe.getPotion().affectEntity(e, e, e, pe.getAmplifier(), 1D);
                else e.addPotionEffect(new PotionEffect(pe));
            }
            return super.onItemUseFinish(s, w, e);
        }
        @Override public int getMaxItemUseDuration(ItemStack s) { return 16; }
        @Override public boolean hasEffect(ItemStack s) { return false; }
        /** One bean per potion with lasting effects (upstream creative tab: every non-instant potion with effects). */
        @Override public void getSubItems(net.minecraft.creativetab.CreativeTabs tab, net.minecraft.util.NonNullList<ItemStack> items) {
            if (!isInCreativeTab(tab)) return;
            for (net.minecraft.potion.PotionType t : net.minecraft.potion.PotionType.REGISTRY) {
                if (t.getEffects().isEmpty() || t.hasInstantEffect()) continue;
                items.add(net.minecraft.potion.PotionUtils.addPotionToItemStack(new ItemStack(this), t));
            }
        }
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        @Override public void addInformation(ItemStack s, World w, java.util.List<String> tip, net.minecraft.client.util.ITooltipFlag f) {
            net.minecraft.potion.PotionUtils.addPotionTooltip(s, tip, 1F);
        }
    });
    public static final Item SWEET_TOOTH = ACItems.reg("sweet_tooth", new Item());
    public static final Item RADIANT_ESSENCE = ACItems.reg("radiant_essence", new Item());
    public static final Item LICOWITCH_RADIANT_ESSENCE = ACItems.reg("licowitch_radiant_essence", new Item());
    public static final Item GINGERBREAD_HELMET = ACItems.reg("gingerbread_helmet", armor(GINGERBREAD, EntityEquipmentSlot.HEAD));
    public static final Item GINGERBREAD_CHESTPLATE = ACItems.reg("gingerbread_chestplate", armor(GINGERBREAD, EntityEquipmentSlot.CHEST));
    public static final Item GINGERBREAD_LEGGINGS = ACItems.reg("gingerbread_leggings", armor(GINGERBREAD, EntityEquipmentSlot.LEGS));
    public static final Item GINGERBREAD_BOOTS = ACItems.reg("gingerbread_boots", armor(GINGERBREAD, EntityEquipmentSlot.FEET));
    public static final Item RAINBOUNCE_BOOTS = ACItems.reg("rainbounce_boots", armor(RAINBOUNCE, EntityEquipmentSlot.FEET));
    public static final Item SHARPENED_CANDY_CANE = ACItems.reg("sharpened_candy_cane", new SharpCane());

    public static final Item[] SWEETISH_FISH = {SWEETISH_FISH_RED, SWEETISH_FISH_GREEN, SWEETISH_FISH_BLUE, SWEETISH_FISH_YELLOW, SWEETISH_FISH_PINK};
    /** gelatin per gummy bear colour (red, green, yellow, blue, pink) */
    public static final Item[] GELATIN = {GELATIN_RED, GELATIN_GREEN, GELATIN_YELLOW, GELATIN_BLUE, GELATIN_PINK};

    /** A jelly bean carrying the digested potion (ACEffectRegistry.createJellybean). */
    public static ItemStack jellyBean(String potion) {
        ItemStack s = new ItemStack(JELLY_BEAN);
        if (potion != null) { s.setTagCompound(new net.minecraft.nbt.NBTTagCompound()); s.getTagCompound().setString("Potion", potion); }
        return s;
    }

    static void load() {
        for (Object[] e : CandyBlocks.EDIBLE) {
            Block b = (Block) e[0];
            ACItems.reg(b.getRegistryName().getResourcePath(), new CandyFood(b, (int) e[1], (float) e[2], (float) e[3]));
        }
        CandyItems2.load();
    }

    static void init() {
        GameRegistry.addSmelting(CandyBlocks.DOUGH_BLOCK, new ItemStack(CandyBlocks.COOKIE_BLOCK), 0.1F);
    }

    private static Item armor(ItemArmor.ArmorMaterial m, EntityEquipmentSlot slot) {
        return new ItemArmor(m, 0, slot) {
            @Override public String getArmorTexture(ItemStack s, net.minecraft.entity.Entity e, EntityEquipmentSlot sl, String type) {
                String n = m == RAINBOUNCE ? "rainbounce" : "gingerbread";
                return "alexscaves:textures/armor/" + n + (sl == EntityEquipmentSlot.LEGS ? "_armor_2" : "_armor_1") + ".png";
            }
        };
    }

    /** Places purple soda like a water bucket. */
    static class SodaBucket extends Item {
        SodaBucket() { setMaxStackSize(1); setContainerItem(Items.BUCKET); }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            RayTraceResult t = rayTrace(w, p, false);
            if (t == null || t.typeOfHit != RayTraceResult.Type.BLOCK) return new ActionResult<>(EnumActionResult.PASS, s);
            BlockPos at = w.getBlockState(t.getBlockPos()).getBlock().isReplaceable(w, t.getBlockPos()) ? t.getBlockPos() : t.getBlockPos().offset(t.sideHit);
            if (!p.canPlayerEdit(at, t.sideHit, s) || !w.getBlockState(at).getBlock().isReplaceable(w, at)) return new ActionResult<>(EnumActionResult.FAIL, s);
            w.setBlockState(at, CandyBlocks.PURPLE_SODA.getDefaultState(), 11);
            w.playSound(p, at, net.minecraft.init.SoundEvents.ITEM_BUCKET_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
            return new ActionResult<>(EnumActionResult.SUCCESS, p.capabilities.isCreativeMode ? s : new ItemStack(Items.BUCKET));
        }
    }

    /** Sharpened candy cane: a one-hit stab (8 dmg) that shatters, or eat it. */
    static class SharpCane extends CandyFood.Plain {
        SharpCane() { super(2, 0.1F, 0.01F); }
        @Override public boolean hitEntity(ItemStack s, net.minecraft.entity.EntityLivingBase target, net.minecraft.entity.EntityLivingBase attacker) {
            if (!(attacker instanceof EntityPlayer) || !((EntityPlayer) attacker).capabilities.isCreativeMode) s.shrink(1);
            attacker.playSound(net.minecraft.init.SoundEvents.ENTITY_ITEM_BREAK, 1F, 1F);
            target.knockBack(attacker, 0.15F, attacker.posX - target.posX, attacker.posZ - target.posZ);
            return true;
        }
        @Override public com.google.common.collect.Multimap<String, net.minecraft.entity.ai.attributes.AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack s) {
            com.google.common.collect.Multimap<String, net.minecraft.entity.ai.attributes.AttributeModifier> m = super.getAttributeModifiers(slot, s);
            if (slot == EntityEquipmentSlot.MAINHAND) m.put(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new net.minecraft.entity.ai.attributes.AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", 7, 0));
            return m;
        }
    }

    static EnumFacing unused() { return null; }
}
