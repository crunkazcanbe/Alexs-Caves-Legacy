package com.pride.alexscaves.biome.toxic.client;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.entity.*;
import com.pride.alexscaves.citadel.AdvancedEntityModel;
import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.client.render.ACMobRenderer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Toxic Caves entity renderers. Every emissive layer of the original (RenderType.eyes / getEyesAlphaEnabled) is an
 * additive, full-bright, depth-write-off pass here; the IRRADIATED post shader (green silhouette blurred into a halo)
 * is approximated by 2-3 enlarged additive untextured passes in pulsing green ("radiation halo").
 */
public final class ToxicRenderers {
    private ToxicRenderers() {}

    public static ResourceLocation tex(String p) { return ACMobRenderer.tex(p); }

    /** Full-bright overlay pass of the main model (eyes / glow textures). */
    public static class GlowLayer<T extends EntityLiving> implements LayerRenderer<T> {
        private final ACMobRenderer<T> parent;
        private final Function<T, ResourceLocation> texture;
        private final ToDoubleFunction<T> alpha;
        private final boolean additive;

        public GlowLayer(ACMobRenderer<T> parent, Function<T, ResourceLocation> texture, ToDoubleFunction<T> alpha, boolean additive) {
            this.parent = parent; this.texture = texture; this.alpha = alpha; this.additive = additive;
        }

        @Override
        public void doRenderLayer(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
            ResourceLocation t = texture.apply(e);
            float a = (float) alpha.applyAsDouble(e);
            if (t == null || a <= 0.003F) return;
            parent.bindTexture(t);
            beginGlow(additive, !e.isInvisible());
            GlStateManager.color(1F, 1F, 1F, a);
            parent.getMainModel().render(e, ls, lsa, age, yaw, pitch, scale);
            endGlow(e);
        }

        @Override public boolean shouldCombineTextures() { return false; }
    }

    public static void beginGlow(boolean additive, boolean depth) {
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, additive ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(!additive && depth);
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
    }

