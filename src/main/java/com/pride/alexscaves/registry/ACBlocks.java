package com.pride.alexscaves.registry;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.block.*;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACBlocks {
    public static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Block> NO_ITEM = new ArrayList<>();

    public static final SoundType NEODYMIUM_SOUND = new SoundType(1F, 1F, ACSounds.get("neodymium_break"), ACSounds.get("neodymium_step"), ACSounds.get("neodymium_place"), ACSounds.get("neodymium_breaking"), ACSounds.get("neodymium_step"));
    public static final SoundType AMBER_SOUND = new SoundType(1F, 1F, ACSounds.get("amber_break"), ACSounds.get("amber_step"), ACSounds.get("amber_place"), ACSounds.get("amber_breaking"), ACSounds.get("amber_step"));

    // ---- Magnetic Caves ----
    public static final Block GALENA = reg("galena", new ACBlock(Material.ROCK, SoundType.STONE, 2.5F, 8F));
    public static final Block GALENA_STAIRS = reg("galena_stairs", new ACStairs(GALENA.getDefaultState()));
    public static final Block GALENA_SLAB = reg("galena_slab", new ACSlab(Material.ROCK, SoundType.STONE, 2.5F, 8F));
    public static final Block PACKED_GALENA = reg("packed_galena", new ACBlock(Material.ROCK, SoundType.STONE, 2.5F, 8F));
    public static final Block GALENA_BRICKS = reg("galena_bricks", new ACBlock(Material.ROCK, SoundType.STONE, 2.5F, 8F));
    public static final Block GALENA_BRICK_STAIRS = reg("galena_brick_stairs", new ACStairs(GALENA_BRICKS.getDefaultState()));
    public static final Block GALENA_BRICK_SLAB = reg("galena_brick_slab", new ACSlab(Material.ROCK, SoundType.STONE, 2.5F, 8F));
    public static final Block GALENA_PILLAR = reg("galena_pillar", new ACStateBlocks.GalenaPillar());
    public static final Block GALENA_IRON_ORE = reg("galena_iron_ore", new ACBlock(Material.ROCK, SoundType.STONE, 3F, 3F));
    public static final Block ENERGIZED_GALENA_NEUTRAL = reg("energized_galena_neutral", new ACBlock(Material.ROCK, SoundType.STONE, 3F, 10F).light(5));
    public static final Block ENERGIZED_GALENA_SCARLET = reg("energized_galena_scarlet", new ACBlock(Material.ROCK, SoundType.STONE, 3F, 10F).light(5));
    public static final Block ENERGIZED_GALENA_AZURE = reg("energized_galena_azure", new ACBlock(Material.ROCK, SoundType.STONE, 3F, 10F).light(5));
    public static final Block GALENA_SPIRE = reg("galena_spire", ACStateBlocks.Spire.create(false));
    public static final Block TESLA_BULB = reg("tesla_bulb", ACStateBlocks.Spire.create(true));
    public static final Block METAL_SWARF = reg("metal_swarf", new ACStateBlocks.Swarf());
    public static final Block SCRAP_METAL = reg("scrap_metal", new ACBlock(Material.IRON, SoundType.METAL, 5F, 15F));
    public static final Block SCRAP_METAL_PLATE = reg("scrap_metal_plate", new ACBlock(Material.IRON, SoundType.METAL, 5F, 15F));
    public static final Block SCARLET_NEODYMIUM_NODE = reg("scarlet_neodymium_node", node(false));
    public static final Block AZURE_NEODYMIUM_NODE = reg("azure_neodymium_node", node(true));
    public static final Block SCARLET_NEODYMIUM_PILLAR = reg("scarlet_neodymium_pillar", new ACStateBlocks.NeodymiumPillar());
    public static final Block AZURE_NEODYMIUM_PILLAR = reg("azure_neodymium_pillar", new ACStateBlocks.NeodymiumPillar());
    public static final Block BLOCK_OF_SCARLET_NEODYMIUM = reg("block_of_scarlet_neodymium", new ACBlock(Material.IRON, NEODYMIUM_SOUND, 5F, 12F).light(3));
    public static final Block BLOCK_OF_AZURE_NEODYMIUM = reg("block_of_azure_neodymium", new ACBlock(Material.IRON, NEODYMIUM_SOUND, 5F, 12F).light(3));
    public static final Block SCARLET_MAGNET = reg("scarlet_magnet", new MagnetBlock(false));
    public static final Block AZURE_MAGNET = reg("azure_magnet", new MagnetBlock(true));
    public static final Block HEART_OF_IRON = reg("heart_of_iron", new ACPillar(Material.IRON, SoundType.METAL, 5F, 12F).light(4));
    public static final Block MAGNETIC_LIGHT = reg("magnetic_light", new ACFacingBlock(Material.IRON, SoundType.METAL, 1F, 3F, false, true, 5).layer(BlockRenderLayer.CUTOUT).light(15));

    // ---- Primordial Caves ----
    public static final Block LIMESTONE = reg("limestone", new ACBlock(Material.ROCK, SoundType.STONE, 1.2F, 6F));
    public static final Block LIMESTONE_STAIRS = reg("limestone_stairs", new ACStairs(LIMESTONE.getDefaultState()));
    public static final Block LIMESTONE_SLAB = reg("limestone_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.2F, 6F));
    public static final Block LIMESTONE_PILLAR = reg("limestone_pillar", new ACPillar(Material.ROCK, SoundType.STONE, 1.2F, 6F));
    public static final Block LIMESTONE_CHISELED = reg("limestone_chiseled", new ACFacingBlock(Material.ROCK, SoundType.STONE, 1.2F, 6F, true, false, 16));
    public static final Block SMOOTH_LIMESTONE = reg("smooth_limestone", new ACBlock(Material.ROCK, SoundType.STONE, 1.2F, 6F));
    public static final Block SMOOTH_LIMESTONE_STAIRS = reg("smooth_limestone_stairs", new ACStairs(SMOOTH_LIMESTONE.getDefaultState()));
    public static final Block SMOOTH_LIMESTONE_SLAB = reg("smooth_limestone_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.2F, 6F));
    public static final Block[] CAVE_PAINTINGS = paintings("ambersol", "dark", "footprint", "footprints", "tree_stars", "pewen", "trilocaris", "grottoceratops", "grottoceratops_friend", "dino_nuggets", "vallumraptor_chest", "vallumraptor_friend", "relicheirus", "relicheirus_slash", "enderman", "portal", "subterranodon", "subterranodon_ride", "tremorsaurus", "tremorsaurus_friend");
    public static final Block AMBER = reg("amber", new ACBlock(Material.GLASS, AMBER_SOUND, 0.3F, 2F).layer(BlockRenderLayer.TRANSLUCENT).light(5));
    public static final Block AMBERSOL = reg("ambersol", new com.pride.alexscaves.misc.MiscBlocks.Ambersol(AMBER_SOUND));
    public static final Block AMBER_MONOLITH = reg("amber_monolith", new ACBlock(Material.GLASS, AMBER_SOUND, 1F, 4F) {
        // amber monoliths hold amber curiosities (alt dinosaur skins) and pewen sap
        @Override public void getDrops(net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> drops, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos pos, net.minecraft.block.state.IBlockState st, int fortune) {
            java.util.Random r = w instanceof net.minecraft.world.World ? ((net.minecraft.world.World) w).rand : RANDOM;
            drops.add(new net.minecraft.item.ItemStack(this));
            if (r.nextInt(4) == 0) drops.add(new net.minecraft.item.ItemStack(ACItems.AMBER_CURIOSITY));
        }
    }.layer(BlockRenderLayer.TRANSLUCENT).light(8));
    public static final Block SUBTERRANODON_EGG = reg("subterranodon_egg", ACStateBlocks.DinoEgg.create("subterranodon", true, 10, 8));
    public static final Block VALLUMRAPTOR_EGG = reg("vallumraptor_egg", ACStateBlocks.DinoEgg.create("vallumraptor", true, 10, 8));
    public static final Block GROTTOCERATOPS_EGG = reg("grottoceratops_egg", ACStateBlocks.DinoEgg.create("grottoceratops", false, 8, 10));
    public static final Block TREMORSAURUS_EGG = reg("tremorsaurus_egg", ACStateBlocks.DinoEgg.create("tremorsaurus", false, 10, 16));
    public static final Block RELICHEIRUS_EGG = reg("relicheirus_egg", ACStateBlocks.DinoEgg.create("relicheirus", false, 14, 16));
    public static final Block ATLATITAN_EGG = reg("atlatitan_egg", ACStateBlocks.DinoEgg.create("atlatitan", false, 16, 16));
    public static final Block PEWEN_LOG = reg("pewen_log", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block PEWEN_WOOD = reg("pewen_wood", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block STRIPPED_PEWEN_LOG = reg("stripped_pewen_log", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block PEWEN_PLANKS = reg("pewen_planks", new ACBlock(Material.WOOD, SoundType.WOOD, 2F, 3F));
    public static final Block PEWEN_STAIRS = reg("pewen_stairs", new ACStairs(PEWEN_PLANKS.getDefaultState()));
    public static final Block PEWEN_SLAB = reg("pewen_slab", new ACSlab(Material.WOOD, SoundType.WOOD, 2F, 3F));
    public static final Block PEWEN_FENCE = reg("pewen_fence", new ACFence());
    public static final Block PEWEN_BRANCH = reg("pewen_branch", new ACStateBlocks.PewenBranch());
    public static final Block PEWEN_PINES = reg("pewen_pines", new ACLeaves(false));
    public static final Block PEWEN_SAPLING = reg("pewen_sapling", new ACSapling(true));
    public static final Block FIDDLEHEAD = reg("fiddlehead", new ACPlant().box(3, 0, 3, 13, 13, 13));
    public static final Block CURLY_FERN = reg("curly_fern", new ACStateBlocks.CurlyFern());
    public static final Block FLYTRAP = reg("flytrap", new ACStateBlocks.Flytrap());
    public static final Block CYCAD = reg("cycad", new ACStateBlocks.Cycad());
    public static final Block ARCHAIC_VINE = reg("archaic_vine", new ACStateBlocks.ArchaicVine(true));
    public static final Block ARCHAIC_VINE_PLANT = regNoItem("archaic_vine_plant", new ACStateBlocks.ArchaicVine(false));
    public static final Block ANCIENT_LEAVES = reg("ancient_leaves", new ACLeaves(true));
    public static final Block ANCIENT_SAPLING = reg("ancient_sapling", new ACSapling(false));
    public static final Block TREE_STAR = reg("tree_star", new ACStateBlocks.TreeStar());
    public static final Block FERN_THATCH = reg("fern_thatch", new ACBlock(Material.GRASS, SoundType.PLANT, 0.5F, 0.5F).layer(BlockRenderLayer.CUTOUT));
    public static final Block PRIMAL_MAGMA = reg("primal_magma", new ACStateBlocks.PrimalMagma());
    public static final Block FLOOD_BASALT = reg("flood_basalt", new ACPillar(Material.ROCK, SoundType.STONE, 3F, 100F));
    public static final Block VOLCANIC_CORE = reg("volcanic_core", new ACBlock(Material.ROCK, SoundType.STONE, 5F, 100F).light(12));
    // building blocks (walls, pewen wood set, pots)
    public static final Block LIMESTONE_WALL = reg("limestone_wall", new ACBuilding.Wall(LIMESTONE));
    public static final Block SMOOTH_LIMESTONE_WALL = reg("smooth_limestone_wall", new ACBuilding.Wall(SMOOTH_LIMESTONE));
    public static final Block GALENA_WALL = reg("galena_wall", new ACBuilding.Wall(GALENA));
    public static final Block GALENA_BRICK_WALL = reg("galena_brick_wall", new ACBuilding.Wall(GALENA_BRICKS));
    public static final ACBuilding.Door PEWEN_DOOR = (ACBuilding.Door) regNoItem("pewen_door", new ACBuilding.Door());
    public static final Block PEWEN_TRAPDOOR = reg("pewen_trapdoor", new ACBuilding.TrapDoor());
    public static final Block PEWEN_BUTTON = reg("pewen_button", new ACBuilding.Button());
    public static final Block PEWEN_PRESSURE_PLATE = reg("pewen_pressure_plate", new ACBuilding.Plate());
    public static final Block PEWEN_FENCE_GATE = reg("pewen_fence_gate", new ACBuilding.Gate());
    public static final ACBuilding.StandingSign PEWEN_SIGN = (ACBuilding.StandingSign) regNoItem("pewen_sign", new ACBuilding.StandingSign());
    public static final ACBuilding.WallSign PEWEN_WALL_SIGN = (ACBuilding.WallSign) regNoItem("pewen_wall_sign", new ACBuilding.WallSign());
    public static final Block POTTED_PEWEN_PINES = regNoItem("potted_pewen_pines", new ACBuilding.Pot(() -> PEWEN_PINES));
    public static final Block POTTED_PEWEN_SAPLING = regNoItem("potted_pewen_sapling", new ACBuilding.Pot(() -> PEWEN_SAPLING));
    public static final Block POTTED_FIDDLEHEAD = regNoItem("potted_fiddlehead", new ACBuilding.Pot(() -> FIDDLEHEAD));
    public static final Block POTTED_CURLY_FERN = regNoItem("potted_curly_fern", new ACBuilding.Pot(() -> CURLY_FERN));
    public static final Block POTTED_FLYTRAP = regNoItem("potted_flytrap", new ACBuilding.Pot(() -> FLYTRAP));
    public static final Block POTTED_CYCAD = regNoItem("potted_cycad", new ACBuilding.Pot(() -> CYCAD));
    public static final Block POTTED_ANCIENT_SAPLING = regNoItem("potted_ancient_sapling", new ACBuilding.Pot(() -> ANCIENT_SAPLING));
    public static final Block SPELUNKERY_TABLE = reg("spelunkery_table", new SpelunkeryTable.TableBlock());
    public static final Block CARMINE_FROGLIGHT = reg("carmine_froglight", new ACPillar(Material.GLASS, SoundType.GLASS, 0.3F, 0.3F).light(15));

    static {
        // glowing blocks render full-bright (see ACBlock.emissive); halos in client.fx.GlowHalos
        for (Block b : new Block[]{AMBER, AMBERSOL, AMBER_MONOLITH, BLOCK_OF_SCARLET_NEODYMIUM, BLOCK_OF_AZURE_NEODYMIUM, VOLCANIC_CORE}) ((ACBlock) b).emissive = true;
        for (Block b : new Block[]{SCARLET_NEODYMIUM_NODE, AZURE_NEODYMIUM_NODE, SCARLET_NEODYMIUM_PILLAR, AZURE_NEODYMIUM_PILLAR, MAGNETIC_LIGHT}) ((ACFacingBlock) b).emissive = true;
        ((ACPillar) CARMINE_FROGLIGHT).emissive = true;
        ((ACPillar) HEART_OF_IRON).emissive = true;
        ((ACStateBlocks.Spire) TESLA_BULB).emissive = true;
        ((ACStateBlocks.PrimalMagma) PRIMAL_MAGMA).emissive = true;
        PEWEN_DOOR.item = () -> ACItems.PEWEN_DOOR;
        PEWEN_SIGN.item = () -> ACItems.PEWEN_SIGN;
        PEWEN_WALL_SIGN.item = () -> ACItems.PEWEN_SIGN;
    }

    private ACBlocks() {}

    /** Neodymium nodes break into raw scarlet / azure neodymium (2-4). */
    private static Block node(boolean azure) {
        return new ACFacingBlock(Material.IRON, NEODYMIUM_SOUND, 4F, 12F, false, true, 12) {
            @Override public net.minecraft.item.Item getItemDropped(net.minecraft.block.state.IBlockState s, java.util.Random r, int fortune) { return azure ? ACItems.RAW_AZURE_NEODYMIUM : ACItems.RAW_SCARLET_NEODYMIUM; }
            @Override public int quantityDropped(net.minecraft.block.state.IBlockState s, int fortune, java.util.Random r) { return 2 + r.nextInt(3 + fortune); }
        }.layer(BlockRenderLayer.CUTOUT).light(3);
    }

    private static Block[] paintings(String... names) {
        Block[] out = new Block[names.length];
        for (int i = 0; i < names.length; i++) {
            out[i] = reg("cave_painting_" + names[i], new ACFacingBlock(Material.ROCK, SoundType.STONE, 1.2F, 6F, true, false, 16));
        }
        return out;
    }

    public static Block reg(String name, Block b) {
        b.setRegistryName(new ResourceLocation(AlexsCaves.MODID, name));
        b.setUnlocalizedName(AlexsCaves.MODID + "." + name);
        b.setCreativeTab(AlexsCaves.TAB);
        BLOCKS.add(b);
        return b;
    }

    public static Block regNoItem(String name, Block b) {
        reg(name, b);
        NO_ITEM.add(b);
        return b;
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> e) {
        com.pride.alexscaves.biome.BiomeModules.blocks();
        for (Block b : BLOCKS) e.getRegistry().register(b);
        GameRegistry.registerTileEntity(MagnetTile.class, new ResourceLocation(AlexsCaves.MODID, "magnet"));
        GameRegistry.registerTileEntity(ACBuilding.SignTile.class, new ResourceLocation(AlexsCaves.MODID, "sign"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> e) {
        for (Block b : BLOCKS) {
            if (NO_ITEM.contains(b)) continue;
            e.getRegistry().register(new ItemBlock(b).setRegistryName(b.getRegistryName()));
        }
    }
}
