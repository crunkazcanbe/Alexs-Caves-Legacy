package com.pride.alexscaves.entity;

import com.pride.alexscaves.biome.forlorn.ForlornItems;
import net.minecraft.item.Item;
import net.minecraft.world.World;

/** Thornwood boat: the original ThornwoodBoatModel / texture, drops itself. */
public class ThornwoodBoatEntity extends PewenBoatEntity {
    public ThornwoodBoatEntity(World w) { super(w); }
    public ThornwoodBoatEntity(World w, double x, double y, double z) { super(w, x, y, z); }
    @Override public Item getItemBoat() { return ForlornItems.THORNWOOD_BOAT; }
}
