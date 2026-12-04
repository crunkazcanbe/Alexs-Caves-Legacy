package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import net.minecraftforge.common.config.Config;

/** Toxic Caves settings (the original's server/client config values). */
@Config(modid = AlexsCaves.MODID, name = "alexscaves_toxic")
public class ToxicConfig {
    @Config.Comment("Scale of nuclear bomb destruction; x16 = crater radius in blocks (original default 3).")
    @Config.RangeDouble(min = 0)
    public static double nukeExplosionSizeModifier = 3.0D;
    @Config.Comment("Highest explosion resistance a block may have and still be destroyed by a nuke. 0 = nukes break no blocks.")
    public static int nukeMaxBlockExplosionResistance = 1000;
    @Config.Comment("Nukes drop a few block items.")
    public static boolean nukesSpawnItemDrops = true;
    @Config.Comment("Chunks of crater carved per tick (lower = smoother, slower crater).")
    @Config.RangeInt(min = 1, max = 64)
    public static int nukeChunksPerTick = 3;
    @Config.Comment("Ticks a nucleeper hisses before it explodes.")
    @Config.RangeInt(min = 20)
    public static int nucleeperFuseTime = 300;
    @Config.Comment("Blinding white flash when a nuke goes off.")
    public static boolean nuclearBombFlash = true;
    @Config.Comment("Tremorzilla's beam breaks more blocks.")
    public static boolean devastatingTremorzillaBeam = true;
}
