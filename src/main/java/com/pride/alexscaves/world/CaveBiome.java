package com.pride.alexscaves.world;

/** Alex's Caves cave biomes with the original 1.20 biome effect values (biome json + ACBiomeRegistry). */
public enum CaveBiome {
    MAGNETIC_CAVES("magnetic_caves", 1315096, 4811680, 0.0F, 1.0F),
    PRIMORDIAL_CAVES("primordial_caves", 15915104, 370073, 0.125F, 0.5F),
    TOXIC_CAVES("toxic_caves", 8781312, 4944498, 0.01F, -0.15F),
    ABYSSAL_CHASM("abyssal_chasm", 3884, 3623, 0.0F, -0.3F),
    FORLORN_HOLLOWS("forlorn_hollows", 2103829, 27552, 0.0F, -0.2F),
    CANDY_CAVITY("candy_cavity", 16171727, 16402936, 0.125F, 0.75F);

    public final String id;
    public final int fogColor;
    public final int waterFogColor;
    public final float ambientLight;
    /** ACBiomeRegistry.getBiomeFogNearness: multiplier on the vanilla fog start distance. */
    public final float fogNearness;

    CaveBiome(String id, int fogColor, int waterFogColor, float ambientLight, float fogNearness) {
        this.id = id; this.fogColor = fogColor; this.waterFogColor = waterFogColor;
        this.ambientLight = ambientLight; this.fogNearness = fogNearness;
    }
}
