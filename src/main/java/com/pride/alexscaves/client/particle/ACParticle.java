package com.pride.alexscaves.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Sprite particles for the port (galena debris, magnetic sparks/flow, stun stars). Sprites are stitched
 * into the block atlas from the original textures/particle files.
 */
public class ACParticle extends Particle {
    public static final Map<String, TextureAtlasSprite> SPRITES = new HashMap<>();
    private final int kind;
    private double tx, ty, tz;
    private float rotSpeed;
    private final boolean fullbright;

    public ACParticle(World w, int kind, double x, double y, double z, double a, double b, double c) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        this.tx = a; this.ty = b; this.tz = c;
        motionX = motionY = motionZ = 0;
        switch (kind) {
            case 0: case 1: { // magnetic flow: glowing mote travelling to (a,b,c)
                particleMaxAge = 40 + rand.nextInt(24);
                particleScale = 0.6F;
                setColor(kind == 1);
                setParticleTexture(sprite("minecraft:particle/generic_0"));
                fullbright = true;
                break;
            }
            case 2: case 3: { // spark
                particleMaxAge = 10 + rand.nextInt(10);
                particleScale = 0.5F;
                setColor(kind == 3);
                motionX = (rand.nextFloat() - 0.5F) * 0.05; motionY = rand.nextFloat() * 0.05; motionZ = (rand.nextFloat() - 0.5F) * 0.05;
                setParticleTexture(sprite("minecraft:particle/generic_" + rand.nextInt(4)));
                fullbright = true;
                break;
            }
            case 4: { // galena debris: floating rocks that drift up (or down from the roof)
                particleMaxAge = 200 + rand.nextInt(200);
                particleScale = 1.5F;
                particleGravity = a > 0 ? 0.001F * 20 : -0.001F * 20;
                rotSpeed = (rand.nextFloat() - 0.5F) * 0.2F;
                particleAngle = rand.nextFloat() * (float) Math.PI * 2F;
                setParticleTexture(sprite("alexscaves:particle/galena_debris_" + rand.nextInt(4)));
                fullbright = false;
                break;
            }
            default: { // stun star
                particleMaxAge = 20;
                particleScale = 1.0F;
                setParticleTexture(sprite("alexscaves:particle/stun_star"));
                fullbright = true;
            }
        }
    }

    private void setColor(boolean azure) {
        if (azure) setRBGColorF(0.25F, 0.55F, 1F); else setRBGColorF(1F, 0.2F, 0.25F);
    }

    static TextureAtlasSprite sprite(String name) {
        TextureAtlasSprite s = SPRITES.get(name);
        if (s == null) s = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(name);
        return s;
    }

    @Override
    public int getFXLayer() { return 1; }

    @Override
    public int getBrightnessForRender(float pt) { return fullbright ? 0xF000F0 : super.getBrightnessForRender(pt); }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        prevParticleAngle = particleAngle;
        switch (kind) {
            case 0: case 1: {
                double f = 1D / Math.max(1, particleMaxAge - particleAge);
                motionX = (tx - posX) * f; motionY = (ty - posY) * f; motionZ = (tz - posZ) * f;
                move(motionX, motionY, motionZ);
                particleAlpha = Math.min(1F, (particleMaxAge - particleAge) / 10F);
                break;
            }
            case 4: {
                particleAngle += (float) Math.PI * rotSpeed * 2.0F;
                motionY += Math.sin(particleAge * 0.2F) * 0.01F;
                int left = particleMaxAge - particleAge;
                if (left < 20) particleScale = 1.5F * left / 20F;
                move(motionX, motionY, motionZ);
                motionY -= particleGravity * 0.05;
                motionY *= 0.98;
                break;
            }
            default: {
                move(motionX, motionY, motionZ);
                motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
                particleAlpha = 1F - particleAge / (float) particleMaxAge;
            }
        }
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
    }

    public static ResourceLocation rl(String s) { return new ResourceLocation(s); }
}
