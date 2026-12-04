package com.pride.alexscaves.client.model;

import com.pride.alexscaves.citadel.AdvancedEntityModel;
import com.pride.alexscaves.citadel.AdvancedModelBox;
import net.minecraft.client.renderer.GlStateManager;

/** A box that can hide its own cubes but still draws its children (Tremorzilla spike rows). */
public class HideableModelBoxWithChildren extends AdvancedModelBox {
    public HideableModelBoxWithChildren(AdvancedEntityModel<?> model, String name) { super(model, name); }
    public HideableModelBoxWithChildren(AdvancedEntityModel<?> model) { super(model); }
    public HideableModelBoxWithChildren(AdvancedEntityModel<?> model, int u, int v) { super(model, u, v); }

    @Override
    public void render(float scale) {
        if (showModel) { super.render(scale); return; }
        if (childModels.isEmpty()) return;
        GlStateManager.pushMatrix();
        translateAndRotate(scale);
        if (!scaleChildren) GlStateManager.scale(1F / Math.max(scaleX, 1e-4F), 1F / Math.max(scaleY, 1e-4F), 1F / Math.max(scaleZ, 1e-4F));
        for (AdvancedModelBox c : childModels) c.render(scale);
        GlStateManager.popMatrix();
    }
}
