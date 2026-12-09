package com.pride.alexscaves.client.particle;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.12 version of the original AbstractTrailParticle + MagneticOrbitParticle / MagneticFlowParticle: a glowing ribbon
 * (textures/particle/trail.png, trail_mirrored.png) drawn through the last 64 positions, full bright, camera facing.
 * ORBIT circles a point (neodymium nodes, pillars, blocks), FLOW shuttles between a magnet and the edge of its field.
 */
public class TrailParticle extends Particle {
    public static final int ORBIT = 0, FLOW = 1;
    private static final ResourceLocation TRAIL = new ResourceLocation(AlexsCaves.MODID, "textures/particle/trail.png");
    private static final ResourceLocation TRAIL_MIRRORED = new ResourceLocation(AlexsCaves.MODID, "textures/particle/trail_mirrored.png");

    private final int kind;
    private final Vec3d[] trail = new Vec3d[64];
    private int pointer = -1;
    private float tr, tg, tb, ta;
    // orbit
    private double ox, oy, oz;
    private Vec3d orbitOffset;
    private boolean reverse;
    private int axis;
    private float speed;
    // flow
    private double fx, fy, fz, sx, sy, sz, gx, gy, gz;

    public TrailParticle(World w, int kind, boolean azure, double x, double y, double z, double a, double b, double c) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        motionX = motionY = motionZ = 0;
        particleGravity = 0;
        canCollide = kind == ORBIT;
        if (azure) { tr = 0.2F + rand.nextFloat() * 0.05F; tg = 0.2F + rand.nextFloat() * 0.05F; tb = 0.9F + rand.nextFloat() * 0.1F; }
        else { tr = 0.9F + rand.nextFloat() * 0.1F; tg = 0.2F + rand.nextFloat() * 0.05F; tb = 0.2F + rand.nextFloat() * 0.05F; }
        if (kind == ORBIT) {
            ta = 0.8F;
            particleMaxAge = 50 + rand.nextInt(30);
            ox = a; oy = b; oz = c;
            orbitOffset = new Vec3d(rand.nextDouble() - 0.5, rand.nextDouble() - 0.5, rand.nextDouble() - 0.5);
            reverse = rand.nextBoolean();
            axis = rand.nextInt(2);
            speed = 1 + rand.nextFloat() * 3F;
        } else {
            ta = 0;
            particleMaxAge = 40 + rand.nextInt(24);
            fx = a; fy = b; fz = c; sx = x; sy = y; sz = z; gx = a; gy = b; gz = c;
        }
    }

    @Override public int getFXLayer() { return 3; }
    @Override public boolean shouldDisableDepth() { return false; }

    private Vec3d orbitPos(float angle) {
        Vec3d add = orbitOffset;
        float rot = angle * (reverse ? -speed : speed) * (float) (Math.PI / 180F);
        add = axis == 0 ? add.rotatePitch(rot) : add.rotateYaw(rot);
        return new Vec3d(ox, oy, oz).add(add);
    }

    @Override
    public void onUpdate() {
        float fade = 1F - particleAge / (float) particleMaxAge;
        if (kind == ORBIT) {
            Vec3d m = orbitPos(particleAge).subtract(posX, posY, posZ).normalize().scale(speed * 0.01F);
            motionX += m.x; motionY += m.y; motionZ += m.z;
            ta = 0.8F * fade;
        } else {
            ta = 0.5F * fade;
            if (dist(fx, fy, fz) < 1) { gx = sx; gy = sy; gz = sz; }
            else if (dist(sx, sy, sz) < 1) { gx = fx; gy = fy; gz = fz; }
            Vec3d m = new Vec3d(gx - posX, gy - posY, gz - posZ).normalize().scale(0.02F);
            motionX += m.x; motionY += m.y; motionZ += m.z;
        }
        // AbstractTrailParticle.tick
        Vec3d cur = new Vec3d(posX, posY, posZ);
        if (pointer == -1) for (int i = 0; i < trail.length; i++) trail[i] = cur;
        if (++pointer == trail.length) pointer = 0;
        trail[pointer] = cur;
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        motionX *= 0.99; motionY *= 0.99; motionZ *= 0.99;
        if (particleAge++ >= particleMaxAge) setExpired();
        else move(motionX, motionY, motionZ);
    }

    private double dist(double x, double y, double z) { double dx = x - posX, dy = y - posY, dz = z - posZ; return Math.sqrt(dx * dx + dy * dy + dz * dz); }

    private Vec3d sample(int back, float pt) {
        int i = pointer - back & 63, j = pointer - back - 1 & 63;
        Vec3d d0 = trail[j];
        return d0.add(trail[i].subtract(d0).scale(isAlive() ? pt : 1F));
    }

    @Override
    public void renderParticle(BufferBuilder unused, Entity cam, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (pointer < 0 || ta <= 0.01F) return;
        int samples = kind == FLOW ? 30 : 20, step = kind == FLOW ? 2 : 1;
        float half = (kind == FLOW ? 0.3F : 0.25F) / 2F;
        Minecraft.getMinecraft().getTextureManager().bindTexture(kind == FLOW ? TRAIL_MIRRORED : TRAIL);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        Vec3d eye = new Vec3d(interpPosX, interpPosY, interpPosZ);
        Vec3d from = new Vec3d(prevPosX + (posX - prevPosX) * pt, prevPosY + (posY - prevPosY) * pt, prevPosZ + (posZ - prevPosZ) * pt);
        Vec3d[] pts = new Vec3d[samples + 1];
        pts[0] = from;
        for (int i = 1; i <= samples; i++) pts[i] = sample((i - 1) * step, pt);
        // one side vector per point (tangent x view) so neighbouring quads share their edges: a smooth ribbon
        Vec3d[] side = new Vec3d[pts.length];
        Vec3d last = new Vec3d(0, half, 0);
        for (int i = 0; i < pts.length; i++) {
            Vec3d tan = pts[Math.min(pts.length - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            Vec3d sd = tan.crossProduct(pts[i].subtract(eye));
            last = sd.lengthSquared() < 1.0E-10 ? last : sd.normalize().scale(half);
            side[i] = last;
        }
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(7, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        for (int s = 0; s < samples; s++) {
            float u1 = s / (float) samples, u2 = u1 + 1F / samples;
            vtx(b, pts[s].subtract(side[s]), eye, u1, 1);
            vtx(b, pts[s + 1].subtract(side[s + 1]), eye, u2, 1);
            vtx(b, pts[s + 1].add(side[s + 1]), eye, u2, 0);
            vtx(b, pts[s].add(side[s]), eye, u1, 0);
        }
        Tessellator.getInstance().draw();
        GlStateManager.resetColor();
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        // the vanilla layer-3 pass expects the particle atlas bound for the next lit particle
        Minecraft.getMinecraft().getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
    }

    private void vtx(BufferBuilder b, Vec3d p, Vec3d eye, float u, float v) {
        b.pos(p.x - eye.x, p.y - eye.y, p.z - eye.z).tex(u, v).color(tr, tg, tb, ta).lightmap(240, 240).endVertex();
    }
}
