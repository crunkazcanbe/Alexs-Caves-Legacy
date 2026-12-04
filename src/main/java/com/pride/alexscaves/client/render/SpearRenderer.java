package com.pride.alexscaves.client.render;

import com.pride.alexscaves.client.model.LimestoneSpearModel;
import com.pride.alexscaves.entity.ThrownSpearEntity;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class SpearRenderer extends Render<ThrownSpearEntity> {
    private static final ResourceLocation TEX = ACMobRenderer.tex("limestone_spear");
    private final LimestoneSpearModel model = new LimestoneSpearModel();

    public SpearRenderer(RenderManager rm) { super(rm); }

    @Override
    public void doRender(ThrownSpearEntity e, double x, double y, double z, float yaw, float pt) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt - 90F, 0, 1, 0);
        GlStateManager.rotate(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt + 90F, 0, 0, 1);
        GlStateManager.scale(-1, -1, 1);
        bindTexture(TEX);
        model.resetToDefaultPose();
        model.renderParts(0.0625F);
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(ThrownSpearEntity e) { return TEX; }
}
