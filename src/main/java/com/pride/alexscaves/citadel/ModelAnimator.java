package com.pride.alexscaves.citadel;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;

/** 1.12 port of Citadel's ModelAnimator (Alexthe666, LGPL-3.0). */
@SideOnly(Side.CLIENT)
public class ModelAnimator {
    private int tempTick, prevTempTick;
    private boolean correctAnimation;
    private IAnimatedEntity entity;
    private final HashMap<AdvancedModelBox, float[]> transformMap = new HashMap<>();
    private final HashMap<AdvancedModelBox, float[]> prevTransformMap = new HashMap<>();

    public static ModelAnimator create() { return new ModelAnimator(); }
    public IAnimatedEntity getEntity() { return entity; }

    public void update(IAnimatedEntity entity) {
        tempTick = prevTempTick = 0;
        correctAnimation = false;
        this.entity = entity;
        transformMap.clear();
        prevTransformMap.clear();
    }

    public boolean setAnimation(Animation animation) {
        tempTick = prevTempTick = 0;
        correctAnimation = entity.getAnimation() == animation;
        return correctAnimation;
    }

    public void startKeyframe(int duration) {
        if (!correctAnimation) return;
        prevTempTick = tempTick;
        tempTick += duration;
    }

    public void setStaticKeyframe(int duration) { startKeyframe(duration); endKeyframe(true); }
    public void resetKeyframe(int duration) { startKeyframe(duration); endKeyframe(); }

    public void rotate(AdvancedModelBox box, float x, float y, float z) {
        if (!correctAnimation) return;
        float[] t = get(box); t[0] += x; t[1] += y; t[2] += z;
    }

    public void move(AdvancedModelBox box, float x, float y, float z) {
        if (!correctAnimation) return;
        float[] t = get(box); t[3] += x; t[4] += y; t[5] += z;
    }

    private float[] get(AdvancedModelBox box) { return transformMap.computeIfAbsent(box, b -> new float[6]); }

    public void endKeyframe() { endKeyframe(false); }

    private void endKeyframe(boolean stationary) {
        if (!correctAnimation) return;
        int animationTick = entity.getAnimationTick();
        if (animationTick >= prevTempTick && animationTick < tempTick) {
            if (stationary) {
                for (java.util.Map.Entry<AdvancedModelBox, float[]> e : prevTransformMap.entrySet()) apply(e.getKey(), e.getValue(), 1F);
            } else {
                Minecraft mc = Minecraft.getMinecraft();
                float frameTime = mc.isGamePaused() ? 0.0F : mc.getRenderPartialTicks();
                float tick = (animationTick - prevTempTick + frameTime) / (tempTick - prevTempTick);
                float inc = MathHelper.sin((float) (tick * Math.PI / 2.0F)), dec = 1.0F - inc;
                for (java.util.Map.Entry<AdvancedModelBox, float[]> e : prevTransformMap.entrySet()) apply(e.getKey(), e.getValue(), dec);
                for (java.util.Map.Entry<AdvancedModelBox, float[]> e : transformMap.entrySet()) apply(e.getKey(), e.getValue(), inc);
            }
        }
        if (!stationary) {
            prevTransformMap.clear();
            prevTransformMap.putAll(transformMap);
            transformMap.clear();
        }
    }

    private static void apply(AdvancedModelBox box, float[] t, float f) {
        box.rotateAngleX += f * t[0]; box.rotateAngleY += f * t[1]; box.rotateAngleZ += f * t[2];
        box.rotationPointX += f * t[3]; box.rotationPointY += f * t[4]; box.rotationPointZ += f * t[5];
    }
}
