package com.pride.alexscaves.client.render;

import com.pride.alexscaves.client.model.GrottoceratopsModel;
import com.pride.alexscaves.client.model.SubterranodonModel;
import com.pride.alexscaves.client.model.TremorsaurusModel;
import com.pride.alexscaves.entity.DinosaurSpiritEntity;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

/**
 * DinosaurSpiritRenderer: the dinosaur's own model drawn as a glowing red ghost (red_ghost shader stand-in:
 * red-tinted, full-bright, translucent and fading in/out with the spirit).
 */
public class DinosaurSpiritRenderer extends Render<DinosaurSpiritEntity> {
    private static final ResourceLocation SUB = ACMobRenderer.tex("subterranodon"), GROTTO = ACMobRenderer.tex("grottoceratops"), TREMOR = ACMobRenderer.tex("tremorsaurus");
    private final SubterranodonModel sub = new SubterranodonModel();
    private final GrottoceratopsModel grotto = new GrottoceratopsModel();
    private final TremorsaurusModel tremor = new TremorsaurusModel();

    public DinosaurSpiritRenderer(RenderManager rm) { super(rm); }

    @Override
    public void doRender(DinosaurSpiritEntity e, double x, double y, double z, float yaw, float pt) {
        float alpha = e.getFadeIn(pt);
        if (alpha <= 0.01F) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 1.5, z);
        if (e.getType() == DinosaurSpiritEntity.Type.GROTTOCERATOPS) {
            EntityPlayer p = e.getPlayer();
            if (p != null) {
                double px = p.prevPosX + (p.posX - p.prevPosX) * pt, pz = p.prevPosZ + (p.posZ - p.prevPosZ) * pt;
                double ex = e.prevPosX + (e.posX - e.prevPosX) * pt, ez = e.prevPosZ + (e.posZ - e.prevPosZ) * pt;
                float f = -((float) MathHelper.atan2(px - ex, pz - ez)) * (180F / (float) Math.PI);
                GlStateManager.rotate(-f, 0, 1, 0);
            }
        } else {
            GlStateManager.rotate(180F - (e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt), 0, 1, 0);
        }
        GlStateManager.scale(-1F, -1F, 1F);
        GlStateManager.rotate(-(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt), 1, 0, 0);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F); // red_ghost.fsh: discard alpha < 0.1 (frill / wing cut-outs)
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.color(1F, 1F, 1F, 1F); // cache buster: particle vertex colours change GL colour behind GlStateManager
        GlStateManager.color(0.9F, 0.3F, 0.05F, alpha); // red_ghost.fsh target colour
        switch (e.getType()) {
            case SUBTERRANODON: bindTexture(SUB); sub.animateSpirit(e, pt); sub.renderParts(0.0625F); break;
            case GROTTOCERATOPS: bindTexture(GROTTO); grotto.renderSpirit(0.0625F); break;
            case TREMORSAURUS: bindTexture(TREMOR); tremor.renderSpirit(e.getAbilityProgress(pt), 0.0625F); break;
        }
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.enableLighting();
        GlStateManager.enableCull();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    @Nullable @Override protected ResourceLocation getEntityTexture(DinosaurSpiritEntity e) { return SUB; }
}
