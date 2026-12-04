package com.pride.alexscaves.client.render;

import com.pride.alexscaves.client.model.TephraModel;
import com.pride.alexscaves.entity.TephraEntity;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

/** Spinning lava rock with an additive full-bright pass on top (the original's eyes render type). */
public class TephraRenderer extends Render<TephraEntity> {
    private static final ResourceLocation TEX = ACMobRenderer.tex("tephra");
    private final TephraModel model = new TephraModel();

    public TephraRenderer(RenderManager rm) { super(rm); }

    @Override
    public void doRender(TephraEntity e, double x, double y, double z, float yaw, float pt) {
        float scale = e.getLerpedScale(pt) == 0 ? 1F : e.getLerpedScale(pt);
        float glow = scale / Math.max(e.getMaxScale(), 1F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.25F, z);
        GlStateManager.scale(scale, scale, scale);
        bindTexture(TEX);
        model.setupAnim(e, 0, 0, e.ticksExisted + pt, 0, 0);
        GlStateManager.disableCull();
        model.renderParts(0.0625F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.color(1F, 1F, 1F, glow);
        GlStateManager.depthMask(false);
        model.renderParts(0.0625F);
        GlStateManager.depthMask(true);
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    @Override
    protected ResourceLocation getEntityTexture(TephraEntity e) { return TEX; }
}
