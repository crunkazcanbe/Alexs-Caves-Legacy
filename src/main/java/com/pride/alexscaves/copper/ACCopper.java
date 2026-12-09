package com.pride.alexscaves.copper;

import com.google.gson.JsonObject;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.block.ACBlock;
import com.pride.alexscaves.block.ACSlab;
import com.pride.alexscaves.block.ACStairs;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.LootFunctionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Copper for a version without copper. Recipes and checks use the OreDictionary (ingotCopper, blockCopper,
 * nuggetCopper, oreCopper) so IE / Mekanism / Thermal copper all work. Our own ingot / nugget / ore are registered
 * (ids must be stable) but only become real - ore dictionary, recipes, creative tab, ore generation - when no other
 * mod provides ingotCopper by postInit. The oxidizing copper family (exposed / weathered / oxidized, cut copper,
 * stairs, slabs) always exists: the abyssal labs are built from it and 1.12 mods do not have it.
 * Oxidation: slow random ticks like vanilla, faster next to acid; an axe scrapes one stage (or the wax) off;
 * beeswax (or a slimeball, since 1.12 has no honeycomb) waxes it.
 */
public final class ACCopper {
    private ACCopper() {}

    static final String[] STAGE = {"", "exposed_", "weathered_", "oxidized_"};
    public static final PropertyBool WAXED = PropertyBool.create("waxed");
    public static final Block[] FULL = new Block[4], CUT = new Block[4], CUT_STAIRS = new Block[4], CUT_SLAB = new Block[4];
    public static Block COPPER_ORE, COPPER_VALVE, ENIGMATIC_ENGINE;
    public static Item INGOT, NUGGET;
    /** true = no other mod has copper ingots; ours are live. Decided in postInit. */
    public static boolean fallback;

    private static final Map<Block, Block> NEXT = new HashMap<>(), PREV = new HashMap<>();

    public static void blocks() {
        for (int i = 0; i < 4; i++) {
            FULL[i] = ACBlocks.reg(i == 0 ? "copper_block" : STAGE[i] + "copper", new CopperBlock(i));
            CUT[i] = ACBlocks.reg(STAGE[i] + "cut_copper", new CopperBlock(i));
            CUT_STAIRS[i] = ACBlocks.reg(STAGE[i] + "cut_copper_stairs", new CopperStairs(CUT[i].getDefaultState(), i));
            CUT_SLAB[i] = ACBlocks.reg(STAGE[i] + "cut_copper_slab", new CopperSlab(i));
        }
        for (Block[] row : new Block[][]{FULL, CUT, CUT_STAIRS, CUT_SLAB})
            for (int i = 0; i < 3; i++) { NEXT.put(row[i], row[i + 1]); PREV.put(row[i + 1], row[i]); }
        COPPER_ORE = ACBlocks.reg("copper_ore", new ACBlock(Material.ROCK, SoundType.STONE, 3F, 3F));
        COPPER_ORE.setHarvestLevel("pickaxe", 1);
        COPPER_VALVE = ACBlocks.reg("copper_valve", new CopperValve());
        ENIGMATIC_ENGINE = ACBlocks.reg("enigmatic_engine", new EnigmaticEngine());
        ACSounds.get("copper_valve_creak_on");
        ACSounds.get("copper_valve_creak_off");
    }

    public static void items() {
        INGOT = ACItems.reg("copper_ingot", new Item());
        NUGGET = ACItems.reg("copper_nugget", new Item());
    }

    public static void init() {
        GameRegistry.registerTileEntity(CopperValve.Tile.class, new ResourceLocation(AlexsCaves.MODID, "copper_valve"));
        GameRegistry.registerTileEntity(EnigmaticEngine.Tile.class, new ResourceLocation(AlexsCaves.MODID, "enigmatic_engine"));
        LootFunctionManager.registerFunction(new PreferOre.Serializer());
        MinecraftForge.EVENT_BUS.register(ACCopper.class);
        // fallback copper ore: only generates while no other mod provides copper (checked per chunk, set in postInit)
        GameRegistry.registerWorldGenerator((r, cx, cz, w, gen, prov) -> {
            if (!fallback || w.provider.getDimension() != 0) return;
            net.minecraft.world.gen.feature.WorldGenMinable vein = new net.minecraft.world.gen.feature.WorldGenMinable(COPPER_ORE.getDefaultState(), 10);
            for (int i = 0; i < 8; i++) vein.generate(w, r, new BlockPos(cx * 16 + 8 + r.nextInt(16), r.nextInt(96), cz * 16 + 8 + r.nextInt(16)));
        }, 5);
    }

