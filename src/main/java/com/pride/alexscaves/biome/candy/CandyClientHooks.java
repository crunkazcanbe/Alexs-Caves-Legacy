package com.pride.alexscaves.biome.candy;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Common-side entry to candy client effects: CandyClient installs SINK on the client, so blocks/entities can
 * ask for particles without loading client classes on a server.
 */
public final class CandyClientHooks {
    private CandyClientHooks() {}

    public static final int SUGAR_FLAKE = 0, SUNDROP_GLOW = 1, SODA_BUBBLE = 2, SODA_FIZZ = 3, CARAMEL_DROP = 4, ICE_CREAM_DRIP = 5, WITCH_MAGIC = 6, RAINBOW = 7;

    public interface Sink { void add(World w, int kind, double x, double y, double z, double a, double b, double c); }
    public static Sink SINK;

    public static void fx(World w, int kind, double x, double y, double z, double a, double b, double c) {
        if (SINK != null && w.isRemote) SINK.add(w, kind, x, y, z, a, b, c);
    }

    /** SundropBlock + SundropRainbowMessage: now and then a rainbow arcs from one sundrop to another within 15 blocks. */
    static void sundropRainbow(World w, BlockPos from, Random r) {
        if (r.nextInt(40) != 0) return;
        for (int i = 0; i < 12; i++) {
            BlockPos to = from.add(r.nextInt(31) - 15, r.nextInt(9) - 4, r.nextInt(31) - 15);
            if (w.getBlockState(to).getBlock() != CandyBlocks.SUNDROP || to.equals(from)) continue;
            fx(w, RAINBOW, from.getX() + 0.5, from.getY() + 0.6, from.getZ() + 0.5, to.getX() + 0.5, to.getY() + 0.6, to.getZ() + 0.5);
            return;
        }
    }
}
