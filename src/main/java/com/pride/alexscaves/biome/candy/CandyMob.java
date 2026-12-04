package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** Shared base for the animated candy mobs: Citadel animation state, attribute setup and named sounds. */
public abstract class CandyMob extends EntityCreature implements IAnimatedMob, ICandyMob {
    private Animation anim = NO_ANIMATION;
    private int animTick;
    private final String sound;

    protected CandyMob(World w, String sound, float width, float height) { super(w); this.sound = sound; setSize(width, height); }

    /** health, speed, damage (0 = none), follow range, armor */
    protected void attrs(double health, double speed, double damage, double follow, double armor) {
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(health);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(speed);
        if (damage > 0) getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(damage);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(follow);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(armor);
    }

    protected float damage() { return (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue(); }

    @Override public void onUpdate() { super.onUpdate(); AnimationHandler.INSTANCE.updateAnimations(this); }

    @Override public int getAnimationTick() { return animTick; }
    @Override public void setAnimationTick(int t) { animTick = t; }
    @Override public Animation getAnimation() { return anim; }
    @Override public void setAnimation(Animation a) { anim = a == null ? NO_ANIMATION : a; }
    @Override public boolean tryAnimation(Animation a) {
        if (anim != NO_ANIMATION) return false;
        if (!world.isRemote) AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(sound + "_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get(sound + "_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get(sound + "_death"); }
    @Override protected boolean canDespawn() { return !hasCustomName(); }
    @Override public boolean getCanSpawnHere() { return true; }
}
