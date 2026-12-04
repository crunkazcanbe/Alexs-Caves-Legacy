package com.pride.alexscaves.biome.abyssal;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player Deep One reputation, saved with the world (ACWorldData.deepOneReputation). */
public class DeepOneReputation extends WorldSavedData {
    private static final String NAME = "alexscaves_deep_one_reputation";
    private final Map<UUID, Integer> rep = new HashMap<>();

    public DeepOneReputation(String name) { super(name); }

    public static DeepOneReputation get(World w) {
        net.minecraft.world.storage.MapStorage s = w.getMapStorage();
        DeepOneReputation d = (DeepOneReputation) s.getOrLoadData(DeepOneReputation.class, NAME);
        if (d == null) { d = new DeepOneReputation(NAME); s.setData(NAME, d); }
        return d;
    }

    public int get(UUID id) { return rep.getOrDefault(id, 0); }
    public void add(UUID id, int amount) { rep.put(id, Math.max(-100, Math.min(100, get(id) + amount))); markDirty(); }

    @Override
    public void readFromNBT(NBTTagCompound t) {
        rep.clear();
        for (String k : t.getKeySet()) { try { rep.put(UUID.fromString(k), t.getInteger(k)); } catch (IllegalArgumentException ignored) {} }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound t) {
        for (Map.Entry<UUID, Integer> e : rep.entrySet()) t.setInteger(e.getKey().toString(), e.getValue());
        return t;
    }
}
