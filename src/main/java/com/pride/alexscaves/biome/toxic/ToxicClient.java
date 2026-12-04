package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.client.NukeFx;
import com.pride.alexscaves.biome.toxic.client.ToxicClientEvents;
import com.pride.alexscaves.biome.toxic.client.ToxicParticle;
import com.pride.alexscaves.biome.toxic.client.ToxicRenderers;
import com.pride.alexscaves.biome.toxic.entity.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;

import java.util.Random;

/** Client hooks for Toxic Caves (called from BiomeModulesClient). */
public final class ToxicClient {
    private ToxicClient() {}
    private static final Random RAND = new Random();

    public static void preInit() {
        ToxicCaves.FX = (k, x, y, z, a, b, c) -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.world == null || mc.effectRenderer == null) return;
            if (mc.gameSettings.particleSetting == 2 && k != ToxicParticleKinds.CLOUD_EXPLOSION) return;
            mc.effectRenderer.addEffect(new ToxicParticle(mc.world, k, x, y, z, a, b, c));
        };
        NukeEvents.START = NukeFx::start;
        RenderingRegistry.registerEntityRenderingHandler(RadgillEntity.class, ToxicRenderers::radgill);
        RenderingRegistry.registerEntityRenderingHandler(GammaroachEntity.class, ToxicRenderers::gammaroach);
        RenderingRegistry.registerEntityRenderingHandler(BrainiacEntity.class, ToxicRenderers::brainiac);
        RenderingRegistry.registerEntityRenderingHandler(RaycatEntity.class, ToxicRenderers::raycat);
        RenderingRegistry.registerEntityRenderingHandler(NucleeperEntity.class, ToxicRenderers::nucleeper);
        RenderingRegistry.registerEntityRenderingHandler(TremorzillaEntity.class, ToxicRenderers::tremorzilla);
        RenderingRegistry.registerEntityRenderingHandler(NuclearBombEntity.class, ToxicRenderers.NuclearBombRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(ThrownWasteDrumEntity.class, ToxicRenderers.WasteDrumRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(NuclearExplosionEntity.class, ToxicRenderers.Nothing::new);
        RenderingRegistry.registerEntityRenderingHandler(CinderBrickEntity.class, rm -> new RenderSnowball<>(rm, ToxicItems.CINDER_BRICK, Minecraft.getMinecraft().getRenderItem()));
        MinecraftForge.EVENT_BUS.register(new ToxicClientEvents());
    }

    public static void stitch(TextureMap map) { ToxicParticle.stitch(map); }

    /** Ambient Toxic Caves particles: green fallout drifting down through the air, acid drips. */
    public static void tick(Minecraft mc, EntityPlayerSP p) {
        if (mc.gameSettings.particleSetting == 2) return;
        for (int i = 0; i < 3; i++) {
            BlockPos at = new BlockPos(p.posX + RAND.nextInt(32) - 16, p.posY + RAND.nextInt(16) - 4, p.posZ + RAND.nextInt(32) - 16);
            if (mc.world.isAirBlock(at)) ToxicCaves.fx(ToxicParticleKinds.FALLOUT, at.getX() + RAND.nextDouble(), at.getY() + RAND.nextDouble(), at.getZ() + RAND.nextDouble(), 0, 0, 0);
        }
    }
}
