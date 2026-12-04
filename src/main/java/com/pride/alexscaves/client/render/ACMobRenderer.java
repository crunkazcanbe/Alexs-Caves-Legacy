package com.pride.alexscaves.client.render;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;

import java.util.function.Function;

/** Generic renderer for the ported Citadel models: texture picker, scale, babies at half size, optional glow layer. */
public class ACMobRenderer<T extends EntityLiving> extends RenderLiving<T> {
    private final Function<T, String> texture;
    private float scale = 1F;
    private Function<T, Float> sizeFn, alphaFn;
    private boolean noDeathFlip;

    public ACMobRenderer(RenderManager rm, ModelBase model, float shadow, Function<T, String> texture) {
        super(rm, model, shadow);
        this.texture = texture;
    }

    public static ResourceLocation tex(String name) { return new ResourceLocation(AlexsCaves.MODID, "textures/entity/" + name + ".png"); }

    public ACMobRenderer<T> scale(float s) { scale = s; return this; }
    /** Per-entity extra scale (elder vallumraptors are 1.1x). */
    public ACMobRenderer<T> size(Function<T, Float> f) { sizeFn = f; return this; }
    /** Per-entity translucency (vallumraptor camouflage). */
    public ACMobRenderer<T> alpha(Function<T, Float> f) { alphaFn = f; return this; }
    /** Bosses with their own death animation don't tip over like vanilla mobs. */
    public ACMobRenderer<T> noDeathFlip() { noDeathFlip = true; return this; }

    @Override
    protected void applyRotations(T e, float age, float yaw, float pt) {
        if (noDeathFlip && e.deathTime > 0) { GlStateManager.rotate(180F - yaw, 0, 1, 0); return; }
        super.applyRotations(e, age, yaw, pt);
    }

    @Override
    protected void renderModel(T e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float s) {
        float a = alphaFn == null ? 1F : alphaFn.apply(e);
        if (a >= 0.999F) { super.renderModel(e, limbSwing, limbSwingAmount, age, yaw, pitch, s); return; }
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(a > 0.5F);
        GlStateManager.color(1F, 1F, 1F, a);
        super.renderModel(e, limbSwing, limbSwingAmount, age, yaw, pitch, s);
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
    }

    /** Emissive overlay (the original's RenderType.eyes / ACRenderTypes.getEyesAlphaEnabled): additive, full bright, no lighting. */
    public ACMobRenderer<T> glow(Function<T, String> glowTex) { return glow(glowTex, (e, age) -> 1F); }

    /** Glow layer with an alpha that can pulse over age (teletor / magnetron layers fade in and out). Layers stack. */
    public ACMobRenderer<T> glow(Function<T, String> glowTex, java.util.function.BiFunction<T, Float, Float> alpha) {
        addLayer(new LayerRenderer<T>() {
            public void doRenderLayer(T e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float s) {
                String g = glowTex.apply(e);
                if (g == null) return;
                bindTexture(tex(g));
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.depthMask(!e.isInvisible());
                GlStateManager.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
                GlStateManager.disableLighting();
                int prev = e.getBrightnessForRender();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
                GlStateManager.color(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha.apply(e, age))));
                net.minecraft.client.Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
                getMainModel().render(e, limbSwing, limbSwingAmount, age, yaw, pitch, s);
                net.minecraft.client.Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prev % 65536, prev / 65536);
                GlStateManager.color(1F, 1F, 1F, 1F);
                GlStateManager.enableLighting();
                GlStateManager.depthMask(true);
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
            }
            public boolean shouldCombineTextures() { return false; }
        });
        return this;
    }

    @Override
    protected void preRenderCallback(T e, float pt) {
        boolean modelBaby = getMainModel() instanceof com.pride.alexscaves.citadel.AdvancedEntityModel && ((com.pride.alexscaves.citadel.AdvancedEntityModel<?>) getMainModel()).handlesBaby();
        float s = scale * (e.isChild() && !modelBaby ? 0.5F : 1F) * (sizeFn == null ? 1F : sizeFn.apply(e));
        if (s != 1F) GlStateManager.scale(s, s, s);
    }

    @Override
    protected ResourceLocation getEntityTexture(T e) { return tex(texture.apply(e)); }
}
