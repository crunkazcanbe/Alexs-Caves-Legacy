package com.pride.alexscaves.client.render;

import com.pride.alexscaves.entity.MagneticWeaponEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

/** Spinning floating weapon lifted by a galena gauntlet or teletor. */
public class MagneticWeaponRenderer extends Render<MagneticWeaponEntity> {
    public MagneticWeaponRenderer(RenderManager rm) { super(rm); shadowSize = 0.2F; }

    @Override
    public void doRender(MagneticWeaponEntity e, double x, double y, double z, float yaw, float pt) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.3, z);
        float spin = e.prevSpin + (e.spin - e.prevSpin) * pt;
        GlStateManager.rotate(spin, 0, 1, 0);
        GlStateManager.rotate(90F, 0, 0, 1);
        GlStateManager.scale(1.2F, 1.2F, 1.2F);
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        Minecraft.getMinecraft().getRenderItem().renderItem(e.getItem(), ItemCameraTransforms.TransformType.FIXED);
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    @Override
    protected ResourceLocation getEntityTexture(MagneticWeaponEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
}
