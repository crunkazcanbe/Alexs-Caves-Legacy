package com.pride.alexscaves.citadel;

import com.pride.alexscaves.network.ACNetwork;
import net.minecraft.entity.Entity;
import org.apache.commons.lang3.ArrayUtils;

/** Port of Citadel's AnimationHandler (iLexiconn / Citadel, LGPL-3.0). */
public enum AnimationHandler {
    INSTANCE;

    public <T extends Entity & IAnimatedEntity> void sendAnimationMessage(T entity, Animation animation) {
        if (entity.world.isRemote) return;
        entity.setAnimation(animation);
        entity.setAnimationTick(0);
        ACNetwork.sendAnimation(entity, ArrayUtils.indexOf(entity.getAnimations(), animation));
    }

    public <T extends Entity & IAnimatedEntity> void updateAnimations(T entity) {
        if (entity.getAnimation() == null) {
            entity.setAnimation(IAnimatedEntity.NO_ANIMATION);
        } else if (entity.getAnimation() != IAnimatedEntity.NO_ANIMATION) {
            if (entity.getAnimationTick() == 0 && !entity.world.isRemote) {
                ACNetwork.sendAnimation(entity, ArrayUtils.indexOf(entity.getAnimations(), entity.getAnimation()));
            }
            if (entity.getAnimationTick() < entity.getAnimation().getDuration()) {
                entity.setAnimationTick(entity.getAnimationTick() + 1);
            }
            if (entity.getAnimationTick() >= entity.getAnimation().getDuration()) {
                entity.setAnimationTick(0);
                entity.setAnimation(IAnimatedEntity.NO_ANIMATION);
            }
        }
    }
}
