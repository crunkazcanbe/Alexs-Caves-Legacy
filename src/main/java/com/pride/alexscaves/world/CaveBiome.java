package com.pride.alexscaves.world;

/** Alex's Caves cave biomes with the original 1.20 biome effect values (biome json + ACBiomeRegistry). */
public enum CaveBiome {
    MAGNETIC_CAVES("magnetic_caves", 1315096, 4811680, 0.0F, 1.0F, 1, 1, 1),
    PRIMORDIAL_CAVES("primordial_caves", 15915104, 370073, 0.125F, 0.5F, 1, 1, 1),
    TOXIC_CAVES("toxic_caves", 8781312, 4944498, 0.01F, -0.15F, 0.5F, 1.5F, 0.5F),
    ABYSSAL_CHASM("abyssal_chasm", 3884, 3623, 0.0F, -0.3F, 0.5F, 0.5F, 1F),
    FORLORN_HOLLOWS("forlorn_hollows", 2103829, 27552, 0.0F, -0.2F, 0.35F, 0.32F, 0.3F),
    CANDY_CAVITY("candy_cavity", 16171727, 16402936, 0.125F, 0.75F, 1.1F, 0.9F, 1.0F);

    public final String id;
    public final int fogColor;
    public final int waterFogColor;
    public final float ambientLight;
    /** ACBiomeRegistry.getBiomeFogNearness: multiplier on the vanilla fog start distance. */
    public final float fogNearness;
    /** ACBiomeRegistry.getBiomeLightColorOverride: per-channel multiplier on the lightmap (Toxic green, Abyssal blue ...). */
    public final float lightR, lightG, lightB;

    CaveBiome(String id, int fogColor, int waterFogColor, float ambientLight, float fogNearness, float lightR, float lightG, float lightB) {
        this.id = id; this.fogColor = fogColor; this.waterFogColor = waterFogColor;
        this.ambientLight = ambientLight; this.fogNearness = fogNearness;
        this.lightR = lightR; this.lightG = lightG; this.lightB = lightB;
    }
}
