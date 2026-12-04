package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.block.*;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/** Toxic Caves blocks (names and stats from ACBlockRegistry). */
public final class ToxicBlocks {
    private ToxicBlocks() {}

    public static SoundType sound(String n) {
        return new SoundType(1F, 1F, ACSounds.get(n + "_break"), ACSounds.get(n + "_step"), ACSounds.get(n + "_place"), ACSounds.get(n + "_breaking"), ACSounds.get(n + "_step"));
    }

    public static final SoundType RADROCK_SOUND = sound("radrock");
    public static final SoundType URANIUM_SOUND = sound("uranium");
    public static final SoundType SULFUR_SOUND = sound("sulfur");
    public static final SoundType HAZMAT_SOUND = sound("hazmat_block");
    public static final SoundType CINDER_SOUND = sound("cinder_block");
    public static final SoundType WASTE_SOUND = sound("unrefined_waste");
    public static final SoundType SCRAP_SOUND = sound("scrap_metal");
    public static final SoundType BOMB_SOUND = sound("nuclear_bomb");

    public static final Fluid ACID_FLUID = registerFluid();

    private static Fluid registerFluid() {
        Fluid f = new Fluid("acid", new net.minecraft.util.ResourceLocation("alexscaves:block/acid_still"), new net.minecraft.util.ResourceLocation("alexscaves:block/acid_flowing"))
                .setLuminosity(5).setDensity(1100).setViscosity(1200).setUnlocalizedName("alexscaves.acid");
        if (!FluidRegistry.registerFluid(f)) f = FluidRegistry.getFluid("acid");
        return f;
    }

