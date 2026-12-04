package com.pride.alexscaves.client.render;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.ResistorShieldModel;
import com.pride.alexscaves.item.ResistorShieldItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Resistor shield in hand: the spinning bolt model with scarlet/azure glow layers cross-faded by polarity. */
public class ResistorShieldRenderer extends TileEntityItemStackRenderer {
    private static final ResourceLocation TEX = new ResourceLocation(AlexsCaves.MODID, "textures/entity/resistor_shield.png");
    private static final ResourceLocation RED = new ResourceLocation(AlexsCaves.MODID, "textures/entity/resistor_shield_red.png");
    private static final ResourceLocation BLUE = new ResourceLocation(AlexsCaves.MODID, "textures/entity/resistor_shield_blue.png");
    private final ResistorShieldModel model = new ResistorShieldModel();

    @Override
    public void renderByItem(ItemStack s, float pt) {
        Minecraft mc = Minecraft.getMinecraft();
        float use = Math.min(10F, ResistorShieldItem.lerpUse(s, pt)) / 10F;
        float sw = ResistorShieldItem.lerpSwitch(s, pt) / 5F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5F, 0.5F, 0.5F);
        GlStateManager.translate(0, 0.25F, 0.125F);
        GlStateManager.translate(0, (float) Math.sin(use * Math.PI) * 0.3F, 0);
        GlStateManager.rotate(-180, 1, 0, 0);
        model.setupAnim(null, use, sw, 0, 0, 0);
        mc.getTextureManager().bindTexture(TEX);
        model.renderParts(0.0625F);
        // eyes-style glow layers (ACRenderTypes.getEyesAlphaEnabled): additive, full bright
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.color(1F, 1F, 1F, sw);
        mc.getTextureManager().bindTexture(RED);
        model.renderParts(0.0625F);
        GlStateManager.color(1F, 1F, 1F, 1F - sw);
        mc.getTextureManager().bindTexture(BLUE);
        model.renderParts(0.0625F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
