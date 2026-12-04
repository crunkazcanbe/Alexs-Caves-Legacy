package com.pride.alexscaves.client;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Common-safe facade: calls only reach client code through the proxy. */
public final class ACParticles {
    private ACParticles() {}

    public static void magneticFlow(World w, boolean azure, Vec3d from, Vec3d to) {
        if (w.isRemote) AlexsCaves.PROXY.particle(azure ? 1 : 0, from.x, from.y, from.z, to.x, to.y, to.z);
    }

    /** DinoParticle kinds (60 tephra smoke, 61 tephra flame, 62 ash, 63 ember); client side only. */
    public static void dino(World w, int kind, double x, double y, double z, double vx, double vy, double vz) {
        if (w.isRemote) AlexsCaves.PROXY.particle(kind, x, y, z, vx, vy, vz);
    }

    public static void ambient(World w, double x, double y, double z, boolean azure) {
        if (w.isRemote) AlexsCaves.PROXY.particle(azure ? 3 : 2, x, y, z, 0, 0, 0);
    }
}
