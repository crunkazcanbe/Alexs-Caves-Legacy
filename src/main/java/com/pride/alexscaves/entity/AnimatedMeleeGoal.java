package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/**
 * Chase the target and attack with one of the mob's attack animations; damage lands on the animation's
 * hit tick (like the per-mob melee goals in Alex's Caves).
 */
public class AnimatedMeleeGoal<T extends EntityCreature & IAnimatedEntity> extends EntityAIBase {
    public interface Attacks {
        /** @return [animation, hitTick] pairs to pick from. */
        Object[][] attacks(EntityLivingBase target);
        void onHit(EntityLivingBase target, Animation anim);
    }

    private final T mob;
    private final Attacks attacks;
    private final double speed;
    private final double extraReach;
    private int pathDelay;

    public AnimatedMeleeGoal(T mob, Attacks attacks, double speed, double extraReach) {
        this.mob = mob; this.attacks = attacks; this.speed = speed; this.extraReach = extraReach;
        setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase t = mob.getAttackTarget();
        return t != null && t.isEntityAlive() && !mob.isBeingRidden();
    }

    @Override
    public void resetTask() { mob.getNavigator().clearPath(); }

    @Override
    public void updateTask() {
        EntityLivingBase t = mob.getAttackTarget();
        if (t == null) return;
        mob.getLookHelper().setLookPositionWithEntity(t, 30F, 30F);
        double reach = mob.width * 0.5 + t.width * 0.5 + extraReach;
        double d2 = mob.getDistanceSq(t);
        if (--pathDelay <= 0) { pathDelay = 5 + mob.getRNG().nextInt(5); mob.getNavigator().tryMoveToEntityLiving(t, speed); }
        if (mob.getAnimation() == IAnimatedEntity.NO_ANIMATION && d2 < (reach + 1) * (reach + 1)) {
            Object[][] options = attacks.attacks(t);
            Object[] pick = options[mob.getRNG().nextInt(options.length)];
            if (mob instanceof DinosaurEntity) ((DinosaurEntity) mob).tryAnimation((Animation) pick[0]);
            else if (mob instanceof IAnimatedMob) ((IAnimatedMob) mob).tryAnimation((Animation) pick[0]);
        }
        Animation a = mob.getAnimation();
        if (a != IAnimatedEntity.NO_ANIMATION) {
            for (Object[] o : attacks.attacks(t)) {
                if (o[0] == a && mob.getAnimationTick() == (int) o[1]) {
                    if (d2 <= reach * reach + 2) attacks.onHit(t, a);
                }
            }
        }
    }
}
