package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Shared base for the Forlorn Hollows monsters: Citadel animation state + sound names by prefix. */
public abstract class ForlornMob extends EntityMob implements IAnimatedMob {
    private Animation animation = NO_ANIMATION;
    private int animationTick;
    private final String sound;

    protected ForlornMob(World w, String sound) { super(w); this.sound = sound; }

    @Override public int getAnimationTick() { return animationTick; }
    @Override public void setAnimationTick(int t) { animationTick = t; }
    @Override public Animation getAnimation() { return animation; }
    @Override public void setAnimation(Animation a) { animation = a == null ? NO_ANIMATION : a; }

    @Override
    public boolean tryAnimation(Animation a) {
        if (getAnimation() != NO_ANIMATION) return false;
        if (!world.isRemote) AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        AnimationHandler.INSTANCE.updateAnimations(this);
    }

    public int getId() { return getEntityId(); }

    protected static float approachDegrees(float from, float to, float step) {
        float d = MathHelper.wrapDegrees(to - from);
        return from + MathHelper.clamp(d, -step, step);
    }

    /** True when (target) is in front of us within the given cone (degrees). */
    protected boolean facing(Entity t, float cone) {
        Vec3d d = t.getPositionVector().subtract(getPositionVector());
        float yaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90F;
        return Math.abs(MathHelper.wrapDegrees(yaw - renderYawOffset)) < cone;
    }

    protected boolean hitIfClose(EntityLivingBase t, float reachMul, float dmgMul) {
        double reach = (width + t.width) * 0.5 + 1.5 * reachMul;
        if (getDistance(t) <= reach) {
            return t.attackEntityFrom(DamageSource.causeMobDamage(this), (float) getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * dmgMul);
        }
        return false;
    }

    protected int lightAt(BlockPos p) { return world.getLightFromNeighbors(p); }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(sound + "_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get(sound + "_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get(sound + "_death"); }
    @Override protected void playStepSound(BlockPos p, net.minecraft.block.Block b) { playSound(net.minecraft.init.SoundEvents.ENTITY_ZOMBIE_STEP, 0.15F, 1.2F); }
    @Override public boolean getCanSpawnHere() { return world.getDifficulty() != net.minecraft.world.EnumDifficulty.PEACEFUL; }

    protected IBlockState stateBelow() { return world.getBlockState(new BlockPos(posX, posY - 0.2, posZ)); }
}
