package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/**
 * Vallumraptor: pack-hunting raptor. Runs and leaps at prey, calls its pack, steals dropped meat;
 * after eating it relaxes, and a relaxed raptor fed a Serene Salad becomes yours (hatchlings bond too).
 */
public class VallumraptorEntity extends DinosaurEntity {
    private static final DataParameter<Boolean> RUNNING = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> LEAPING = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> ELDER = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Float> PUZZLED_HEAD_ROT = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Integer> RELAXED_FOR = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HIDE_FOR = EntityDataManager.createKey(VallumraptorEntity.class, DataSerializers.VARINT);
    public static final Animation ANIMATION_CALL_1 = Animation.create(15);
    public static final Animation ANIMATION_CALL_2 = Animation.create(25);
    public static final Animation ANIMATION_SCRATCH_1 = Animation.create(20);
    public static final Animation ANIMATION_SCRATCH_2 = Animation.create(20);
    public static final Animation ANIMATION_SHAKE = Animation.create(40);
    public static final Animation ANIMATION_STARTLEAP = Animation.create(20);
    public static final Animation ANIMATION_MELEE_BITE = Animation.create(15);
    public static final Animation ANIMATION_MELEE_SLASH_1 = Animation.create(15);
    public static final Animation ANIMATION_MELEE_SLASH_2 = Animation.create(15);
    public static final Animation ANIMATION_GRAB = Animation.create(40);
    private final Progress run = new Progress(5F), leap = new Progress(5F), relaxed = new Progress(20F), hide = new Progress(20F);
    private float tailYaw, prevTailYaw, prevPuzzleHeadRot;
    /** Pack leader (an elder); followers wander near it and take its target. */
    private VallumraptorEntity leader;
    private Vec3d fleeFrom;
    private int fleeTicks;
    private boolean elderAttrs;

    public VallumraptorEntity(World w) {
        super(w);
        setSize(0.8F, 1.5F);
        stepHeight = 1.1F;
        ((net.minecraft.pathfinding.PathNavigateGround) getNavigator()).setEnterDoors(true);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(RUNNING, false);
        dataManager.register(LEAPING, false);
        dataManager.register(ELDER, false);
        dataManager.register(PUZZLED_HEAD_ROT, 0F);
        dataManager.register(RELAXED_FOR, 0);
        dataManager.register(HIDE_FOR, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, aiSit);
        tasks.addTask(2, new FleeGoal());
        tasks.addTask(3, new EntityAIFollowOwner(this, 1.2D, 6.0F, 2.0F) {
            @Override public boolean shouldExecute() { return getCommand() == 2 && super.shouldExecute(); }
        });
        tasks.addTask(4, new EatDroppedMeatGoal());
        tasks.addTask(5, new AmbushGoal());
        tasks.addTask(6, new MeleeGoal());
        tasks.addTask(7, new EntityAIMate(this, 1.0D));
        tasks.addTask(8, new EntityAITempt(this, 1.1D, ACItems.DINOSAUR_NUGGET, false));
        tasks.addTask(9, new EntityAIWanderAvoidWater(this, 1.0D, 0.004F) {
            @Override protected Vec3d getPosition() {
                // pack followers wander toward their elder (VallumraptorWanderGoal)
                if (leader != null && leader.isEntityAlive()) return net.minecraft.entity.ai.RandomPositionGenerator.findRandomTargetBlockTowards(VallumraptorEntity.this, 10, 7, leader.getPositionVector());
                return super.getPosition();
            }
        });
        tasks.addTask(10, new OpenDoorGoal());
        tasks.addTask(11, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        tasks.addTask(12, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, true, VallumraptorEntity.class));
        targetTasks.addTask(4, new EntityAITargetNonTamed<>(this, GrottoceratopsEntity.class, false, e -> e != null && !e.isChild() && getPackSize() >= 4));
        targetTasks.addTask(5, new EntityAITargetNonTamed<>(this, EntityAnimal.class, false, e -> e != null && !(e instanceof DinosaurEntity) && e.width < 1.2F && rand.nextInt(4) == 0));
        targetTasks.addTask(6, new EntityAITargetNonTamed<>(this, EntityPlayer.class, true, e -> e != null && getRelaxedFor() == 0 && getDistanceSq(e) < 144));
    }

