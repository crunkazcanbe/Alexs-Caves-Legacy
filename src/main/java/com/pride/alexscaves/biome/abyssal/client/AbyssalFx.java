package com.pride.alexscaves.biome.abyssal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Shader stand-ins for 1.12 (ACRenderTypes): additive "eyes" passes, translucent emissive ("ghostly") passes,
 * the submarine/searchlight light cones (getSubmarineLights: lightning shader, additive gradient), and
 * camera-facing soft halos that fake bloom around light sources.
 */
public final class AbyssalFx {
    private AbyssalFx() {}

    private static ResourceLocation halo;

    /** 64x64 radial falloff texture generated once (the bloom halo sprite). */
    public static ResourceLocation halo() {
        if (halo == null) {
            int n = 64;
            DynamicTexture t = new DynamicTexture(n, n);
            int[] px = t.getTextureData();
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double dx = (x + 0.5) / n * 2 - 1, dy = (y + 0.5) / n * 2 - 1;
                double d = Math.sqrt(dx * dx + dy * dy);
                double a = Math.max(0, 1 - d);
                a = a * a * (3 - 2 * a); // smoothstep: soft core, long tail
                px[y * n + x] = ((int) (a * 255) << 24) | 0xFFFFFF;
            }
            t.updateDynamicTexture();
            halo = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("alexscaves_halo", t);
        }
        return halo;
    }

    public static void fullbright(boolean on, Entity e) {
        if (on) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        else { int b = e.getBrightnessForRender(); OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, b % 65536, b / 65536); }
    }

    /**
     * Re-renders the model with another texture. additive = RenderType.eyes / getEyesAlphaEnabled, else
     * translucent alpha (getGhostly / entityTranslucent). Fullbright unless {@code lit}.
     */
    public static void pass(ModelBase model, ResourceLocation tex, Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale,
                            boolean additive, boolean lit, float alpha) {
        if (alpha <= 0.003F) return;
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, additive ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(!additive && !e.isInvisible());
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        if (!lit) { GlStateManager.disableLighting(); fullbright(true, e); }
        GlStateManager.color(1F, 1F, 1F, alpha);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
        model.render(e, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
        if (!lit) { fullbright(false, e); GlStateManager.enableLighting(); }
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
    }

    /**
     * Light cone along +Z from the current origin: bright white-blue core fading to nothing at the rim and tip
     * (SubmarineRenderer.shine*Vertex: 200,235,255 rim with 0 alpha).
     */
    public static void cone(float length, float radius, float alpha) {
        GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        int seg = 16;
        for (int layer = 0; layer < 3; layer++) { // nested cones give a brighter core like the shader's falloff
            float r = radius * (1F - layer * 0.3F), l = length * (1F - layer * 0.15F), a = alpha * (0.35F + layer * 0.2F);
            b.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
            b.pos(0, 0, 0).color(1F, 1F, 1F, a).endVertex();
            for (int i = 0; i <= seg; i++) {
                double t = i * Math.PI * 2 / seg;
                b.pos(Math.cos(t) * r, Math.sin(t) * r, l).color(200 / 255F, 235 / 255F, 1F, 0F).endVertex();
            }
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
    }

    /** Camera-facing additive soft disc at (x,y,z) relative to the camera. */
    public static void halo(double x, double y, double z, float size, float r, float g, float bl, float a) {
        Minecraft mc = Minecraft.getMinecraft();
        float yaw = mc.getRenderManager().playerViewY, pitch = mc.getRenderManager().playerViewX;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-yaw, 0, 1, 0);
        GlStateManager.rotate((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * pitch, 1, 0, 0);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        b.pos(-size, -size, 0).tex(0, 1).color(r, g, bl, a).endVertex();
        b.pos(size, -size, 0).tex(1, 1).color(r, g, bl, a).endVertex();
        b.pos(size, size, 0).tex(1, 0).color(r, g, bl, a).endVertex();
        b.pos(-size, size, 0).tex(0, 0).color(r, g, bl, a).endVertex();
        Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        GlStateManager.popMatrix();
    }

    public static void beginHalos() {
        Minecraft.getMinecraft().getTextureManager().bindTexture(halo());
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
    }

    public static void endHalos() {
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
    }
}
