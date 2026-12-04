package com.pride.alexscaves.item;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.network.CaveMessages;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The cave lore loop of the original: Cave Tablets (found in underground cabins / caveman houses) are translated at a
 * Spelunkery Table into Cave Codices; a codex unlocks the next Cave Compendium section for its biome
 * (General, Resources, Inhabitants, Utilities, Secrets), and codex + paper makes a Cave Biome Map.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class CaveItems {
    private CaveItems() {}

    public static final String[] SUBCATEGORIES = {"empty", "general", "resources", "mobs", "utilities", "secrets"};

    // ------------------------------------------------------------------ biome NBT ("CaveBiome": "alexscaves:<id>")
    @Nullable
    public static CaveBiome biomeOf(ItemStack s) {
        if (!s.hasTagCompound()) return null;
        String id = s.getTagCompound().getString("CaveBiome").replace("alexscaves:", "");
        for (CaveBiome b : CaveBiome.values()) if (b.id.equals(id)) return b;
        return null;
    }

    public static ItemStack withBiome(Item item, CaveBiome b) {
        ItemStack s = new ItemStack(item);
        NBTTagCompound t = new NBTTagCompound();
        t.setString("CaveBiome", "alexscaves:" + b.id);
        s.setTagCompound(t);
        return s;
    }

    /** ACBiomeRegistry.getBiomeTabletColor (tablet text / codex corners tint, layer 1). */
    public static int tabletColor(ItemStack s) {
        CaveBiome b = biomeOf(s);
        if (b == null) return -1;
        switch (b) {
            case MAGNETIC_CAVES: return 0x392447;
            case PRIMORDIAL_CAVES: return 0xFCBA00;
            case TOXIC_CAVES: return 0x6ACA04;
            case ABYSSAL_CHASM: return 0x1919AC;
            case FORLORN_HOLLOWS: return 0x705632;
            default: return CANDY_COLOR;
        }
    }
    static final int CANDY_COLOR = 0xFF5BC0;

    static String biomeName(CaveBiome b) { return I18n.translateToLocal("biome.alexscaves." + b.id); }

    // ------------------------------------------------------------------ book progress (player persisted NBT)
    public static NBTTagCompound progress(EntityPlayer p) {
        NBTTagCompound persist = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!p.getEntityData().hasKey(EntityPlayer.PERSISTED_NBT_TAG)) p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persist);
        if (!persist.hasKey("AlexsCavesBook")) persist.setTag("AlexsCavesBook", new NBTTagCompound());
        return persist.getCompoundTag("AlexsCavesBook");
    }

    static boolean secretsAllowed(CaveBiome b) { return b == CaveBiome.PRIMORDIAL_CAVES || b == CaveBiome.TOXIC_CAVES; }

    /** CaveBookProgress.unlockNextFor: 0 = nothing more to learn, else the newly unlocked subcategory index. */
    static int unlockNext(EntityPlayer p, CaveBiome b) {
        NBTTagCompound t = progress(p);
        int cur = t.getInteger(b.id);
        int max = secretsAllowed(b) ? 5 : 4;
        if (cur >= max) return 0;
        t.setInteger(b.id, cur + 1);
        return cur + 1;
    }

    // ------------------------------------------------------------------ items
    public static class Book extends Item {
        public Book() { setMaxStackSize(1); }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            if (!w.isRemote && p instanceof EntityPlayerMP) CaveMessages.sendBook((EntityPlayerMP) p);
            p.playSound(ACSounds.get("cave_book_open"), 1F, 1F);
            return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(h));
        }
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + I18n.translateToLocal("item.alexscaves.cave_book.desc"));
        }
    }

    /** Tablet / codex: a biome-tagged item; creative tab lists one per biome. */
    public static class BiomeItem extends Item {
        private final boolean codex;
        public BiomeItem(boolean codex) { this.codex = codex; setMaxStackSize(codex ? 64 : 16); }

        @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
            if (!isInCreativeTab(tab)) return;
            for (CaveBiome b : CaveBiome.values()) items.add(withBiome(this, b));
        }

        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            CaveBiome b = biomeOf(s);
            if (b != null) tip.add(TextFormatting.GRAY + biomeName(b));
        }

        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            CaveBiome b = biomeOf(s);
            if (!codex || b == null) return new ActionResult<>(EnumActionResult.PASS, s);
            if (!w.isRemote) {
                int sub = unlockNext(p, b);
                if (sub == 0) {
                    p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.cave_codex.end").setStyle(new net.minecraft.util.text.Style().setColor(TextFormatting.RED)), true);
                    return new ActionResult<>(EnumActionResult.FAIL, s);
                }
                TextComponentTranslation msg = sub >= (secretsAllowed(b) ? 5 : 4)
                        ? new TextComponentTranslation("item.alexscaves.cave_codex.add_all", new TextComponentTranslation("biome.alexscaves." + b.id))
                        : new TextComponentTranslation("item.alexscaves.cave_codex.add", new TextComponentTranslation("biome.alexscaves." + b.id), new TextComponentTranslation("item.alexscaves.cave_book." + SUBCATEGORIES[sub]));
                if (sub == 5) msg.getStyle().setColor(TextFormatting.LIGHT_PURPLE);
                p.sendStatusMessage(msg, true);
                if (!p.capabilities.isCreativeMode) s.shrink(1);
            }
            p.playSound(ACSounds.get("cave_book_turn"), 1F, 1F);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    /** Cave Biome Map: right-click locates the nearest cave biome of its type, then shows it (CaveMapScreen). */
    public static class CaveMap extends Item {
        public static final int RANGE = 6000;
        public CaveMap() { setMaxStackSize(1); }

        public static boolean isFilled(ItemStack s) { return s.hasTagCompound() && s.getTagCompound().getBoolean("Filled"); }

        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            CaveBiome b = biomeOf(s);
            if (b == null) return new ActionResult<>(EnumActionResult.PASS, s);
            if (!isFilled(s)) {
                if (!w.isRemote) {
                    BlockPos at = CaveBiomeMap.locate(w.getSeed(), (int) p.posX, (int) p.posZ, b, RANGE);
                    if (at == null) {
                        p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.cave_map.error", RANGE), true);
                    } else {
                        NBTTagCompound t = s.getTagCompound();
                        t.setBoolean("Filled", true);
                        t.setInteger("BiomeX", at.getX());
                        t.setInteger("BiomeZ", at.getZ());
                    }
                }
                return new ActionResult<>(EnumActionResult.SUCCESS, s);
            }
            if (w.isRemote) com.pride.alexscaves.client.gui.CaveMapScreen.open(s);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }

        @Override public String getItemStackDisplayName(ItemStack s) {
            CaveBiome b = biomeOf(s);
            return super.getItemStackDisplayName(s) + (b == null ? "" : " (" + biomeName(b) + ")");
        }

        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (isFilled(s)) tip.add(TextFormatting.GRAY + "X " + s.getTagCompound().getInteger("BiomeX") + "  Z " + s.getTagCompound().getInteger("BiomeZ"));
            else tip.add(TextFormatting.GRAY + I18n.translateToLocal("item.alexscaves.cave_map_loading"));
        }
    }

    // ------------------------------------------------------------------ codex + paper -> cave map
    public static class MapRecipe extends net.minecraftforge.registries.IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
        private CaveBiome find(InventoryCrafting inv) {
            CaveBiome biome = null;
            int paper = 0, codex = 0;
            for (int i = 0; i < inv.getSizeInventory(); i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (s.isEmpty()) continue;
                if (s.getItem() == Items.PAPER) paper++;
                else if (s.getItem() == ACItems.CAVE_CODEX && biomeOf(s) != null) { codex++; biome = biomeOf(s); }
                else return null;
            }
            return paper == 1 && codex == 1 ? biome : null;
        }
        @Override public boolean matches(InventoryCrafting inv, World w) { return find(inv) != null; }
        @Override public ItemStack getCraftingResult(InventoryCrafting inv) { CaveBiome b = find(inv); return b == null ? ItemStack.EMPTY : withBiome(ACItems.CAVE_MAP, b); }
        @Override public boolean canFit(int w, int h) { return w * h >= 2; }
        @Override public ItemStack getRecipeOutput() { return new ItemStack(ACItems.CAVE_MAP); }
        @Override public boolean isDynamic() { return true; }
    }

    @SubscribeEvent
    public static void recipes(RegistryEvent.Register<IRecipe> e) {
        e.getRegistry().register(new MapRecipe().setRegistryName(new ResourceLocation(AlexsCaves.MODID, "cave_map")));
    }
}
