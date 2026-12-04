package com.pride.alexscaves.biome.candy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Candy Cavity particles from the original textures/particle sprites: sugar flakes, sundrop glow (an additive
 * camera-facing halo standing in for the original's emissive bloom), purple soda bubbles/fizz, caramel drops,
 * ice cream drips, witch magic and the sundrop rainbow (sprites strung along an arc, additive).
 */
@SideOnly(Side.CLIENT)
public class CandyParticle extends Particle {
    static final TextureAtlasSprite[] FLAKES = new TextureAtlasSprite[5], FIZZ = new TextureAtlasSprite[4], CARAMEL = new TextureAtlasSprite[4];
    static TextureAtlasSprite SUNDROP, BUBBLE, DRIP, MAGIC, RAINBOW;
    private final int kind;
    private final boolean additive;
    private double ex, ey, ez; // rainbow arc end
    private float baseScale;

    static void stitch(TextureMap map) {
        for (int i = 0; i < 5; i++) FLAKES[i] = map.registerSprite(new ResourceLocation("alexscaves:particle/sugar_flake_" + i));
        for (int i = 0; i < 4; i++) FIZZ[i] = map.registerSprite(new ResourceLocation("alexscaves:particle/purple_soda_fizz_" + i));
        for (int i = 0; i < 4; i++) CARAMEL[i] = map.registerSprite(new ResourceLocation("alexscaves:particle/caramel_drop_" + i));
        SUNDROP = map.registerSprite(new ResourceLocation("alexscaves:particle/sundrop"));
        BUBBLE = map.registerSprite(new ResourceLocation("alexscaves:particle/purple_soda_bubble"));
        DRIP = map.registerSprite(new ResourceLocation("alexscaves:particle/ice_cream_drip"));
        MAGIC = map.registerSprite(new ResourceLocation("alexscaves:particle/purple_witch_magic"));
        RAINBOW = map.registerSprite(new ResourceLocation("alexscaves:particle/rainbow"));
    }

    public CandyParticle(World w, int kind, double x, double y, double z, double a, double b, double c) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        motionX = motionY = motionZ = 0;
        boolean add = false;
        switch (kind) {
            case CandyClientHooks.SUGAR_FLAKE:
                setParticleTexture(FLAKES[rand.nextInt(5)]);
                particleMaxAge = 80 + rand.nextInt(60); particleScale = 0.6F + rand.nextFloat() * 0.5F;
                motionY = -0.01 - rand.nextFloat() * 0.01; motionX = (rand.nextFloat() - 0.5) * 0.01; motionZ = (rand.nextFloat() - 0.5) * 0.01;
                particleAngle = rand.nextFloat() * 6.28F;
                break;
            case CandyClientHooks.SUNDROP_GLOW:
                setParticleTexture(SUNDROP);
                particleMaxAge = 30 + rand.nextInt(20); particleScale = 6F + rand.nextFloat() * 2F;
                setRBGColorF(1F, 0.85F, 0.35F);
                add = true;
                break;
            case CandyClientHooks.SODA_BUBBLE:
                setParticleTexture(BUBBLE);
                particleMaxAge = 20 + rand.nextInt(20); particleScale = 0.5F + rand.nextFloat() * 0.4F;
                motionY = b;
                break;
            case CandyClientHooks.SODA_FIZZ:
                setParticleTexture(FIZZ[0]);
                particleMaxAge = 12; particleScale = 1.2F;
                break;
            case CandyClientHooks.CARAMEL_DROP:
                setParticleTexture(CARAMEL[rand.nextInt(4)]);
                particleMaxAge = 30; particleGravity = 0.6F; particleScale = 0.8F;
                break;
            case CandyClientHooks.ICE_CREAM_DRIP:
                setParticleTexture(DRIP);
                int col = (int) a;
                setRBGColorF((col >> 16 & 255) / 255F, (col >> 8 & 255) / 255F, (col & 255) / 255F);
                particleMaxAge = 40; particleGravity = 0.3F; particleScale = 0.7F;
                break;
            case CandyClientHooks.WITCH_MAGIC:
                setParticleTexture(MAGIC);
                particleMaxAge = 20 + rand.nextInt(10); particleScale = 1F;
                motionX = a; motionY = b; motionZ = c;
                add = true;
                break;
            default: // rainbow: (a,b,c) = arc end
                setParticleTexture(RAINBOW);
                ex = a; ey = b; ez = c;
                particleMaxAge = 60; particleScale = 1F;
                add = true;
        }
        baseScale = particleScale;
        additive = add;
    }

    @Override public int getFXLayer() { return 1; }
    @Override public int getBrightnessForRender(float pt) { return kind == CandyClientHooks.SUNDROP_GLOW || kind == CandyClientHooks.RAINBOW || kind == CandyClientHooks.WITCH_MAGIC ? 0xF000F0 : super.getBrightnessForRender(pt); }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        prevParticleAngle = particleAngle;
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        float life = particleAge / (float) particleMaxAge;
        switch (kind) {
            case CandyClientHooks.SUGAR_FLAKE: particleAngle += 0.05F; particleAlpha = Math.min(1F, (1F - life) * 3F); break;
            case CandyClientHooks.SUNDROP_GLOW: particleAlpha = 0.35F * MathHelper.sin(life * (float) Math.PI); particleScale = baseScale * (0.9F + 0.1F * MathHelper.sin(life * 6F)); break;
            case CandyClientHooks.SODA_BUBBLE: if (!world.getBlockState(new net.minecraft.util.math.BlockPos(posX, posY, posZ)).getMaterial().isLiquid()) setExpired(); break;
            case CandyClientHooks.SODA_FIZZ: setParticleTexture(FIZZ[Math.min(3, particleAge * 4 / particleMaxAge)]); break;
            case CandyClientHooks.WITCH_MAGIC: particleAlpha = 1F - life; motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9; break;
            case CandyClientHooks.RAINBOW: particleAlpha = 0.8F * MathHelper.sin(life * (float) Math.PI); break;
            default: break;
        }
        motionY -= 0.04 * particleGravity;
        move(motionX, motionY, motionZ);
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (!additive) { super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz); return; }
        // additive: flush the shared buffer, draw ours with ONE/ONE blending, restart the buffer
        Tessellator t = Tessellator.getInstance();
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        buf.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        if (kind == CandyClientHooks.RAINBOW) renderRainbow(buf, pt, rx, rz, ryz, rxy, rxz);
        else super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        buf.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
    }

    /** A ribbon arc of the rainbow sprite from (posX..) to (ex..), facing the camera's up vector. */
    private void renderRainbow(BufferBuilder buf, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        double sx = posX - interpPosX, sy = posY - interpPosY, sz = posZ - interpPosZ;
        double dx = ex - posX, dy = ey - posY, dz = ez - posZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        int steps = Math.max(8, (int) (len * 2));
        float grow = Math.min(1F, (particleAge + pt) / 15F);
        double w = 0.35;
        float u0 = particleTexture.getMinU(), u1 = particleTexture.getMaxU(), v0 = particleTexture.getMinV(), v1 = particleTexture.getMaxV();
        int light = 0xF000F0, lj = light >> 16 & 65535, lk = light & 65535;
        for (int i = 0; i < steps * grow; i++) {
            double t0 = i / (double) steps, t1 = (i + 1) / (double) steps;
            double ax = sx + dx * t0, ay = sy + dy * t0 + Math.sin(t0 * Math.PI) * len * 0.35, az = sz + dz * t0;
            double bx = sx + dx * t1, by = sy + dy * t1 + Math.sin(t1 * Math.PI) * len * 0.35, bz = sz + dz * t1;
            float va = (float) (v0 + (v1 - v0) * t0), vb = (float) (v0 + (v1 - v0) * t1);
            buf.pos(ax, ay - w, az).tex(u0, va).color(1F, 1F, 1F, particleAlpha).lightmap(lj, lk).endVertex();
            buf.pos(ax, ay + w, az).tex(u1, va).color(1F, 1F, 1F, particleAlpha).lightmap(lj, lk).endVertex();
            buf.pos(bx, by + w, bz).tex(u1, vb).color(1F, 1F, 1F, particleAlpha).lightmap(lj, lk).endVertex();
            buf.pos(bx, by - w, bz).tex(u0, vb).color(1F, 1F, 1F, particleAlpha).lightmap(lj, lk).endVertex();
        }
    }

    static void add(World w, int kind, double x, double y, double z, double a, double b, double c) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.effectRenderer == null || SUNDROP == null) return;
        mc.effectRenderer.addEffect(new CandyParticle(w, kind, x, y, z, a, b, c));
    }
}
