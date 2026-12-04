package com.pride.alexscaves.citadel;

/** Port of Citadel's IAnimatedEntity (LGPL-3.0). */
public interface IAnimatedEntity {
    Animation NO_ANIMATION = Animation.create(0);
    int getAnimationTick();
    void setAnimationTick(int tick);
    Animation getAnimation();
    void setAnimation(Animation animation);
    Animation[] getAnimations();
}
