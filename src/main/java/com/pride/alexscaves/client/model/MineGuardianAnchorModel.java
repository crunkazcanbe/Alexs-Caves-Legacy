package com.pride.alexscaves.client.model;

import com.pride.alexscaves.citadel.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.biome.abyssal.*;
import com.pride.alexscaves.world.ACMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;



public class MineGuardianAnchorModel extends AdvancedEntityModel<MineGuardianAnchorEntity> {
    private final AdvancedModelBox anchor;
    private final AdvancedModelBox cube_r1;
    private final AdvancedModelBox cube_r2;

    public MineGuardianAnchorModel() {
        texWidth = 64;
        texHeight = 64;

        anchor = new AdvancedModelBox(this);
        anchor.setRotationPoint(0.0F, -1.75F, 0.0F);
        anchor.setTextureOffset(0, 0).addBox(-6.0F, -4.0F, 0.0F, 12.0F, 14.0F, 0.0F, 0.0F, false);
        anchor.setTextureOffset(0, 14).addBox(-2.0F, 4.0F, -2.0F, 4.0F, 16.0F, 4.0F, 0.0F, false);

        cube_r1 = new AdvancedModelBox(this);
        cube_r1.setRotationPoint(0.0F, 23.0F, 0.0F);
        anchor.addChild(cube_r1);
        setRotateAngle(cube_r1, 0.0F, 0.0F, -0.7854F);
        cube_r1.setTextureOffset(24, 0).addBox(1.0F, -15.0F, -2.0F, 3.0F, 3.0F, 4.0F, 0.0F, true);
        cube_r1.setTextureOffset(16, 26).addBox(-2.0F, -15.0F, -2.0F, 3.0F, 11.0F, 4.0F, 0.0F, true);

        cube_r2 = new AdvancedModelBox(this);
        cube_r2.setRotationPoint(0.0F, 23.0F, 0.0F);
        anchor.addChild(cube_r2);
        setRotateAngle(cube_r2, 0.0F, 0.0F, 0.7854F);
        cube_r2.setTextureOffset(24, 0).addBox(-4.0F, -15.0F, -2.0F, 3.0F, 3.0F, 4.0F, 0.0F, false);
        cube_r2.setTextureOffset(16, 26).addBox(-1.0F, -15.0F, -2.0F, 3.0F, 11.0F, 4.0F, 0.0F, false);
        cube_r2.setTextureOffset(16, 14).addBox(-4.0F, -4.0F, -3.0F, 6.0F, 6.0F, 6.0F, 0.0F, false);
        this.updateDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> parts() {
        return ImmutableList.of(anchor);
    }

    @Override
    public void setupAnim(MineGuardianAnchorEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetToDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> getAllParts() {
        return ImmutableList.of(cube_r1, cube_r2, anchor);
    }

    /** Chain fixing point in entity space (the anchor never rotates in 1.12, so a plain offset). */
    public Vec3d getChainPosition(Vec3d offsetIn) {
        return new Vec3d(offsetIn.x + anchor.rotationPointX / 16F, -(offsetIn.y + anchor.rotationPointY / 16F) + 0.6F, offsetIn.z + anchor.rotationPointZ / 16F);
    }
}
