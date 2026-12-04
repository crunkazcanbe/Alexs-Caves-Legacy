package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.biome.abyssal.client.AbyssalFx;
import com.pride.alexscaves.biome.abyssal.client.AbyssalRenderers;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Client hooks for this biome (called from BiomeModulesClient). */
public final class AbyssalClient {
    private AbyssalClient() {}

    private static final Random RAND = new Random();
    private static int lastKeys = -1;
    /** Cached emissive blocks around the camera: x, y, z, kind. */
    private static final List<int[]> GLOWS = new ArrayList<>();
    private static TextureAtlasSprite bricksGlow, tilesGlow, pillarGlow, pillarTopGlow, altarGlow;

    public static void preInit() {
        AbyssalRenderers.register();
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    public static void stitch(TextureMap map) {
        bricksGlow = map.registerSprite(new ResourceLocation("alexscaves", "block/abyssmarine_bricks_glow"));
        tilesGlow = map.registerSprite(new ResourceLocation("alexscaves", "block/abyssmarine_tiles_glow"));
        pillarGlow = map.registerSprite(new ResourceLocation("alexscaves", "block/abyssmarine_pillar_glow"));
        pillarTopGlow = map.registerSprite(new ResourceLocation("alexscaves", "block/abyssmarine_pillar_top_glow"));
        altarGlow = map.registerSprite(new ResourceLocation("alexscaves", "block/abyssal_altar_glow_0"));
    }

    /** Every client tick inside the Abyssal Chasm: marine snow, vent smoke and bubbles. */
    public static void tick(Minecraft mc, EntityPlayerSP p) {
        World w = mc.world;
        if (p.isInWater() || w.getBlockState(new BlockPos(p.posX, p.posY + p.getEyeHeight(), p.posZ)).getMaterial() == Material.WATER) {
            // marine snow: slow lavender specks drifting down through the dark (the ambient underwater motes)
            for (int i = 0; i < 6; i++) {
                double x = p.posX + RAND.nextGaussian() * 12, y = p.posY + RAND.nextGaussian() * 6, z = p.posZ + RAND.nextGaussian() * 12;
                if (w.getBlockState(new BlockPos(x, y, z)).getMaterial() == Material.WATER) mc.effectRenderer.addEffect(new MarineSnow(w, x, y, z));
            }
        }
        for (int i = 0; i < 4; i++) { // black smokers and bubbles off magma vents
            BlockPos at = new BlockPos(p.posX + RAND.nextInt(32) - 16, p.posY + RAND.nextInt(16) - 8, p.posZ + RAND.nextInt(32) - 16);
            if (w.getBlockState(at).getBlock() == Blocks.MAGMA && w.getBlockState(at.up()).getMaterial() == Material.WATER) {
                for (int k = 0; k < 4; k++) {
                    w.spawnParticle(EnumParticleTypes.SMOKE_LARGE, at.getX() + 0.5 + RAND.nextGaussian() * 0.15, at.getY() + 1.1, at.getZ() + 0.5 + RAND.nextGaussian() * 0.15, 0, 0.08, 0);
                    w.spawnParticle(EnumParticleTypes.WATER_BUBBLE, at.getX() + RAND.nextDouble(), at.getY() + 1.1, at.getZ() + RAND.nextDouble(), 0, 0.2, 0);
                }
            }
        }
        if (p.ticksExisted % 20 == 0) scanGlows(w, p);
    }

    /** Submarine controls (rise / dive held keys) are sent every tick while riding, outside the biome too. */
    static void riderKeys(Minecraft mc, EntityPlayerSP p) {
        if (!(p.getRidingEntity() instanceof SubmarineEntity)) { lastKeys = -1; return; }
        int keys = 100 + (mc.gameSettings.keyBindJump.isKeyDown() ? 1 : 0) + (mc.gameSettings.keyBindSprint.isKeyDown() ? 2 : 0);
        if (keys != lastKeys) {
            ACNetwork.CHANNEL.sendToServer(new ACNetwork.KeyMsg(p.getRidingEntity().getEntityId(), keys));
            lastKeys = keys;
        }
    }

    private static void scanGlows(World w, Entity p) {
        GLOWS.clear();
        BlockPos c = new BlockPos(p);
        for (BlockPos q : BlockPos.getAllInBoxMutable(c.add(-20, -12, -20), c.add(20, 12, 20))) {
            Block b = w.getBlockState(q).getBlock();
            int kind = b == AbyssalBlocks.PING_PONG_SPONGE ? 1 : b == AbyssalBlocks.BIOLUMINESCENT_TORCH ? 2 : b == AbyssalBlocks.ABYSSAL_ALTAR ? 3
                    : AbyssalBlocks.glows(b) ? 4 : b == AbyssalBlocks.LIGHT_WATER ? 0 : -1;
            if (kind < 0 || kind == 0) continue;
            IBlockState s = w.getBlockState(q);
            if ((kind == 3 || kind == 4) && !s.getValue(AbyssalBlocks.ACTIVE)) continue;
            if (kind == 1 && w.getBlockState(q.up()).getBlock() == b) continue; // halo on the top ball only
            if (GLOWS.size() < 600) GLOWS.add(new int[]{q.getX(), q.getY(), q.getZ(), kind});
        }
    }

    public static class Events {
        @SubscribeEvent
        public void models(ModelRegistryEvent e) {
            for (Block b : ACBlocks.BLOCKS) if (b instanceof WaterPlant) ModelLoader.setCustomStateMapper(b, new StateMap.Builder().ignore(BlockLiquid.LEVEL).build());
        }

        @SubscribeEvent
        public void clientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
            if (e.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player != null && !mc.isGamePaused()) riderKeys(mc, mc.player);
        }

        /** Abyssal water fog: getBiomeWaterFogFarness 0.5 = twice the vanilla underwater fog density. */
        @SubscribeEvent(priority = EventPriority.LOW)
        public void fogDensity(EntityViewRenderEvent.FogDensity e) {
            if (e.getState().getMaterial() != Material.WATER || !com.pride.alexscaves.ACConfig.biomeFog) return;
            Entity v = e.getEntity();
            if (CaveBiomeMap.get(v.world, new BlockPos(v)) != CaveBiome.ABYSSAL_CHASM) return;
            float d = 0.2F;
            if (v instanceof net.minecraft.entity.EntityLivingBase && ((net.minecraft.entity.EntityLivingBase) v).isPotionActive(net.minecraft.init.MobEffects.NIGHT_VISION)) d = 0.07F; // deepsight-like
            if (v.getRidingEntity() instanceof SubmarineEntity && ((SubmarineEntity) v.getRidingEntity()).areLightsOn()) d = Math.min(d, 0.05F);
            GlStateManager.setFog(GlStateManager.FogMode.EXP);
            e.setDensity(d);
            e.setCanceled(true);
        }

        /** Emissive overlay pass (partially_fullbright models) + bloom halos around glowing blocks. */
        @SubscribeEvent
        public void renderLast(RenderWorldLastEvent e) {
            if (GLOWS.isEmpty()) return;
            Minecraft mc = Minecraft.getMinecraft();
            Entity cam = mc.getRenderViewEntity();
            if (cam == null) return;
            float pt = e.getPartialTicks();
            double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
            // 1) fullbright glow textures on lit abyssmarine faces
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-1F, -1F);
            net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, 240F, 240F);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            float pulse = 0.75F + 0.25F * (float) Math.sin((cam.ticksExisted + pt) * 0.08F);
            for (int[] g : GLOWS) {
                if (g[3] != 4 && g[3] != 3) continue;
                BlockPos q = new BlockPos(g[0], g[1], g[2]);
                Block blk = mc.world.getBlockState(q).getBlock();
                TextureAtlasSprite side = blk == AbyssalBlocks.ABYSSMARINE_TILES ? tilesGlow : blk == AbyssalBlocks.ABYSSMARINE_PILLAR ? pillarGlow : blk == AbyssalBlocks.ABYSSAL_ALTAR ? altarGlow : bricksGlow;
                if (side == null || blk == AbyssalBlocks.ABYSSAL_ALTAR) continue;
                for (EnumFacing f : EnumFacing.values()) {
                    if (mc.world.getBlockState(q.offset(f)).isOpaqueCube()) continue;
                    TextureAtlasSprite s = blk == AbyssalBlocks.ABYSSMARINE_PILLAR && f.getAxis() == EnumFacing.Axis.Y ? pillarTopGlow : side;
                    face(b, q.getX() - cx, q.getY() - cy, q.getZ() - cz, f, s, pulse);
                }
            }
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
            GlStateManager.disablePolygonOffset();
            // 2) halos
            AbyssalFx.beginHalos();
            for (int[] g : GLOWS) {
                double x = g[0] + 0.5 - cx, y = g[1] + 0.5 - cy, z = g[2] + 0.5 - cz;
                double d2 = x * x + y * y + z * z;
                if (d2 > 24 * 24) continue;
                switch (g[3]) {
                    case 1: AbyssalFx.halo(x, y + 0.3, z, 0.9F, 0.55F, 0.95F, 1F, 0.35F * pulse); break;
                    case 2: AbyssalFx.halo(x, y + 0.1, z, 1.3F, 0.35F, 0.85F, 1F, 0.5F); break;
                    case 3: AbyssalFx.halo(x, y + 0.4, z, 1.8F, 0.3F, 1F, 0.8F, 0.45F * pulse); break;
                    default: if ((g[0] * 7 + g[1] * 13 + g[2] * 3) % 3 == 0) AbyssalFx.halo(x, y, z, 1.2F, 0.25F, 0.95F, 0.75F, 0.18F * pulse);
                }
            }
            AbyssalFx.endHalos();
        }
    }

    private static void face(BufferBuilder b, double x, double y, double z, EnumFacing f, TextureAtlasSprite s, float a) {
        double u0 = s.getMinU(), u1 = s.getMaxU(), v0 = s.getMinV(), v1 = s.getMaxV();
        double[][] q;
        switch (f) {
            case UP: q = new double[][]{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}; break;
            case DOWN: q = new double[][]{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}}; break;
            case NORTH: q = new double[][]{{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}}; break;
            case SOUTH: q = new double[][]{{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}}; break;
            case WEST: q = new double[][]{{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}}; break;
            default: q = new double[][]{{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}};
        }
        double[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        for (int i = 0; i < 4; i++) b.pos(x + q[i][0], y + q[i][1], z + q[i][2]).tex(uv[i][0], uv[i][1]).color(1F, 1F, 1F, a).endVertex();
    }

    /** Marine snow mote: tiny lavender square, self-lit, sinking and swaying. */
    static class MarineSnow extends Particle {
        MarineSnow(World w, double x, double y, double z) {
            super(w, x, y, z, 0, 0, 0);
            motionX = (rand.nextFloat() - 0.5) * 0.004; motionY = -0.004 - rand.nextFloat() * 0.006; motionZ = (rand.nextFloat() - 0.5) * 0.004;
            particleMaxAge = 120 + rand.nextInt(120);
            particleScale = 0.25F + rand.nextFloat() * 0.25F;
            float c = 0.85F + rand.nextFloat() * 0.15F;
            setRBGColorF(0.48F * c, 0.44F * c, 0.95F * c);
            particleAlpha = 0F;
            setParticleTextureIndex(0);
            canCollide = false;
        }
        @Override public int getBrightnessForRender(float pt) { return 0xB000B0; }
        @Override public void onUpdate() {
            prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
            if (particleAge++ >= particleMaxAge || world.getBlockState(new BlockPos(posX, posY, posZ)).getMaterial() != Material.WATER) { setExpired(); return; }
            int left = particleMaxAge - particleAge;
            particleAlpha = Math.min(1F, Math.min(particleAge, left) / 20F) * 0.9F;
            motionX += Math.sin((particleAge + hashCode()) * 0.05) * 0.0004;
            move(motionX, motionY, motionZ);
        }
    }
}
