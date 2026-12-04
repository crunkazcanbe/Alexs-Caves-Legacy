package com.pride.alexscaves.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class ACEntityUtil {
    private ACEntityUtil() {}

    /** Hatches a baby; species that tame from hatching bond with the nearest player. */
    public static void spawnBaby(World w, String id, BlockPos pos) {
        Entity e = EntityList.createEntityByIDFromName(new ResourceLocation("alexscaves", id), w);
        if (e == null) return;
        e.setLocationAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, w.rand.nextFloat() * 360F, 0);
        if (e instanceof EntityAgeable) ((EntityAgeable) e).setGrowingAge(-24000);
        if (e instanceof DinosaurEntity && ((DinosaurEntity) e).tamesFromHatching()) {
            EntityPlayer p = w.getClosestPlayer(pos.getX(), pos.getY(), pos.getZ(), 10, false);
            if (p != null) { ((DinosaurEntity) e).setTamedBy(p); }
        }
        w.spawnEntity(e);
    }
}
