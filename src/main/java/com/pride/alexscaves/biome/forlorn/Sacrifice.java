package com.pride.alexscaves.biome.forlorn;

/** UnderzealotSacrifice: creatures underzealots carry to their ritual (vesper -> forsaken, gloomoth -> watcher). */
public interface Sacrifice {
    boolean isValidSacrifice(int distanceFromGround);
    void triggerSacrificeIn(int ticks);
}
