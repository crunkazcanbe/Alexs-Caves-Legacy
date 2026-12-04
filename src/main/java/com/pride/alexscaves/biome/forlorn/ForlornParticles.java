package com.pride.alexscaves.biome.forlorn;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/** Common-side facade: spawns Forlorn particles only on the client (no client classes touched on a server). */
public final class ForlornParticles {
    private ForlornParticles() {}

    /** Buzzing fly over guano (fly_0/fly_1). */
    public static void fly(World w, double x, double y, double z) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.FLY, x, y, z, 0, 0, 0, null); }
    /** underzealot_magic: dark-red spell motes drifting up / toward a point. */
    public static void magic(World w, double x, double y, double z) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.MAGIC, x, y, z, x, y + 1.5, z, null); }
    public static void magicTo(World w, double x, double y, double z, double tx, double ty, double tz) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.MAGIC, x, y, z, tx, ty, tz, null); }
    /** moth_dust: pale shimmering puff. */
    public static void mothDust(World w, double x, double y, double z, double vx, double vy, double vz) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.MOTH_DUST, x, y, z, vx, vy, vz, null); }
    /** forsaken_spit: drool from the forsaken's mouth. */
    public static void spit(World w, double x, double y, double z, Entity from) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.SPIT, x, y, z, 0, 0, 0, from); }
    /** forsaken_sonar(_large): travelling red rings of the screech. */
    public static void sonar(World w, ForsakenEntity f, boolean massive) { if (w.isRemote) ForlornFx.spawn(w, massive ? ForlornFx.SONAR_LARGE : ForlornFx.SONAR, f.posX, f.posY + 2, f.posZ, 0, 0, 0, f); }
    /** Drifting dust in the dark air of the hollows. */
    public static void dust(World w, double x, double y, double z) { if (w.isRemote) ForlornFx.spawn(w, ForlornFx.DUST, x, y, z, 0, 0, 0, null); }
}
