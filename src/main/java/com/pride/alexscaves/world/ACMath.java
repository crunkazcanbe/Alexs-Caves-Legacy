package com.pride.alexscaves.world;

import com.pride.alexscaves.citadel.Animation;
import net.minecraft.util.math.MathHelper;

/** Bits of Alex's Caves' ACMath used by the port. */
public final class ACMath {
    private ACMath() {}

    public static float smin(float a, float b, float k) {
        float h = Math.max(k - Math.abs(a - b), 0.0F) / k;
        return Math.min(a, b) - h * h * k * (1.0F / 4.0F);
    }

    public static float sampleNoise2D(int x, int z, float rate) {
        return (float) ACSimplexNoise.noise((x + rate) / rate, (z + rate) / rate);
    }

    public static float sampleNoise3D(int x, int y, int z, float rate) {
        return (float) ACSimplexNoise.noise((x + rate) / rate, (y + rate) / rate, (z + rate) / rate);
    }

    public static float sampleNoise3D(float x, float y, float z, float rate) {
        return (float) ACSimplexNoise.noise((x + rate) / rate, (y + rate) / rate, (z + rate) / rate);
    }

    public static float lerp(float t, float a, float b) { return a + t * (b - a); }

    public static float approachDegrees(float from, float to, float step) {
        float d = MathHelper.wrapDegrees(to - from);
        return from + MathHelper.clamp(d, -step, step);
    }

    public static float cullAnimationTick(int tick, float amplitude, Animation animation, float partialTick, int startOffset) {
        return cullAnimationTick(tick, amplitude, animation, partialTick, startOffset, animation.getDuration() - startOffset);
    }

    public static float cullAnimationTick(int tick, float amplitude, Animation animation, float partialTick, int startOffset, int endOffset) {
        float i = MathHelper.clamp(tick + partialTick - startOffset, 0, endOffset);
        float f = (float) Math.sin((i / (float) (endOffset)) * Math.PI) * amplitude;
        return smin(f, 1.0F, 0.1F);
    }

    public static float walkValue(float limbSwing, float limbSwingAmount, float speed, float offset, float degree, boolean inverse) {
        return (float) ((Math.cos(limbSwing * speed + offset) * degree * limbSwingAmount) * (inverse ? -1 : 1));
    }

    public static float approach(float from, float to, float step) {
        return from < to ? Math.min(from + step, to) : Math.max(from - step, to);
    }
}
