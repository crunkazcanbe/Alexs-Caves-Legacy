package com.pride.alexscaves.citadel;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** 1.12 port of Citadel's AdvancedEntityModel (gegy1000 / AlexModGuy, LGPL-3.0). */
@SideOnly(Side.CLIENT)
public abstract class AdvancedEntityModel<T extends Entity> extends ModelBase {
    private float movementScale = 1.0F;
    public int texWidth = 32;
    public int texHeight = 32;
    public boolean young;
    /** Baby look from the original renderToBuffer: whole model scaled + lifted, head enlarged (with children). */
    protected AdvancedModelBox babyHead;
    protected float babyScale = 0.5F, babyLift = 1.5F, babyHeadScale = 1.5F;
    /** Optional head pivot used only for babies (Atlatitan lowers its head). */
    protected float[] babyHeadPivot;

    public boolean handlesBaby() { return babyHead != null; }

    public void updateDefaultPose() { for (AdvancedModelBox b : getAllParts()) b.updateDefaultPose(); }
    public void resetToDefaultPose() { for (AdvancedModelBox b : getAllParts()) b.resetToDefaultPose(); }

    public abstract Iterable<AdvancedModelBox> getAllParts();
    public abstract Iterable<AdvancedModelBox> parts();
    public abstract void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch);

    @SuppressWarnings("unchecked")
    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        this.young = isChild;
        setupAnim((T) entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (young && babyHead != null) {
            float px = babyHead.rotationPointX, py = babyHead.rotationPointY, pz = babyHead.rotationPointZ;
            babyHead.setScale(babyHeadScale, babyHeadScale, babyHeadScale);
            babyHead.setShouldScaleChildren(true);
            if (babyHeadPivot != null) babyHead.setRotationPoint(babyHeadPivot[0], babyHeadPivot[1], babyHeadPivot[2]);
            GlStateManager.pushMatrix();
            GlStateManager.scale(babyScale, babyScale, babyScale);
            GlStateManager.translate(0, babyLift, 0);
            renderParts(scale);
            GlStateManager.popMatrix();
            babyHead.setScale(1, 1, 1);
            babyHead.setRotationPoint(px, py, pz);
        } else {
            renderParts(scale);
        }
    }

    protected void baby(AdvancedModelBox head, float scale, float lift, float headScale) {
        babyHead = head; babyScale = scale; babyLift = lift; babyHeadScale = headScale;
    }

    public void renderParts(float scale) { for (AdvancedModelBox b : parts()) b.render(scale); }

    public void faceTarget(float yaw, float pitch, float rotationDivisor, AdvancedModelBox... boxes) {
        float d = rotationDivisor * boxes.length;
        float yawAmount = yaw / (180.0F / (float) Math.PI) / d;
        float pitchAmount = pitch / (180.0F / (float) Math.PI) / d;
        for (AdvancedModelBox box : boxes) { box.rotateAngleY += yawAmount; box.rotateAngleX += pitchAmount; }
    }

    public void chainSwing(AdvancedModelBox[] boxes, float speed, float degree, double rootOffset, float swing, float swingAmount) {
        float offset = calculateChainOffset(rootOffset, boxes);
        for (int i = 0; i < boxes.length; i++) boxes[i].rotateAngleY += calculateChainRotation(speed, degree, swing, swingAmount, offset, i);
    }

    public void chainWave(AdvancedModelBox[] boxes, float speed, float degree, double rootOffset, float swing, float swingAmount) {
        float offset = calculateChainOffset(rootOffset, boxes);
        for (int i = 0; i < boxes.length; i++) boxes[i].rotateAngleX += calculateChainRotation(speed, degree, swing, swingAmount, offset, i);
    }

    public void chainFlap(AdvancedModelBox[] boxes, float speed, float degree, double rootOffset, float swing, float swingAmount) {
        float offset = calculateChainOffset(rootOffset, boxes);
        for (int i = 0; i < boxes.length; i++) boxes[i].rotateAngleZ += calculateChainRotation(speed, degree, swing, swingAmount, offset, i);
    }

    private float calculateChainRotation(float speed, float degree, float swing, float swingAmount, float offset, int i) {
        return MathHelper.cos(swing * (speed * movementScale) + offset * i) * swingAmount * (degree * movementScale);
    }

    private float calculateChainOffset(double rootOffset, AdvancedModelBox... boxes) {
        return (float) ((rootOffset * Math.PI) / (2 * boxes.length));
    }

    public float getMovementScale() { return movementScale; }
    public void setMovementScale(float s) { movementScale = s; }

    public void walk(AdvancedModelBox box, float speed, float degree, boolean invert, float offset, float weight, float walk, float walkAmount) { box.walk(speed, degree, invert, offset, weight, walk, walkAmount); }
    public void flap(AdvancedModelBox box, float speed, float degree, boolean invert, float offset, float weight, float flap, float flapAmount) { box.flap(speed, degree, invert, offset, weight, flap, flapAmount); }
    public void swing(AdvancedModelBox box, float speed, float degree, boolean invert, float offset, float weight, float swing, float swingAmount) { box.swing(speed, degree, invert, offset, weight, swing, swingAmount); }
    public void bob(AdvancedModelBox box, float speed, float degree, boolean bounce, float f, float f1) { box.bob(speed, degree, bounce, f, f1); }

    public float moveBox(float speed, float degree, boolean bounce, float f, float f1) {
        if (bounce) return -MathHelper.abs(MathHelper.sin(f * speed) * f1 * degree);
        return MathHelper.sin(f * speed) * f1 * degree - f1 * degree;
    }

    public void setRotateAngle(AdvancedModelBox m, float x, float y, float z) { m.rotateAngleX = x; m.rotateAngleY = y; m.rotateAngleZ = z; }

    public void progressRotation(AdvancedModelBox m, float p, float rx, float ry, float rz, float div) {
        m.rotateAngleX += p * (rx - m.defaultRotationX) / div;
        m.rotateAngleY += p * (ry - m.defaultRotationY) / div;
        m.rotateAngleZ += p * (rz - m.defaultRotationZ) / div;
    }

    public void progressRotationPrev(AdvancedModelBox m, float p, float rx, float ry, float rz, float div) {
        m.rotateAngleX += p * rx / div; m.rotateAngleY += p * ry / div; m.rotateAngleZ += p * rz / div;
    }

    public void progressPosition(AdvancedModelBox m, float p, float x, float y, float z, float div) {
        m.rotationPointX += p * (x - m.defaultPositionX) / div;
        m.rotationPointY += p * (y - m.defaultPositionY) / div;
        m.rotationPointZ += p * (z - m.defaultPositionZ) / div;
    }

    public void progressPositionPrev(AdvancedModelBox m, float p, float x, float y, float z, float div) {
        m.rotationPointX += p * x / div; m.rotationPointY += p * y / div; m.rotationPointZ += p * z / div;
    }
}
