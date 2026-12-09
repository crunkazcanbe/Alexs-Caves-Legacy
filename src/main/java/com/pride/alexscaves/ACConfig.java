package com.pride.alexscaves;

import net.minecraftforge.common.config.Config;

@Config(modid = AlexsCaves.MODID, name = "alexscaves")
public class ACConfig {
    @Config.Comment("Average radius (in blocks) of an Alex's Caves cave biome.")
    @Config.RangeDouble(min = 32)
    public static double caveBiomeMeanWidth = 300D;
    @Config.Comment("Average separation (in blocks) between each Alex's Caves cave biome.")
    @Config.RangeInt(min = 50)
    public static int caveBiomeMeanSeparation = 900;
    @Config.Comment("How irregularly shaped cave biomes can be. 0 = circular, 1 = squiggly.")
    @Config.RangeDouble(min = 0, max = 1)
    public static double caveBiomeWidthRandomness = 0.15D;
    @Config.Comment("How random the spacing between cave biomes is. 0 = even grid, 1 = fully random.")
    @Config.RangeDouble(min = 0, max = 1)
    public static double caveBiomeSpacingRandomness = 0.45D;
    @Config.Comment("No cave biome generates closer than this to world spawn (blocks).")
    public static int distanceFromSpawn = 400;
    @Config.Comment("Highest Y a cave biome reaches (a 1.12 world is 0-255; the original 1.20 caves sit below y=0).")
    @Config.RangeInt(min = 20, max = 120)
    public static int caveBiomeTopY = 58;
    @Config.Comment("Dimension ids that get Alex's Caves cave biomes.")
    public static int[] dimensions = {0};
    @Config.Comment("Enabled cave biomes (in order: magnetic_caves, primordial_caves).")
    public static boolean[] enabledBiomes = {true, true, true, true, true, true};
    @Config.Comment("Play Alex's Caves biome music while inside a cave biome.")
    public static boolean biomeMusic = true;
    @Config.Comment("Apply cave biome fog colors and fog distance.")
    public static boolean biomeFog = true;
    @Config.Comment("Apply cave biome ambient light (Primordial Caves glow like a lost world).")
    public static boolean biomeAmbientLight = true;
    @Config.Comment("Max Alex's Caves mobs spawned near each player inside a cave biome.")
    public static int caveMobCap = 18;
    @Config.Comment("Whether the Enchantments added by AC appear in loot tables / on enchanted books (upstream enchantments_in_loot).")
    public static boolean enchantmentsInLoot = false;
}
