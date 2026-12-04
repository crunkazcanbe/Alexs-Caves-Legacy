package com.pride.alexscaves.citadel;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.12 port of Citadel's AdvancedModelBox (gegy1000 / AlexModGuy, LGPL-3.0): float-sized boxes,
 * default pose, walk/swing/flap/bob helpers, scale with optional child scaling. Same field names as
 * Citadel so Alex's Caves model code ports nearly line for line.
 */
@SideOnly(Side.CLIENT)
public class AdvancedModelBox {
    public float defaultRotationX, defaultRotationY, defaultRotationZ;
    public float defaultPositionX, defaultPositionY, defaultPositionZ;
    public float scaleX = 1.0F, scaleY = 1.0F, scaleZ = 1.0F;
    public int textureOffsetX, textureOffsetY;
    public boolean scaleChildren;
    public float rotationPointX, rotationPointY, rotationPointZ;
    public float rotateAngleX, rotateAngleY, rotateAngleZ;
    public float offsetX, offsetY, offsetZ;
    public boolean mirror;
    public boolean showModel = true;
    public String boxName = "";
    private final AdvancedEntityModel<?> model;
    private AdvancedModelBox parent;
    private final List<float[]> boxes = new ArrayList<>();
    private final List<Object> boxMirror = new ArrayList<>();
    public final List<AdvancedModelBox> childModels = new ArrayList<>();
    private float textureWidth, textureHeight;
    private int displayList;
    private boolean compiled;

    public AdvancedModelBox(AdvancedEntityModel<?> model, String name) {
        this.model = model;
        this.textureWidth = model.texWidth;
        this.textureHeight = model.texHeight;
        this.boxName = name;
    }

    public AdvancedModelBox(AdvancedEntityModel<?> model) { this(model, (String) null); }

    public AdvancedModelBox(AdvancedEntityModel<?> model, int u, int v) {
        this(model);
        setTextureOffset(u, v);
    }

    public AdvancedModelBox setTexSize(int w, int h) { textureWidth = w; textureHeight = h; return this; }

    public AdvancedModelBox setTextureOffset(int u, int v) { textureOffsetX = u; textureOffsetY = v; return this; }

    public AdvancedModelBox addBox(float x, float y, float z, float w, float h, float d) { return addBox(x, y, z, w, h, d, 0F, mirror); }
    public AdvancedModelBox addBox(float x, float y, float z, float w, float h, float d, boolean mirrorIn) { return addBox(x, y, z, w, h, d, 0F, mirrorIn); }
    public AdvancedModelBox addBox(float x, float y, float z, float w, float h, float d, float delta) { return addBox(x, y, z, w, h, d, delta, mirror); }

    public AdvancedModelBox addBox(float x, float y, float z, float w, float h, float d, float delta, boolean mirrorIn) {
        boxes.add(new float[]{textureOffsetX, textureOffsetY, x, y, z, w, h, d, delta, mirrorIn ? 1 : 0});
        compiled = false;
        return this;
    }

    public void setShouldScaleChildren(boolean b) { scaleChildren = b; }
    public void setScale(float x, float y, float z) { scaleX = x; scaleY = y; scaleZ = z; }
    public void setScaleX(float s) { scaleX = s; }
    public void setScaleY(float s) { scaleY = s; }
    public void setScaleZ(float s) { scaleZ = s; }

    public void updateDefaultPose() {
        defaultRotationX = rotateAngleX; defaultRotationY = rotateAngleY; defaultRotationZ = rotateAngleZ;
        defaultPositionX = rotationPointX; defaultPositionY = rotationPointY; defaultPositionZ = rotationPointZ;
    }

    public void setPos(float x, float y, float z) { rotationPointX = x; rotationPointY = y; rotationPointZ = z; }
    public void setRotationPoint(float x, float y, float z) { setPos(x, y, z); }

    public void resetToDefaultPose() {
        rotateAngleX = defaultRotationX; rotateAngleY = defaultRotationY; rotateAngleZ = defaultRotationZ;
        rotationPointX = defaultPositionX; rotationPointY = defaultPositionY; rotationPointZ = defaultPositionZ;
    }

    public void addChild(AdvancedModelBox child) { childModels.add(child); child.parent = this; }
    public AdvancedModelBox getParent() { return parent; }
    public void setParent(AdvancedModelBox p) { parent = p; }
    public AdvancedEntityModel<?> getModel() { return model; }

    /** Applies this box's transform (and its parents') to the current GL matrix, e.g. to attach held items. */
    public void translateRotateWithParents(float scale) {
        if (parent != null) parent.translateRotateWithParents(scale);
        translateAndRotate(scale);
    }

    public void translateAndRotate(float scale) {
        GlStateManager.translate(offsetX + rotationPointX * scale, offsetY + rotationPointY * scale, offsetZ + rotationPointZ * scale);
        if (rotateAngleZ != 0F) GlStateManager.rotate(rotateAngleZ * (180F / (float) Math.PI), 0F, 0F, 1F);
        if (rotateAngleY != 0F) GlStateManager.rotate(rotateAngleY * (180F / (float) Math.PI), 0F, 1F, 0F);
        if (rotateAngleX != 0F) GlStateManager.rotate(rotateAngleX * (180F / (float) Math.PI), 1F, 0F, 0F);
        if (scaleX != 1F || scaleY != 1F || scaleZ != 1F) GlStateManager.scale(scaleX, scaleY, scaleZ);
    }