    public static final Block RADROCK = ACBlocks.reg("radrock", new ACBlock(Material.ROCK, RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_STAIRS = ACBlocks.reg("radrock_stairs", new ACStairs(RADROCK.getDefaultState()));
    public static final Block RADROCK_SLAB = ACBlocks.reg("radrock_slab", new ACSlab(Material.ROCK, RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_BRICKS = ACBlocks.reg("radrock_bricks", new ACBlock(Material.ROCK, RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_BRICK_STAIRS = ACBlocks.reg("radrock_brick_stairs", new ACStairs(RADROCK_BRICKS.getDefaultState()));
    public static final Block RADROCK_BRICK_SLAB = ACBlocks.reg("radrock_brick_slab", new ACSlab(Material.ROCK, RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_CHISELED = ACBlocks.reg("radrock_chiseled", new ACBlock(Material.ROCK, RADROCK_SOUND, 4F, 11F));
    public static final Block RADROCK_URANIUM_ORE = ACBlocks.reg("radrock_uranium_ore", new ToxicBlockTypes.UraniumOre());
    public static final Block ACIDIC_RADROCK = ACBlocks.reg("acidic_radrock", new ToxicBlockTypes.AcidicRadrock());
    public static final Block GEOTHERMAL_VENT = ACBlocks.reg("geothermal_vent", new ToxicBlockTypes.Vent(16));
    public static final Block GEOTHERMAL_VENT_MEDIUM = ACBlocks.reg("geothermal_vent_medium", new ToxicBlockTypes.Vent(12));
    public static final Block GEOTHERMAL_VENT_THIN = ACBlocks.reg("geothermal_vent_thin", new ToxicBlockTypes.Vent(8));
    /** Registered by name constant so tools/convert_assets.py leaves its hand-written forge fluid blockstate alone. */
    public static final String ACID_NAME = "acid";
    public static final Block ACID = ACBlocks.regNoItem(ACID_NAME, new ToxicBlockTypes.AcidBlock(ACID_FLUID));
    /** Underweed is shared with Forlorn Hollows (same block in the original). */
    public static final Block UNDERWEED = com.pride.alexscaves.biome.forlorn.ForlornBlocks.UNDERWEED;
    public static final Block METAL_BARREL = ACBlocks.reg("metal_barrel", new ToxicBlockTypes.MetalBarrel());
    public static final Block RUSTY_BARREL = ACBlocks.reg("rusty_barrel", new ToxicBlockTypes.MetalBarrel());
    public static final Block WASTE_DRUM = ACBlocks.reg("waste_drum", new ToxicBlockTypes.WasteDrum());
    public static final Block RUSTY_SCRAP_METAL = ACBlocks.reg("rusty_scrap_metal", new ACBlock(Material.IRON, SCRAP_SOUND, 5F, 15F));
    public static final Block RUSTY_SCRAP_METAL_PLATE = ACBlocks.reg("rusty_scrap_metal_plate", new ACBlock(Material.IRON, SCRAP_SOUND, 5F, 15F));
    public static final Block URANIUM_ROD = ACBlocks.reg("uranium_rod", new ToxicBlockTypes.UraniumRod());
    public static final Block BLOCK_OF_URANIUM = ACBlocks.reg("block_of_uranium", new ToxicBlockTypes.UraniumBlock());
    public static final Block NUCLEAR_BOMB = ACBlocks.reg("nuclear_bomb", new ToxicBlockTypes.NuclearBomb());
    public static final Block UNREFINED_WASTE = ACBlocks.reg("unrefined_waste", new ToxicBlockTypes.UnrefinedWaste());
    public static final Block NUCLEAR_FURNACE_COMPONENT = ACBlocks.reg("nuclear_furnace_component", new ToxicBlockTypes.FurnaceComponent());
    public static final Block NUCLEAR_FURNACE = ACBlocks.regNoItem("nuclear_furnace", new NuclearFurnace());
    public static final Block SULFUR = ACBlocks.reg("sulfur", new ACBlock(Material.ROCK, SULFUR_SOUND, 3F, 3F));
    public static final Block SULFUR_BUD_SMALL = ACBlocks.reg("sulfur_bud_small", new ToxicBlockTypes.SulfurBud(4, 0));
    public static final Block SULFUR_BUD_MEDIUM = ACBlocks.reg("sulfur_bud_medium", new ToxicBlockTypes.SulfurBud(8, 1));
    public static final Block SULFUR_BUD_LARGE = ACBlocks.reg("sulfur_bud_large", new ToxicBlockTypes.SulfurBud(12, 2));
    public static final Block SULFUR_CLUSTER = ACBlocks.reg("sulfur_cluster", new ToxicBlockTypes.SulfurBud(14, 3));
    public static final Block CINDER_BLOCK = ACBlocks.reg("cinder_block", new ACBlock(Material.ROCK, CINDER_SOUND, 3F, 10F));
    public static final Block CINDER_BLOCK_STAIRS = ACBlocks.reg("cinder_block_stairs", new ACStairs(CINDER_BLOCK.getDefaultState()));
    public static final Block CINDER_BLOCK_SLAB = ACBlocks.reg("cinder_block_slab", new ACSlab(Material.ROCK, CINDER_SOUND, 3F, 10F));
    public static final Block HAZMAT_BLOCK = ACBlocks.reg("hazmat_block", new ACPillar(Material.IRON, HAZMAT_SOUND, 3F, 15F));
    public static final Block HAZMAT_WARNING_BLOCK = ACBlocks.reg("hazmat_warning_block", new ACPillar(Material.IRON, HAZMAT_SOUND, 3F, 15F));
    public static final Block HAZMAT_SKULL_BLOCK = ACBlocks.reg("hazmat_skull_block", new ACPillar(Material.IRON, HAZMAT_SOUND, 3F, 15F));
    public static final Block NUCLEAR_SIREN = ACBlocks.reg("nuclear_siren", new ToxicBlockTypes.Siren());
    public static final Block[] RADON_LAMPS = {
            ACBlocks.reg("radon_lamp_white", radonLamp()),
            ACBlocks.reg("radon_lamp_orange", radonLamp()),
            ACBlocks.reg("radon_lamp_magenta", radonLamp()),
            ACBlocks.reg("radon_lamp_light_blue", radonLamp()),
            ACBlocks.reg("radon_lamp_yellow", radonLamp()),
            ACBlocks.reg("radon_lamp_lime", radonLamp()),
            ACBlocks.reg("radon_lamp_pink", radonLamp()),
            ACBlocks.reg("radon_lamp_gray", radonLamp()),
            ACBlocks.reg("radon_lamp_light_gray", radonLamp()),
            ACBlocks.reg("radon_lamp_cyan", radonLamp()),
            ACBlocks.reg("radon_lamp_purple", radonLamp()),
            ACBlocks.reg("radon_lamp_blue", radonLamp()),
            ACBlocks.reg("radon_lamp_brown", radonLamp()),
            ACBlocks.reg("radon_lamp_green", radonLamp()),
            ACBlocks.reg("radon_lamp_red", radonLamp()),
            ACBlocks.reg("radon_lamp_black", radonLamp())
    };
    public static final Block TREMORZILLA_EGG = ACBlocks.reg("tremorzilla_egg", new ToxicBlockTypes.TremorzillaEgg());

    private static Block radonLamp() { return new ToxicBlockTypes.Emissive(Material.GLASS, SoundType.GLASS, 2F, 11F).light(15); }

    static void load() {}
}
