package com.pride.alexscaves.biome.forlorn;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/** Client particles of the Forlorn Hollows (1.12 versions of FlyParticle, UnderzealotMagicParticle, ForsakenSonarParticle ...). */
public class ForlornFx extends Particle {
    static final int FLY = 0, MAGIC = 1, MOTH_DUST = 2, SPIT = 3, SONAR = 4, SONAR_LARGE = 5, DUST = 6;
    static final Map<String, TextureAtlasSprite> SPRITES = new HashMap<>();
    private final int kind;
    private final Entity owner;
    private final double tx, ty, tz;
    private float yaw, pitch;
    private float fadeR = 0.9F, fadeG = 0F, fadeB = 0F;

    static void stitch(TextureMap map) {
        for (String s : new String[]{"fly_0", "fly_1", "sonar", "forsaken_spit", "forsaken_spit_land"}) SPRITES.put(s, map.registerSprite(new ResourceLocation("alexscaves", "particle/" + s)));
    }

    static void spawn(World w, int kind, double x, double y, double z, double a, double b, double c, Entity owner) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.effectRenderer == null || mc.world != w) return;
        mc.effectRenderer.addEffect(new ForlornFx(w, kind, x, y, z, a, b, c, owner));
    }

    private ForlornFx(World w, int kind, double x, double y, double z, double a, double b, double c, Entity owner) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind; this.owner = owner; this.tx = a; this.ty = b; this.tz = c;
        motionX = motionY = motionZ = 0;
        switch (kind) {
            case FLY: particleMaxAge = 30 + rand.nextInt(30); particleScale = 0.5F; setParticleTexture(SPRITES.get("fly_0")); setRBGColorF(1, 1, 1); break;
            case MAGIC: particleMaxAge = 20 + rand.nextInt(10); particleScale = 1F + rand.nextFloat() * 0.5F; setRBGColorF(0.55F + rand.nextFloat() * 0.2F, 0.05F, 0.08F); setParticleTextureIndex(128 + 7); break;
            case MOTH_DUST: particleMaxAge = 20 + rand.nextInt(20); particleScale = 1.2F; motionX = a; motionY = b; motionZ = c; setRBGColorF(0.92F, 0.86F, 0.78F); setParticleTextureIndex(7); break;
            case SPIT: particleMaxAge = 40; particleScale = 0.8F; particleGravity = 0.6F; setParticleTexture(SPRITES.get("forsaken_spit")); setRBGColorF(1, 1, 1); break;
            case SONAR: case SONAR_LARGE: {
                particleMaxAge = kind == SONAR_LARGE ? 15 : 40;
                particleScale = kind == SONAR_LARGE ? 3F + rand.nextFloat() * 0.5F : 1F + rand.nextFloat() * 0.3F;
                setParticleTexture(SPRITES.get("sonar")); setRBGColorF(1, 1, 1);
                if (owner instanceof ForsakenEntity) {
                    ForsakenEntity f = (ForsakenEntity) owner;
                    Vec3d mouth = new Vec3d(0, kind == SONAR_LARGE ? 3.0 : 2.4, 2.6).rotateYaw(-f.renderYawOffset * ((float) Math.PI / 180F));
                    setPosition(f.posX + mouth.x, f.posY + mouth.y, f.posZ + mouth.z);
                    prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
                    yaw = f.rotationYawHead; pitch = kind == SONAR_LARGE ? 90 : f.rotationPitch;
                    Entity t = f.getSonarTarget();
                    if (kind == SONAR && t != null) {
                        particleMaxAge = 15 + Math.min(15, (int) Math.ceil(f.getDistance(t) * 3));
                        Vec3d d = t.getPositionEyes(1F).subtract(getPos());
                        yaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90F;
                        pitch = (float) -(MathHelper.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI);
                    }
                }
                fadeR = 0xE6 / 255F;
                break;
            }
            default: particleMaxAge = 60 + rand.nextInt(60); particleScale = 0.4F + rand.nextFloat() * 0.4F; motionY = -0.003; setRBGColorF(0.35F, 0.28F, 0.24F); particleAlpha = 0.6F; setParticleTextureIndex(rand.nextInt(4));
        }
    }

    private Vec3d getPos() { return new Vec3d(posX, posY, posZ); }

    @Override public int getFXLayer() { return kind == FLY || kind == SPIT || kind == SONAR || kind == SONAR_LARGE ? 1 : 0; }

    @Override public int getBrightnessForRender(float pt) { return kind == MAGIC || kind == SONAR || kind == SONAR_LARGE || kind == MOTH_DUST ? 0xF000F0 : super.getBrightnessForRender(pt); }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        float life = particleAge / (float) particleMaxAge;
        switch (kind) {
            case FLY:
                setParticleTexture(SPRITES.get(particleAge % 2 == 0 ? "fly_0" : "fly_1"));
                motionX += (rand.nextFloat() - 0.5) * 0.06; motionY += (rand.nextFloat() - 0.5) * 0.04; motionZ += (rand.nextFloat() - 0.5) * 0.06;
                move(motionX, motionY, motionZ); motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
                break;
            case MAGIC: {
                setParticleTextureIndex(128 + Math.max(0, 7 - (int) (life * 8)));
                double f = 1D / Math.max(1, particleMaxAge - particleAge);
                move((tx - posX) * f * 0.5, (ty - posY) * f * 0.5 + 0.01, (tz - posZ) * f * 0.5);
                particleAlpha = 1F - life * life;
                break;
            }
            case MOTH_DUST:
                setParticleTextureIndex(Math.max(0, 7 - (int) (life * 8)));
                move(motionX, motionY, motionZ); motionX *= 0.92; motionY = motionY * 0.92 - 0.002; motionZ *= 0.92;
                particleAlpha = 1F - life;
                break;
            case SPIT:
                motionY -= 0.04 * particleGravity;
                move(motionX, motionY, motionZ);
                if (onGround) setParticleTexture(SPRITES.get("forsaken_spit_land"));
                break;
            case SONAR: case SONAR_LARGE: {
                if (particleAge > particleMaxAge / 2) particleAlpha = 1F - (life - 0.5F) * 2F;
                particleRed += (fadeR - particleRed) * 0.1F; particleGreen += (fadeG - particleGreen) * 0.1F; particleBlue += (fadeB - particleBlue) * 0.1F;
                float friction = 1F - 0.65F * life;
                Vec3d m = new Vec3d(0, 0, kind == SONAR_LARGE ? -0.2 : 0.5).rotatePitch((float) Math.toRadians(-pitch)).rotateYaw(-(float) Math.toRadians(yaw));
                float f2 = 1F - 0.1F * life;
                motionX += m.x * f2; motionY += m.y * f2; motionZ += m.z * f2;
                posX += motionX; posY += motionY; posZ += motionZ;
                motionX *= friction; motionY *= friction; motionZ *= friction;
                if (kind == SONAR_LARGE) particleScale += 0.6F;
                break;
            }
            default:
                move(motionX + Math.sin(particleAge * 0.05) * 0.003, motionY, motionZ + Math.cos(particleAge * 0.05) * 0.003);
                particleAlpha = 0.6F * (1F - life);
        }
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity view, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (kind != SONAR && kind != SONAR_LARGE) { super.renderParticle(buf, view, pt, rx, rz, ryz, rxy, rxz); return; }
        // ring flies along its direction: a quad facing the flight direction (not the camera)
        float u0 = particleTexture.getMinU(), u1 = particleTexture.getMaxU(), v0 = particleTexture.getMinV(), v1 = particleTexture.getMaxV();
        float s = 0.1F * particleScale;
        double x = prevPosX + (posX - prevPosX) * pt - interpPosX, y = prevPosY + (posY - prevPosY) * pt - interpPosY, z = prevPosZ + (posZ - prevPosZ) * pt - interpPosZ;
        Vec3d right = new Vec3d(s, 0, 0).rotatePitch((float) Math.toRadians(-pitch)).rotateYaw(-(float) Math.toRadians(yaw));
        Vec3d up = new Vec3d(0, s, 0).rotatePitch((float) Math.toRadians(-pitch)).rotateYaw(-(float) Math.toRadians(yaw));
        int j = 0xF0;
        Vec3d[] c = {right.scale(-1).subtract(up), right.scale(-1).add(up), right.add(up), right.subtract(up)};
        float[][] uv = {{u1, v1}, {u1, v0}, {u0, v0}, {u0, v1}};
        for (int pass = 0; pass < 2; pass++) { // both faces
            for (int i = 0; i < 4; i++) {
                int k = pass == 0 ? i : 3 - i;
                buf.pos(x + c[k].x, y + c[k].y, z + c[k].z).tex(uv[k][0], uv[k][1]).color(particleRed, particleGreen, particleBlue, particleAlpha).lightmap(j, j).endVertex();
            }
        }
    }
}
