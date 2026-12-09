package com.pride.alexscaves.biome.toxic.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.ToxicConfig;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import com.pride.alexscaves.client.model.MushroomCloudModel;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The nuclear explosion's client show (MushroomCloudParticle + ClientProxy flash / sky / shake / sounds):
 * blinding white flash (bomb_flash overlay), the MushroomCloudModel drawn huge in three passes (translucent base,
 * additive full-bright copy = getEyesAlphaEnabled, additive glow texture fading = the glow pass), a hot fireball halo,
 * an expanding ground shockwave ring, smoke + fireball particles, darkened sky, heavy camera shake, and the
 * ringing / blast / rumble sounds heard at any distance. A dim orange-green afterglow lingers over the crater.
 */
public final class NukeFx {
    private NukeFx() {}

    private static final ResourceLocation TEXTURE = new ResourceLocation(AlexsCaves.MODID, "textures/particle/mushroom_cloud.png");
    private static final ResourceLocation TEXTURE_GLOW = new ResourceLocation(AlexsCaves.MODID, "textures/particle/mushroom_cloud_glow.png");
    static final ResourceLocation FLASH = new ResourceLocation(AlexsCaves.MODID, "textures/misc/bomb_flash.png");
    private static final MushroomCloudModel MODEL = new MushroomCloudModel();
    private static final int BALL_FOR = 10, FADE_SPEED = 10;
    private static final List<Cloud> CLOUDS = new ArrayList<>();
    static int flashFor, skyDarkFor;
    static float flash, prevFlash;
    private static final Random RAND = new Random();

    static final class Cloud {
        final double x, y, z;
        final float size, scale;
        final int lifetime;
        int age;
        boolean ringing, explosion, rumble;
        Cloud(double x, double y, double z, float size) {
            this.x = x; this.y = y; this.z = z; this.size = size;
            this.scale = size + 0.2F;
            this.lifetime = (int) Math.ceil(133.33F * size);
        }
    }

    public static void start(double[] d) { CLOUDS.add(new Cloud(d[0], d[1], d[2], (float) Math.max(0.5, d[3]))); }

    public static boolean active() { return !CLOUDS.isEmpty() || flash > 0 || skyDarkFor > 0; }
    public static float skyDark() { return MathHelper.clamp(skyDarkFor / 20F, 0F, 1F); }

    public static void tick(Minecraft mc) {
        prevFlash = flash;
        if (flashFor > 0) { flash = Math.min(flash + 0.4F, 1F); flashFor--; }
        else if (flash > 0) flash = Math.max(flash - 0.05F, 0F);
        if (skyDarkFor > 0) skyDarkFor--;
        if (mc.world == null || CLOUDS.isEmpty()) { CLOUDS.clear(); ToxicParticle.livePuffs = 0; if (mc.world == null) return; }
        Iterator<Cloud> it = CLOUDS.iterator();
        while (it.hasNext()) {
            Cloud c = it.next();
            if (++c.age >= c.lifetime + 400) { it.remove(); continue; }
            if (c.age >= c.lifetime) { if (c.age < c.lifetime + 200 && RAND.nextInt(2) == 0) mushroom(mc, c); continue; } // the cloud lingers, cooling, after the blast
            skyDarkFor = 70;
            boolean large = c.scale > 2F;
            if (c.age > BALL_FOR / 2 + 5 && !c.explosion) { c.explosion = true; play(mc, ACSounds.get(large ? "large_nuclear_explosion" : "nuclear_explosion"), c, c.lifetime - 20, false); }
            if (c.age < BALL_FOR) {
                if (!c.ringing && ToxicConfig.nuclearBombFlash) { c.ringing = true; play(mc, ACSounds.get("nuclear_explosion_ringing"), c, 100, false); }
                flashFor = 16;
            } else if (c.age < c.lifetime - FADE_SPEED) {
                float life = (float) Math.log(1 + (c.age - BALL_FOR) / (float) (c.lifetime - BALL_FOR)) * 2F;
                float spread = (12 * life + 4F) * c.scale;
                for (int i = 0; i < (1 + RAND.nextInt(2)) * c.scale; i++) {
                    double fx = c.x + (RAND.nextFloat() - 0.5F) * c.scale * 1.4F, fy = c.y + (RAND.nextFloat() - 0.5F) * c.scale * 1.4F, fz = c.z + (RAND.nextFloat() - 0.5F) * c.scale * 1.4F;
                    add(mc, ToxicParticleKinds.CLOUD_SMOKE, fx, fy, fz, (RAND.nextFloat() - 0.5F) * 2.34F, (RAND.nextFloat() - 0.5F) * 2.34F + 0.6F, (RAND.nextFloat() - 0.5F) * 2.34F);
                }
                for (int j = 0; j < c.scale * c.scale; j++) {
                    add(mc, ToxicParticleKinds.CLOUD_EXPLOSION, c.x + (RAND.nextFloat() - 0.5F) * spread, c.y + (-0.6F + RAND.nextFloat() * 0.5F) * spread * 0.1F, c.z + (RAND.nextFloat() - 0.5F) * spread, 0, 0, 0);
                }
                if (c.age > BALL_FOR) mushroom(mc, c);
                if (c.age > BALL_FOR && !c.rumble) { c.rumble = true; play(mc, ACSounds.get("nuclear_explosion_rumble"), c, c.lifetime + 100, true); }
            }
        }
    }

