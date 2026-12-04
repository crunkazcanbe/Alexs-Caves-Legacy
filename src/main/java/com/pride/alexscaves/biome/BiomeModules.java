package com.pride.alexscaves.biome;

import com.pride.alexscaves.biome.abyssal.AbyssalChasm;
import com.pride.alexscaves.biome.candy.CandyCavity;
import com.pride.alexscaves.biome.forlorn.ForlornHollows;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;

import java.util.Random;

/** Phase 2 biomes: each lives in its own package; the shared code calls them through here. */
public final class BiomeModules {
    private BiomeModules() {}

    public static void blocks() { ToxicCaves.blocks(); AbyssalChasm.blocks(); ForlornHollows.blocks(); CandyCavity.blocks(); }
    public static void items() { ToxicCaves.items(); AbyssalChasm.items(); ForlornHollows.items(); CandyCavity.items(); }
    public static void entities(RegistryEvent.Register<EntityEntry> e) { ToxicCaves.entities(e); AbyssalChasm.entities(e); ForlornHollows.entities(e); CandyCavity.entities(e); }
    public static void init() { ToxicCaves.init(); AbyssalChasm.init(); ForlornHollows.init(); CandyCavity.init(); }

    public static void column(CaveBiome b, World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        switch (b) {
            case TOXIC_CAVES: ToxicCaves.column(w, primer, x, z, wx, wz, top, s, rand); break;
            case ABYSSAL_CHASM: AbyssalChasm.column(w, primer, x, z, wx, wz, top, s, rand); break;
            case FORLORN_HOLLOWS: ForlornHollows.column(w, primer, x, z, wx, wz, top, s, rand); break;
            case CANDY_CAVITY: CandyCavity.column(w, primer, x, z, wx, wz, top, s, rand); break;
            default: break;
        }
    }

    public static void decorate(CaveBiome b, World w, Random r, int bx, int bz) {
        switch (b) {
            case TOXIC_CAVES: ToxicCaves.decorate(w, r, bx, bz); break;
            case ABYSSAL_CHASM: AbyssalChasm.decorate(w, r, bx, bz); break;
            case FORLORN_HOLLOWS: ForlornHollows.decorate(w, r, bx, bz); break;
            case CANDY_CAVITY: CandyCavity.decorate(w, r, bx, bz); break;
            default: break;
        }
    }

    /** CaveSpawner table rows {entityName, weight, min, max}; null = nothing. */
    public static Object[][] spawns(CaveBiome b, boolean water) {
        switch (b) {
            case TOXIC_CAVES: return ToxicCaves.spawns(water);
            case ABYSSAL_CHASM: return AbyssalChasm.spawns(water);
            case FORLORN_HOLLOWS: return ForlornHollows.spawns(water);
            case CANDY_CAVITY: return CandyCavity.spawns(water);
            default: return null;
        }
    }
}