    public void render(float scale) {
        if (!showModel || (boxes.isEmpty() && childModels.isEmpty())) return;
        if (!compiled) compile(scale);
        GlStateManager.pushMatrix();
        translateAndRotate(scale);
        if (!boxes.isEmpty()) GlStateManager.callList(displayList);
        if (!scaleChildren && (scaleX != 1F || scaleY != 1F || scaleZ != 1F)) {
            GlStateManager.scale(1F / Math.max(scaleX, 0.0001F), 1F / Math.max(scaleY, 0.0001F), 1F / Math.max(scaleZ, 0.0001F));
        }
        for (AdvancedModelBox child : childModels) child.render(scale);
        GlStateManager.popMatrix();
    }

    private void compile(float scale) {
        if (displayList == 0) displayList = GLAllocation.generateDisplayLists(1);
        GlStateManager.glNewList(displayList, GL11.GL_COMPILE);
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        for (float[] b : boxes) drawBox(buf, b, scale);
        GlStateManager.glEndList();
        compiled = true;
    }

    // Box layout identical to Citadel TabulaModelRenderUtils.ModelBox / vanilla ModelBox, but with float sizes.
    private void drawBox(BufferBuilder buf, float[] b, float scale) {
        int u = (int) b[0], v = (int) b[1];
        float x = b[2], y = b[3], z = b[4], w = b[5], h = b[6], d = b[7], delta = b[8];
        boolean mir = b[9] > 0;
        float x2 = x + w, y2 = y + h, z2 = z + d;
        x -= delta; y -= delta; z -= delta; x2 += delta; y2 += delta; z2 += delta;
        if (mir) { float t = x2; x2 = x; x = t; }
        float[] p0 = {x, y, z}, p1 = {x2, y, z}, p2 = {x2, y2, z}, p3 = {x, y2, z};
        float[] p4 = {x, y, z2}, p5 = {x2, y, z2}, p6 = {x2, y2, z2}, p7 = {x, y2, z2};
        float u0 = u, u1 = u + d, u2 = u + d + w, u3 = u + d + w + w, u4 = u + d + w + d, u5 = u + d + w + d + w;
        float v0 = v, v1 = v + d, v2 = v + d + h;
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
        quad(buf, new float[][]{p5, p1, p2, p6}, u2, v1, u4, v2, 1, 0, 0, mir, scale);   // east
        quad(buf, new float[][]{p0, p4, p7, p3}, u0, v1, u1, v2, -1, 0, 0, mir, scale);  // west
        quad(buf, new float[][]{p5, p4, p0, p1}, u1, v0, u2, v1, 0, -1, 0, mir, scale);  // down
        quad(buf, new float[][]{p2, p3, p7, p6}, u2, v1, u3, v0, 0, 1, 0, mir, scale);   // up
        quad(buf, new float[][]{p1, p0, p3, p2}, u1, v1, u2, v2, 0, 0, -1, mir, scale);  // north
        quad(buf, new float[][]{p4, p5, p6, p7}, u4, v1, u5, v2, 0, 0, 1, mir, scale);   // south
        Tessellator.getInstance().draw();
    }

    private void quad(BufferBuilder buf, float[][] p, float ua, float va, float ub, float vb, float nx, float ny, float nz, boolean mir, float scale) {
        float tw = textureWidth, th = textureHeight;
        float[][] uv = {{ub / tw, va / th}, {ua / tw, va / th}, {ua / tw, vb / th}, {ub / tw, vb / th}};
        int[] order = mir ? new int[]{3, 2, 1, 0} : new int[]{0, 1, 2, 3};
        if (mir) nx = -nx;
        for (int i : order) {
            buf.pos(p[i][0] * scale, p[i][1] * scale, p[i][2] * scale).tex(uv[i][0], uv[i][1]).normal(nx, ny, nz).endVertex();
        }
    }

    private float calculateRotation(float speed, float degree, boolean invert, float offset, float weight, float f, float f1) {
        float ms = model.getMovementScale();
        float rotation = (MathHelper.cos(f * (speed * ms) + offset) * (degree * ms) * f1) + (weight * f1);
        return invert ? -rotation : rotation;
    }

    public void walk(float speed, float degree, boolean invert, float offset, float weight, float walk, float walkAmount) {
        rotateAngleX += calculateRotation(speed, degree, invert, offset, weight, walk, walkAmount);
    }

    public void flap(float speed, float degree, boolean invert, float offset, float weight, float flap, float flapAmount) {
        rotateAngleZ += calculateRotation(speed, degree, invert, offset, weight, flap, flapAmount);
    }

    public void swing(float speed, float degree, boolean invert, float offset, float weight, float swing, float swingAmount) {
        rotateAngleY += calculateRotation(speed, degree, invert, offset, weight, swing, swingAmount);
    }

    public void bob(float speed, float degree, boolean bounce, float f, float f1) {
        float ms = model.getMovementScale();
        degree *= ms; speed *= ms;
        float bob = (float) (Math.sin(f * speed) * f1 * degree - f1 * degree);
        if (bounce) bob = (float) -Math.abs(Math.sin(f * speed) * f1 * degree);
        rotationPointY += bob;
    }
}
