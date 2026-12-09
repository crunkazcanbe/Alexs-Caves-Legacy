package com.pride.alexscaves.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Animated sprite particles ported from the original particle classes that had no 1.12 counterpart yet
 * (FlyParticle, BioPopParticle, HappinessParticle, ...). Sprites are the original textures/particle frames,
 * stitched on the block atlas (layer 1); glowing kinds use the full-bright lightmap like the original's getLightColor 240.
 */
public class SpriteFx extends Particle {
    public static final int FLY = 0, BIO_POP = 1, HAPPINESS = 2;
    /** kind -> sprite base name + frame count (the original particles/*.json texture lists). */
    private static final String[] NAMES = {"fly", "bio_pop", "happiness"};
    private static final int[] FRAMES = {2, 7, 7};
    private static final Map<String, TextureAtlasSprite[]> SPRITES = new HashMap<>();

    private final int kind;
    private TextureAtlasSprite[] frames;
    private double ox, oy, oz;
    private Vec3d orbitOffset;
    private boolean reverse;
    private float speed, friction = 0.98F;
    private boolean fullbright;

    public static void stitch(TextureMap map) {
        for (int k = 0; k < NAMES.length; k++) {
            TextureAtlasSprite[] f = new TextureAtlasSprite[FRAMES[k]];
            for (int i = 0; i < f.length; i++) f[i] = map.registerSprite(new ResourceLocation("alexscaves", "particle/" + NAMES[k] + "_" + i));
            SPRITES.put(NAMES[k], f);
        }
    }

    public static void spawn(World w, int kind, double x, double y, double z, double a, double b, double c) {
        if (Minecraft.getMinecraft().effectRenderer != null) Minecraft.getMinecraft().effectRenderer.addEffect(new SpriteFx(w, kind, x, y, z, a, b, c));
    }

    public SpriteFx(World w, int kind, double x, double y, double z, double a, double b, double c) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        this.frames = SPRITES.get(NAMES[kind]);
        motionX = motionY = motionZ = 0;
        setRBGColorF(1, 1, 1);
        switch (kind) {
            case FLY:
                particleScale *= 1F + rand.nextFloat() * 0.3F;
                ox = a; oy = b; oz = c;
                particleMaxAge = (int) (Math.random() * 10.0D) + 40;
                friction = 0.8F;
                orbitOffset = new Vec3d((0.5F - rand.nextFloat()) * 2.0F, 0, (0.5F - rand.nextFloat()) * 2.0F);
                reverse = rand.nextBoolean();
                speed = 3 + rand.nextFloat() * 3F;
                break;
            case BIO_POP:
                particleScale *= 0.75F + rand.nextFloat() * 1.2F;
                particleGravity = -0.02F - 0.03F * rand.nextFloat();
                motionX = a + rand.nextFloat() * 0.1F - 0.05F;
                motionY = b + 0.05F + rand.nextFloat() * 0.05F;
                motionZ = c + rand.nextFloat() * 0.1F - 0.05F;
                friction = 0.8F;
                particleMaxAge = 6 + rand.nextInt(12);
                break;
            case HAPPINESS:
                motionX = a; motionY = b; motionZ = c;
                setSize(0.5F, 0.5F);
                particleScale = (0.3F + rand.nextFloat() * 0.3F) * 5F; // 1.20 quadSize 0.3-0.6 = 1.12 scale x5 (0.2 * scale / 2... = quad half size)
                particleMaxAge = 10 + rand.nextInt(20);
                friction = 0.99F;
                fullbright = true;
                break;
        }
        setParticleTexture(frames[0]);
    }

    @Override public int getFXLayer() { return 1; }
    @Override public int getBrightnessForRender(float pt) { return fullbright ? 0xF000F0 : super.getBrightnessForRender(pt); }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        switch (kind) {
            case FLY: setParticleTexture(frames[particleAge % 4 >= 2 ? 1 : 0]); break;
            case BIO_POP: { int at = particleMaxAge - 6; setParticleTexture(frames[particleAge >= at ? Math.min(particleAge - at, 6) : 0]); break; }
            case HAPPINESS: setParticleTexture(frames[Math.min(frames.length - 1, particleAge * frames.length / Math.max(1, particleMaxAge))]); particleGravity = -0.05F + 0.09F * particleAge / (float) particleMaxAge; break;
        }
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        if (kind == FLY) {
            float rot = particleAge * (reverse ? -speed : speed) * (float) (Math.PI / 180F);
            Vec3d target = new Vec3d(ox, oy, oz).add(orbitOffset.rotateYaw(rot));
            Vec3d m = target.subtract(posX, posY, posZ).normalize().scale(0.1F);
            motionX = m.x + rand.nextGaussian() * 0.015F;
            motionY += m.y + rand.nextGaussian() * 0.015F;
            if (onGround) motionY += 0.3F;
            motionZ += m.z + rand.nextGaussian() * 0.015F;
        } else {
            motionY -= 0.04D * particleGravity;
        }
        move(motionX, motionY, motionZ);
        motionX *= friction; motionY *= friction; motionZ *= friction;
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        float s0 = particleScale;
        if (kind == FLY) particleScale = s0 * MathHelper.clamp((particleAge + pt) / particleMaxAge * 16F, 0F, 1F);
        super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
        particleScale = s0;
    }
}
