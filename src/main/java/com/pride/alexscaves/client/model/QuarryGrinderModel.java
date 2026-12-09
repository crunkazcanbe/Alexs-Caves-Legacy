package com.pride.alexscaves.client.model;

import com.pride.alexscaves.citadel.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.world.ACMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;



public class QuarryGrinderModel extends AdvancedEntityModel {
    private final AdvancedModelBox spinner;

    public QuarryGrinderModel() {
        texWidth = 64;
        texHeight = 64;

        spinner = new AdvancedModelBox(this);
        spinner.setRotationPoint(0.0F, 16.0F, -1.0F);
        spinner.setTextureOffset(0, 16).addBox(-6.0F, -4.0F, -4.0F, 12.0F, 8.0F, 8.0F, 0.0F, false);
        spinner.setTextureOffset(0, 0).addBox(-6.0F, -4.0F, -4.0F, 12.0F, 8.0F, 8.0F, 0.5F, false);
        this.updateDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> parts() {
        return ImmutableList.of(spinner);
    }

    @Override
    public void setupAnim(Entity entity, float spin, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetToDefaultPose();
        spinner.rotateAngleX -= spin * 0.5F;
    }

    @Override
    public Iterable<AdvancedModelBox> getAllParts() {
        return ImmutableList.of(spinner);
    }


}