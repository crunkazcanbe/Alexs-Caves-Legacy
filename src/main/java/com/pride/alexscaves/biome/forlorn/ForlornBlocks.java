package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.block.*;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.init.Items;
import net.minecraft.util.BlockRenderLayer;

/** Forlorn Hollows blocks (names = the original ACBlockRegistry ids). */
public final class ForlornBlocks {
    private ForlornBlocks() {}

    public static final Block GUANO_BLOCK = ACBlocks.reg("guano_block", new ForlornBlockTypes.Guano());
    public static final Block GUANO_LAYER = ACBlocks.reg("guano_layer", new ForlornBlockTypes.GuanoLayer());
    public static final Block GUANOSTONE = ACBlocks.reg("guanostone", new ACBlock(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_STAIRS = ACBlocks.reg("guanostone_stairs", new ACStairs(GUANOSTONE.getDefaultState()));
    public static final Block GUANOSTONE_SLAB = ACBlocks.reg("guanostone_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_WALL = ACBlocks.reg("guanostone_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_BRICKS = ACBlocks.reg("guanostone_bricks", new ACBlock(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_BRICK_STAIRS = ACBlocks.reg("guanostone_brick_stairs", new ACStairs(GUANOSTONE_BRICKS.getDefaultState()));
    public static final Block GUANOSTONE_BRICK_SLAB = ACBlocks.reg("guanostone_brick_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_BRICK_WALL = ACBlocks.reg("guanostone_brick_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_CHISELED = ACBlocks.reg("guanostone_chiseled", new ACBlock(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_TILES = ACBlocks.reg("guanostone_tiles", new ACBlock(Material.ROCK, SoundType.STONE, 1.3F, 2F));
    public static final Block GUANOSTONE_REDSTONE_ORE = ACBlocks.reg("guanostone_redstone_ore", new ForlornBlockTypes.Ore(Items.REDSTONE, 4, 5, 1, 5, 3F));
    public static final Block COPROLITH = ACBlocks.reg("coprolith", new ACBlock(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block COPROLITH_STAIRS = ACBlocks.reg("coprolith_stairs", new ACStairs(COPROLITH.getDefaultState()));
    public static final Block COPROLITH_SLAB = ACBlocks.reg("coprolith_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block COPROLITH_WALL = ACBlocks.reg("coprolith_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block SMOOTH_COPROLITH = ACBlocks.reg("smooth_coprolith", new ACBlock(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block SMOOTH_COPROLITH_STAIRS = ACBlocks.reg("smooth_coprolith_stairs", new ACStairs(SMOOTH_COPROLITH.getDefaultState()));
    public static final Block SMOOTH_COPROLITH_SLAB = ACBlocks.reg("smooth_coprolith_slab", new ACSlab(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block SMOOTH_COPROLITH_WALL = ACBlocks.reg("smooth_coprolith_wall", new ForlornBlockTypes.Wall(Material.ROCK, SoundType.STONE, 1.75F, 4F));
    public static final Block COPROLITH_COAL_ORE = ACBlocks.reg("coprolith_coal_ore", new ForlornBlockTypes.Ore(Items.COAL, 1, 1, 0, 2, 3F));
    public static final Block POROUS_COPROLITH = ACBlocks.reg("porous_coprolith", new ACBlock(Material.ROCK, SoundType.STONE, 1.75F, 4F).layer(BlockRenderLayer.CUTOUT));
    public static final Block PEERING_COPROLITH = ACBlocks.reg("peering_coprolith", new ACBlock(Material.ROCK, SoundType.STONE, 1.75F, 4F).layer(BlockRenderLayer.TRANSLUCENT));
    public static final Block FORSAKEN_IDOL = ACBlocks.reg("forsaken_idol", new ForlornBlockTypes.Idol());
    public static final Block THORNWOOD_LOG = ACBlocks.reg("thornwood_log", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block THORNWOOD_BRANCH = ACBlocks.reg("thornwood_branch", new ForlornBlockTypes.Branch());
    public static final Block THORNWOOD_WOOD = ACBlocks.reg("thornwood_wood", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block STRIPPED_THORNWOOD_LOG = ACBlocks.reg("stripped_thornwood_log", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block STRIPPED_THORNWOOD_WOOD = ACBlocks.reg("stripped_thornwood_wood", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block THORNWOOD_PLANKS = ACBlocks.reg("thornwood_planks", new ACBlock(Material.WOOD, SoundType.WOOD, 2F, 3F));
    public static final Block THORNWOOD_STAIRS = ACBlocks.reg("thornwood_stairs", new ACStairs(THORNWOOD_PLANKS.getDefaultState()));
    public static final Block THORNWOOD_SLAB = ACBlocks.reg("thornwood_slab", new ACSlab(Material.WOOD, SoundType.WOOD, 2F, 3F));
    public static final Block THORNWOOD_FENCE = ACBlocks.reg("thornwood_fence", new ACFence());
    public static final Block THORNWOOD_PRESSURE_PLATE = ACBlocks.reg("thornwood_pressure_plate", new ForlornBlockTypes.Plate());
    public static final Block THORNWOOD_TRAPDOOR = ACBlocks.reg("thornwood_trapdoor", new ForlornBlockTypes.Trapdoor());
    public static final Block THORNWOOD_BUTTON = ACBlocks.reg("thornwood_button", new ForlornBlockTypes.Button());
    public static final Block THORNWOOD_FENCE_GATE = ACBlocks.reg("thornwood_fence_gate", new ForlornBlockTypes.Gate());
    public static final Block THORNWOOD_DOOR = ACBlocks.regNoItem("thornwood_door", new ForlornBlockTypes.Door());
    public static final com.pride.alexscaves.block.ACBuilding.StandingSign THORNWOOD_SIGN = (com.pride.alexscaves.block.ACBuilding.StandingSign) ACBlocks.regNoItem("thornwood_sign", new com.pride.alexscaves.block.ACBuilding.StandingSign());
    public static final com.pride.alexscaves.block.ACBuilding.WallSign THORNWOOD_WALL_SIGN = (com.pride.alexscaves.block.ACBuilding.WallSign) ACBlocks.regNoItem("thornwood_wall_sign", new com.pride.alexscaves.block.ACBuilding.WallSign());
    public static final Block THORNWOOD_SAPLING = ACBlocks.reg("thornwood_sapling", new ForlornBlockTypes.Sapling());
    public static final Block UNDERWEED = ACBlocks.reg("underweed", new ForlornBlockTypes.Weed());
    public static final Block MOTH_BALL = ACBlocks.reg("moth_ball", new ForlornBlockTypes.MothBall());
    public static final Block BEHOLDER = ACBlocks.reg("beholder", new ForlornBlockTypes.Beholder());

    static void load() {}
}
