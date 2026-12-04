package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.IAnimatedEntity;

/** Non-dinosaur animated mobs (robots etc.) that can start animations from goals. */
public interface IAnimatedMob extends IAnimatedEntity {
    boolean tryAnimation(Animation a);
}