    /** VallumraptorMeleeGoal: run in, bite/slash at close range, crouch and leap from 3-7 blocks; a leap hurts on contact. */
    private class MeleeGoal extends EntityAIBase {
        MeleeGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            EntityLivingBase t = getAttackTarget();
            return t != null && t.isEntityAlive() && !(t instanceof EntityPlayer && ((EntityPlayer) t).capabilities.isCreativeMode) && !isBeingRidden();
        }
        public void resetTask() { setRunning(false); dataManager.set(LEAPING, false); }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            setRunning(true);
            float dist = getDistance(t);
            if (dataManager.get(LEAPING)) {
                hurtIfTouching(t);
                if ((onGround || isInWater()) && ticksExisted % 2 == 0 && motionY <= 0) dataManager.set(LEAPING, false);
            } else if (getAnimation() == ANIMATION_STARTLEAP) {
                getNavigator().clearPath();
                getLookHelper().setLookPositionWithEntity(t, 30, 30);
                faceEntity(t, 30, 30);
                if (getAnimationTick() > 15 && onGround) {
                    dataManager.set(LEAPING, true);
                    playSound(ACSounds.get("vallumraptor_attack"), 1F, getSoundPitch());
                    Vec3d d = new Vec3d(t.posX - posX, 0, t.posZ - posZ);
                    if (d.lengthSquared() > 1.0E-7D) d = d.normalize().scale(0.9D).addVector(motionX * 0.5, 0, motionZ * 0.5);
                    motionX = d.x; motionY = 0.6; motionZ = d.z;
                    hide(0);
                }
            } else {
                getNavigator().tryMoveToEntityLiving(t, 1.0D);
                if (dist < width + t.width + 1) {
                    if (getAnimation() == NO_ANIMATION) tryAnimation(rand.nextBoolean() ? ANIMATION_MELEE_BITE : rand.nextBoolean() ? ANIMATION_MELEE_SLASH_2 : ANIMATION_MELEE_SLASH_1);
                    int at = getAnimationTick();
                    if (getAnimation() == ANIMATION_MELEE_BITE && at > 5 && at <= 8) hurtIfTouching(t);
                    if ((getAnimation() == ANIMATION_MELEE_SLASH_1 || getAnimation() == ANIMATION_MELEE_SLASH_2) && at > 7 && at <= 10) hurtIfTouching(t);
                } else if (dist > 3F && dist < 7F && getAnimation() == NO_ANIMATION && rand.nextInt(isTamed() ? 5 : 10) == 0) {
                    tryAnimation(ANIMATION_STARTLEAP);
                }
            }
        }
    }

    private int lastHurtTick;
    private void hurtIfTouching(EntityLivingBase t) {
        if (ticksExisted - lastHurtTick < 4 || !canEntityBeSeen(t) || getDistance(t) >= width + t.width + 1) return;
        lastHurtTick = ticksExisted;
        playSound(ACSounds.get("vallumraptor_scratch"), 1F, getSoundPitch());
        attackEntityAsMob(t);
    }

    /** Hide in ferns / leaves / tall grass (fading out like the original camouflage) and leap at whoever walks close. */
    private class AmbushGoal extends EntityAIBase {
        int sitFor;
        AmbushGoal() { setMutexBits(3); }
        public boolean shouldExecute() {
            if (isTamed() || isChild() || getAttackTarget() != null || getRelaxedFor() > 0 || rand.nextInt(200) != 0) return false;
            return isCover(new BlockPos(VallumraptorEntity.this)) || isCover(new BlockPos(VallumraptorEntity.this).up());
        }
        public void startExecuting() { sitFor = 600 + rand.nextInt(600); getNavigator().clearPath(); }
        public boolean shouldContinueExecuting() { return sitFor > 0 && getAttackTarget() == null && !isTamed(); }
        public void resetTask() { if (getAttackTarget() == null) hide(0); }
        public void updateTask() {
            sitFor--;
            hide(40);
            getNavigator().clearPath();
            EntityPlayer p = world.getNearestAttackablePlayer(VallumraptorEntity.this, 9, 4);
            if (p != null && !p.capabilities.isCreativeMode && !p.isSpectator()) {
                setAttackTarget(p);
                callPack(p);
                tryAnimation(ANIMATION_STARTLEAP);
            }
        }
    }

    private boolean isCover(BlockPos p) {
        net.minecraft.block.state.IBlockState st = world.getBlockState(p);
        Block b = st.getBlock();
        return b == net.minecraft.init.Blocks.TALLGRASS || b == net.minecraft.init.Blocks.DOUBLE_PLANT || b == ACBlocks.CURLY_FERN || b == ACBlocks.FIDDLEHEAD || st.getMaterial() == net.minecraft.block.material.Material.LEAVES;
    }

    /** Run from a position (hurt tamed raptors hide; a small pack scatters from a grottoceratops). */
    private class FleeGoal extends EntityAIBase {
        FleeGoal() { setMutexBits(1); }
        public boolean shouldExecute() { return fleeTicks > 0 && fleeFrom != null; }
        public void resetTask() { fleeFrom = null; setRunning(false); }
        public void updateTask() {
            setRunning(true);
            if (getNavigator().noPath()) {
                int d = getHideFor() > 0 ? 4 : 8;
                Vec3d v = net.minecraft.entity.ai.RandomPositionGenerator.findRandomTargetBlockAwayFrom(VallumraptorEntity.this, d, d, fleeFrom);
                if (v != null) getNavigator().tryMoveToXYZ(v.x, v.y, v.z, 1.0);
            }
        }
    }

    /** VallumraptorOpenDoorGoal: grab the handle (grab animation) and open wooden doors; tamed ones close it behind them. */
    private class OpenDoorGoal extends net.minecraft.entity.ai.EntityAIDoorInteract {
        int passed;
        OpenDoorGoal() { super(VallumraptorEntity.this); }
        @Override public boolean shouldExecute() { return super.shouldExecute() && !net.minecraft.block.BlockDoor.isOpen(world, doorPosition); }
        @Override public boolean shouldContinueExecuting() { return isTamed() ? passed < 15 : !net.minecraft.block.BlockDoor.isOpen(world, doorPosition); }
        @Override public void startExecuting() { super.startExecuting(); passed = 0; }
        @Override public void updateTask() {
            super.updateTask();
            boolean open = net.minecraft.block.BlockDoor.isOpen(world, doorPosition);
            if (!open && getDistanceSq(doorPosition.getX() + 0.5, doorPosition.getY() + 0.5, doorPosition.getZ() + 0.5) < 4) {
                getLookHelper().setLookPosition(doorPosition.getX() + 0.5, doorPosition.getY() + 1, doorPosition.getZ() + 0.5, 30, 30);
                if (getAnimation() == NO_ANIMATION) tryAnimation(ANIMATION_GRAB);
            }
            if (getAnimation() == ANIMATION_GRAB && getAnimationTick() == 16 && !open) doorBlock.toggleDoor(world, doorPosition, true);
            if (open && super.shouldContinueExecuting() == false) passed++;
        }
        @Override public void resetTask() { if (isTamed() && net.minecraft.block.BlockDoor.isOpen(world, doorPosition)) doorBlock.toggleDoor(world, doorPosition, false); passed = 0; }
    }

    /** Fence gates and wooden trapdoors in the way get pawed open too. */
    private void openGatesInFront() {
        if (!collidedHorizontally || getNavigator().noPath() || getAnimation() != NO_ANIMATION && getAnimation() != ANIMATION_GRAB) return;
        BlockPos front = new BlockPos(posX + getLookVec().x * 0.9, posY + 0.5, posZ + getLookVec().z * 0.9);
        for (BlockPos p : new BlockPos[]{front, front.up()}) {
            net.minecraft.block.state.IBlockState st = world.getBlockState(p);
            boolean gate = st.getBlock() instanceof net.minecraft.block.BlockFenceGate && !st.getValue(net.minecraft.block.BlockFenceGate.OPEN);
            boolean trap = st.getBlock() instanceof net.minecraft.block.BlockTrapDoor && st.getMaterial() == net.minecraft.block.material.Material.WOOD && !st.getValue(net.minecraft.block.BlockTrapDoor.OPEN);
            if (!gate && !trap) continue;
            if (getAnimation() == NO_ANIMATION) { tryAnimation(ANIMATION_GRAB); return; }
            if (getAnimationTick() == 16) {
                world.setBlockState(p, st.withProperty(gate ? net.minecraft.block.BlockFenceGate.OPEN : net.minecraft.block.BlockTrapDoor.OPEN, true), 10);
                world.playEvent(null, gate ? 1008 : 1007, p, 0);
            }
            return;
        }
    }

    public int getPackSize() {
        int n = 0;
        for (VallumraptorEntity v : world.getEntitiesWithinAABB(VallumraptorEntity.class, getEntityBoundingBox().grow(16, 6, 16))) if (!v.isTamed() || v.getOwnerId() != null && v.getOwnerId().equals(getOwnerId())) n++;
        return n;
    }

    /** The elder pulls every follower onto its target. */
    private void callPack(EntityLivingBase target) {
        for (VallumraptorEntity v : world.getEntitiesWithinAABB(VallumraptorEntity.class, getEntityBoundingBox().grow(24, 8, 24))) {
            if (v == this || v.isTamed() != isTamed() || v.getAttackTarget() != null) continue;
            if (v.leader == this || isElder() && v.leader == null) { v.setAttackTarget(target); v.hide(0); }
        }
    }

    public int getHideFor() { return dataManager.get(HIDE_FOR); }
    public void hide(int ticks) { if (getHideFor() != ticks) dataManager.set(HIDE_FOR, ticks); }

    private class EatDroppedMeatGoal extends EntityAIBase {
        EntityItem item;
        EatDroppedMeatGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (isTamed() || getRelaxedFor() > 0 || ticksExisted % 10 != 0) return false;
            List<EntityItem> l = world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(12, 4, 12), e -> e != null && e.getItem().getItem() instanceof ItemFood && ((ItemFood) e.getItem().getItem()).isWolfsFavoriteMeat());
            if (l.isEmpty()) return false;
            item = l.get(0);
            setRunning(true);
            return true;
        }
        public boolean shouldContinueExecuting() { return item != null && item.isEntityAlive(); }
        public void resetTask() { setRunning(false); }
        public void updateTask() {
            getNavigator().tryMoveToEntityLiving(item, 1.6);
            if (getDistanceSq(item) < 2.5) {
                item.getItem().shrink(1);
                if (item.getItem().isEmpty()) item.setDead();
                heal(4);
                tryAnimation(ANIMATION_GRAB);
                setRelaxedFor(600);
                setAttackTarget(null);
                item = null;
            }
        }
    }

    public boolean isRunning() { return dataManager.get(RUNNING); }
    public void setRunning(boolean b) { dataManager.set(RUNNING, b); }
    public boolean isElder() { return dataManager.get(ELDER); }
    public int getRelaxedFor() { return dataManager.get(RELAXED_FOR); }
    public void setRelaxedFor(int t) { dataManager.set(RELAXED_FOR, t); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevTailYaw = tailYaw;
        prevPuzzleHeadRot = dataManager.get(PUZZLED_HEAD_ROT);
        run.tick(isRunning());
        leap.tick(dataManager.get(LEAPING));
        relaxed.tick(getRelaxedFor() > 0 || isSitting());
        hide.tick(getHideFor() > 0);
        tailYaw = ACMath.approachDegrees(tailYaw, renderYawOffset, 8);
        if (!world.isRemote) {
            if (getRelaxedFor() > 0) setRelaxedFor(getRelaxedFor() - 1);
            if (getHideFor() > 0) hide(getHideFor() - 1);
            if (fleeTicks > 0) fleeTicks--;
            IAttrSpeed();
            elderAttributes();
            if (ticksExisted % (getHideFor() > 0 ? 15 : 100) == 0 && getHealth() < getMaxHealth()) heal(2);
            tickPack();
            openGatesInFront();
            float puzzle = dataManager.get(PUZZLED_HEAD_ROT);
            boolean still = motionX * motionX + motionZ * motionZ < 0.0025;
            if (still && getAttackTarget() == null && rand.nextInt(120) == 0) dataManager.set(PUZZLED_HEAD_ROT, (float) ((rand.nextBoolean() ? 1 : -1) * (20 + rand.nextInt(20))));
            else if (!still || rand.nextInt(60) == 0) dataManager.set(PUZZLED_HEAD_ROT, ACMath.approachDegrees(puzzle, 0, 5));
        }
        if (getAnimation() == ANIMATION_CALL_1 && getAnimationTick() == 5 || getAnimation() == ANIMATION_CALL_2 && getAnimationTick() == 5) playSound(ACSounds.get("vallumraptor_call"), 1.5F, getSoundPitch());
        if ((getAnimation() == ANIMATION_MELEE_SLASH_1 || getAnimation() == ANIMATION_MELEE_SLASH_2) && getAnimationTick() == 6) playSound(ACSounds.get("vallumraptor_scratch"), 1F, getSoundPitch());
        if (getAnimation() == ANIMATION_MELEE_BITE && getAnimationTick() == 4) playSound(ACSounds.get("vallumraptor_attack"), 1F, getSoundPitch());
    }

    private void elderAttributes() {
        if (isElder() == elderAttrs) return;
        elderAttrs = isElder();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(elderAttrs ? 32 : 24);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(elderAttrs ? 5 : 0);
        heal(36);
    }

    private void tickPack() {
        if (!isElder() && !isTamed() && (leader == null || !leader.isEntityAlive() || getDistanceSq(leader) > 676) && (ticksExisted + getEntityId()) % 60 == 0) {
            leader = null;
            double best = 900;
            for (VallumraptorEntity v : world.getEntitiesWithinAABB(VallumraptorEntity.class, getEntityBoundingBox().grow(30, 10, 30))) {
                if (v != this && v.isElder() && !v.isTamed() && getDistanceSq(v) < best) { best = getDistanceSq(v); leader = v; }
            }
        }
        EntityLivingBase t = getAttackTarget();
        if (t == null || !t.isEntityAlive() || t instanceof EntityPlayer && ((EntityPlayer) t).capabilities.isCreativeMode) return;
        if (isElder() && ticksExisted % 10 == 0) callPack(t);
        if (isTamed() && getHealth() < getMaxHealth() * 0.45F && getHideFor() <= 0) {
            int i = 80 + rand.nextInt(40);
            hide(i); fleeTicks = i; fleeFrom = t.getPositionVector();
            if (t instanceof net.minecraft.entity.EntityLiving) { ((net.minecraft.entity.EntityLiving) t).setAttackTarget(null); t.setRevengeTarget(null); }
        }
        if (t instanceof GrottoceratopsEntity && (ticksExisted + getEntityId()) % 20 == 0 && getPackSize() < 4 && !isTamed()) {
            fleeFrom = t.getPositionVector(); fleeTicks = 100 + rand.nextInt(100);
            setAttackTarget(null); setRevengeTarget(null);
        }
    }

    private void IAttrSpeed() {
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(isRunning() ? 0.32 : 0.2);
    }

    public float getTailYaw(float pt) { return prevTailYaw + (tailYaw - prevTailYaw) * pt; }
    public float getPuzzledHeadRot(float pt) { return prevPuzzleHeadRot + (dataManager.get(PUZZLED_HEAD_ROT) - prevPuzzleHeadRot) * pt; }
    public float getLeapProgress(float pt) { return leap.get(pt); }
    public float getRunProgress(float pt) { return run.get(pt); }
    public float getRelaxedProgress(float pt) { return relaxed.get(pt); }
    public float getHideProgress(float pt) { return hide.get(pt); }
    /** Renderer alpha: 1 visible .. 0.1 camouflaged. */
    public float getCamoAlpha(float pt) { return 1F - 0.9F * hide.get(pt); }

    @Override
    public Animation[] getAnimations() { return new Animation[]{ANIMATION_CALL_1, ANIMATION_CALL_2, ANIMATION_SCRATCH_1, ANIMATION_SCRATCH_2, ANIMATION_SHAKE, ANIMATION_STARTLEAP, ANIMATION_MELEE_BITE, ANIMATION_MELEE_SLASH_1, ANIMATION_MELEE_SLASH_2, ANIMATION_GRAB}; }

    @Override
    public void playLivingSound() {
        if (getRelaxedFor() > 0) { playSound(ACSounds.get("vallumraptor_sleep"), 1F, getSoundPitch()); return; }
        int r = rand.nextInt(4);
        if (r == 0) tryAnimation(rand.nextBoolean() ? ANIMATION_CALL_1 : ANIMATION_CALL_2);
        else if (r == 1) tryAnimation(rand.nextBoolean() ? ANIMATION_SCRATCH_1 : ANIMATION_SCRATCH_2);
        else if (r == 2) tryAnimation(ANIMATION_SHAKE);
        playSound(ACSounds.get("vallumraptor_idle"), 1F, getSoundPitch());
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, net.minecraft.entity.IEntityLivingData data) {
        data = super.onInitialSpawn(d, data);
        // the first raptor of a spawned group leads it (original: group size 0 -> elder; lone spawns 50%)
        if (data instanceof PackData) return data;
        dataManager.set(ELDER, true);
        return new PackData();
    }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == ACItems.SERENE_SALAD && getRelaxedFor() > 0 && !isTamed()) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            if (!world.isRemote) { heal(5); setRelaxedFor(0); setTamedBy(p); setCommand(1); setSitting(true); aiSit.setSitting(true); world.setEntityState(this, (byte) 7); }
            return true;
        }
        return super.processInteract(p, hand);
    }

    private static class PackData implements net.minecraft.entity.IEntityLivingData {}

    @Override public boolean tamesFromHatching() { return true; }
    @Override public boolean isBreedingItem(ItemStack s) { return isTamed() && s.getItem() == ACItems.DINOSAUR_NUGGET; }
    @Override public Block getEggBlock() { return ACBlocks.VALLUMRAPTOR_EGG; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("vallumraptor_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("vallumraptor_death"); }

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextBoolean()) dropItem(ACItems.DINOSAUR_NUGGET, 1 + rand.nextInt(2 + looting));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Elder", isElder()); t.setInteger("RelaxedFor", getRelaxedFor()); t.setInteger("HideFor", getHideFor()); }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(ELDER, t.getBoolean("Elder")); setRelaxedFor(t.getInteger("RelaxedFor")); hide(t.getInteger("HideFor")); }

    @Override public float getEyeHeight() { return height * 0.85F; }
    public static float wrap(float f) { return MathHelper.wrapDegrees(f); }
}