    /** Recipes / ore dictionary that depend on whether another mod brings copper. */
    public static void postInit() {
        fallback = !hasForeign("ingotCopper");
        com.pride.alexscaves.biome.abyssal.AbyssalItems.DIVING.setRepairItem(ingot(1)); // diving suit repairs with copper
        if (fallback) {
            OreDictionary.registerOre("ingotCopper", INGOT);
            OreDictionary.registerOre("nuggetCopper", NUGGET);
            OreDictionary.registerOre("blockCopper", FULL[0]);
            OreDictionary.registerOre("oreCopper", COPPER_ORE);
            ResourceLocation g = new ResourceLocation(AlexsCaves.MODID, "copper_fallback");
            reg("copper_block_from_ingots", new ShapedOreRecipe(g, new ItemStack(FULL[0]), "III", "III", "III", 'I', "ingotCopper"));
            reg("copper_ingot_from_block", new ShapelessOreRecipe(g, new ItemStack(INGOT, 9), FULL[0]));
            reg("copper_ingot_from_nuggets", new ShapedOreRecipe(g, new ItemStack(INGOT), "NNN", "NNN", "NNN", 'N', "nuggetCopper"));
            reg("copper_nugget_from_ingot", new ShapelessOreRecipe(g, new ItemStack(NUGGET, 9), "ingotCopper"));
            GameRegistry.addSmelting(COPPER_ORE, new ItemStack(INGOT), 0.7F);
            AlexsCaves.LOGGER.info("No other mod has ingotCopper: Alex's Caves copper ingot/nugget/block/ore are active");
        } else {
            for (Item i : new Item[]{INGOT, NUGGET, Item.getItemFromBlock(COPPER_ORE), Item.getItemFromBlock(FULL[0])}) i.setCreativeTab(null);
            AlexsCaves.LOGGER.info("Using other mods' copper ({}); Alex's Caves fallback copper hidden", firstForeign("ingotCopper", 1).getDisplayName());
        }
    }

    private static void reg(String name, net.minecraft.item.crafting.IRecipe r) {
        r.setRegistryName(new ResourceLocation(AlexsCaves.MODID, name));
        net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.register(r);
    }

    static boolean hasForeign(String ore) {
        for (ItemStack s : OreDictionary.getOres(ore, false))
            if (!s.isEmpty() && !AlexsCaves.MODID.equals(s.getItem().getRegistryName().getResourceDomain())) return true;
        return false;
    }

    /** First copper item of the ore entry, preferring other mods' (ours when it is the only one). */
    public static ItemStack firstForeign(String ore, int count) {
        ItemStack ours = ItemStack.EMPTY;
        for (ItemStack s : OreDictionary.getOres(ore, false)) {
            if (s.isEmpty()) continue;
            ItemStack c = s.copy();
            if (c.getMetadata() == OreDictionary.WILDCARD_VALUE) c.setItemDamage(0);
            c.setCount(count);
            if (!AlexsCaves.MODID.equals(c.getItem().getRegistryName().getResourceDomain())) return c;
            if (ours.isEmpty()) ours = c;
        }
        if (!ours.isEmpty()) return ours;
        return ore.equals("blockCopper") ? new ItemStack(FULL[0], count) : new ItemStack(ore.startsWith("nugget") ? NUGGET : INGOT, count);
    }

    public static ItemStack ingot(int count) { return firstForeign("ingotCopper", count); }

    public static boolean isOre(ItemStack s, String ore) {
        if (s.isEmpty()) return false;
        for (int id : OreDictionary.getOreIDs(s)) if (OreDictionary.getOreName(id).equals(ore)) return true;
        return false;
    }