    /**
     * The billowing stem + cap: big soft smoke puffs (hot orange at first, cooling to grey-brown) along a rising
     * stem and rolling in a torus around its top, with radioactive ash falling out of the cap later. The model's
     * spinning fire rings stay on top of this, as in the original.
     */
    private static void mushroom(Minecraft mc, Cloud c) {
        float s = c.scale;
        float rise = Math.min(1F, (c.age - BALL_FOR) / (c.lifetime * 0.45F));
        float p = 1F - (1F - rise) * (1F - rise);
        float height = 34F * s, top = height * p;
        float heat = Math.max(0.05F, 0.95F - 0.75F * rise - Math.max(0, c.age - c.lifetime) / 200F);
        if (ToxicParticle.livePuffs > 380) return; // overdraw budget: big translucent quads are fill-rate heavy (900 dipped size-3 blasts to ~10 FPS)
        int stem = Math.min(5, Math.round(2.5F * s)), cap = Math.min(9, Math.round(4.5F * s));
        for (int i = 0; i < stem; i++) { // stem: a narrow column that widens toward the cap
            float f = RAND.nextFloat();
            double y = c.y + f * top;
            double r = (1.2F + RAND.nextFloat() * 1.3F) * s * (0.7F + 0.5F * f);
            double ang = RAND.nextFloat() * Math.PI * 2;
            add(mc, ToxicParticleKinds.CLOUD_PUFF, c.x + Math.cos(ang) * r, y, c.z + Math.sin(ang) * r, 0.05F * s * (1F - rise) + 0.01F, (2.5F + RAND.nextFloat() * 1.5F) * s, heat * (1.1F - 0.4F * f));
        }
        float bigR = (5F + 9F * p) * s, small = (2.5F + 3F * p) * s;
        for (int i = 0; i < cap; i++) { // cap: rolling torus + dome around the stem top
            double th = RAND.nextFloat() * Math.PI * 2, ph = RAND.nextFloat() * Math.PI * 2;
            double ring = RAND.nextInt(5) == 0 ? RAND.nextFloat() * bigR * 0.6 : bigR + Math.cos(ph) * small;
            double y = c.y + top + Math.sin(ph) * small * 0.8 + (ring < bigR * 0.6 ? small * 0.9 : 0);
            add(mc, ToxicParticleKinds.CLOUD_PUFF, c.x + Math.cos(th) * ring, y, c.z + Math.sin(th) * ring, 0.04F * s * (1F - rise) + 0.008F, (3.5F + RAND.nextFloat() * 2.5F) * s, heat);
        }
        if (rise > 0.5F && RAND.nextInt(2) == 0) { // radioactive ash falling out of the cap
            for (int i = 0; i < Math.round(3 * s); i++) {
                double th = RAND.nextFloat() * Math.PI * 2, r = RAND.nextFloat() * bigR * 1.2;
                add(mc, ToxicParticleKinds.FALLOUT, c.x + Math.cos(th) * r, c.y + top - RAND.nextFloat() * small, c.z + Math.sin(th) * r, 0, 0, 0);
            }
        }
    }

