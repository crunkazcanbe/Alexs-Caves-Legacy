package com.pride.alexscaves.world;

import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.AlexsCaves;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.Random;

/**
 * Spawns each cave biome's creatures near players (the biome json "cave_creature"/"monster"/"ambient" lists).
 * 1.12 biomes are 2D, so the vanilla spawner can't see cave biomes; this does it instead, capped per player.
 */
public final class CaveSpawner {
    private CaveSpawner() {}

    private static final Object[][] PRIMORDIAL = {
            {"grottoceratops", 27, 2, 4}, {"relicheirus", 13, 1, 1}, {"atlatitan", 6, 1, 2}, {"subterranodon", 8, 2, 4},
            {"vallumraptor", 6, 3, 5}, {"tremorsaurus", 5, 1, 1}};
    private static final Object[][] PRIMORDIAL_WATER = {{"trilocaris", 15, 1, 2}};
    private static final Object[][] MAGNETIC = {
            {"boundroid", 35, 1, 2}, {"teletor", 22, 1, 1}, {"ferrouslime", 20, 1, 2}, {"magnetron", 8, 1, 1}, {"notor", 20, 1, 3}};

    public static void tick(WorldServer w) {
        if (w.getTotalWorldTime() % 40 != 0 || !CaveBiomeMap.dimensionAllowed(w.provider.getDimension())) return;
        if (!w.getGameRules().getBoolean("doMobSpawning")) return;
        Random r = w.rand;
        for (EntityPlayer p : w.playerEntities) {
            if (p.isSpectator()) continue;
            CaveBiome here = CaveBiomeMap.get(w, p.getPosition());
            if (here == null) continue;
            int count = 0;
            for (Entity e : w.getEntitiesWithinAABB(EntityLiving.class, p.getEntityBoundingBox().grow(56, 40, 56))) {
                ResourceLocation id = EntityList.getKey(e);
                if (id != null && AlexsCaves.MODID.equals(id.getResourceDomain())) count++;
            }
            if (count >= ACConfig.caveMobCap) continue;
            double ang = r.nextDouble() * Math.PI * 2;
            int dist = 18 + r.nextInt(26);
            int x = (int) (p.posX + Math.cos(ang) * dist), z = (int) (p.posZ + Math.sin(ang) * dist);
            int y = (int) p.posY + r.nextInt(17) - 8;
            BlockPos at = findSpot(w, new BlockPos(x, y, z));
            if (at == null || CaveBiomeMap.get(w, at) != here) continue;
            boolean water = w.getBlockState(at).getMaterial().isLiquid();
            Object[][] table = here == CaveBiome.PRIMORDIAL_CAVES ? (water ? PRIMORDIAL_WATER : PRIMORDIAL) : here == CaveBiome.MAGNETIC_CAVES ? (water ? null : MAGNETIC)
                    : com.pride.alexscaves.biome.BiomeModules.spawns(here, water);
            if (table == null) continue;
            Object[] pick = weighted(table, r);
            int n = (int) pick[2] + r.nextInt((int) pick[3] - (int) pick[2] + 1);
            IEntityLivingData data = null;
            for (int i = 0; i < n; i++) {
                Entity e = EntityList.createEntityByIDFromName(new ResourceLocation(AlexsCaves.MODID, (String) pick[0]), w);
                if (!(e instanceof EntityLiving)) break;
                EntityLiving l = (EntityLiving) e;
                l.setLocationAndAngles(at.getX() + 0.5 + r.nextInt(3) - 1, at.getY(), at.getZ() + 0.5 + r.nextInt(3) - 1, r.nextFloat() * 360F, 0);
                if (!w.getCollisionBoxes(l, l.getEntityBoundingBox()).isEmpty()) continue;
                data = l.onInitialSpawn(w.getDifficultyForLocation(at), data);
                w.spawnEntity(l);
            }
        }
    }

    private static Object[] weighted(Object[][] t, Random r) {
        int total = 0;
        for (Object[] o : t) total += (int) o[1];
        int k = r.nextInt(total);
        for (Object[] o : t) { k -= (int) o[1]; if (k < 0) return o; }
        return t[0];
    }

    /** Nearest floor (air or water with solid below) within 10 blocks vertically. */
    private static BlockPos findSpot(WorldServer w, BlockPos start) {
        if (!w.isBlockLoaded(start)) return null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(start);
        for (int i = 0; i < 20; i++) {
            boolean free = w.isAirBlock(p) || w.getBlockState(p).getMaterial().isLiquid();
            boolean solidBelow = w.getBlockState(p.down()).getMaterial().isSolid();
            if (free && solidBelow && (w.isAirBlock(p.up()) || w.getBlockState(p.up()).getMaterial().isLiquid())) return p.toImmutable();
            p.move(free ? EnumFacing.DOWN : EnumFacing.UP);
            if (p.getY() < 3 || p.getY() > 120) return null;
        }
        return null;
    }
}
