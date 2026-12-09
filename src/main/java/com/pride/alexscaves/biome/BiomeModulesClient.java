package com.pride.alexscaves.biome;

import com.pride.alexscaves.biome.abyssal.AbyssalClient;
import com.pride.alexscaves.biome.candy.CandyClient;
import com.pride.alexscaves.biome.forlorn.ForlornClient;
import com.pride.alexscaves.biome.toxic.ToxicClient;
import com.pride.alexscaves.world.CaveBiome;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.texture.TextureMap;

/** Client side of the phase 2 biome modules (renderers, sprites, ambient particles). */
public final class BiomeModulesClient {
    private BiomeModulesClient() {}

    public static void preInit() { com.pride.alexscaves.copper.client.CopperClient.preInit(); ToxicClient.preInit(); AbyssalClient.preInit(); ForlornClient.preInit(); CandyClient.preInit(); com.pride.alexscaves.misc.ACMiscClient.preInit(); com.pride.alexscaves.tech.TechClient.preInit(); }
    public static void stitch(TextureMap map) { ToxicClient.stitch(map); AbyssalClient.stitch(map); ForlornClient.stitch(map); CandyClient.stitch(map); }

    /** Called every client tick while the player is inside that biome. */
    public static void tick(CaveBiome b, Minecraft mc, EntityPlayerSP p) {
        switch (b) {
            case TOXIC_CAVES: ToxicClient.tick(mc, p); break;
            case ABYSSAL_CHASM: AbyssalClient.tick(mc, p); break;
            case FORLORN_HOLLOWS: ForlornClient.tick(mc, p); break;
            case CANDY_CAVITY: CandyClient.tick(mc, p); break;
            default: break;
        }
    }
}
