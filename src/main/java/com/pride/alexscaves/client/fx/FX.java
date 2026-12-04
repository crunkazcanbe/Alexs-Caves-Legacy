package com.pride.alexscaves.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * Shared shader stand-ins for 1.12: additive full-bright state (the original's "eyes"/"lightning"/glow render types),
 * camera-facing halo quads (bloom), additive beams, and a procedural soft radial glow texture.
 */
public final class FX {
    private FX() {}

    private static ResourceLocation glowTex;

    /** Soft radial falloff (bright core, gaussian-ish edge), generated once. */
    public static ResourceLocation glowTexture() {
        if (glowTex == null) {
            int n = 64;
            DynamicTexture t = new DynamicTexture(n, n);
            int[] px = t.getTextureData();
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double dx = (x + 0.5) / n * 2 - 1, dy = (y + 0.5) / n * 2 - 1;
                double d = Math.sqrt(dx * dx + dy * dy);
                double a = d >= 1 ? 0 : Math.pow(1 - d, 2.2) * 0.85 + Math.exp(-d * d * 18) * 0.15;
                px[y * n + x] = ((int) (Math.min(1, a) * 255) << 24) | 0xFFFFFF;
            }
            t.updateDynamicTexture();
            glowTex = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("alexscaves_glow", t);
        }
        return glowTex;
    }

    /** Additive (SRC_ALPHA, ONE), no depth writes, no culling, full-bright lightmap. */
    public static void beginAdditive(boolean textured) {
        if (textured) { GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D); } else { GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D); }
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
    }

    public static void endAdditive() {
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** Interpolated camera position (world space). */
    public static Vec3d camera(float pt) {
        Entity c = Minecraft.getMinecraft().getRenderViewEntity();
        return new Vec3d(c.lastTickPosX + (c.posX - c.lastTickPosX) * pt, c.lastTickPosY + (c.posY - c.lastTickPosY) * pt + c.getEyeHeight(), c.lastTickPosZ + (c.posZ - c.lastTickPosZ) * pt);
    }

    /**
     * Camera-facing quad of half-size r at p (coordinates relative to whatever translation is active, cam in the same
     * space). Call between buffer begin(QUADS, POSITION_TEX_COLOR) and draw.
     */
    public static void billboard(BufferBuilder b, Vec3d p, Vec3d cam, double r, float red, float green, float blue, float alpha) {
        Vec3d to = cam.subtract(p).normalize();
        Vec3d right = to.crossProduct(Math.abs(to.y) > 0.99 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize().scale(r);
        Vec3d up = right.crossProduct(to).normalize().scale(r);
        b.pos(p.x - right.x - up.x, p.y - right.y - up.y, p.z - right.z - up.z).tex(0, 1).color(red, green, blue, alpha).endVertex();
        b.pos(p.x + right.x - up.x, p.y + right.y - up.y, p.z + right.z - up.z).tex(1, 1).color(red, green, blue, alpha).endVertex();
        b.pos(p.x + right.x + up.x, p.y + right.y + up.y, p.z + right.z + up.z).tex(1, 0).color(red, green, blue, alpha).endVertex();
        b.pos(p.x - right.x + up.x, p.y - right.y + up.y, p.z - right.z + up.z).tex(0, 0).color(red, green, blue, alpha).endVertex();
    }

    /** Glowing beam from a to b: a camera-facing ribbon with the soft glow texture across its width (call inside beginAdditive(true)). */
    public static void beam(Vec3d a, Vec3d b, Vec3d cam, double width, float red, float green, float blue, float alpha) {
        Vec3d dir = b.subtract(a);
        Vec3d side = dir.crossProduct(cam.subtract(a.add(dir.scale(0.5)))).normalize().scale(width);
        Minecraft.getMinecraft().getTextureManager().bindTexture(glowTexture());
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        buf.pos(a.x - side.x, a.y - side.y, a.z - side.z).tex(0, 0.5).color(red, green, blue, alpha).endVertex();
        buf.pos(a.x + side.x, a.y + side.y, a.z + side.z).tex(1, 0.5).color(red, green, blue, alpha).endVertex();
        buf.pos(b.x + side.x, b.y + side.y, b.z + side.z).tex(1, 0.5).color(red, green, blue, alpha).endVertex();
        buf.pos(b.x - side.x, b.y - side.y, b.z - side.z).tex(0, 0.5).color(red, green, blue, alpha).endVertex();
        Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
    }
}