    /** Copper blocks of any mod, or ours in any stage (submarine hull: tag submarine_assembly_blocks). */
    public static boolean isCopperBlock(IBlockState s) {
        Block b = s.getBlock();
        for (int i = 0; i < 4; i++) if (b == FULL[i] || b == CUT[i]) return true;
        Item it = Item.getItemFromBlock(b);
        return it != net.minecraft.init.Items.AIR && isOre(new ItemStack(it, 1, b.damageDropped(s)), "blockCopper");
    }

    /** 0..3 for our copper family, -1 otherwise. */
    public static int stage(Block b) {
        for (int i = 0; i < 4; i++) if (b == FULL[i] || b == CUT[i] || b == CUT_STAIRS[i] || b == CUT_SLAB[i]) return i;
        return -1;
    }

    /** Same shape one stage on (+1) or back (-1); other mods' copper blocks oxidize into our exposed copper. */
    public static IBlockState shift(IBlockState s, int dir) {
        Block to = (dir > 0 ? NEXT : PREV).get(s.getBlock());
        if (to == null && dir > 0 && isCopperBlock(s) && stage(s.getBlock()) < 0) return FULL[1].getDefaultState();
        if (to == null) return null;
        if (to == FULL[0] && !fallback) { // scraped back to plain copper: the block of the copper mod in use
            ItemStack f = firstForeign("blockCopper", 1);
            if (f.getItem() instanceof ItemBlock) return ((ItemBlock) f.getItem()).getBlock().getStateFromMeta(f.getMetadata());
        }
        return copyProps(s, to.getDefaultState());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static IBlockState copyProps(IBlockState from, IBlockState to) {
        for (IProperty p : from.getPropertyKeys())
            if (to.getPropertyKeys().contains(p)) to = to.withProperty(p, from.getValue(p));
        return to;
    }

    /** Acid next to copper / scrap metal corrodes it (AcidBlock.tickCorrosion), here also copper one stage on. */
    public static void corrode(World w, BlockPos acid) {
        if (w.isRemote) return;
        for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.HORIZONTALS) {
            BlockPos p = acid.offset(f);
            IBlockState s = w.getBlockState(p);
            IBlockState to = null;
            if (s.getPropertyKeys().contains(WAXED) && s.getValue(WAXED)) continue;
            if (stage(s.getBlock()) >= 0 || isCopperBlock(s)) to = shift(s, 1);
            else {
                Block rust = RUST.get(s.getBlock().getRegistryName().getResourcePath());
                if (rust != null && AlexsCaves.MODID.equals(s.getBlock().getRegistryName().getResourceDomain())) to = copyProps(s, rust.getDefaultState());
            }
            if (to != null) {
                w.setBlockState(p, to);
                ((net.minecraft.world.WorldServer) w).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0);
            }
        }
    }

    private static final Map<String, Block> RUST = new HashMap<>();
    public static void initRust() {
        String[][] pairs = {{"scrap_metal", "rusty_scrap_metal"}, {"scrap_metal_plate", "rusty_scrap_metal_plate"}, {"metal_barrel", "rusty_barrel"},
                {"metal_scaffolding", "rusty_scaffolding"}, {"metal_rebar", "rusty_rebar"}};
        for (String[] p : pairs) {
            Block b = Block.getBlockFromName(AlexsCaves.MODID + ":" + p[1]);
            if (b != null && b != net.minecraft.init.Blocks.AIR) RUST.put(p[0], b);
        }
    }

    /** Random-tick weathering at vanilla WeatheringCopper's pace for a lone block (0.0569 per random tick, x0.75 while
     *  unaffected; ~25 min per stage at randomTickSpeed 3). ponytail: no neighbour-age rule, add if big copper builds look too uniform. */
    static void weather(World w, BlockPos pos, IBlockState s, Random r) {
        if (s.getValue(WAXED) || r.nextFloat() >= 0.05688889F * (stage(s.getBlock()) == 0 ? 0.75F : 1F)) return;
        IBlockState to = shift(s, 1);
        if (to != null) w.setBlockState(pos, to);
    }

    // ------------------------------------------------------------------ axe scraping / waxing
    @SubscribeEvent
    public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
        World w = e.getWorld();
        IBlockState s = w.getBlockState(e.getPos());
        if (stage(s.getBlock()) < 0 || !s.getPropertyKeys().contains(WAXED)) return;
        ItemStack held = e.getItemStack();
        EntityPlayer p = e.getEntityPlayer();
        IBlockState to = null;
        boolean wax = isOre(held, "itemBeeswax") || isOre(held, "materialBeeswax") || isOre(held, "slimeball");
        if (wax && !s.getValue(WAXED)) to = s.withProperty(WAXED, true);
        else if (held.getItem().getToolClasses(held).contains("axe")) to = s.getValue(WAXED) ? s.withProperty(WAXED, false) : shift(s, -1);
        if (to == null) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
        p.swingArm(e.getHand());
        if (w.isRemote) return;
        w.setBlockState(e.getPos(), to);
        w.playSound(null, e.getPos(), wax ? SoundEvents.BLOCK_SLIME_PLACE : SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.BLOCKS, 0.8F, wax ? 1.4F : 1.6F);
        ((net.minecraft.world.WorldServer) w).spawnParticle(wax ? EnumParticleTypes.VILLAGER_HAPPY : EnumParticleTypes.CRIT, e.getPos().getX() + 0.5, e.getPos().getY() + 0.5, e.getPos().getZ() + 0.5, 10, 0.5, 0.5, 0.5, 0.05);
        if (!p.capabilities.isCreativeMode) {
            if (wax) held.shrink(1); else held.damageItem(1, p);
        }
    }

    // ------------------------------------------------------------------ blocks
    public static class CopperBlock extends ACBlock {
        public CopperBlock(int stage) {
            super(Material.IRON, SoundType.METAL, 3F, 6F);
            setHarvestLevel("pickaxe", 1);
            setTickRandomly(stage < 3);
            setDefaultState(blockState.getBaseState().withProperty(WAXED, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, WAXED); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(WAXED, (m & 1) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(WAXED) ? 1 : 0; }
        @Override public int damageDropped(IBlockState s) { return 0; }
        @Override public void randomTick(World w, BlockPos pos, IBlockState s, Random r) { weather(w, pos, s, r); }
    }

    public static class CopperStairs extends ACStairs {
        public CopperStairs(IBlockState base, int stage) {
            super(base);
            setHarvestLevel("pickaxe", 1);
            setTickRandomly(stage < 3);
            setDefaultState(getDefaultState().withProperty(WAXED, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, HALF, SHAPE, WAXED); }
        @Override public IBlockState getStateFromMeta(int m) { return super.getStateFromMeta(m & 7).withProperty(WAXED, (m & 8) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(WAXED) ? 8 : 0); }
        @Override public void randomTick(World w, BlockPos pos, IBlockState s, Random r) { weather(w, pos, s, r); }
    }

    public static class CopperSlab extends ACSlab {
        public CopperSlab(int stage) {
            super(Material.IRON, SoundType.METAL, 3F, 6F);
            setHarvestLevel("pickaxe", 1);
            setTickRandomly(stage < 3);
            setDefaultState(getDefaultState().withProperty(WAXED, false));
        }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, TYPE, WAXED); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(TYPE, Type.values()[(m & 3) % 3]).withProperty(WAXED, (m & 4) != 0); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(TYPE).ordinal() | (s.getValue(WAXED) ? 4 : 0); }
        @Override public void randomTick(World w, BlockPos pos, IBlockState s, Random r) { weather(w, pos, s, r); }
    }

    // ------------------------------------------------------------------ loot: copper of whichever mod is present
    /** {"function": "alexscaves:prefer_ore", "ore": "ingotCopper"} swaps the entry for that ore's first item. */
    public static class PreferOre extends LootFunction {
        final String ore;
        PreferOre(LootCondition[] c, String ore) { super(c); this.ore = ore; }
        @Override public ItemStack apply(ItemStack s, Random r, LootContext ctx) { return firstForeign(ore, s.getCount()); }

        public static class Serializer extends LootFunction.Serializer<PreferOre> {
            public Serializer() { super(new ResourceLocation(AlexsCaves.MODID, "prefer_ore"), PreferOre.class); }
            @Override public void serialize(JsonObject o, PreferOre f, com.google.gson.JsonSerializationContext c) { o.addProperty("ore", f.ore); }
            @Override public PreferOre deserialize(JsonObject o, com.google.gson.JsonDeserializationContext c, LootCondition[] cond) { return new PreferOre(cond, JsonUtils.getString(o, "ore")); }
        }
    }
}
