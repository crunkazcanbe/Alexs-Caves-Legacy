package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.client.render.ACMobRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * Forlorn Hollows renderers. Original render types approximated with 1.12 GL state:
 * RenderType.eyes / ACRenderTypes.getEyesAlphaEnabled -> additive full-bright pass ({@link #glowPass});
 * RenderType.entityTranslucent (watcher shade, forsaken darkness) -> alpha-blended pass with depth write off.
 */
final class ForlornRenderers {
    private ForlornRenderers() {}

    static ResourceLocation tex(String n) { return ACMobRenderer.tex(n); }

    /** Additive full-bright re-render of the model with a glow texture (eyes render type). */
    static void glowPass(RenderLiving<?> r, ModelBase model, String texture, EntityLivingBase e, float alpha, float ls, float lsa, float age, float yaw, float pitch, float scale) {
        r.bindTexture(tex(texture));
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.color(1F, 1F, 1F, alpha);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
        model.render(e, ls, lsa, age, yaw, pitch, scale);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
        int b = e.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, b % 65536, b / 65536F);
        GlStateManager.enableLighting();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** Translucent (alpha-blended) pass with a separate texture. */
    static void translucentPass(RenderLiving<?> r, ModelBase model, String texture, EntityLivingBase e, float alpha, float ls, float lsa, float age, float yaw, float pitch, float scale) {
        if (alpha <= 0.01F) return;
        r.bindTexture(tex(texture));
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1F, 1F, 1F, alpha);
        GlStateManager.depthMask(false);
        model.render(e, ls, lsa, age, yaw, pitch, scale);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    static <T extends EntityLiving> LayerRenderer<T> layer(RenderLiving<T> r, Layer<T> l) {
        return new LayerRenderer<T>() {
            public void doRenderLayer(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) { l.render(e, ls, lsa, pt, age, yaw, pitch, scale); }
            public boolean shouldCombineTextures() { return false; }
        };
    }

    interface Layer<T> { void render(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale); }

    static class Simple<T extends EntityLiving> extends ACMobRenderer<T> {
        Simple(RenderManager rm, ModelBase m, float shadow, String texture) { super(rm, m, shadow, e -> texture); }
        Simple<T> glowAlpha(String texture, float alpha) {
            addLayer(layer(this, (e, ls, lsa, pt, age, yaw, pitch, s) -> glowPass(this, getMainModel(), texture, e, alpha, ls, lsa, age, yaw, pitch, s)));
            return this;
        }
    }

    /** UnderzealotRenderer: invisible once fully buried. */
    static class Underzealot extends ACMobRenderer<UnderzealotEntity> {
        Underzealot(RenderManager rm) { super(rm, new UnderzealotModel(), 0.25F, e -> "underzealot"); }
        @Override public void doRender(UnderzealotEntity e, double x, double y, double z, float yaw, float pt) {
            if (e.getBuriedProgress(pt) >= 1F) return;
            super.doRender(e, x, y, z, yaw, pt);
        }
    }

    /** WatcherRenderer: translucent body that fades to a 20% shade in flight, moth wings, eyespot glow at 0.66. */
    static class Watcher extends ACMobRenderer<WatcherEntity> {
        Watcher(RenderManager rm) {
            super(rm, new WatcherModel(), 0.5F, e -> "watcher");
            addLayer(layer(this, (e, ls, lsa, pt, age, yaw, pitch, s) -> {
                bindTexture(tex("watcher_moth"));
                GlStateManager.enableAlpha();
                getMainModel().render(e, ls, lsa, age, yaw, pitch, s);
                glowPass(this, getMainModel(), "watcher_eyespots", e, 0.66F, ls, lsa, age, yaw, pitch, s);
            }));
        }
        @Override protected void renderModel(WatcherEntity e, float ls, float lsa, float age, float yaw, float pitch, float scale) {
            float a = (1F - e.getShadeAmount(Minecraft.getMinecraft().getRenderPartialTicks())) * 0.8F + 0.2F;
            bindEntityTexture(e);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.color(1F, 1F, 1F, a);
            GlStateManager.alphaFunc(516, 0.003921569F);
            mainModel.render(e, ls, lsa, age, yaw, pitch, scale);
            GlStateManager.alphaFunc(516, 0.1F);
            GlStateManager.disableBlend();
            GlStateManager.color(1F, 1F, 1F, 1F);
        }
    }

    /** ForsakenRenderer: base + darkness overlay (alpha = darkness amount) + eyes. */
    static class Forsaken extends ACMobRenderer<ForsakenEntity> {
        Forsaken(RenderManager rm) {
            super(rm, new ForsakenModel(), 1.15F, e -> "forsaken");
            addLayer(layer(this, (e, ls, lsa, pt, age, yaw, pitch, s) -> {
                translucentPass(this, getMainModel(), "forsaken_darkness", e, e.getDarknessAmount(pt), ls, lsa, age, yaw, pitch, s);
                glowPass(this, getMainModel(), "forsaken_eyes", e, 1F, ls, lsa, age, yaw, pitch, s);
            }));
        }
    }

    /** DarkArrowRenderer: the shadow-arrow model, full bright, fading out on impact. */
    static class DarkArrow extends Render<ForlornProjectiles.DarkArrow> {
        private final DarkArrowModel model = new DarkArrowModel();
        DarkArrow(RenderManager rm) { super(rm); }
        @Override public void doRender(ForlornProjectiles.DarkArrow e, double x, double y, double z, float yaw, float pt) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt - 180F, 0, 1, 0);
            GlStateManager.rotate(-(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt), 1, 0, 0);
            GlStateManager.scale(-1F, -1F, 1F);
            GlStateManager.translate(0, -1.5F, 0);
            bindEntityTexture(e);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            GlStateManager.color(1F, 1F, 1F, 1F - e.getFadeOut(pt) / 6F);
            model.render(e, 0, 0, e.ticksExisted + pt, 0, 0, 0.0625F);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            super.doRender(e, x, y, z, yaw, pt);
        }
        @Override protected ResourceLocation getEntityTexture(ForlornProjectiles.DarkArrow e) { return tex("dark_arrow"); }
    }

    /** DesolateDaggerRenderer: a red, translucent spectral dagger item bobbing around its victim. */
    static class Dagger extends Render<ForlornProjectiles.DesolateDagger> {
        private static final ItemStack STACK = new ItemStack(ForlornItems.DESOLATE_DAGGER);
        Dagger(RenderManager rm) { super(rm); }
        @Override public void doRender(ForlornProjectiles.DesolateDagger e, double x, double y, double z, float yaw, float pt) {
            float age = e.ticksExisted + pt;
            double stab = Math.max(e.getStab(pt), Math.sin(age * 0.1F) * 0.2F);
            float alpha = (float) Math.min(0.6F + stab, Math.min(1F, age < 3 ? 0 : (age - 3) / 6F));
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 0.3, z);
            GlStateManager.rotate(-(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt) - 90F, 0, 1, 0);
            GlStateManager.rotate(-((e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt) + 5F * MathHelper.sin(age * 0.2F)), 0, 0, 1);
            GlStateManager.rotate(-45F, 0, 0, 1);
            GlStateManager.translate(stab, stab + Math.cos(age * 0.1F) * 0.2F, 0);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.color(1F, 0.35F, 0.35F, alpha);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            RenderHelper.enableStandardItemLighting();
            Minecraft.getMinecraft().getRenderItem().renderItem(STACK, ItemCameraTransforms.TransformType.FIXED);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
        @Nullable @Override protected ResourceLocation getEntityTexture(ForlornProjectiles.DesolateDagger e) { return null; }
    }

    /** Renders nothing (beholder eye camera, dark cloud is all particles). */
    static class Nothing<T extends Entity> extends Render<T> {
        Nothing(RenderManager rm) { super(rm); }
        @Override public void doRender(T e, double x, double y, double z, float yaw, float pt) {}
        @Nullable @Override protected ResourceLocation getEntityTexture(T e) { return null; }
    }

    /** BeholderBlockRenderer: the stalked eye follows its viewer; eye glow pass; eye hidden when looking out of it. */
    static class Beholder extends TileEntitySpecialRenderer<BeholderTile> {
        private final BeholderModel model = new BeholderModel();
        @Override public void render(BeholderTile t, double x, double y, double z, float pt, int destroy, float alpha) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 1.5, z + 0.5);
            GlStateManager.rotate(180F, 1, 0, 0);
            Entity cam = Minecraft.getMinecraft().getRenderViewEntity();
            model.hideEye(cam instanceof ForlornProjectiles.BeholderEye && cam.getPosition().equals(t.getPos()));
            model.setupAnim(null, t.eyeX(pt), t.eyeY(pt), t.age() + pt, 0, 0);
            bindTexture(tex("beholder"));
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            bindTexture(tex("beholder_eye"));
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            model.renderParts(0.0625F);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
        @Override public boolean isGlobalRenderer(BeholderTile te) { return true; }
    }

    static <T extends EntityLiving> Function<T, String> fixed(String s) { return e -> s; }
}
