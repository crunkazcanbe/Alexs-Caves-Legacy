package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Trilocaris: small trilobite crustacean that crawls along the bottom of primordial lakes and bites. */
public class TrilocarisEntity extends EntityCreature {
    private static final DataParameter<Integer> ATTACK_TICK = EntityDataManager.createKey(TrilocarisEntity.class, DataSerializers.VARINT);
    private final Progress ground = new Progress(5F);
    private final Progress bite = new Progress(5F);

    public TrilocarisEntity(World w) { super(w); setSize(0.9F, 0.4F); setPathPriority(net.minecraft.pathfinding.PathNodeType.WATER, 0F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(ATTACK_TICK, 0); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.15);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIBase() {
            { setMutexBits(3); }
            public boolean shouldExecute() { return getAttackTarget() != null; }
            public void updateTask() {
                EntityLivingBase t = getAttackTarget();
                getNavigator().tryMoveToEntityLiving(t, 1.2);
                if (getDistance(t) < 1.5F && dataManager.get(ATTACK_TICK) == 0) dataManager.set(ATTACK_TICK, 5);
            }
        });
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0D, 0.001F) {
            @Override public boolean shouldExecute() { return super.shouldExecute(); }
        });
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    @Override
    protected PathNavigate createNavigator(World w) { return new PathNavigateSwimmer(this, w) { @Override protected boolean canNavigate() { return true; } }; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        ground.tick(onGround);
        int at = dataManager.get(ATTACK_TICK);
        if (at > 0) {
            if (!world.isRemote) dataManager.set(ATTACK_TICK, at - 1);
            bite.tick(true);
        } else {
            if (bite.cur > 4 && getAttackTarget() != null && getDistance(getAttackTarget()) < 1.5F) {
                getAttackTarget().attackEntityFrom(DamageSource.causeMobDamage(this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
            }
            bite.tick(false);
        }
        if (isInWater()) {
            // crawl: sink to the lake floor and bump up when blocked
            motionY -= collidedHorizontally ? -0.08 : 0.02;
            motionX *= 0.9; motionZ *= 0.9;
        }
    }

    @Override public void travel(float strafe, float vertical, float forward) {
        if (isInWater()) {
            moveRelative(strafe, vertical, forward, 0.05F);
            move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
        } else super.travel(strafe, vertical, forward);
    }

    public float getGroundProgress(float pt) { return ground.get(pt); }
    public float getBiteProgress(float pt) { return bite.get(pt); }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean getCanSpawnHere() { return true; }
    @Override protected boolean canDespawn() { return true; }
    @Override public int getTalkInterval() { return 200; }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == Items.WATER_BUCKET && isEntityAlive()) {
            playSound(net.minecraft.init.SoundEvents.ITEM_BUCKET_FILL, 1F, 1F);
            s.shrink(1);
            ItemStack bucket = new ItemStack(ACItems.TRILOCARIS_BUCKET);
            if (s.isEmpty()) p.setHeldItem(hand, bucket);
            else if (!p.inventory.addItemStackToInventory(bucket)) p.dropItem(bucket, false);
            setDead();
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("trilocaris_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("trilocaris_death"); }
    @Override protected void playStepSound(BlockPos p, net.minecraft.block.Block b) { playSound(ACSounds.get("trilocaris_step"), 0.2F, 1F); }

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextInt(3) != 0) dropItem(isBurning() ? ACItems.COOKED_TRILOCARIS_TAIL : ACItems.TRILOCARIS_TAIL, 1);
    }
}
