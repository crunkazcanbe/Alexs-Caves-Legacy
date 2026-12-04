package com.pride.alexscaves.client;

import com.pride.alexscaves.client.particle.ACParticle;
import net.minecraft.client.Minecraft;

final class AlexsCavesParticles {
    private AlexsCavesParticles() {}
    static void add(Minecraft mc, int type, double x, double y, double z, double a) {
        if (mc.gameSettings.particleSetting == 2) return;
        mc.effectRenderer.addEffect(new ACParticle(mc.world, type, x, y, z, a, 0, 0));
    }
}
