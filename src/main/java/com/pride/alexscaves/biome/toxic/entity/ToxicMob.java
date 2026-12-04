package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.entity.IAnimatedMob;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/** Hostile Toxic Caves mob with Citadel animations (Gammaroach, Brainiac). */
public abstract class ToxicMob extends EntityMob implements IAnimatedMob {
    private Animation animation = NO_ANIMATION;
    private int animationTick;

    public ToxicMob(World w) { super(w); }

    @Override public int getAnimationTick() { return animationTick; }
    @Override public void setAnimationTick(int t) { animationTick = t; }
    @Override public Animation getAnimation() { return animation; }
    @Override public void setAnimation(Animation a) { animation = a == null ? NO_ANIMATION : a; }

    @Override
    public boolean tryAnimation(Animation a) {
        if (world.isRemote || getAnimation() != NO_ANIMATION) return false;
        AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        AnimationHandler.INSTANCE.updateAnimations(this);
    }

    @Override public boolean isPotionApplicable(PotionEffect e) { return e.getPotion() != ToxicCaves.IRRADIATED && super.isPotionApplicable(e); }

    /** Lingering green radiation cloud (the original's AreaEffectCloud with the gammaroach particle). */
    public static void radiationCloud(World w, double x, double y, double z, float radius, int duration, int effectTicks, int amp) {
        EntityAreaEffectCloud c = new EntityAreaEffectCloud(w, x, y, z);
        c.setParticle(EnumParticleTypes.SPELL_MOB);
        c.setColor(0x77D60E);
        c.addEffect(new PotionEffect(ToxicCaves.IRRADIATED, effectTicks, amp));
        c.setRadius(radius);
        c.setDuration(duration);
        c.setWaitTime(10);
        c.setRadiusPerTick(-radius / duration);
        w.spawnEntity(c);
    }
}
