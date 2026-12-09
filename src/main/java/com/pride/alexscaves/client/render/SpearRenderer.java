package com.pride.alexscaves.client.render;

import com.pride.alexscaves.client.model.LimestoneSpearModel;
import com.pride.alexscaves.entity.ThrownSpearEntity;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class SpearRenderer extends Render<ThrownSpearEntity> {
    private final ResourceLocation tex;
    private final com.pride.alexscaves.citadel.AdvancedEntityModel<?> model;

    public SpearRenderer(RenderManager rm) { this(rm, false); }
    /** extinction: the Extinction Spear's own model / texture. */
    public SpearRenderer(RenderManager rm, boolean extinction) {
        super(rm);
        tex = ACMobRenderer.tex(extinction ? "extinction_spear" : "limestone_spear");
        model = extinction ? new com.pride.alexscaves.client.model.ExtinctionSpearModel() : new LimestoneSpearModel();
    }

    @Override
    public void doRender(ThrownSpearEntity e, double x, double y, double z, float yaw, float pt) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt - 90F, 0, 1, 0);
        GlStateManager.rotate(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt + 90F, 0, 0, 1);
        GlStateManager.scale(-1, -1, 1);
        bindTexture(tex);
        ((com.pride.alexscaves.citadel.AdvancedEntityModel<net.minecraft.entity.Entity>) (Object) model).setupAnim(e, 0, 0, e.ticksExisted + pt, 0, 0);
        model.renderParts(0.0625F);
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(ThrownSpearEntity e) { return tex; }
}
