package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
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

/**
 * Subterranodon: cave pterosaur. Roosts on ledges, flies in flocks under the cavern ceiling, swoops to bite.
 * Feed it trilocaris tails to tame (1 in 3), then right-click to ride: it flies where you look.
 */
public class SubterranodonEntity extends DinosaurEntity {
    private static final DataParameter<Boolean> FLYING = EntityDataManager.createKey(SubterranodonEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> HOVERING = EntityDataManager.createKey(SubterranodonEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> ATTACK_TICK = EntityDataManager.createKey(SubterranodonEntity.class, DataSerializers.VARINT);
    private final Progress fly = new Progress(5F), hover = new Progress(5F), bite = new Progress(5F);
    private float flapAmount, prevFlapAmount, flightPitch, prevFlightPitch, flightRoll, prevFlightRoll, tailYaw, prevTailYaw;
    private int timeFlying, groundTime;
    private Vec3d flightTarget;

    public SubterranodonEntity(World w) { super(w); setSize(1.75F, 1.2F); }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(FLYING, false);
        dataManager.register(HOVERING, false);
        dataManager.register(ATTACK_TICK, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, aiSit);
        tasks.addTask(2, new EntityAIBase() { // swoop and bite the target
            { setMutexBits(3); }
            public boolean shouldExecute() { return getAttackTarget() != null && getAttackTarget().isEntityAlive() && !isBeingRidden(); }
            public void updateTask() {
                EntityLivingBase t = getAttackTarget();
                setFlying(true);
                flightTarget = t.getPositionVector().addVector(0, t.height * 0.6, 0);
                if (getDistanceSq(t) < 4.5 && dataManager.get(ATTACK_TICK) == 0) {
                    dataManager.set(ATTACK_TICK, 7);
                    playSound(ACSounds.get("subterranodon_attack"), 1F, getSoundPitch());
                    attackEntityAsMob(t);
                    flightTarget = getPositionVector().addVector(rand.nextGaussian() * 8, 4 + rand.nextInt(4), rand.nextGaussian() * 8);
                }
            }
        });
        tasks.addTask(3, new EntityAIFollowOwner(this, 1.2D, 8.0F, 3.0F) { @Override public boolean shouldExecute() { return !isFlying() && super.shouldExecute(); } });
        tasks.addTask(4, new EntityAIMate(this, 1.0D));
        tasks.addTask(5, new EntityAITempt(this, 1.1D, ACItems.TRILOCARIS_TAIL, false));
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D, 0.01F) { @Override public boolean shouldExecute() { return !isFlying() && super.shouldExecute(); } });
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new EntityAIHurtByTarget(this, true));
    }

    public boolean isFlying() { return dataManager.get(FLYING); }
    public void setFlying(boolean b) { dataManager.set(FLYING, b); }
    public boolean isHovering() { return dataManager.get(HOVERING); }
    public void setHovering(boolean b) { dataManager.set(HOVERING, b); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevFlapAmount = flapAmount; prevFlightPitch = flightPitch; prevFlightRoll = flightRoll; prevTailYaw = tailYaw;
        fly.tick(isFlying());
        hover.tick(isHovering());
        int at = dataManager.get(ATTACK_TICK);
        bite.tick(at > 0);
        if (at > 0 && !world.isRemote) dataManager.set(ATTACK_TICK, at - 1);
        float yMov = (float) motionY;
        if (yMov > 0 || isHovering()) { if (flapAmount < 5F) flapAmount += 1F; }
        else if (yMov <= 0.05F && flapAmount > 0) flapAmount -= 0.5F;
        if (isFlying()) {
            timeFlying++;
            if (timeFlying % 10 == 0 && flapAmount > 0) playSound(ACSounds.get("subterranodon_flap"), 0.8F, 1F);
            if (motionY < 0) motionY *= 0.6;
        } else timeFlying = 0;
        flightPitch = ACMath.approachDegrees(flightPitch, MathHelper.clamp(-yMov * 80F, -60, 60), 10);
        float dyaw = prevRotationYaw - rotationYaw;
        boolean turned = false;
        if (isFlying() && dyaw > 1F) { flightRoll += 10; turned = true; }
        if (isFlying() && dyaw < -1F) { flightRoll -= 10; turned = true; }
        if (!turned) flightRoll = flightRoll > 0 ? Math.max(flightRoll - 5, 0) : Math.min(flightRoll + 5, 0);
        flightRoll = MathHelper.clamp(flightRoll, -60, 60);
        tailYaw = ACMath.approachDegrees(tailYaw, renderYawOffset, 8);
        if (ticksExisted % 100 == 0 && getHealth() < getMaxHealth()) heal(2);
        if (!world.isRemote) serverFlight();
    }

    /** Flock leader (lowest id wild subterranodon nearby); followers fly in a V behind its flight target. */
    private SubterranodonEntity leader;
    private Vec3d lastFlightTarget;
    private boolean wantsFlight;

    /** SubterranodonFlightGoal + SubterranodonFleeGoal, run as a state machine on the server. */
    private void serverFlight() {
        if (isBeingRidden() || isSitting() || isChild()) { if (!isBeingRidden()) setFlying(false); setHovering(false); return; }
        if (ticksExisted % 40 == 0) findLeader();
        boolean leaderFlying = leader != null && leader.isFlying();
        if (!isFlying()) {
            groundTime++;
            boolean scared = ticksExisted % 10 == 0 && !world.getEntitiesWithinAABB(TremorsaurusEntity.class, getEntityBoundingBox().grow(7)).isEmpty();
            boolean takeOff = leaderFlying || scared || getAttackTarget() != null || isInWater() || rand.nextInt(70) == 0 && rand.nextInt(3) == 0 && groundTime > 60;
            if (takeOff) { setFlying(true); setHovering(scared); wantsFlight = true; flightTarget = null; groundTime = 0; motionY = 0.4; }
            return;
        }
        boolean attacking = getAttackTarget() != null; // the swoop goal sets flightTarget
        if (rand.nextInt(70) == 0 && !leaderFlying) wantsFlight = rand.nextInt(8) > 0 && timeFlying < 200 || overVoidOrWater();
        boolean landing = !attacking && (!wantsFlight || timeFlying > 2000 && !leaderFlying && !overVoidOrWater());
        if (!attacking && (flightTarget == null || getDistanceSq(flightTarget.x, flightTarget.y, flightTarget.z) < 9 || collidedHorizontally && timeFlying % 10 == 0)) {
            Vec3d pos = findOrFollowFlightPos();
            flightTarget = landing ? groundPosition(pos).addVector(0, -1, 0) : pos;
        }
        if (flightTarget == null) return;
        Vec3d d = flightTarget.subtract(getPositionVector());
        double len = d.lengthVector();
        if (len > 0.1) {
            double speed = attacking ? 0.5 : landing ? 0.25 : 0.32;
            Vec3d m = d.normalize().scale(speed);
            motionX += (m.x - motionX) * 0.15; motionY += (m.y - motionY) * 0.15; motionZ += (m.z - motionZ) * 0.15;
            float yaw = (float) (MathHelper.atan2(motionZ, motionX) * (180D / Math.PI)) - 90F;
            rotationYaw = ACMath.approachDegrees(rotationYaw, yaw, 8F);
            renderYawOffset = rotationYaw;
        }
        setHovering(len < 3 || isHovering() && timeFlying < 20);
        if (onGround && (timeFlying > 40 || landing)) { setFlying(false); setHovering(false); flightTarget = null; }
    }

    private void findLeader() {
        if (isTamed()) { leader = null; return; }
        SubterranodonEntity best = null;
        for (SubterranodonEntity o : world.getEntitiesWithinAABB(SubterranodonEntity.class, getEntityBoundingBox().grow(30))) {
            if (o != this && !o.isTamed() && !o.isChild() && o.getEntityId() < getEntityId() && (best == null || o.getEntityId() < best.getEntityId())) best = o;
        }
        leader = best;
    }

    private boolean overVoidOrWater() {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(new BlockPos(this));
        while (p.getY() > 1 && world.isAirBlock(p)) p.move(net.minecraft.util.EnumFacing.DOWN);
        return p.getY() <= 1 || world.getBlockState(p).getMaterial().isLiquid();
    }

    private Vec3d findOrFollowFlightPos() {
        if (leader == null || !leader.isEntityAlive() || leader.lastFlightTarget == null) {
            return findFlightPos().addVector((rand.nextFloat() - 0.5F) * 2, (rand.nextFloat() - 0.5F) * 2, (rand.nextFloat() - 0.5F) * 2);
        }
        int index = 1;
        for (SubterranodonEntity o : world.getEntitiesWithinAABB(SubterranodonEntity.class, leader.getEntityBoundingBox().grow(30))) if (o.leader == leader && o.getEntityId() < getEntityId()) index++;
        int half = (int) Math.ceil(index / 2F);
        Vec3d off = new Vec3d(((index % 2) - 0.5F) * (6F + rand.nextFloat() * 2F) * half, 0, half * (4F + rand.nextFloat() * 3F)).rotateYaw((float) Math.toRadians(180 - leader.renderYawOffset));
        return leader.lastFlightTarget.add(off);
    }

    /** Ahead of the look direction (any direction when blocked), 15-30 blocks; in caves between 50-70% of floor-to-ceiling. */
    private Vec3d findFlightPos() {
        float maxRot = collidedHorizontally ? 360 : 90;
        float xo = (float) Math.toRadians(rand.nextFloat() * (maxRot - maxRot / 2) * 0.5F), yo = (float) Math.toRadians(rand.nextFloat() * maxRot - maxRot / 2);
        Vec3d look = new Vec3d(-MathHelper.sin(rotationYaw * 0.017453292F), 0, MathHelper.cos(rotationYaw * 0.017453292F));
        Vec3d target = getPositionVector().add(look.scale(15 + rand.nextInt(15)).rotatePitch(xo).rotateYaw(yo));
        if (!world.isBlockLoaded(new BlockPos(target))) return getPositionVector();
        Vec3d ground = groundPosition(target);
        if (world.canSeeSky(new BlockPos(target))) target = new Vec3d(target.x, ground.y + 5 + rand.nextInt(10), target.z);
        else {
            BlockPos ceil = new BlockPos(ground).up(2);
            while (ceil.getY() < 255 && !world.getBlockState(ceil).getMaterial().isSolid()) ceil = ceil.up();
            target = new Vec3d(target.x, ground.y + (ceil.getY() - ground.y) * (0.5F + rand.nextFloat() * 0.2F), target.z);
        }
        net.minecraft.util.math.RayTraceResult hit = world.rayTraceBlocks(getPositionEyes(1F), target, false, true, false);
        if (hit == null) { lastFlightTarget = target; return target; }
        return hit.hitVec;
    }

    private Vec3d groundPosition(Vec3d at) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(MathHelper.floor(at.x), MathHelper.floor(at.y), MathHelper.floor(at.z));
        while (p.getY() > 1 && !world.getBlockState(p).getMaterial().isSolid() && !world.getBlockState(p).getMaterial().isLiquid()) p.move(net.minecraft.util.EnumFacing.DOWN);
        return new Vec3d(at.x, p.getY() + 1, at.z);
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        Entity rider = getControllingPassenger();
        if (isBeingRidden() && rider instanceof EntityLivingBase) {
            EntityLivingBase r = (EntityLivingBase) rider;
            rotationYaw = r.rotationYaw; prevRotationYaw = rotationYaw; rotationPitch = r.rotationPitch * 0.5F;
            setRotation(rotationYaw, rotationPitch);
            renderYawOffset = rotationYaw; rotationYawHead = rotationYaw;
            float f = r.moveForward, s = r.moveStrafing * 0.5F;
            setFlying(!onGround || f > 0);
            if (isFlying()) {
                Vec3d look = r.getLookVec();
                double speed = 0.06 * f;
                motionX += look.x * speed; motionZ += look.z * speed;
                motionY += look.y * speed * 1.5 + (f > 0 ? 0.0 : -0.01);
                motionX *= 0.92; motionY *= 0.92; motionZ *= 0.92;
                move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
                fallDistance = 0;
                return;
            }
            setAIMoveSpeed((float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
            super.travel(s, vertical, f);
            return;
        }
        if (isFlying()) {
            move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.91; motionY *= 0.91; motionZ *= 0.91;
            fallDistance = 0;
            return;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return getControllingPassenger() instanceof EntityLivingBase; }
    @Override public double getMountedYOffset() { return height * 0.35; }
    @Override public boolean canOwnerMount(EntityPlayer p) { return !isChild(); }
    @Override public void fall(float d, float m) {}

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (!isTamed() && (s.getItem() == ACItems.TRILOCARIS_TAIL || s.getItem() == ACItems.COOKED_TRILOCARIS_TAIL)) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            if (!world.isRemote) {
                if (rand.nextInt(3) == 0) { setTamedBy(p); world.setEntityState(this, (byte) 7); }
                else world.setEntityState(this, (byte) 6);
            }
            return true;
        }
        return super.processInteract(p, hand);
    }

    public float getFlapAmount(float pt) { return (prevFlapAmount + (flapAmount - prevFlapAmount) * pt) * 0.2F; }
    public float getFlyProgress(float pt) { return fly.get(pt); }
    public float getHoverProgress(float pt) { return hover.get(pt); }
    public float getBiteProgress(float pt) { return bite.get(pt); }
    public float getFlightPitch(float pt) { return prevFlightPitch + (flightPitch - prevFlightPitch) * pt; }
    public float getFlightRoll(float pt) { return prevFlightRoll + (flightRoll - prevFlightRoll) * pt; }
    public float getTailYaw(float pt) { return prevTailYaw + (tailYaw - prevTailYaw) * pt; }

    @Override public Animation[] getAnimations() { return new Animation[0]; }
    @Override public boolean isBreedingItem(ItemStack s) { return isTamed() && (s.getItem() == ACItems.TRILOCARIS_TAIL || s.getItem() == ACItems.COOKED_TRILOCARIS_TAIL); }
    @Override public Block getEggBlock() { return ACBlocks.SUBTERRANODON_EGG; }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("subterranodon_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("subterranodon_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("subterranodon_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (rand.nextBoolean()) dropItem(ACItems.DINOSAUR_NUGGET, 1 + rand.nextInt(1 + looting)); }
}