    public static void endGlow(Entity e) {
        Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
        int b = e.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, b % 65536, b / 65536F);
        GlStateManager.enableLighting();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** Fake bloom of the IRRADIATED post effect: the model re-drawn slightly larger, untextured, additive, pulsing green. */
    public static class RadiationHalo<T extends EntityLiving> implements LayerRenderer<T> {
        private final ACMobRenderer<T> parent;
        private final ToDoubleFunction<T> strength;
        private final int color;
        public RadiationHalo(ACMobRenderer<T> parent, ToDoubleFunction<T> strength, int color) { this.parent = parent; this.strength = strength; this.color = color; }
        @Override
        public void doRenderLayer(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
            float s = (float) strength.applyAsDouble(e);
            if (s <= 0.01F || e.isInvisible()) return;
            float pulse = (MathHelper.sin(age * 0.3F) + 1F) * 0.5F;
            beginGlow(true, false);
            GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            GlStateManager.disableCull();
            float r = (color >> 16 & 255) / 255F, g = (color >> 8 & 255) / 255F, b = (color & 255) / 255F;
            for (int i = 1; i <= 3; i++) {
                float k = 1F + i * 0.045F;
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, 1.5F * (1 - k), 0);
                GlStateManager.scale(k, k, k);
                GlStateManager.color(r, g * (0.85F + pulse * 0.15F), b, s * (0.16F - i * 0.035F));
                parent.getMainModel().render(e, ls, lsa, age, yaw, pitch, scale);
                GlStateManager.popMatrix();
            }
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            endGlow(e);
        }
        @Override public boolean shouldCombineTextures() { return false; }
    }

    // ------------------------------------------------------------------ simple mobs
    public static ACMobRenderer<RadgillEntity> radgill(RenderManager rm) {
        ACMobRenderer<RadgillEntity> r = new ACMobRenderer<>(rm, new RadgillModel(), 0.35F, e -> "radgill");
        r.addLayer(new GlowLayer<>(r, e -> tex("radgill_eyes"), e -> 1, true));
        return r;
    }

    public static ACMobRenderer<GammaroachEntity> gammaroach(RenderManager rm) {
        ACMobRenderer<GammaroachEntity> r = new ACMobRenderer<GammaroachEntity>(rm, new GammaroachModel(), 0.5F, e -> "gammaroach") {
            @Override protected float getDeathMaxRotation(GammaroachEntity e) { return 180F; }
        };
        r.addLayer(new GlowLayer<>(r, e -> tex("gammaroach_eyes"), e -> 1, true));
        return r;
    }

    public static ACMobRenderer<BrainiacEntity> brainiac(RenderManager rm) {
        ACMobRenderer<BrainiacEntity> r = new ACMobRenderer<>(rm, new BrainiacModel(), 0.6F, e -> "brainiac");
        r.addLayer(new LayerRenderer<BrainiacEntity>() {
            public void doRenderLayer(BrainiacEntity e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
                if (!e.hasBarrel()) return;
                boolean hand = (e.getAnimation() == BrainiacEntity.ANIMATION_THROW_BARREL || e.getAnimation() == BrainiacEntity.ANIMATION_DRINK_BARREL) && e.getAnimationTick() > 10;
                GlStateManager.pushMatrix();
                ((BrainiacModel) r.getMainModel()).translateToArmOrChest(hand);
                GlStateManager.translate(-0.5F, -0.7F, 1.01F);
                if (hand) { GlStateManager.translate(1.25F, 2.1F, -1.5F); GlStateManager.rotate(90, 0, 0, 1); }
                else GlStateManager.rotate(-90, 1, 0, 0);
                renderBlock(ToxicBlocks.WASTE_DRUM.getDefaultState(), 1F, 1F, 1F, e.getBrightness());
                GlStateManager.popMatrix();
            }
            public boolean shouldCombineTextures() { return false; }
        });
        r.addLayer(new GlowLayer<>(r, e -> tex("brainiac_glow"), e -> 1, true));
        return r;
    }

    public static ACMobRenderer<RaycatEntity> raycat(RenderManager rm) {
        ACMobRenderer<RaycatEntity> r = new ACMobRenderer<RaycatEntity>(rm, new RaycatModel(), 0.4F, e -> "raycat_body") {
            @Override
            public void doRender(RaycatEntity e, double x, double y, double z, float yaw, float pt) {
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.depthMask(false); // translucent body must not hide the dark markings inside it (original draws translucent last)
                super.doRender(e, x, y, z, yaw, pt);
                GlStateManager.depthMask(true);
                GlStateManager.disableBlend();
                float absorb = e.getAbsorbAmount(pt);
                Entity target = e.getAbsorbTarget();
                if (absorb > 0F && e.isEntityAlive() && target != null) {
                    Vec3d from = interp(e, pt).addVector(0, e.height * 0.5, 0);
                    Vec3d to = interp(target, pt).addVector(0, target.height * 0.5, 0);
                    Vec3d d = to.subtract(from);
                    shineCone(x, y + e.height * 0.5, z, d.scale(absorb), absorb * 0.8F, 0x00FF00, 1F);
                }
            }
        };
        // RaycatRenderer.LayerGlow: the markings layer is a plain lit cutout (only the eyes glow), and the radiation
        // glow is a soft rim; the old full-bright layer + full-strength halo turned the cat into a green blob
        r.addLayer(new net.minecraft.client.renderer.entity.layers.LayerRenderer<RaycatEntity>() {
            public void doRenderLayer(RaycatEntity e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
                r.bindTexture(tex("raycat"));
                r.getMainModel().render(e, ls, lsa, age, yaw, pitch, scale);
            }
            public boolean shouldCombineTextures() { return true; }
        });
        r.addLayer(new GlowLayer<>(r, e -> tex("raycat_eyes"), e -> 1, true));
        r.addLayer(new RadiationHalo<>(r, e -> 0.4, 0x26FF00));
        return r;
    }

    public static ACMobRenderer<NucleeperEntity> nucleeper(RenderManager rm) {
        ACMobRenderer<NucleeperEntity> r = new ACMobRenderer<NucleeperEntity>(rm, new NucleeperModel(0F), 0.8F, e -> "nucleeper/nucleeper") {
            @Override
            public void doRender(NucleeperEntity e, double x, double y, double z, float yaw, float pt) {
                super.doRender(e, x, y, z, yaw, pt);
                float close = e.getCloseProgress(pt);
                if (close > 0F && e.isEntityAlive() && !e.isExploding()) {
                    float sq = MathHelper.sqrt(close);
                    float len = sq * 3, width = (1F - sq) * 1.25F;
                    double ang = Math.toRadians(e.getSirenAngle(pt));
                    double hy = y + 3.4F;
                    Vec3d dir = new Vec3d(Math.cos(ang), 0, Math.sin(ang)).scale(len);
                    shineCone(x, hy, z, dir, width, 0x00FF00, 0.9F);
                    shineCone(x, hy, z, dir.scale(-1), width, 0x00FF00, 0.9F);
                }
            }
        };
        r.addLayer(new GlowLayer<>(r, e -> tex("nucleeper/nucleeper_glow"), e -> (1F + Math.sin((e.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks()) * 0.3F)) * 0.25F + 0.5F, true));
        r.addLayer(new GlowLayer<>(r, e -> tex("nucleeper/nucleeper_glass"), e -> 1, false));
        r.addLayer(new GlowLayer<>(r, e -> {
            int div = e.isCharged() ? e.ticksExisted / 2 % 6 : e.ticksExisted / 5 % 6;
            return tex("nucleeper/nucleeper_buttons_" + (div < 2 ? 0 : div < 4 ? 1 : 2));
        }, e -> 1, true));
        r.addLayer(new GlowLayer<>(r, e -> tex("nucleeper/nucleeper_explode"), e -> e.getExplodeProgress(Minecraft.getMinecraft().getRenderPartialTicks()), true));
        r.addLayer(new LayerRenderer<NucleeperEntity>() { // charged energy swirl (creeper-style)
            final NucleeperModel swirl = new NucleeperModel(1F);
            public void doRenderLayer(NucleeperEntity e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
                if (!e.isCharged()) return;
                r.bindTexture(tex("nucleeper/nucleeper_charged"));
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.loadIdentity();
                float f = age * 0.01F;
                GlStateManager.translate(f, f, 0F);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                beginGlow(true, false);
                GlStateManager.color(0.5F, 0.5F, 0.5F, 1F);
                swirl.setModelAttributes(r.getMainModel());
                swirl.render(e, ls, lsa, age, yaw, pitch, scale);
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.loadIdentity();
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                endGlow(e);
            }
            public boolean shouldCombineTextures() { return false; }
        });
        return r;
    }

    // ------------------------------------------------------------------ tremorzilla
    public static ACMobRenderer<TremorzillaEntity> tremorzilla(RenderManager rm) {
        ACMobRenderer<TremorzillaEntity> r = new ACMobRenderer<TremorzillaEntity>(rm, new TremorzillaModel(), 4.0F,
                e -> "tremorzilla/tremorzilla" + skin(e)) {
            @Override
            public void doRender(TremorzillaEntity e, double x, double y, double z, float yaw, float pt) {
                shadowSize = 4F * e.getScale();
                super.doRender(e, x, y, z, yaw, pt);
                renderBeam(e, x, y, z, pt);
            }
            @Override protected void preRenderCallback(TremorzillaEntity e, float pt) {
                float s = e.getScale();
                if (s != 1F) GlStateManager.scale(s, s, s);
            }
        };
        r.addLayer(new GlowLayer<>(r, e -> tex("tremorzilla/tremorzilla" + skin(e) + (e.isPowered() ? "_glow_powered" : "_glow")),
                e -> Math.sin((e.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks()) * 0.2F) * 0.15F + 0.5F, true));
        // the lit spike rows: the model hides rows that are not charged yet, so this pass shows them filling up one by one
        r.addLayer(new LayerRenderer<TremorzillaEntity>() {
            public void doRenderLayer(TremorzillaEntity e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
                float spikes = e.getClientSpikeDownAmount(pt);
                if (spikes <= 0F) return;
                TremorzillaModel m = (TremorzillaModel) r.getMainModel();
                m.showSpikesBasedOnProgress(spikes, 0.0F);
                r.bindTexture(tex("tremorzilla/tremorzilla" + skin(e) + "_glow_powered"));
                beginGlow(true, false);
                GlStateManager.color(1F, 1F, 1F, 1F);
                m.renderParts(scale);
                GlStateManager.color(1F, 1F, 1F, 0.5F);
                m.renderParts(scale);
                endGlow(e);
                m.showAllSpikes();
            }
            public boolean shouldCombineTextures() { return false; }
        });
        r.addLayer(new RadiationHalo<>(r, e -> e.getBeamProgress(Minecraft.getMinecraft().getRenderPartialTicks()), skinColor(0)));
        return r;
    }

    static String skin(TremorzillaEntity e) { return e.getAltSkin() == 2 ? "_tectonic" : e.getAltSkin() == 1 ? "_retro" : ""; }
    static int skinColor(int skin) { return skin == 1 ? 0xFF2E2E : skin == 2 ? 0xFF8A00 : 0x26FF00; }

    private static void renderBeam(TremorzillaEntity e, double x, double y, double z, float pt) {
        float progress = e.getBeamProgress(pt);
        Vec3d end = e.getClientBeamEndPosition(pt);
        if (progress <= 0F || end == null || !e.isEntityAlive()) return;
        float bodyYaw = e.prevRenderYawOffset + (e.renderYawOffset - e.prevRenderYawOffset) * pt;
        Vec3d mouth = new Vec3d(0, 7.8F * e.getScale(), 3.6F * e.getScale()).rotateYaw(-bodyYaw * 0.017453292F);
        Vec3d base = interp(e, pt);
        Vec3d ray = end.subtract(base.add(mouth));
        float age = e.ticksExisted + pt;
        float shake = 0.075F;
        double sx = x + mouth.x + Math.sin(age * 4F) * shake, sy = y + mouth.y + Math.sin(age * 4F + 1.2F) * shake, sz = z + mouth.z + Math.sin(age * 4F + 2.4F) * shake;
        String sk = e.getAltSkin() == 2 ? "tectonic_" : e.getAltSkin() == 1 ? "retro_" : "";
        float width = progress * 1.5F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(sx, sy, sz);
        orientZ(ray);
        float len = (float) ray.lengthVector();
        beginGlow(true, false);
        GlStateManager.disableCull();
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex("tremorzilla/tremorzilla_" + sk + "beam_inner"));
        tube(4, width, len, age * -0.25F * 0.5F, len * 0.5F, 1F, 1F);
        tube(4, width, len, age * -0.25F * 0.5F, len * 0.5F, 0.5F, 0.5F);                 // the "irradiated" second pass
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex("tremorzilla/tremorzilla_" + sk + "beam_outer"));
        tube(8, width + 0.25F, len, age * -0.25F, len * 0.15F, 1F, 0F);
        // glow halo around the beam (IRRADIATED shader bloom)
        GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        int c = skinColor(e.getAltSkin());
        GlStateManager.color((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, 1F);
        tubeColor(8, width * 2.2F, len, 0.18F * progress, 0F, c);
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        // end burst
        GlStateManager.translate(0, 0, len - 1.5F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex("tremorzilla/tremorzilla_" + sk + "beam_end_" + (e.ticksExisted / 2 % 3)));
        for (int i = 0; i < 3; i++) {
            GlStateManager.rotate(60, 0, 0, 1);
            quadXZ(width * 2.5F);
            GlStateManager.rotate(90, 1, 0, 0);
            quadXZ(width * 2.5F);
            GlStateManager.rotate(-90, 1, 0, 0);
        }
        GlStateManager.enableCull();
        endGlow(e);
        GlStateManager.popMatrix();
    }

    public static Vec3d interp(Entity e, float pt) {
        return new Vec3d(e.prevPosX + (e.posX - e.prevPosX) * pt, e.prevPosY + (e.posY - e.prevPosY) * pt, e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
    }

    /** Rotates the GL matrix so +Z points along v. */
    public static void orientZ(Vec3d v) {
        Vec3d n = v.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(n.x, n.z));
        float pitch = (float) Math.toDegrees(Math.asin(MathHelper.clamp(-n.y, -1, 1)));
        GlStateManager.rotate(yaw, 0, 1, 0);
        GlStateManager.rotate(pitch, 1, 0, 0);
    }

    /** Tapered textured tube along +Z (TremorzillaRenderer.renderBeam vertex scheme). */
    public static void tube(int sides, float width, float len, float v, float vLen, float startA, float endA) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        float px = -width, py = 0, pu = 0;
        for (int j = 0; j <= sides; j++) {
            float a = (float) Math.PI + j * (float) Math.PI * 2F / sides;
            float cx = MathHelper.cos(a) * width, cy = MathHelper.sin(a) * width, cu = j + 1;
            b.pos(px * 0.55F, py * 0.55F, 0).tex(pu, v).color(1F, 1F, 1F, startA).endVertex();
            b.pos(px, py, len).tex(pu, v + vLen).color(1F, 1F, 1F, endA).endVertex();
            b.pos(cx, cy, len).tex(cu, v + vLen).color(1F, 1F, 1F, endA).endVertex();
            b.pos(cx * 0.55F, cy * 0.55F, 0).tex(cu, v).color(1F, 1F, 1F, startA).endVertex();
            px = cx; py = cy; pu = cu;
        }
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
    }

    private static void tubeColor(int sides, float width, float len, float a0, float a1, int c) {
        float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, bl = (c & 255) / 255F;
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        float px = -width, py = 0;
        for (int j = 0; j <= sides; j++) {
            float a = (float) Math.PI + j * (float) Math.PI * 2F / sides;
            float cx = MathHelper.cos(a) * width, cy = MathHelper.sin(a) * width;
            b.pos(px * 0.4F, py * 0.4F, 0).color(r, g, bl, a0).endVertex();
            b.pos(px, py, len).color(r, g, bl, a0 * 0.6F + a1).endVertex();
            b.pos(cx, cy, len).color(r, g, bl, a0 * 0.6F + a1).endVertex();
            b.pos(cx * 0.4F, cy * 0.4F, 0).color(r, g, bl, a0).endVertex();
            px = cx; py = cy;
        }
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
    }

    private static void quadXZ(float s) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(-s, -s, 0).tex(0, 1).endVertex();
        b.pos(-s, s, 0).tex(0, 0).endVertex();
        b.pos(s, s, 0).tex(1, 0).endVertex();
        b.pos(s, -s, 0).tex(1, 1).endVertex();
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
    }

    /** Nucleeper siren / raycat absorb light: two crossed additive triangles fading from the origin (getNucleeperLights). */
    public static void shineCone(double x, double y, double z, Vec3d dir, float width, int color, float alpha) {
        float len = (float) dir.lengthVector();
        if (len < 0.01F) return;
        float r = (color >> 16 & 255) / 255F, g = (color >> 8 & 255) / 255F, b = (color & 255) / 255F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        orientZ(dir);
        GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder buf = t.getBuffer();
        float h = 0.8660254F * width;
        for (int i = 0; i < 2; i++) {
            buf.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            buf.pos(0, 0, 0).color(r, g, b, alpha).endVertex();
            buf.pos(-h, 0, len).color(r, g, b, 0F).endVertex();
            buf.pos(h, 0, len).color(r, g, b, 0F).endVertex();
            t.draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
            GlStateManager.rotate(90, 0, 0, 1);
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    /** Draws a block model at the current matrix (0..1 cube) tinted r,g,b. */
    public static void renderBlock(IBlockState s, float r, float g, float b, float brightness) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.color(r, g, b, 1F);
        mc.getBlockRendererDispatcher().renderBlockBrightness(s, brightness);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    // ------------------------------------------------------------------ non-living
    public static class NuclearBombRenderer extends Render<NuclearBombEntity> {
        public NuclearBombRenderer(RenderManager rm) { super(rm); shadowSize = 0.5F; }
        @Override
        public void doRender(NuclearBombEntity e, double x, double y, double z, float yaw, float pt) {
            float p = (e.getTime() + pt) / NuclearBombEntity.MAX_TIME;
            float expand = 1F + (float) Math.sin(p * p * Math.PI) * 0.5F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate((float) (Math.cos(e.ticksExisted * 3.25D) * 1.2F * p * Math.PI), 0, 1, 0);
            GlStateManager.scale(1F + p * 0.03F, 1, 1F + p * 0.03F);
            GlStateManager.scale(expand, expand - p * 0.3F, expand);
            GlStateManager.translate(-0.5, 0, 0.5);
            GlStateManager.rotate(-90, 0, 1, 0);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            renderBlock(ToxicBlocks.NUCLEAR_BOMB.getDefaultState(), 1F - p * 0.5F, Math.min(1F, 1F + p), 1F - p, 1F);
            if (e.ticksExisted / 5 % 2 == 0) { // TNT-style white flash
                GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D); GlStateManager.disableLighting(); GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.DST_ALPHA);
                GlStateManager.color(1F, 1F, 1F, (1F - (e.ticksExisted % 5 + pt) / 5F) * 0.8F);
                GlStateManager.doPolygonOffset(-3F, -3F); GlStateManager.enablePolygonOffset();
                Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(ToxicBlocks.NUCLEAR_BOMB.getDefaultState(), 1F);
                GlStateManager.doPolygonOffset(0F, 0F); GlStateManager.disablePolygonOffset();
                GlStateManager.color(1F, 1F, 1F, 1F); GlStateManager.disableBlend(); GlStateManager.enableLighting(); GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            }
            GlStateManager.popMatrix();
            super.doRender(e, x, y, z, yaw, pt);
        }
        @Nullable @Override protected ResourceLocation getEntityTexture(NuclearBombEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
    }

    public static class WasteDrumRenderer extends Render<ThrownWasteDrumEntity> {
        public WasteDrumRenderer(RenderManager rm) { super(rm); shadowSize = 0.5F; }
        @Override
        public void doRender(ThrownWasteDrumEntity e, double x, double y, double z, float yaw, float pt) {
            float p = (e.getOnGroundFor() + pt) / ThrownWasteDrumEntity.MAX_TIME;
            if (p > 1F) return;
            float expand = 1F + (float) Math.sin(p * p * Math.PI) * 0.5F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.scale(1F, 1 - p * 0.03F, 1F);
            GlStateManager.scale(expand, expand - p * 0.3F, expand);
            GlStateManager.translate(0, 0.5, 0);
            if (e.onGround) GlStateManager.rotate(90, 1, 0, 0);
            else { GlStateManager.rotate(-(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt) + 90F, 0, 1, 0); GlStateManager.rotate((e.ticksExisted + pt) * 25, 0, 0, 1); }
            GlStateManager.translate(-0.5, -0.5, 0.5);
            renderBlock(ToxicBlocks.WASTE_DRUM.getDefaultState(), 1F - p * 0.5F, Math.min(1F, 1F + p), 1F - p, e.getBrightness());
            GlStateManager.popMatrix();
        }
        @Nullable @Override protected ResourceLocation getEntityTexture(ThrownWasteDrumEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
    }

    public static class Nothing<T extends Entity> extends Render<T> {
        public Nothing(RenderManager rm) { super(rm); }
        @Override public void doRender(T e, double x, double y, double z, float yaw, float pt) {}
        @Override public boolean shouldRender(T e, net.minecraft.client.renderer.culling.ICamera c, double x, double y, double z) { return false; }
        @Nullable @Override protected ResourceLocation getEntityTexture(T e) { return null; }
    }

}
