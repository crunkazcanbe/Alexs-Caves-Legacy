package com.pride.alexscaves.client.model;

import com.pride.alexscaves.citadel.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.world.ACMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;



public class ACBoatChestModel extends AdvancedEntityModel {
    private final AdvancedModelBox chest;

    public ACBoatChestModel() {
        texWidth = 64;
        texHeight = 64;

        chest = new AdvancedModelBox(this);
        chest.setRotationPoint(2.0F, 24.0F, 0.0F);
        chest.setTextureOffset(0, 18).addBox(-8.0F, -7.0F, -6.0F, 12.0F, 7.0F, 12.0F, 0.0F, false);
        chest.setTextureOffset(0, 0).addBox(-8.0F, -12.0F, -6.0F, 12.0F, 5.0F, 12.0F, 0.0F, false);
        chest.setTextureOffset(0, 1).addBox(-3.0F, -9.0F, -7.0F, 2.0F, 3.0F, 1.0F, 0.0F, false);
        this.updateDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> parts() {
        return ImmutableList.of(chest);
    }

    @Override
    public void setupAnim(Entity entity, float v, float v1, float v2, float v3, float v4) {
        this.resetToDefaultPose();
    }

    @Override
    public Iterable<AdvancedModelBox> getAllParts() {
        return ImmutableList.of(chest);
    }

}