    private static void add(Minecraft mc, int kind, double x, double y, double z, double a, double b, double c) {
        if (mc.effectRenderer != null) mc.effectRenderer.addEffect(new ToxicParticle(mc.world, kind, x, y, z, a, b, c));
    }

    /** Distance-independent sound that fades out at the end (NuclearExplosionSound). */
    private static void play(Minecraft mc, SoundEvent ev, Cloud c, int duration, boolean loop) {
        mc.getSoundHandler().playSound(new MovingSound(ev, SoundCategory.BLOCKS) {
            int t;
            {
                attenuationType = ISound.AttenuationType.NONE;
                repeat = loop; volume = 1F;
                xPosF = (float) c.x; yPosF = (float) c.y; zPosF = (float) c.z;
            }
            public void update() {
                t++;
                Entity v = mc.getRenderViewEntity();
                float dist = v == null ? 0 : (float) Math.sqrt(v.getDistanceSq(c.x, c.y, c.z));
                float fade = t > duration - 40 ? Math.max(0F, (duration - t) / 40F) : 1F;
                volume = MathHelper.clamp(1F - dist / 1500F, 0.15F, 1F) * fade * (loop ? 0.8F : 1F);
                if (t >= duration) donePlaying = true;
            }
        });
    }

    public static float shake(float pt) {
        float s = 0;
        Entity v = Minecraft.getMinecraft().getRenderViewEntity();
        if (v == null) return 0;
        for (Cloud c : CLOUDS) {
            if (c.age > c.lifetime) continue;
            double dist = Math.sqrt(v.getDistanceSq(c.x, c.y, c.z));
            float near = (float) MathHelper.clamp(1 - dist / (400 * c.scale), 0.2, 1);
            float t = c.age + pt;
            float env = t < 60 ? 1F : Math.max(0F, 1F - (t - 60) / 120F);
            s = Math.max(s, 1.5F * near * env);
        }
        return s;
    }

