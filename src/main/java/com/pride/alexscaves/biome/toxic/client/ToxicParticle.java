package com.pride.alexscaves.biome.toxic.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * Toxic Caves particles. Smoke uses the vanilla particle sheet (layer 0, = the original's minecraft:generic_N),
 * sprite particles use the original textures stitched on the block atlas (layer 1), and glowing ones (protons,
 * beam lightning, explosion fireballs, raygun scorch) draw themselves additively and full-bright in layer 3, the
 * 1.12 stand-in for the original's eyes / translucent emissive particle render types.
 */
public class ToxicParticle extends Particle {
    public static final Map<String, TextureAtlasSprite> SPRITES = new HashMap<>();
    private static final ResourceLocation EXPLOSION = new ResourceLocation("textures/entity/explosion.png");
    private static final ResourceLocation PROTON_CORE = new ResourceLocation(AlexsCaves.MODID, "textures/particle/proton_core.png");
    private final int kind;
    private final double cx, cy, cz;
    private int orbitAxis, skin;
    private float startScale;
    private boolean additive;

    static final String[] STITCH = {"acid_bubble", "acid_bubble_pop_0", "acid_bubble_pop_1", "acid_bubble_pop_2", "acid_bubble_pop_3", "acid_bubble_pop_4", "acid_bubble_pop_5", "acid_bubble_pop_6", "acid_bubble_pop_7",
            "acid_drop", "acid_drop_land", "raygun_blast", "radgill_splash", "tremorzilla_proton"};

    public static void stitch(TextureMap map) {
        for (String s : STITCH) SPRITES.put(s, map.registerSprite(new ResourceLocation(AlexsCaves.MODID, "particle/" + s)));
        for (String skin : new String[]{"", "retro_", "tectonic_"}) for (int i = 0; i < 8; i++) {
            String n = "tremorzilla_" + skin + "lightning_" + i;
            SPRITES.put(n, map.registerSprite(new ResourceLocation(AlexsCaves.MODID, "particle/" + n)));
        }
    }

    private static final ResourceLocation NUKE_PUFF = new ResourceLocation(AlexsCaves.MODID, "textures/particle/nuke_puff.png");
    private float heat; private int puffIndex;
    /** Live CLOUD_PUFF count (client thread only). */
    public static int livePuffs;

    public ToxicParticle(World w, int kind, double x, double y, double z, double a, double b, double c) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        this.cx = a; this.cy = b; this.cz = c;
        motionX = motionY = motionZ = 0;
        canCollide = false;
        switch (kind) {
            case ToxicParticleKinds.ACID_DROP:
                particleMaxAge = 60; particleGravity = 0.06F; canCollide = true; particleScale = 0.6F;
                sprite("acid_drop");
                break;
            case ToxicParticleKinds.ACID_BUBBLE:
                motionX = a; motionY = b; motionZ = c;
                particleMaxAge = 18 + rand.nextInt(6); particleScale = 0.6F + rand.nextFloat() * 0.4F;
                sprite("acid_bubble");
                break;
            case ToxicParticleKinds.PROTON:
                particleMaxAge = 30 + rand.nextInt(20); orbitAxis = rand.nextInt(3); particleScale = 1F; additive = true;
                setRBGColorF(0.47F, 0.84F, 0.06F);
                break;
            case ToxicParticleKinds.ACID_SMOKE: case ToxicParticleKinds.WHITE_SMOKE: case ToxicParticleKinds.BLACK_SMOKE:
                motionX = a; motionY = b; motionZ = c;
                particleMaxAge = 40 + rand.nextInt(30); particleScale = 3F + rand.nextFloat() * 2F; particleAlpha = 0.85F;
                if (kind == ToxicParticleKinds.ACID_SMOKE) setRBGColorF(0.47F + rand.nextFloat() * 0.1F, 0.95F, 0.1F);
                else if (kind == ToxicParticleKinds.BLACK_SMOKE) setRBGColorF(0.1F, 0.1F, 0.1F);
                else setRBGColorF(0.9F, 0.9F, 0.9F);
                break;
            case ToxicParticleKinds.GAMMAROACH: case ToxicParticleKinds.HAZMAT_BREATHE:
                motionX = a; motionY = b; motionZ = c;
                particleMaxAge = 30 + rand.nextInt(20); particleScale = kind == ToxicParticleKinds.HAZMAT_BREATHE ? 1.2F : 2F;
                setRBGColorF(0.47F, 0.84F + rand.nextFloat() * 0.15F, 0.06F); particleAlpha = 0.8F;
                break;
            case ToxicParticleKinds.FALLOUT:
                motionX = (rand.nextFloat() - 0.5F) * 0.01; motionY = -0.01 - rand.nextFloat() * 0.02; motionZ = (rand.nextFloat() - 0.5F) * 0.01;
                particleMaxAge = 120 + rand.nextInt(80); particleScale = 0.4F + rand.nextFloat() * 0.4F;
                setRBGColorF(0.55F, 0.95F, 0.25F);
                break;
            case ToxicParticleKinds.RAYGUN_BLAST:
                particleMaxAge = 30; particleScale = 1F; additive = true;
                sprite("raygun_blast");
                break;
            case ToxicParticleKinds.CLOUD_SMOKE:
                motionX = a * 0.1; motionY = b * 0.1; motionZ = c * 0.1;
                particleMaxAge = 120 + rand.nextInt(100); particleScale = 12F + rand.nextFloat() * 10F;
                float g = 0.25F + rand.nextFloat() * 0.2F;
                setRBGColorF(g + 0.08F, g + 0.03F, g); particleAlpha = 0.9F;
                break;
            case ToxicParticleKinds.CLOUD_PUFF: // billowing mushroom-cloud puff: a = rise speed, b = size (blocks), c = heat 0..1
                motionX = (rand.nextFloat() - 0.5F) * 0.03; motionY = a; motionZ = (rand.nextFloat() - 0.5F) * 0.03;
                particleMaxAge = 70 + rand.nextInt(50); particleScale = (float) b * 10F; heat = (float) c;
                particleScale *= 1.35F; // soft round puff texture covers less of its quad than the vanilla smoke frame
                particleAlpha = 0F; puffIndex = rand.nextInt(4); particleAngle = rand.nextFloat() * 6.28F; livePuffs++;
                break;
            case ToxicParticleKinds.CLOUD_EXPLOSION:
                skin = (int) a;
                particleMaxAge = 16 + rand.nextInt(6); particleScale = 4F + rand.nextFloat() * 3F; additive = true;
                if (skin == 1) setRBGColorF(1F, 0.35F, 0.2F); else if (skin == 2) setRBGColorF(1F, 0.5F, 0.1F); else setRBGColorF(1F, 0.85F, 0.35F);
                break;
            case ToxicParticleKinds.TREMORZILLA_PROTON:
                skin = (int) b; particleMaxAge = 14; particleScale = 2F + rand.nextFloat(); additive = true;
                motionX = (rand.nextFloat() - 0.5) * 0.4; motionY = (rand.nextFloat() - 0.5) * 0.4; motionZ = (rand.nextFloat() - 0.5) * 0.4;
                sprite("tremorzilla_proton");
                if (skin == 1) setRBGColorF(1F, 0.3F, 0.3F); else if (skin == 2) setRBGColorF(1F, 0.55F, 0.1F);
                break;
            case ToxicParticleKinds.TREMORZILLA_LIGHTNING:
                skin = (int) b; particleMaxAge = 8; particleScale = 3F + rand.nextFloat() * 3F; additive = true;
                particleAngle = rand.nextFloat() * 6.28F;
                sprite("tremorzilla_" + (skin == 1 ? "retro_" : skin == 2 ? "tectonic_" : "") + "lightning_0");
                break;
            case ToxicParticleKinds.RADGILL_SPLASH:
                motionX = a; motionY = b; motionZ = c;
                particleMaxAge = 20; particleGravity = 0.6F; particleScale = 0.8F;
                sprite("radgill_splash");
                break;
            default:
                particleMaxAge = 20;
        }
        startScale = particleScale;
    }

    private void sprite(String n) { TextureAtlasSprite s = SPRITES.get(n); if (s != null) setParticleTexture(s); }

    @Override
    public int getFXLayer() {
        switch (kind) {
            case ToxicParticleKinds.ACID_SMOKE: case ToxicParticleKinds.WHITE_SMOKE: case ToxicParticleKinds.BLACK_SMOKE:
            case ToxicParticleKinds.GAMMAROACH: case ToxicParticleKinds.HAZMAT_BREATHE: case ToxicParticleKinds.FALLOUT: case ToxicParticleKinds.CLOUD_SMOKE:
                return 0;
            case ToxicParticleKinds.ACID_DROP: case ToxicParticleKinds.ACID_BUBBLE: case ToxicParticleKinds.RADGILL_SPLASH:
                return 1;
            default:
                return 3;
        }
    }

    @Override
    public int getBrightnessForRender(float pt) {
        if (kind == ToxicParticleKinds.CLOUD_PUFF) { float h = heat * (1F - particleAge / (float) particleMaxAge); return h > 0.25F ? 0xF000F0 : Math.max(super.getBrightnessForRender(pt), 0x700070); }
        if (kind == ToxicParticleKinds.BLACK_SMOKE || kind == ToxicParticleKinds.WHITE_SMOKE || kind == ToxicParticleKinds.CLOUD_SMOKE) return super.getBrightnessForRender(pt);
        return 0xF000F0;
    }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) { if (kind == ToxicParticleKinds.CLOUD_PUFF) livePuffs--; setExpired(); return; }
        float life = particleAge / (float) particleMaxAge;
        switch (kind) {
            case ToxicParticleKinds.ACID_DROP:
                motionY -= 0.04 * particleGravity * 10;
                move(motionX, motionY, motionZ);
                if (onGround) { sprite("acid_drop_land"); motionY = 0; if (particleMaxAge - particleAge > 8) particleMaxAge = particleAge + 8; }
                break;
            case ToxicParticleKinds.ACID_BUBBLE:
                move(motionX, motionY, motionZ);
                motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
                int left = particleMaxAge - particleAge;
                if (left <= 8) sprite("acid_bubble_pop_" + (7 - Math.max(0, left - 1)));
                break;
            case ToxicParticleKinds.PROTON: {
                double ang = particleAge * 4 * 0.0174533 * 8 + orbitAxis;
                double r = 0.9 * (1F - life * 0.5F);
                double ox = 0, oy = 0, oz = 0;
                if (orbitAxis == 0) { ox = Math.cos(ang) * r; oy = Math.sin(ang) * r; }
                else if (orbitAxis == 1) { oy = Math.cos(ang) * r; oz = Math.sin(ang) * r; }
                else { ox = Math.cos(ang) * r; oz = Math.sin(ang) * r; }
                setPosition(cx + ox, cy + oy, cz + oz);
                particleAlpha = 1F - life;
                break;
            }
            case ToxicParticleKinds.CLOUD_PUFF: {
                posX += motionX; posY += motionY; posZ += motionZ; // no collision: the cloud rolls through terrain
                motionX *= 0.97; motionY *= 0.985; motionZ *= 0.97;
                float h = heat * (1F - life) * (1F - life);
                // fireball orange-yellow -> dark grey-brown smoke (mushroom_cloud.png palette)
                particleRed = 0.40F + 0.60F * h; particleGreen = 0.34F + 0.36F * h; particleBlue = 0.30F - 0.08F * h;
                particleAlpha = 0.82F * Math.min(1F, life * 8F) * Math.min(1F, (1F - life) * 3F);
                particleScale = startScale * (0.75F + life * 0.6F);
                break;
            }
            case ToxicParticleKinds.CLOUD_SMOKE:
                move(motionX, motionY, motionZ);
                motionX *= 0.96; motionY = motionY * 0.96 + 0.004; motionZ *= 0.96;
                particleScale = startScale * (1F + life * 0.8F);
                particleAlpha = 0.9F * (1F - life);
                setParticleTextureIndex(7 - Math.min(7, (int) (life * 8)));
                break;
            case ToxicParticleKinds.ACID_SMOKE: case ToxicParticleKinds.WHITE_SMOKE: case ToxicParticleKinds.BLACK_SMOKE:
            case ToxicParticleKinds.GAMMAROACH: case ToxicParticleKinds.HAZMAT_BREATHE: case ToxicParticleKinds.FALLOUT:
                move(motionX, motionY, motionZ);
                motionX *= 0.96; motionY *= 0.96; motionZ *= 0.96;
                if (kind != ToxicParticleKinds.FALLOUT) particleScale = startScale * (1F + life);
                particleAlpha = (kind == ToxicParticleKinds.FALLOUT ? 1F : 0.85F) * (1F - life);
                setParticleTextureIndex(7 - Math.min(7, (int) (life * 8)));
                break;
            case ToxicParticleKinds.TREMORZILLA_LIGHTNING:
                sprite("tremorzilla_" + (skin == 1 ? "retro_" : skin == 2 ? "tectonic_" : "") + "lightning_" + Math.min(7, (int) (life * 8)));
                break;
            case ToxicParticleKinds.TREMORZILLA_PROTON:
                move(motionX, motionY, motionZ);
                particleAlpha = 1F - life;
                break;
            case ToxicParticleKinds.RADGILL_SPLASH:
                motionY -= 0.04 * particleGravity;
                move(motionX, motionY, motionZ);
                break;
            case ToxicParticleKinds.RAYGUN_BLAST:
                particleAlpha = 1F - life;
                break;
            default:
                move(motionX, motionY, motionZ);
        }
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (getFXLayer() != 3) { super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz); return; }
        Minecraft mc = Minecraft.getMinecraft();
        float u0, u1, v0, v1;
        if (kind == ToxicParticleKinds.CLOUD_EXPLOSION) {
            mc.getTextureManager().bindTexture(EXPLOSION);
            int frame = Math.min(15, (int) ((particleAge + pt) * 15F / particleMaxAge));
            u0 = (frame % 4) / 4F; u1 = u0 + 0.24975F; v0 = (frame / 4) / 4F; v1 = v0 + 0.24975F;
        } else if (kind == ToxicParticleKinds.CLOUD_PUFF) { // own soft puff sheet (2x2), no depth writes: no square cut-outs
            mc.getTextureManager().bindTexture(NUKE_PUFF);
            u0 = (puffIndex % 2) * 0.5F; u1 = u0 + 0.5F; v0 = (puffIndex / 2) * 0.5F; v1 = v0 + 0.5F;
        } else if (kind == ToxicParticleKinds.PROTON) {
            mc.getTextureManager().bindTexture(PROTON_CORE);
            u0 = 0; u1 = 1; v0 = 0; v1 = 1;
        } else {
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            if (particleTexture == null) return;
            u0 = particleTexture.getMinU(); u1 = particleTexture.getMaxU(); v0 = particleTexture.getMinV(); v1 = particleTexture.getMaxV();
        }
        float s = 0.1F * particleScale;
        float x = (float) (prevPosX + (posX - prevPosX) * pt - interpPosX);
        float y = (float) (prevPosY + (posY - prevPosY) * pt - interpPosY);
        float z = (float) (prevPosZ + (posZ - prevPosZ) * pt - interpPosZ);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, additive ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        RenderHelper.disableStandardItemLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.color(1F, 1F, 1F, 1F);
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        float rot = kind == ToxicParticleKinds.TREMORZILLA_LIGHTNING || kind == ToxicParticleKinds.CLOUD_PUFF ? particleAngle : 0;
        if (kind == ToxicParticleKinds.CLOUD_PUFF) GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        float cos = (float) Math.cos(rot), sin = (float) Math.sin(rot);
        float[][] corner = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        float[][] uv = {{u1, v1}, {u1, v0}, {u0, v0}, {u0, v1}};
        float a = Math.max(0F, particleAlpha);
        for (int i = 0; i < 4; i++) {
            float cxr = corner[i][0] * cos - corner[i][1] * sin, cyr = corner[i][0] * sin + corner[i][1] * cos;
            buf.pos(x + (rx * cxr + rxy * cyr) * s, y + rz * cyr * s, z + (ryz * cxr + rxz * cyr) * s).tex(uv[i][0], uv[i][1]).color(particleRed, particleGreen, particleBlue, a).endVertex();
        }
        Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(true);
        if (kind == ToxicParticleKinds.CLOUD_PUFF) GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
    }
}
