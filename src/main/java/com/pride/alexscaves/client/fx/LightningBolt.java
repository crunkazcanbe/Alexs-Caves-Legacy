package com.pride.alexscaves.client.fx;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 1.12 port of Citadel's LightningBoltData + LightningRender (bolt code by aidancbrady, used in Citadel with permission;
 * Citadel LGPL-3.0): jagged branching bolts built from double-sided quad tubes, drawn additively (the "lightning" render
 * type), growing in and fading out segment by segment. Used for magnetic cave lightning, tesla bulbs, the magnetron,
 * the resistor shield and seeking arrows.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class LightningBolt {
    private static final Random RAND = new Random();
    private static final List<LightningBolt> ACTIVE = new ArrayList<>();

    // BoltRenderInfo
    private final float parallelNoise, spreadFactor, branchInit, branchCont, closeness;
    public final float r, g, b, a;
    private final Vec3d start, end;
    private final int segments;
    private float size = 0.1F;
    private int lifespan = 30;
    private float fade = 0.5F;
    /** CONSECUTIVE spawn: regenerate a fresh bolt each time one ends, until totalLife runs out. */
    private int totalLife;
    private boolean consecutive;
    private List<Vec3d> quads;
    private float age;

    public LightningBolt(float parallelNoise, float spreadFactor, float branchInit, float branchCont, float r, float g, float b, float a, float closeness, Vec3d start, Vec3d end, int segments) {
        this.parallelNoise = parallelNoise; this.spreadFactor = spreadFactor; this.branchInit = branchInit; this.branchCont = branchCont;
        this.r = r; this.g = g; this.b = b; this.a = a; this.closeness = closeness;
        this.start = start; this.end = end; this.segments = Math.max(1, segments);
    }

    /** The magnet / tesla preset (BoltRenderInfo(0.2, 0.1, 0.2, 0.6, color, 0.5)). */
    public static LightningBolt magnetic(Vec3d from, Vec3d to, float r, float g, float b, float a) {
        int life = (int) Math.ceil(to.subtract(from).lengthVector());
        return new LightningBolt(0.2F, 0.1F, 0.2F, 0.6F, r, g, b, a, 0.5F, from, to, 4 * Math.max(1, life)).size(0.3F + RAND.nextFloat() * 0.2F).lifespan(life + 1);
    }

    /** ResistorShieldLightningParticle preset (also the seeking arrow trail). */
    public static LightningBolt shield(Vec3d from, Vec3d to, boolean azure) {
        int sections = 1 + (int) (9 * to.subtract(from).lengthVector());
        return new LightningBolt(0.1F, 0.1F, 0.3F, 0.5F, azure ? 0.1F : 0.8F, 0.1F, azure ? 0.8F : 0.1F, 0.3F, 0.4F, from, to, sections).size(0.1F + RAND.nextFloat() * 0.1F).lifespan(5);
    }

    public LightningBolt size(float s) { size = s; return this; }
    public LightningBolt lifespan(int l) { lifespan = Math.max(1, l); totalLife = Math.max(totalLife, lifespan); return this; }
    public LightningBolt fade(float f) { fade = f; return this; }
    public LightningBolt consecutive(int total) { consecutive = true; totalLife = total; return this; }

    public LightningBolt spawn() { ACTIVE.add(this); return this; }

    // ------------------------------------------------------------------ generation (LightningBoltData.generate)
    public List<Vec3d> generate() {
        List<Vec3d> out = new ArrayList<>();
        Vec3d diff = end.subtract(start);
        float total = (float) diff.lengthVector();
        List<Object[]> queue = new ArrayList<>(); // {start, progress, perpendicular, cache(Vec3d[3]), isBranch}
        queue.add(new Object[]{start, 0F, Vec3d.ZERO, null, false});
        while (!queue.isEmpty()) {
            Object[] d = queue.remove(0);
            Vec3d perp = (Vec3d) d[2];
            float progress = (float) d[1] + (1F / segments) * (1 - parallelNoise + RAND.nextFloat() * parallelNoise * 2);
            Vec3d segEnd;
            if (progress >= 1) {
                segEnd = end;
            } else {
                float scale = (float) Math.sin(Math.PI * progress);
                float maxDiff = spreadFactor * scale * total * (float) RAND.nextGaussian();
                Vec3d randVec = diff.crossProduct(new Vec3d(-0.5 + RAND.nextDouble(), -0.5 + RAND.nextDouble(), -0.5 + RAND.nextDouble())).normalize();
                Vec3d cur = randVec.scale(maxDiff * (1 - closeness));
                if (progress > 0.5F) cur = cur.add(perp.scale(-1 * (1 - scale)));
                perp = perp.add(cur);
                segEnd = start.add(diff.scale(progress)).add(perp);
            }
            float boltSize = size * (0.5F + (1 - progress) * 0.5F);
            Vec3d[] cache = quads(out, (Vec3d[]) d[3], (Vec3d) d[0], segEnd, boltSize);
            if (segEnd == end) break;
            boolean branch = (boolean) d[4];
            if (!branch) queue.add(new Object[]{segEnd, progress, perp, cache, false});
            else if (RAND.nextFloat() < branchCont) queue.add(new Object[]{segEnd, progress, perp, cache, true});
            while (RAND.nextFloat() < branchInit * (1 - progress)) queue.add(new Object[]{segEnd, progress, perp, cache, true});
        }
        return out;
    }

    private static Vec3d[] quads(List<Vec3d> out, Vec3d[] cache, Vec3d startPos, Vec3d end, float size) {
        Vec3d diff = end.subtract(startPos);
        Vec3d right = diff.crossProduct(new Vec3d(0.5, 0.5, 0.5)).normalize().scale(size);
        Vec3d back = diff.crossProduct(right).normalize().scale(size), rightHalf = right.scale(0.5F);
        Vec3d s = cache != null ? cache[0] : startPos;
        Vec3d sR = cache != null ? cache[1] : s.add(right);
        Vec3d sB = cache != null ? cache[2] : s.add(rightHalf).add(back);
        Vec3d eR = end.add(right), eB = end.add(rightHalf).add(back);
        add(out, s, end, eR, sR); add(out, sR, eR, end, s);
        add(out, sR, eR, eB, sB); add(out, sB, eB, eR, sR);
        return new Vec3d[]{end, eR, eB};
    }

    private static void add(List<Vec3d> out, Vec3d... v) { for (Vec3d x : v) out.add(x); }

    // ------------------------------------------------------------------ drawing
    /** Draws quads (world coordinates) with FadeFunction.fade over lifeScale 0..1. Caller sets the GL state. */
    public static void draw(List<Vec3d> quads, float lifeScale, float fade, float r, float g, float b, float a) {
        int n = quads.size() / 16; // 4 quads x 4 vertices per segment
        int from = lifeScale > (1 - fade) ? (int) (n * (lifeScale - (1 - fade)) / fade) : 0;
        int to = lifeScale < fade ? (int) (n * (lifeScale / fade)) : n;
        if (to <= from) return;
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = from * 16; i < to * 16; i++) { Vec3d v = quads.get(i); buf.pos(v.x, v.y, v.z).color(r, g, b, a).endVertex(); }
        Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
    }

    public static void beginAdditive() { FX.beginAdditive(false); }
    public static void endAdditive() { FX.endAdditive(); }

    @SubscribeEvent
    public static void render(RenderWorldLastEvent e) {
        if (ACTIVE.isEmpty()) return;
        Entity cam = Minecraft.getMinecraft().getRenderViewEntity();
        if (cam == null) return;
        float pt = e.getPartialTicks();
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx, -cy, -cz);
        beginAdditive();
        for (LightningBolt bolt : ACTIVE) {
            if (bolt.quads == null) bolt.quads = bolt.generate();
            float local = (bolt.age + pt) % bolt.lifespan;
            draw(bolt.quads, Math.min(1F, local / bolt.lifespan), bolt.fade, bolt.r, bolt.g, bolt.b, bolt.a);
        }
        endAdditive();
        GlStateManager.popMatrix();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END || mc.isGamePaused()) return;
        if (mc.world == null) { ACTIVE.clear(); return; }
        for (Iterator<LightningBolt> it = ACTIVE.iterator(); it.hasNext(); ) {
            LightningBolt bolt = it.next();
            float before = bolt.age;
            bolt.age++;
            if (bolt.age >= bolt.totalLife) it.remove();
            else if (bolt.consecutive && (int) (before / bolt.lifespan) != (int) (bolt.age / bolt.lifespan)) bolt.quads = bolt.generate();
        }
        if (mc.player != null && ACTIVE.size() < 64) ambient(mc.world, mc.player);
    }

    // ------------------------------------------------------------------ ambient magnetic cave lightning + tesla bulbs
    private static void ambient(World w, Entity p) {
        if (CaveBiomeMap.get(w, new BlockPos(p)) != CaveBiome.MAGNETIC_CAVES) return;
        // MagneticCavesAmbientParticle: ~one bolt a second somewhere within 15 blocks, from floor or roof to a visible point
        if (RAND.nextInt(20) == 0) {
            Vec3d o = new Vec3d(p.posX + (RAND.nextFloat() - 0.5F) * 30, p.posY + (RAND.nextFloat() - 0.5F) * 30, p.posZ + (RAND.nextFloat() - 0.5F) * 30);
            Vec3d from = startPos(w, RAND.nextBoolean(), o);
            if (from.squareDistanceTo(p.posX, p.posY, p.posZ) > 25) {
                Vec3d to = findVisible(w, from, 32);
                if (to != null) {
                    boolean blue = RAND.nextBoolean();
                    LightningBolt bolt = magnetic(from, to, blue ? 0.1F : 0.8F, 0.1F, blue ? 0.8F : 0.1F, 0.3F);
                    bolt.consecutive(bolt.lifespan).spawn();
                }
            }
        }
        // TeslaBulbLightningParticle: bulbs crackle to nearby surfaces
        if (RAND.nextInt(4) == 0) {
            BlockPos at = new BlockPos(p.posX + RAND.nextInt(33) - 16, p.posY + RAND.nextInt(17) - 8, p.posZ + RAND.nextInt(33) - 16);
            if (w.getBlockState(at).getBlock() == ACBlocks.TESLA_BULB) {
                Vec3d from = new Vec3d(at).addVector(0.5, 0.5, 0.5);
                for (int i = 0; i < 1 + RAND.nextInt(3); i++) {
                    Vec3d to = findVisible(w, from, 8);
                    if (to != null) magnetic(from, to, 0.71F, 0.76F, 0.95F, 0.3F).fade(0.5F).spawn();
                }
            }
        }
    }

    private static Vec3d startPos(World w, boolean up, Vec3d v) {
        BlockPos pos = new BlockPos(v);
        for (int i = 0; i < 40 && w.isAirBlock(pos); i++) pos = up ? pos.up() : pos.down();
        return new Vec3d(pos.getX() + 0.5, pos.getY() + (up ? 0 : 1), pos.getZ() + 0.5);
    }

    private static Vec3d findVisible(World w, Vec3d from, int range) {
        for (int i = 0; i < 10; i++) {
            Vec3d to = from.addVector(RAND.nextFloat() * range - range / 2F, RAND.nextFloat() * range - range / 2F, RAND.nextFloat() * range - range / 2F);
            RayTraceResult r = w.rayTraceBlocks(from, to, false, true, false);
            if (r == null) continue;
            if (new Vec3d(r.getBlockPos()).addVector(0.5, 0.5, 0.5).distanceTo(to) < 3.0) return r.hitVec;
        }
        return null;
    }
}
