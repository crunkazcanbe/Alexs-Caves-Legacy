package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.item.Item;
import net.minecraft.world.World;

/** Pewen boat: a vanilla boat with the pewen texture and drop. */
public class PewenBoatEntity extends EntityBoat {
    public PewenBoatEntity(World w) { super(w); }
    public PewenBoatEntity(World w, double x, double y, double z) { super(w, x, y, z); }
    @Override public Item getItemBoat() { return ACItems.PEWEN_BOAT; }
}
