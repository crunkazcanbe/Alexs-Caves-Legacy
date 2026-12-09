package com.pride.alexscaves.client.model;

import com.google.common.collect.ImmutableList;
import com.pride.alexscaves.citadel.AdvancedEntityModel;
import com.pride.alexscaves.citadel.AdvancedModelBox;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/** The 3D Cave Compendium (original CaveBookModel, same boxes / open + page-flip animation). */
public class CaveBookModel extends AdvancedEntityModel<Entity> {
    public static final float MOUSE_LEAN_THRESHOLD = 0.75F;
    private final AdvancedModelBox root, spine, lcover, lpageStack, rcover, rpageStack, rpageOpen, pageFlip;

    public CaveBookModel() {
        texWidth = 128;
        texHeight = 128;
        root = new AdvancedModelBox(this);
        root.setRotationPoint(0.0F, 24.0F, 0.0F);
        spine = new AdvancedModelBox(this);
        root.addChild(spine);
        spine.setTextureOffset(0, 49).addBox(-1.0F, -0.5F, -8.0F, 2.0F, 1.0F, 16.0F, 0.0F, false);
        lcover = new AdvancedModelBox(this);
        lcover.setRotationPoint(0.5F, 0.0F, 0.0F);
        root.addChild(lcover);
        lcover.setTextureOffset(0, 32).addBox(-0.5F, -1.0F, -8.0F, 13.0F, 1.0F, 16.0F, 0.0F, false);
        lpageStack = new AdvancedModelBox(this);
        lpageStack.setRotationPoint(0.5F, 0.0F, 0.0F);
        lcover.addChild(lpageStack);
        lpageStack.setTextureOffset(0, 16).addBox(-1.0F, -3.0F, -7.0F, 12.0F, 2.0F, 14.0F, 0.01F, false);
        lpageStack.setTextureOffset(-16, 0).addBox(-1.0F, -4.0F, -8.0F, 13.0F, 1.0F, 16.0F, 0.01F, false);
        rcover = new AdvancedModelBox(this);
        rcover.setRotationPoint(-0.5F, 0.0F, 0.0F);
        root.addChild(rcover);
        rcover.setTextureOffset(0, 32).addBox(-12.5F, -1.0F, -8.0F, 13.0F, 1.0F, 16.0F, 0.0F, true);
        rpageStack = new AdvancedModelBox(this);
        rpageStack.setRotationPoint(-0.5F, 0.0F, 0.0F);
        rcover.addChild(rpageStack);
        rpageStack.setTextureOffset(0, 16).addBox(-11.0F, -3.0F, -7.0F, 12.0F, 2.0F, 14.0F, 0.0F, true);
        rpageStack.setTextureOffset(-16, 0).addBox(-12.0F, -4.0F, -8.0F, 13.0F, 1.0F, 16.0F, 0.0F, true);
        rpageOpen = new AdvancedModelBox(this);
        rpageOpen.setRotationPoint(0.5F, -3.0F, 0.0F);
        rcover.addChild(rpageOpen);
        setRotateAngle(rpageOpen, 0.0F, 0.0F, 0.1309F);
        pageFlip = new AdvancedModelBox(this);
        pageFlip.setRotationPoint(0.0F, -3.0F, 0.0F);
        root.addChild(pageFlip);
        setRotateAngle(pageFlip, 0.0F, 0.0F, -1.5708F);
        pageFlip.setTextureOffset(-16, 0).addBox(0.0F, -1.0F, -8.0F, 13.0F, 1.0F, 16.0F, 0.0F, false);
        updateDefaultPose();
    }

    @Override public Iterable<AdvancedModelBox> parts() { return ImmutableList.of(root); }
    @Override public Iterable<AdvancedModelBox> getAllParts() { return ImmutableList.of(root, rcover, lcover, rpageOpen, rpageStack, lpageStack, pageFlip, spine); }

    /** limbSwing = open amount, limbSwingAmount = page angle, netHeadYaw/headPitch = book tilt X/Z (degrees). */
    @Override
    public void setupAnim(Entity entity, float openAmount, float pageAngle, float pageUp, float bookRotateX, float bookRotateY) {
        resetToDefaultPose();
        float close = 1F - openAmount;
        progressRotationPrev(lcover, close, 0F, 0F, (float) Math.toRadians(-90F), 1F);
        progressRotationPrev(rcover, close, 0F, 0F, (float) Math.toRadians(90F), 1F);
        progressPositionPrev(lcover, close, 1.75F, 0, 0, 1F);
        progressPositionPrev(rcover, close, -1.75F, 0, 0, 1F);
        progressRotationPrev(root, close, 0F, 0, (float) Math.toRadians(-90F), 1F);
        root.rotateAngleX += (float) Math.toRadians(bookRotateX);
        root.rotateAngleZ += (float) Math.toRadians(bookRotateY);
        lcover.setScale(1.0F + close * 0.01F, 1.0F + close * 0.01F, 1.0F + close * 0.01F);
        pageFlip.showModel = openAmount >= 1.0F;
        if (pageFlip.showModel) pageFlip.rotateAngleZ = lcover.rotateAngleZ - pageAngle;
    }

    /** Page corner lifts and wobbles when the mouse hovers the outer edge of a page (original mouseOver). */
    public void mouseOver(float leanX, float ageInTicks, float flipAmount, boolean canGoLeft, boolean canGoRight) {
        float wobble = (float) ((Math.sin(ageInTicks * 0.2F) + 1F) * 0.5F) * (1F - flipAmount);
        if (flipAmount != 0) return;
        if (leanX < -MOUSE_LEAN_THRESHOLD && canGoLeft) {
            float c = MathHelper.clamp((leanX + MOUSE_LEAN_THRESHOLD) * 8, -1.0F, 0);
            pageFlip.rotateAngleZ = lcover.rotateAngleZ + c * (float) Math.toRadians(wobble * 15F);
        }
        if (leanX > MOUSE_LEAN_THRESHOLD && canGoRight) {
            float c = MathHelper.clamp((leanX - MOUSE_LEAN_THRESHOLD) * 8, 0.0F, 1.0F);
            pageFlip.rotateAngleZ = lcover.rotateAngleZ + (float) Math.PI + c * (float) Math.toRadians(wobble * 15F);
        }
    }

    /** GL transform onto a page: 0 = left page stack, 1 = right page stack, 2 = the flipping page. */
    public void translateToPage(int kind) {
        float s = 0.0625F;
        root.translateAndRotate(s);
        if (kind == 0) { lcover.translateAndRotate(s); lpageStack.translateAndRotate(s); }
        else if (kind == 1) { rcover.translateAndRotate(s); rpageStack.translateAndRotate(s); }
        else pageFlip.translateAndRotate(s);
    }
}
