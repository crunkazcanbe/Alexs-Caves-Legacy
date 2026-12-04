package com.pride.alexscaves.client.model;

import com.pride.alexscaves.citadel.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.world.ACMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;



public class FerrouslimeModel extends AdvancedEntityModel<FerrouslimeEntity> {

    private final AdvancedModelBox ferrouslime;

    public FerrouslimeModel() {
        texWidth = 32;
        texHeight = 32;
        ferrouslime = new AdvancedModelBox(this);
        ferrouslime.setRotationPoint(0.0F, 0.0F, 0.0F);
        ferrouslime.setTextureOffset(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, 0.0F, false);
        ferrouslime.setTextureOffset(0, 12).addBox(-3.5F, 0.0F, -3.5F, 2.0F, 2.0F, 2.0F, 0.0F, false);
        ferrouslime.setTextureOffset(0, 12).addBox(1.5F, 0.0F, -3.5F, 2.0F, 2.0F, 2.0F, 0.0F, false);
        ferrouslime.setTextureOffset(0, 12).addBox(-1.0F, -3.5F, -3.5F, 2.0F, 2.0F, 2.0F, 0.0F, false);
        this.updateDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> parts() {
        return ImmutableList.of(ferrouslime);
    }

    @Override
    public void setupAnim(FerrouslimeEntity ferrouslimeEntity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetToDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> getAllParts() {
        return ImmutableList.of(ferrouslime);
    }

}
