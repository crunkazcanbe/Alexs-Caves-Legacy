package com.pride.alexscaves.client.render;

import com.pride.alexscaves.client.fx.LightningBolt;
import com.pride.alexscaves.client.model.BoundroidWinchModel;
import com.pride.alexscaves.client.model.FerrouslimeModel;
import com.pride.alexscaves.client.model.MagnetronModel;
import com.pride.alexscaves.entity.BoundroidEntity;
import com.pride.alexscaves.entity.BoundroidWinchEntity;
import com.pride.alexscaves.entity.FerrouslimeEntity;
import com.pride.alexscaves.entity.MagnetronEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/** Renderers with extra geometry: ferrouslime gel + heads, magnetron block body + arcs, boundroid chain. */
public final class MagneticExtrasRenderers {
    private MagneticExtrasRenderers() {}

    public static class Ferrouslime extends ACMobRenderer<FerrouslimeEntity> {
        public Ferrouslime(RenderManager rm) { super(rm, new FerrouslimeModel(), 0.5F, e -> "ferrouslime"); glow(e -> "ferrouslime_eyes"); }

        @Override
        public void doRender(FerrouslimeEntity e, double x, double y, double z, float yaw, float pt) {
            float age = e.ticksExisted + pt;
            float orbit = e.getSlimeSize(pt) * 0.1F;
            float bodyYaw = e.prevRenderYawOffset + (e.renderYawOffset - e.prevRenderYawOffset) * pt;
            for (int i = 1; i <= e.getHeadCount(); i++) {
                Vec3d v = e.getHeadOffsetPos(i);
                if (i > e.prevHeadCount) v = v.scale(e.getMergeProgress(pt));
                double hx = v.x + orbit * Math.sin(i + age * 0.05F), hy = v.y + orbit * Math.sin(2 + i + age * 0.1F), hz = v.z + orbit * Math.cos(i + age * 0.035F);
                super.doRender(e, x + hx, y + hy + 0.2 + e.height * 0.5 - 0.35, z + hz, yaw, pt);
            }
            // magnetic gel (rendertype_ferrouslime_gel): translucent, unculled, tiled gel texture whose vertices wobble with
            // the shader's offsets (cos x, |sin y|, -sin z) * 0.12; subdivided so the wobble ripples across the faces
            float gel = e.getSlimeSize(pt) - 0.2F;
            float anim = (e.world.getTotalWorldTime() % 24000L + pt) / 24000F * 3000F;
            double wx = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt, wy = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt + 0.2 + e.height * 0.5, wz = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
            boolean hurt = e.hurtTime > 0 || e.deathTime > 0;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 0.2 + e.height * 0.5, z);
            bindTexture(tex("ferrouslime_gel"));
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            GlStateManager.disableLighting();
            int light = e.getBrightnessForRender();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
            gelCube(gel, anim, wx, wy, wz, 1F, hurt ? 0.04F : 1F, 1F);
            // magnetic sheen: a slightly larger additive shell (approximates the shader's specular glint)
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            gelCube(gel * 1.06F, anim + 0.7F, wx, wy, wz, 0.18F, 0.25F, 0.35F);
            GlStateManager.depthMask(true);
            // attack spikes (renderGelSpikes): eight wobbling triangles thrust out while it lunges
            float len = (gel + 1) * MathHelper.sin(e.getSwingProgress(pt) * (float) Math.PI);
            if (len > 0.01F) {
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
                bindTexture(tex("ferrouslime_gel"));
                float t = e.ticksExisted + pt;
                for (int i = 0; i < 8; i++) {
                    GlStateManager.pushMatrix();
                    GlStateManager.rotate(i * 45, 0, 1, 0);
                    float w = 20 * MathHelper.sin(i * 2.3F + t * 0.4F);
                    GlStateManager.rotate(w, 1, 0, 0);
                    GlStateManager.rotate(w, 0, 0, 1);
                    float off = gel * 0.25F, wd = gel * 0.25F;
                    BufferBuilder bb = Tessellator.getInstance().getBuffer();
                    bb.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR);
                    float g = hurt ? 0.04F : 1F;
                    bb.pos(0, 0, off + len).tex(0, 0).color(1F, g, g, 1F).endVertex();
                    bb.pos(0, wd, off).tex(wd, len).color(1F, g, g, 1F).endVertex();
                    bb.pos(0, -wd, off).tex(0, len).color(1F, g, g, 1F).endVertex();
                    Tessellator.getInstance().draw();
                    net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
                    GlStateManager.popMatrix();
                }
            }
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.popMatrix();
        }

        private static final int GEL_STEPS = 4;

        /** Cube of side s centred on the origin, each face a GEL_STEPS grid, vertices displaced like the gel vertex shader. */
        private static void gelCube(float s, float anim, double wx, double wy, double wz, float alpha, float gb, float rb) {
            float h = s / 2;
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                int axis = face / 2;
                float sign = face % 2 == 0 ? -h : h;
                for (int i = 0; i < GEL_STEPS; i++) for (int j = 0; j < GEL_STEPS; j++) {
                    float[][] c = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                    for (float[] q : c) {
                        float u = -h + s * q[0] / GEL_STEPS, v = -h + s * q[1] / GEL_STEPS;
                        float px = axis == 0 ? sign : u, py = axis == 1 ? sign : (axis == 0 ? u : v), pz = axis == 2 ? sign : v;
                        if (axis == 0) { py = u; pz = v; }
                        double ax = wx + px, ay = wy + py, az = wz + pz;
                        px += (float) Math.cos(ax + anim) * 0.12F;
                        py += Math.abs((float) Math.sin(ay + anim + 1.4)) * 0.12F;
                        pz += -(float) Math.sin(az + anim) * 0.12F;
                        b.pos(px, py, pz).tex(q[0] / GEL_STEPS * s, q[1] / GEL_STEPS * s).color(rb, gb, gb, alpha).endVertex();
                    }
                }
            }
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        }
    }

    public static class Magnetron extends ACMobRenderer<MagnetronEntity> {
        private static final java.util.Map<Integer, java.util.List<java.util.List<Vec3d>>> ARCS = new java.util.HashMap<>();
        private static final java.util.Map<Integer, Integer> ARC_STAMP = new java.util.HashMap<>();
        public Magnetron(RenderManager rm) { super(rm, new MagnetronModel(), 0.8F, e -> "magnetron");
            // MagnetronRenderer.LayerGlow: blue (sin) and red (cos) glows breathe against each other, eyes steady
            glow(e -> "magnetron_glow_blue", (e, age) -> MathHelper.sin(age * 0.1F) * 0.5F + 0.5F);
            glow(e -> "magnetron_glow_red", (e, age) -> MathHelper.cos(age * 0.1F) * 0.5F + 0.5F);
            glow(e -> "magnetron_glow_eyes");
        }

        /** Joint offsets (blocks) for the formed body: shoulders, elbows, hands, knees, feet (left/right). */
        private static final float[][] JOINTS = {{0.9F, 2.1F, 0}, {-0.9F, 2.1F, 0}, {1.3F, 1.4F, 0.2F}, {-1.3F, 1.4F, 0.2F}, {1.4F, 0.7F, 0.6F}, {-1.4F, 0.7F, 0.6F},
                {0.5F, 0.9F, 0}, {-0.5F, 0.9F, 0}, {0.5F, 0F, 0}, {-0.5F, 0F, 0}};

        @Override
        public void doRender(MagnetronEntity e, double x, double y, double z, float yaw, float pt) {
            float form = e.getFormProgress(pt);
            float lift = form * 1.6F;
            super.doRender(e, x, y + lift, z, yaw, pt);
            if (form <= 0) return;
            float bodyYaw = e.prevRenderYawOffset + (e.renderYawOffset - e.prevRenderYawOffset) * pt;
            float walk = e.limbSwing - e.limbSwingAmount * (1F - pt), walkAmt = Math.min(1F, e.prevLimbSwingAmount + (e.limbSwingAmount - e.prevLimbSwingAmount) * pt);
            float punch = e.getPunchProgress(pt);
            Vec3d[] pos = new Vec3d[JOINTS.length];
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-bodyYaw, 0, 1, 0);
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            for (int i = 0; i < JOINTS.length; i++) {
                float[] j = JOINTS[i];
                boolean left = i % 2 == 0;
                float swing = MathHelper.cos(walk * 0.6F + (left ? 0 : (float) Math.PI)) * walkAmt;
                float jx = j[0] * form, jy = j[1] * form + (i >= 6 ? 0 : lift * 0.3F), jz = j[2] * form;
                if (i >= 6) jz += swing * (i >= 8 ? 0.6F : 0.3F);
                else if (i >= 2) jz -= swing * 0.3F + (left ? punch * 1.4F : 0);
                pos[i] = new Vec3d(jx, jy, jz);
                IBlockState s = e.getPartState(i);
                if (s == null) continue;
                GlStateManager.pushMatrix();
                GlStateManager.translate(jx, jy + 0.3F, jz);
                float sc = i >= 4 && i < 6 ? 0.55F : 0.5F;
                GlStateManager.scale(sc, sc, sc);
                GlStateManager.translate(-0.5, -0.5, 0.5);
                Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(s, 1F);
                GlStateManager.popMatrix();
            }
            // magnetic arcs between joints and the core: Citadel-style bolts, re-rolled every other tick
            Vec3d core = new Vec3d(0, lift + 0.6, 0);
            int[][] links = {{0, 2}, {2, 4}, {1, 3}, {3, 5}, {6, 8}, {7, 9}};
            int stamp = e.ticksExisted / 2;
            java.util.List<java.util.List<Vec3d>> arcs = ARCS.get(e.getEntityId());
            if (arcs == null || ARC_STAMP.getOrDefault(e.getEntityId(), -1) != stamp) {
                arcs = new java.util.ArrayList<>();
                for (int k = 0; k < 10; k++) {
                    Vec3d a, c;
                    if (k < 4) { a = core; c = pos[k < 2 ? k : k + 4]; } else { int[] l = links[k - 4]; a = pos[l[0]]; c = pos[l[1]]; }
                    if (a == null || c == null) { arcs.add(null); continue; }
                    boolean blue = k % 2 == 1;
                    arcs.add(LightningBolt.magnetic(a.addVector(0, 0.3, 0), c.addVector(0, 0.3, 0), blue ? 0.1F : 0.8F, 0.1F, blue ? 0.8F : 0.1F, 0.3F).size(0.12F).generate());
                }
                ARCS.put(e.getEntityId(), arcs);
                ARC_STAMP.put(e.getEntityId(), stamp);
                if (ARCS.size() > 64) { ARCS.clear(); ARC_STAMP.clear(); }
            }
            LightningBolt.beginAdditive();
            for (int k = 0; k < arcs.size(); k++) {
                if (arcs.get(k) == null) continue;
                boolean blue = k % 2 == 1;
                LightningBolt.draw(arcs.get(k), 0.5F, 0.5F, blue ? 0.1F : 0.8F, 0.1F, blue ? 0.8F : 0.1F, 0.3F * form);
                LightningBolt.draw(arcs.get(k), 0.5F, 0.5F, 1F, 1F, 1F, 0.15F * form);
            }
            LightningBolt.endAdditive();
            GlStateManager.popMatrix();
        }
    }

    public static class Winch extends ACMobRenderer<BoundroidWinchEntity> {
        private static final net.minecraft.util.ResourceLocation CHAIN = tex("boundroid_winch");

        public Winch(RenderManager rm) { super(rm, new BoundroidWinchModel(), 0.3F, e -> "boundroid_winch"); glow(e -> "boundroid_winch_glow"); }

        @Override
        public void doRender(BoundroidWinchEntity e, double x, double y, double z, float yaw, float pt) {
            super.doRender(e, x, y, z, yaw, pt);
            Entity head = e.getHead();
            if (!(head instanceof BoundroidEntity)) return;
            double hx = head.prevPosX + (head.posX - head.prevPosX) * pt - (e.prevPosX + (e.posX - e.prevPosX) * pt);
            double hy = head.prevPosY + (head.posY - head.prevPosY) * pt - (e.prevPosY + (e.posY - e.prevPosY) * pt) + head.height;
            double hz = head.prevPosZ + (head.posZ - head.prevPosZ) * pt - (e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
            // iron chain links from the winch drum down to the head
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 0.3, z);
            GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            GlStateManager.disableLighting();
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            double len = Math.sqrt(hx * hx + (hy - 0.3) * (hy - 0.3) + hz * hz);
            int links = Math.max(1, (int) (len / 0.25));
            GL11.glLineWidth(4F);
            b.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < links; i++) {
                double f0 = i / (double) links, f1 = (i + 0.7) / links;
                float c = i % 2 == 0 ? 0.35F : 0.5F;
                b.pos(hx * f0, (hy - 0.3) * f0, hz * f0).color(c, c, c + 0.05F, 1F).endVertex();
                b.pos(hx * f1, (hy - 0.3) * f1, hz * f1).color(c, c, c + 0.05F, 1F).endVertex();
            }
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
            GL11.glLineWidth(1F);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            GlStateManager.popMatrix();
        }
    }
}