    public static void render(float pt) {
        if (CLOUDS.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null) return;
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
        boolean fogWas = GL11.glIsEnabled(GL11.GL_FOG); // RenderWorldLast: leave fog as found, a stray enable fogs the whole HUD brown
        mc.entityRenderer.disableLightmap();
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.disableFog();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.003F);
        for (Cloud c : CLOUDS) {
            float t = c.age + pt;
            double x = c.x - cx, y = c.y - cy, z = c.z - cz;
            if (c.age >= c.lifetime) { afterglow(x, y, z, c, t); continue; }
            float life = (float) Math.log(1 + Math.max(0, t - BALL_FOR) / (c.lifetime - BALL_FOR)) * 2F;
            float glowLife = life < 1F ? 1F - life : 0;
            int left = c.lifetime - c.age;
            float alpha = left <= FADE_SPEED ? left / (float) FADE_SPEED : 1F;
            shockwave(x, y, z, c, t);
            fireballHalo(x, y, z, c, t, alpha);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y - 0.5F, z);
            GlStateManager.scale(-c.scale, -c.scale, c.scale);
            MODEL.hideFireball(c.age >= BALL_FOR);
            MODEL.animateParticle(c.age, ACMath.smin(life, 1.0F, 0.5F), pt);
            // pass 1: translucent base lit by the cloud's own fire
            mc.getTextureManager().bindTexture(TEXTURE);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(true);
            GlStateManager.color(0.92F, 0.88F, 0.85F, alpha);
            MODEL.renderParts(0.0625F);
            // pass 2: additive full-bright copy (getEyesAlphaEnabled)
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            GlStateManager.color(1F, 1F, 1F, alpha * 0.55F);
            MODEL.renderParts(0.0625F);
            // pass 3: the glow texture, fading as the cloud cools
            if (glowLife > 0) {
                mc.getTextureManager().bindTexture(TEXTURE_GLOW);
                GlStateManager.color(1F, 1F, 1F, glowLife * alpha);
                MODEL.renderParts(0.0625F);
                GlStateManager.color(1F, 0.8F, 0.5F, glowLife * alpha * 0.5F);
                GlStateManager.pushMatrix();
                GlStateManager.scale(1.04F, 1.02F, 1.04F);
                MODEL.renderParts(0.0625F);
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
        }
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.color(1F, 1F, 1F, 1F);
        if (fogWas) GlStateManager.enableFog();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    /** Expanding ground ring of light and dust (the blast front). */
    private static void shockwave(double x, double y, double z, Cloud c, float t) {
        float dur = 50F * c.scale;
        if (t > dur) return;
        float p = t / dur;
        float radius = 4F + p * 70F * c.scale;
        float width = 3F + p * 8F * c.scale;
        float a = (1F - p) * (1F - p);
        GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder b = tes.getBuffer();
        for (int layer = 0; layer < 3; layer++) {
            float yo = layer * 1.2F - 1F;
            float r0 = radius - width * (1 + layer * 0.3F), r1 = radius + width * 0.4F;
            b.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i <= 48; i++) {
                double ang = i * Math.PI * 2 / 48;
                float cs = (float) Math.cos(ang), sn = (float) Math.sin(ang);
                b.pos(x + cs * Math.max(0, r0), y + yo, z + sn * Math.max(0, r0)).color(1F, 0.85F, 0.6F, 0F).endVertex();
                b.pos(x + cs * r1, y + yo + width * 0.15F, z + sn * r1).color(1F, 0.95F, 0.85F, a * (0.55F - layer * 0.15F)).endVertex();
            }
            tes.draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
    }

    /** Camera-facing additive halo around the fireball: bright white-yellow at first, cooling to orange. */
    private static void fireballHalo(double x, double y, double z, Cloud c, float t, float alpha) {
        float heat = Math.max(0F, 1F - t / (c.lifetime * 0.6F));
        if (heat <= 0) return;
        float size = (10F + Math.min(t, 40F) * 0.6F) * c.scale;
        float cy = (float) y + Math.min(t * 0.25F, 22F) * c.scale;
        billboardGlow(x, cy, z, size, 1F, 0.85F + heat * 0.15F, 0.45F + heat * 0.5F, heat * 0.55F * alpha);
        billboardGlow(x, cy, z, size * 2.2F, 1F, 0.55F, 0.2F, heat * 0.25F * alpha);
    }

    /** After the cloud is gone: a dim orange / radioactive green glow over the crater for 20 s. */
    private static void afterglow(double x, double y, double z, Cloud c, float t) {
        float p = (t - c.lifetime) / 400F;
        if (p >= 1) return;
        float a = (1F - p) * 0.35F;
        billboardGlow(x, y + 2, z, 18F * c.scale, 1F, 0.45F, 0.1F, a);
        billboardGlow(x, y + 1, z, 30F * c.scale, 0.45F, 1F, 0.1F, a * 0.5F);
    }

    static void billboardGlow(double x, double y, double z, float size, float r, float g, float b, float a) {
        Minecraft mc = Minecraft.getMinecraft();
        float yaw = mc.getRenderManager().playerViewY, pitch = mc.getRenderManager().playerViewX;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-yaw, 0, 1, 0);
        GlStateManager.rotate(pitch, 1, 0, 0);
        GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        buf.pos(0, 0, 0).color(r, g, b, a).endVertex();
        for (int i = 0; i <= 24; i++) {
            double ang = i * Math.PI * 2 / 24;
            buf.pos(Math.cos(ang) * size, Math.sin(ang) * size, 0).color(r, g, b, 0F).endVertex();
        }
        tes.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        GlStateManager.popMatrix();
    }

    public static float flash(float pt) { return prevFlash + (flash - prevFlash) * pt; }
}
