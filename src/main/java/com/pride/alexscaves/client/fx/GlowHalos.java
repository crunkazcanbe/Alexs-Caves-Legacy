package com.pride.alexscaves.client.fx;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Bloom stand-in: soft additive camera-facing halos around Alex's Caves light sources (1.12 has no post bloom; the
 * original's glow comes from light + emissive textures under shader packs). Light blocks near the player are found by
 * scanning a few chunk sections per tick; halos fade with distance and pulse gently.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class GlowHalos {
    private GlowHalos() {}

    /** {r, g, b, alpha, radius, pulse} per block. Add entries to give more blocks a halo. */
    public static final Map<Block, float[]> SPECS = new IdentityHashMap<>();
    private static final int RANGE_SECTIONS = 2, MAX_DRAW = 300;
    private static final float FADE_DIST = 40F;
    private static final Map<Long, List<float[]>> FOUND = new HashMap<>(); // section -> {x, y, z, specIndex...}
    private static final List<float[]> SPEC_LIST = new ArrayList<>();
    private static final Map<Block, Integer> SPEC_INDEX = new IdentityHashMap<>();
    private static int scanCursor;

    static {
        spec(ACBlocks.AMBERSOL, 1.0F, 0.72F, 0.25F, 0.55F, 1.6F, 0.05F);
        spec(ACBlocks.TESLA_BULB, 0.71F, 0.76F, 0.95F, 0.6F, 1.1F, 0.25F);
        spec(ACBlocks.MAGNETIC_LIGHT, 0.85F, 0.9F, 1.0F, 0.45F, 1.0F, 0.05F);
        spec(ACBlocks.CARMINE_FROGLIGHT, 1.0F, 0.3F, 0.35F, 0.45F, 1.3F, 0.05F);
        spec(ACBlocks.VOLCANIC_CORE, 1.0F, 0.45F, 0.1F, 0.5F, 1.5F, 0.15F);
        spec(ACBlocks.PRIMAL_MAGMA, 1.0F, 0.4F, 0.1F, 0.18F, 0.9F, 0.2F);
        spec(ACBlocks.SCARLET_NEODYMIUM_NODE, 1.0F, 0.15F, 0.2F, 0.35F, 0.8F, 0.1F);
        spec(ACBlocks.AZURE_NEODYMIUM_NODE, 0.2F, 0.4F, 1.0F, 0.35F, 0.8F, 0.1F);
        spec(ACBlocks.AMBER, 1.0F, 0.6F, 0.15F, 0.12F, 0.9F, 0.0F);
        spec(ACBlocks.HEART_OF_IRON, 0.9F, 0.5F, 0.6F, 0.3F, 0.9F, 0.2F);
    }

    public static void spec(Block b, float r, float g, float bl, float a, float radius, float pulse) {
        SPEC_INDEX.put(b, SPEC_LIST.size());
        SPEC_LIST.add(new float[]{r, g, bl, a, radius, pulse});
        SPECS.put(b, SPEC_LIST.get(SPEC_LIST.size() - 1));
    }

    private static long key(int sx, int sy, int sz) { return ((long) sx & 0x3FFFFF) << 42 | ((long) sz & 0x3FFFFF) << 20 | (sy & 0xFFFFF); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.world == null || mc.player == null) { FOUND.clear(); return; }
        int px = MathHelper.floor(mc.player.posX) >> 4, py = MathHelper.floor(mc.player.posY) >> 4, pz = MathHelper.floor(mc.player.posZ) >> 4;
        int w = RANGE_SECTIONS * 2 + 1, total = w * 3 * w;
        for (int n = 0; n < 9; n++) {
            int i = scanCursor++ % total;
            int sx = px - RANGE_SECTIONS + i % w, sy = py - 1 + (i / w) % 3, sz = pz - RANGE_SECTIONS + i / (w * 3);
            if (sy < 0 || sy > 15) continue;
            Chunk c = mc.world.getChunkProvider().getLoadedChunk(sx, sz);
            ExtendedBlockStorage st = c == null ? null : c.getBlockStorageArray()[sy];
            long k = key(sx, sy, sz);
            if (st == null || st.isEmpty()) { FOUND.remove(k); continue; }
            List<float[]> list = new ArrayList<>();
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                Integer idx = SPEC_INDEX.get(st.get(x, y, z).getBlock());
                if (idx != null) list.add(new float[]{(sx << 4) + x + 0.5F, (sy << 4) + y + 0.5F, (sz << 4) + z + 0.5F, idx});
            }
            if (list.isEmpty()) FOUND.remove(k); else FOUND.put(k, list);
        }
        for (Iterator<Long> it = FOUND.keySet().iterator(); it.hasNext(); ) {
            long k = it.next();
            int sx = (int) (k >> 42), sz = (int) (k << 22 >> 42);
            if (Math.abs(sx - px) > RANGE_SECTIONS + 1 || Math.abs(sz - pz) > RANGE_SECTIONS + 1) it.remove();
        }
    }

    @SubscribeEvent
    public static void render(RenderWorldLastEvent e) {
        if (FOUND.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) return;
        float pt = e.getPartialTicks();
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        Vec3d eye = new Vec3d(0, cam.getEyeHeight(), 0);
        float time = (mc.world.getTotalWorldTime() % 100000L) + pt;
        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx, -cy, -cz);
        FX.beginAdditive(true);
        mc.getTextureManager().bindTexture(FX.glowTexture());
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        Vec3d camW = eye.addVector(cx, cy, cz);
        int drawn = 0;
        outer:
        for (List<float[]> list : FOUND.values()) {
            for (float[] h : list) {
                Vec3d p = new Vec3d(h[0], h[1], h[2]);
                double d = p.distanceTo(camW);
                if (d > FADE_DIST || d < 0.8) continue;
                float[] s = SPEC_LIST.get((int) h[3]);
                float fade = (float) (1 - d / FADE_DIST);
                float pulse = 1 + s[5] * MathHelper.sin(time * 0.15F + h[0] * 1.7F + h[2] * 0.9F);
                // pull the quad toward the camera so the block's own faces don't clip it
                Vec3d at = p.add(camW.subtract(p).normalize().scale(0.6));
                FX.billboard(b, at, camW, s[4] * pulse, s[0], s[1], s[2], s[3] * fade * fade);
                if (++drawn >= MAX_DRAW) break outer;
            }
        }
        Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        FX.endAdditive();
        GlStateManager.popMatrix();
    }
}
