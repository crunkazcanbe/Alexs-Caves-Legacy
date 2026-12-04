package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** Grottoceratops: herding horned dinosaur; grazes, rams and tail-whips anything that hurts the herd. */
public class GrottoceratopsEntity extends DinosaurEntity {
    private static final DataParameter<Float> TAIL_SWING_ROT = EntityDataManager.createKey(GrottoceratopsEntity.class, DataSerializers.FLOAT);
    public static final Animation ANIMATION_SPEAK_1 = Animation.create(15);
    public static final Animation ANIMATION_SPEAK_2 = Animation.create(20);
    public static final Animation ANIMATION_CHEW_FROM_GROUND = Animation.create(60);
    public static final Animation ANIMATION_CHEW = Animation.create(40);
    public static final Animation ANIMATION_MELEE_RAM = Animation.create(20);
    public static final Animation ANIMATION_MELEE_TAIL_1 = Animation.create(20);
    public static final Animation ANIMATION_MELEE_TAIL_2 = Animation.create(20);
    public final LegSolver.Quadruped legSolver = new LegSolver.Quadruped(0.0F, 1.1F, 1.15F, 1.15F, 1);
    private float prevTailSwingRot;

    public GrottoceratopsEntity(World w) { super(w); setSize(2.3F, 2.5F); stepHeight = 1.1F; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(TAIL_SWING_ROT, 0F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(50);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return new Object[][]{{ANIMATION_MELEE_RAM, 11}, {ANIMATION_MELEE_TAIL_1, 11}, {ANIMATION_MELEE_TAIL_2, 11}}; }
            public void onHit(EntityLivingBase t, Animation a) {
                float mult = a == ANIMATION_MELEE_RAM ? 1F : 0.5F;
                t.attackEntityFrom(DamageSource.causeMobDamage(GrottoceratopsEntity.this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * mult);
                t.knockBack(GrottoceratopsEntity.this, 0.8F + 0.5F * mult, posX - t.posX, posZ - t.posZ);
            }
        }, 1.2, 1.0));
        tasks.addTask(2, new EntityAIMate(this, 1.0D));
        tasks.addTask(4, new EntityAITempt(this, 1.1D, Item.getItemFromBlock(ACBlocks.TREE_STAR), false));
        tasks.addTask(5, new GrazeGoal());
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D, 0.0222F));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
    }

    /** GrottoceratopsEatPlantsGoal: walk to a fern / grass and chew it. */
    private class GrazeGoal extends EntityAIBase {
        BlockPos target;
        GrazeGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (isChild() || rand.nextInt(160) != 0 || getAttackTarget() != null) return false;
            for (int i = 0; i < 20; i++) {
                BlockPos p = new BlockPos(GrottoceratopsEntity.this).add(rand.nextInt(16) - 8, rand.nextInt(4) - 2, rand.nextInt(16) - 8);
                Block b = world.getBlockState(p).getBlock();
                if (b == net.minecraft.init.Blocks.TALLGRASS || b == ACBlocks.FIDDLEHEAD || b == ACBlocks.TREE_STAR || b == ACBlocks.CURLY_FERN) { target = p; return true; }
            }
            return false;
        }
        public boolean shouldContinueExecuting() { return target != null && getAnimation() != ANIMATION_CHEW_FROM_GROUND && world.getBlockState(target).getBlock() != net.minecraft.init.Blocks.AIR && getDistanceSq(target) > 0; }
        public void startExecuting() { getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0); }
        public void updateTask() {
            getLookHelper().setLookPosition(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 30, 30);
            if (getDistanceSq(target) < (width + 1) * (width + 1)) {
                if (tryAnimation(ANIMATION_CHEW_FROM_GROUND)) world.destroyBlock(target, false);
                target = null;
            }
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        float tail = dataManager.get(TAIL_SWING_ROT);
        prevTailSwingRot = tail;
        if (!world.isRemote) {
            if (getAnimation() == ANIMATION_MELEE_TAIL_1 || getAnimation() == ANIMATION_MELEE_TAIL_2) {
                float start = getAnimation() == ANIMATION_MELEE_TAIL_1 ? 30 : -30;
                float end = getAnimation() == ANIMATION_MELEE_TAIL_1 ? -180 : 180;
                dataManager.set(TAIL_SWING_ROT, getAnimationTick() <= 7 ? ACMath.approachDegrees(tail, start, 5) : ACMath.approachDegrees(tail, end, 25));
            } else if (Math.abs(tail) > 0) {
                dataManager.set(TAIL_SWING_ROT, ACMath.approachDegrees(tail, 0, 20));
            }
        }
        if ((getAnimation() == ANIMATION_CHEW || getAnimation() == ANIMATION_CHEW_FROM_GROUND) && getAnimationTick() == getAnimation().getDuration() - 1) heal(5);
        if (getAnimation() == ANIMATION_CHEW && getAnimationTick() == 2 || getAnimation() == ANIMATION_CHEW_FROM_GROUND && getAnimationTick() == 10) playSound(ACSounds.get("grottoceratops_graze"), 1F, 1F);
        if (getAnimation() == ANIMATION_SPEAK_1 && getAnimationTick() == 5) playSound(ACSounds.get("grottoceratops_idle"), getSoundVolume(), getSoundPitch());
        if (getAnimation() == ANIMATION_SPEAK_2 && getAnimationTick() == 2) playSound(ACSounds.get("grottoceratops_call"), getSoundVolume() + 1F, getSoundPitch());
        if (ticksExisted % 100 == 0 && getHealth() < getMaxHealth()) heal(2);
        legSolver.update(this, renderYawOffset + getTailSwingRot(1F), isChild() ? 0.5F : 1F);
    }

    public float getTailSwingRot(float f) { return prevTailSwingRot + (dataManager.get(TAIL_SWING_ROT) - prevTailSwingRot) * f; }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SPEAK_1, ANIMATION_SPEAK_2, ANIMATION_CHEW_FROM_GROUND, ANIMATION_CHEW, ANIMATION_MELEE_RAM, ANIMATION_MELEE_TAIL_1, ANIMATION_MELEE_TAIL_2}; }

    @Override
    public void playLivingSound() { tryAnimation(rand.nextBoolean() ? ANIMATION_SPEAK_2 : ANIMATION_SPEAK_1); }

    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == Item.getItemFromBlock(ACBlocks.TREE_STAR); }
    @Override public void setInLove(EntityPlayer p) { super.setInLove(p); tryAnimation(ANIMATION_CHEW); }
    @Override public Block getEggBlock() { return ACBlocks.GROTTOCERATOPS_EGG; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("grottoceratops_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("grottoceratops_death"); }
    @Override protected void playStepSound(BlockPos p, Block b) { if (!isChild()) playSound(ACSounds.get("grottoceratops_step"), 0.7F, 0.85F); }

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        dropItem(isBurning() ? ACItems.COOKED_DINOSAUR_CHOP : ACItems.DINOSAUR_CHOP, 1 + rand.nextInt(2 + looting));
        if (rand.nextInt(3) == 0) dropItem(ACItems.TOUGH_HIDE, 1);
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float f) {
        if (src.getTrueSource() instanceof VallumraptorEntity) f *= 0.75F;
        return super.attackEntityFrom(src, f);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        // keep the body turning slowly like the original (approachDegrees on yBodyRot)
        if (getAnimation() != ANIMATION_MELEE_TAIL_1 && getAnimation() != ANIMATION_MELEE_TAIL_2) renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, renderYawOffset, 6F);
    }

    @Override public float getEyeHeight() { return height * 0.6F; }
    public static float clampRot(float f) { return MathHelper.wrapDegrees(f); }
}
