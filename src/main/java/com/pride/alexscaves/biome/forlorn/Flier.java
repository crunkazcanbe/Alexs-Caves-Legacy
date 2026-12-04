package com.pride.alexscaves.biome.forlorn;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Smooth flying steering + the flight pitch/roll the gloomoth and vesper models lean with. */
final class Flier {
    float pitch, prevPitch, roll, prevRoll;
    private float lastYaw;

    void tick(EntityLiving e) {
        prevPitch = pitch; prevRoll = roll;
        pitch = pitch + (MathHelper.clamp((float) e.motionY * 2.5F * -(180F / (float) Math.PI), -60, 60) - pitch) * 0.3F;
        float yawDiff = MathHelper.wrapDegrees(e.rotationYaw - lastYaw);
        roll = roll + (MathHelper.clamp(yawDiff * 3F, -45, 45) - roll) * 0.25F;
        lastYaw = e.rotationYaw;
    }

    /** Accelerate toward a point, turning the body to face the flight direction. */
    static void steer(EntityLiving e, Vec3d to, double accel) {
        Vec3d d = to.subtract(e.getPositionVector());
        double len = d.lengthVector();
        if (len < 0.05) return;
        Vec3d m = d.scale(accel / len);
        e.motionX += m.x; e.motionY += m.y; e.motionZ += m.z;
        float yaw = (float) (MathHelper.atan2(e.motionZ, e.motionX) * 180 / Math.PI) - 90F;
        e.rotationYaw = ForlornMob.approachDegrees(e.rotationYaw, yaw, 12F);
        e.renderYawOffset = e.rotationYaw;
    }

    float pitch(float pt) { return prevPitch + (pitch - prevPitch) * pt; }
    float roll(float pt) { return prevRoll + (roll - prevRoll) * pt; }
}
