package com.pride.alexscaves.biome.toxic.entity;

import java.util.function.Consumer;

/** Client hook: ToxicClient sets START to begin the mushroom cloud / flash at {x, groundY, z, size}. */
public final class NukeEvents {
    private NukeEvents() {}
    public static Consumer<double[]> START = d -> {};
}
