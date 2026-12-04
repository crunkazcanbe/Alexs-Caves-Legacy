package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicConfig;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.entity.DinosaurEntity;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.registry.ACPotions;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Tremorzilla: the kaiju of the Toxic Caves. Bites, claws, stomps and whips its tail through terrain; when powered its
 * dorsal spikes light up one row at a time and it fires an atomic beam that melts everything in its path. Heals from
 * radiation. Feed it waste drums (4+) to tame it; tamed ones are rideable (attack key = melee, special key = beam).
 */
public class TremorzillaEntity extends DinosaurEntity implements ACNetwork.IRiderKeyListener {
    public static final Animation ANIMATION_SPEAK = Animation.create(20);
    public static final Animation ANIMATION_ROAR_1 = Animation.create(60);
    public static final Animation ANIMATION_ROAR_2 = Animation.create(60);
    public static final Animation ANIMATION_RIGHT_SCRATCH = Animation.create(35);
    public static final Animation ANIMATION_LEFT_SCRATCH = Animation.create(35);
    public static final Animation ANIMATION_RIGHT_TAIL = Animation.create(40);
    public static final Animation ANIMATION_LEFT_TAIL = Animation.create(40);
    public static final Animation ANIMATION_RIGHT_STOMP = Animation.create(35);
    public static final Animation ANIMATION_LEFT_STOMP = Animation.create(35);
    public static final Animation ANIMATION_BITE = Animation.create(25);
    public static final Animation ANIMATION_PREPARE_BREATH = Animation.create(20);
    public static final Animation ANIMATION_CHEW = Animation.create(35);
    private static final DataParameter<Boolean> SWIMMING = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> CHARGE = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Float> SPIKES_DOWN = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> FIRING = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Float> BEAM_X = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> BEAM_Y = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> BEAM_Z = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> HAS_BEAM_END = EntityDataManager.createKey(TremorzillaEntity.class, DataSerializers.BOOLEAN);
    private static final int MAX_CHARGE = 1000;

    public final TailPart tailPart1, tailPart2, tailPart3, tailPart4, tailPart5;
    private final TailPart[] allParts;
    public final LegSolver legSolver = new LegSolver(new LegSolver.Leg(-1F, 2.15F, 3F, false), new LegSolver.Leg(-1F, -2.15F, 3F, false));
    private final float[] yawBuffer = new float[128];
    private int yawPointer = -1;
    private float tailXRot, tailYRot, lastYawBeforeWhip;
    private float prevShake, shake, beamProgress, prevBeamProgress, prevClientSpikes, clientSpikes, swimProgress, prevSwimProgress;
    public Vec3d beamServerTarget, prevClientBeamEnd, clientBeamEnd;
    public boolean wantsToUseBeam;
    private int beamTime, maxBeamTime = 200, timeWithoutTarget, roarCooldown, chargeSoundCooldown, blockBreakCounter, tameAttempts, lastScare;
    private float maxBeamBreakLength = 100F;
    private double lastStompX, lastStompZ;
    private EntityPlayer lastFedPlayer;
    private boolean firstTick = true;

    public TremorzillaEntity(World w) {
        super(w);
        setSize(4.5F, 11F);
        stepHeight = 2.1F;
        isImmuneToFire = true;
        tailPart1 = new TailPart(this, null, 3F, 3F);
        tailPart2 = new TailPart(this, tailPart1, 2.5F, 2F);
        tailPart3 = new TailPart(this, tailPart2, 2.5F, 1.5F);
        tailPart4 = new TailPart(this, tailPart3, 2.5F, 1.5F);
        tailPart5 = new TailPart(this, tailPart4, 2F, 1F);
        allParts = new TailPart[]{tailPart1, tailPart2, tailPart3, tailPart4, tailPart5};
        ignoreFrustumCheck = true;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(SWIMMING, false);
        dataManager.register(CHARGE, MAX_CHARGE);
        dataManager.register(SPIKES_DOWN, 0F);
        dataManager.register(FIRING, false);
        dataManager.register(BEAM_X, 0F);
        dataManager.register(BEAM_Y, 0F);
        dataManager.register(BEAM_Z, 0F);
        dataManager.register(HAS_BEAM_END, false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(10D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(128D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(30D);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1D);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, aiSit);
        tasks.addTask(1, new AttackGoal());
        tasks.addTask(2, new EntityAIFollowOwner(this, 1.0D, 14F, 6F) {
            @Override public boolean shouldExecute() { return getCommand() == 2 && super.shouldExecute(); }
        });
        tasks.addTask(3, new EntityAIMate(this, 1.0D));
        tasks.addTask(5, new EntityAITempt(this, 1.1D, false, com.google.common.collect.ImmutableSet.of(Item.getItemFromBlock(ToxicBlocks.WASTE_DRUM), Item.getItemFromBlock(ToxicBlocks.NUCLEAR_BOMB))));
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D, 0.005F));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityLivingBase.class, 30F));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(3, new EntityAIOwnerHurtTarget(this));
    }

    // ------------------------------------------------------------------ synced state
    public boolean isTremorzillaSwimming() { return dataManager.get(SWIMMING); }
    public int getCharge() { return dataManager.get(CHARGE); }
    public void setCharge(int c) { dataManager.set(CHARGE, Math.min(c, MAX_CHARGE)); }
    public boolean isPowered() { return getCharge() >= MAX_CHARGE; }
    public float getSpikesDownAmount() { return dataManager.get(SPIKES_DOWN); }
    public void setSpikesDownAmount(float f) { dataManager.set(SPIKES_DOWN, f); }
    public boolean isFiring() { return dataManager.get(FIRING); }
    public void setFiring(boolean b) { dataManager.set(FIRING, b); }
    public float getMeterAmount() { return getCharge() / (float) MAX_CHARGE; }
    public boolean isFakeEntity() { return firstTick; }
    public float getScale() { return isChild() ? 0.15F : 1F; }

    @Nullable public Vec3d getBeamEndPosition() { return dataManager.get(HAS_BEAM_END) ? new Vec3d(dataManager.get(BEAM_X), dataManager.get(BEAM_Y), dataManager.get(BEAM_Z)) : null; }
    public void setBeamEndPosition(@Nullable Vec3d v) {
        dataManager.set(HAS_BEAM_END, v != null);
        if (v != null) { dataManager.set(BEAM_X, (float) v.x); dataManager.set(BEAM_Y, (float) v.y); dataManager.set(BEAM_Z, (float) v.z); }
    }
    @Nullable public Vec3d getClientBeamEndPosition(float pt) {
        if (clientBeamEnd == null) return null;
        if (prevClientBeamEnd == null) return clientBeamEnd;
        return prevClientBeamEnd.add(clientBeamEnd.subtract(prevClientBeamEnd).scale(pt));
    }
    public Vec3d getBeamShootFrom(float pt) {
        return new Vec3d(prevPosX + (posX - prevPosX) * pt, prevPosY + (posY - prevPosY) * pt, prevPosZ + (posZ - prevPosZ) * pt).addVector(0, 7.5F * getScale(), 0);
    }
    public Vec3d getBodyRotViewVector(float pt) {
        float yaw = prevRenderYawOffset + (renderYawOffset - prevRenderYawOffset) * pt;
        return getVectorForRotation(rotationPitch, yaw);
    }
    public float getBeamProgress(float pt) { return (prevBeamProgress + (beamProgress - prevBeamProgress) * pt) * 0.2F; }
    public float getClientSpikeDownAmount(float pt) { return prevClientSpikes + (clientSpikes - prevClientSpikes) * pt; }
    public float getSwimAmount(float pt) { return (prevSwimProgress + (swimProgress - prevSwimProgress) * pt) * 0.2F; }
    public float getScreenShakeAmount(float pt) { return isChild() ? 0 : prevShake + (shake - prevShake) * pt; }

    public static float calculateSpikesDownAmount(float progress, float spikeCount) {
        float scaled = progress * spikeCount;
        float remains = scaled % 1.0F;
        return MathHelper.floor(scaled) + (float) Math.pow(remains, 5);
    }

    public static float calculateSpikesDownAmountAtIndex(float progress, float spikeCount, float idx) {
        return MathHelper.clamp(calculateSpikesDownAmount(progress, spikeCount) - idx, 0F, 1F);
    }

    // ------------------------------------------------------------------ tick
    @Override
    public void onUpdate() {
        super.onUpdate();
        legSolver.update(this, renderYawOffset, getScale());
        prevShake = shake; prevBeamProgress = beamProgress; prevClientBeamEnd = clientBeamEnd; prevClientSpikes = clientSpikes; prevSwimProgress = swimProgress;
        if (isTremorzillaSwimming() && swimProgress < 5F) swimProgress++;
        if (!isTremorzillaSwimming() && swimProgress > 0F) swimProgress--;
        if (shake > 0) shake = Math.max(0, shake - 0.34F);
        if (isFiring() && beamProgress < 5F) beamProgress++;
        if (!isFiring() && beamProgress > 0F) beamProgress--;
        clientSpikes = ACMath.approach(clientSpikes, getSpikesDownAmount(), 0.1F);
        clientBeamEnd = getBeamEndPosition();
        updateBodyYaw();
        if (onGround && !isInWater() && limbSwingAmount > 0.1F && !isChild() && isEntityAlive()) {
            float f = MathHelper.cos(limbSwing * 0.25F - 1.5F);
            if (Math.abs(f) < 0.2F) {
                if (shake <= 0.3) playSound(ACSounds.get("tremorzilla_stomp"), 6F, 0.7F);
                shake = 2F;
            }
        }
        tickMultipart();
        if (!world.isRemote) {
            double wh = waterDepth();
            if (wh > 0 && wh < height - 1F && !collidedVertically) motionY -= 0.02;
            dataManager.set(SWIMMING, wh > 2.0F);
            if (isTremorzillaSwimming()) setAir(300);
        }
        if (isEntityAlive()) {
            if (isFiring()) tickBreath();
            Animation a = getAnimation();
            int t = getAnimationTick();
            float yawRad = renderYawOffset * 0.017453292F;
            if ((a == ANIMATION_RIGHT_SCRATCH || a == ANIMATION_LEFT_SCRATCH) && t == 18) {
                Vec3d c = new Vec3d(0, 5 * getScale(), 6 * getScale()).rotateYaw(-yawRad).add(getPositionVector());
                hurtAround(c, 6F, 10F, 2F, false, true);
                breakAround(c, 3F, false, 0.6F);
            }
            if ((a == ANIMATION_RIGHT_TAIL || a == ANIMATION_LEFT_TAIL) && t >= 10 && t < 25) {
                for (TailPart p : allParts) {
                    hurtAround(p.centeredPosition(), p == tailPart4 || p == tailPart5 ? 3F : 4F, 10F, 2F, false, true);
                    breakAround(p.centeredPosition(), p == tailPart4 || p == tailPart5 ? 1F : 2F, false, 0.6F);
                }
            }
            if ((a == ANIMATION_LEFT_STOMP || a == ANIMATION_RIGHT_STOMP) && t == 18) { stompEffect(a == ANIMATION_LEFT_STOMP, 2F, 5F, 1.2F, 10F); shake = 4F; }
            if (a == ANIMATION_BITE && t == 10) {
                Vec3d c = new Vec3d(0, 7 * getScale(), 5 * getScale()).rotateYaw(-yawRad).add(getPositionVector());
                hurtAround(c, 7.5F, 10F, 2F, false, true);
                breakAround(c, 4F, false, 0.6F);
            }
            if ((a == ANIMATION_ROAR_1 && t > 10 && t < 50) || (a == ANIMATION_ROAR_2 && t > 15 && t < 50)) { shake = 8F; if (!world.isRemote) scareMobs(); }
            if (a == ANIMATION_SPEAK && t == 5 && !isFiring()) playSound(ACSounds.get("tremorzilla_idle"), getSoundVolume(), getSoundPitch());
            if (a == ANIMATION_BITE && t == 2) playSound(ACSounds.get("tremorzilla_bite"), 4F, getSoundPitch());
            if ((a == ANIMATION_RIGHT_SCRATCH || a == ANIMATION_LEFT_SCRATCH) && t == 2) playSound(ACSounds.get("tremorzilla_scratch_attack"), 4F, getSoundPitch());
            if ((a == ANIMATION_RIGHT_STOMP || a == ANIMATION_LEFT_STOMP) && t == 2) playSound(ACSounds.get("tremorzilla_stomp_attack"), 4F, getSoundPitch());
            if ((a == ANIMATION_RIGHT_TAIL || a == ANIMATION_LEFT_TAIL) && t == 2) playSound(ACSounds.get("tremorzilla_tail_attack"), 4F, getSoundPitch());
            if (a == ANIMATION_CHEW && t % 6 == 0 && t <= 30) {
                playSound(ACSounds.get("tremorzilla_eat"), 4F, getSoundPitch());
                if (world.isRemote) for (int i = 0; i < 8; i++) {
                    Vec3d p = getBeamShootFrom(1F).add(new Vec3d(rand.nextBoolean() ? -0.8 : 0.8, 2, 2.5 + rand.nextFloat()).scale(getScale()).rotateYaw(-rotationYawHead * 0.017453292F));
                    world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, p.x, p.y, p.z, 0, 0, 0, Block.getStateId((rand.nextInt(3) == 0 ? ToxicBlocks.WASTE_DRUM : ToxicBlocks.BLOCK_OF_URANIUM).getDefaultState()));
                }
            }
            if (!world.isRemote && a == ANIMATION_CHEW && t == 34 && lastFedPlayer != null) {
                if (!isTamed()) {
                    tameAttempts++;
                    if (tameAttempts >= 4 && rand.nextInt(3) == 0) { setTamedBy(lastFedPlayer); world.setEntityState(this, (byte) 7); }
                    else world.setEntityState(this, (byte) 6);
                }
                lastFedPlayer = null;
            }
        }
        if (!world.isRemote) serverTick();
        if (!isPowered()) { if (!world.isRemote) setSpikesDownAmount(0F); }
        if (roarCooldown > 0) roarCooldown--;
        if (isPotionActive(ToxicCaves.IRRADIATED)) {
            PotionEffect p = getActivePotionEffect(ToxicCaves.IRRADIATED);
            heal((p == null ? 1 : 1 + p.getAmplifier()) * 12);
            removePotionEffect(ToxicCaves.IRRADIATED);
        }
        lastStompX = prevPosX; lastStompZ = prevPosZ;
        firstTick = false;
    }

    private void updateBodyYaw() {
        Animation a = getAnimation();
        Vec3d end = getBeamEndPosition();
        if (isFiring()) {
            boolean turned = false;
            if (end != null) {
                Vec3d v = end.subtract(getBeamShootFrom(1F));
                float beamYaw = -((float) MathHelper.atan2(v.x, v.z)) * (180F / (float) Math.PI);
                if (Math.abs(MathHelper.wrapDegrees(beamYaw - MathHelper.wrapDegrees(renderYawOffset))) > 80F) {
                    turned = true;
                    rotationYaw = ACMath.approachDegrees(rotationYaw, beamYaw, 10);
                    renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, beamYaw, 10);
                    lastYawBeforeWhip = beamYaw;
                }
            }
            if (!turned) renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, lastYawBeforeWhip, 15);
        } else if (a != ANIMATION_RIGHT_TAIL && a != ANIMATION_LEFT_TAIL) {
            renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, rotationYaw, 4);
            lastYawBeforeWhip = renderYawOffset;
        } else {
            float neg = a == ANIMATION_RIGHT_TAIL ? -1 : 1;
            float target = getAnimationTick() < 5 ? getAnimationTick() / 5F * -10 : MathHelper.clamp((getAnimationTick() - 10) / 15F, 0F, 1F) * 170;
            if (getAnimationTick() > 25) renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, lastYawBeforeWhip, 15);
            else renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, lastYawBeforeWhip + neg * target, 70);
        }
    }

    private void serverTick() {
        EntityLivingBase target = getAttackTarget();
        timeWithoutTarget = target == null || !target.isEntityAlive() ? timeWithoutTarget + 1 : 0;
        if (wantsToUseBeam && ((timeWithoutTarget > 100 && !isBeingRidden()) || isSitting())) wantsToUseBeam = false;
        if (isFiring()) {
            wantsToUseBeam = false;
            int by = 1;
            if (!isBeingRidden()) {
                if (target == null || !target.isEntityAlive()) by = 3;
                else if (target.getDistance(this) > 100) by = 8;
            }
            beamTime += by;
            if (beamTime > maxBeamTime) {
                beamTime = 0;
                setFiring(false);
                playSound(ACSounds.get("tremorzilla_beam_end"), 8F, 1F);
                beamServerTarget = null;
                setBeamEndPosition(null);
                setCharge(0);
            } else {
                if (!isPotionActive(ACPotions.STUNNED)) tickBeamTargeting();
                setCharge(MAX_CHARGE);
            }
        } else if (wantsToUseBeam && isPowered()) {
            if (getAnimation() == ANIMATION_PREPARE_BREATH && getSpikesDownAmount() >= 0.95F && getAnimationTick() > 15) {
                maxBeamTime = 100 + rand.nextInt(150);
                beamServerTarget = initialBeamVec();
                setFiring(true);
                maxBeamBreakLength = 100F;
            }
            if (getSpikesDownAmount() >= 0.95F && getAnimation() == NO_ANIMATION && !isPotionActive(ACPotions.STUNNED)) {
                tryAnimation(ANIMATION_PREPARE_BREATH);
                playSound(ACSounds.get("tremorzilla_beam_start"), 8F, 1F);
            }
            setSpikesDownAmount(Math.min(getSpikesDownAmount() + 0.005F, 1F));
            float f = calculateSpikesDownAmount(getSpikesDownAmount(), 6F);
            if (Math.floor(f - 0.005F) != Math.floor(f) && chargeSoundCooldown <= 0 && f <= 5) {
                playSound(ACSounds.get(f > 4 ? "tremorzilla_charge_complete" : "tremorzilla_charge_normal"), 8F, 0.7F + getSpikesDownAmount() * 0.7F);
                chargeSoundCooldown = 19;
            }
            if (chargeSoundCooldown > 0) chargeSoundCooldown--;
        } else {
            setSpikesDownAmount(Math.max(getSpikesDownAmount() - 0.05F, 0F));
            if (motionX * motionX + motionZ * motionZ < 0.0025 && getAnimation() == NO_ANIMATION && !isSitting() && rand.nextInt(800) == 0 && !isBeingRidden()) tryRoar();
        }
        if (!isPowered()) setCharge(getCharge() + 1);
        float hp = getHealth() / getMaxHealth();
        int every = hp <= 0.2F ? 10 : hp <= 0.5F ? 20 : 100;
        if (ticksExisted % every == 0) heal(hp <= 0.2F ? 5F : hp <= 0.5F ? 3F : 2F);
        if (world.getGameRules().getBoolean("mobGriefing") && --blockBreakCounter <= 0) { breakInBox(0.1F); blockBreakCounter = 10; }
    }

    private double waterDepth() {
        AxisAlignedBB bb = getEntityBoundingBox();
        double d = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < height; y++) {
            p.setPos(posX, bb.minY + y, posZ);
            if (world.getBlockState(p).getMaterial().isLiquid()) d = y + 1; else break;
        }
        return d;
    }

    // ------------------------------------------------------------------ beam
    private void tickBeamTargeting() {
        EntityLivingBase target = getAttackTarget();
        Vec3d cur = beamServerTarget == null ? getPositionVector() : beamServerTarget;
        Vec3d from = getBeamShootFrom(1F);
        Entity rider = getControllingPassenger();
        if (rider instanceof EntityPlayer) {
            Vec3d look = rider.getLookVec().scale(100);
            beamServerTarget = from.add(look).subtract(cur).scale(0.2).add(cur);
        } else if (target != null && target.isEntityAlive()) {
            float time = (float) beamTime / maxBeamTime;
            float accuracy = 1F - (Math.min(0.75F, time) / 0.75F);
            Vec3d swing = new Vec3d(Math.sin(ticksExisted * 0.2F) * 6, 0, Math.cos(ticksExisted * 0.2F) * -6).rotateYaw(-renderYawOffset * 0.017453292F).scale(accuracy);
            beamServerTarget = target.getPositionVector().add(swing).subtract(cur).scale(0.1).add(cur);
        } else {
            Vec3d nt = new Vec3d(Math.sin(ticksExisted * 0.1F) * 10, cur.y - from.y, 6).rotateYaw(-renderYawOffset * 0.017453292F);
            beamServerTarget = from.add(nt).subtract(cur).scale(0.1).add(cur);
        }
    }

    private Vec3d initialBeamVec() {
        EntityLivingBase target = getAttackTarget();
        if (target != null && target.isEntityAlive()) {
            Vec3d r = new Vec3d(-100 + rand.nextFloat() * 200F, 0, 15 + 15 * rand.nextFloat()).rotateYaw((-renderYawOffset + 50 - rand.nextFloat() * 100) * 0.017453292F);
            return target.getPositionVector().add(r.scale(0.1));
        } else if (isBeingRidden()) return getBeamShootFrom(1F).add(new Vec3d(0, 0, 10).rotateYaw(-renderYawOffset * 0.017453292F));
        return getBeamShootFrom(1F).add(new Vec3d(0, rand.nextBoolean() ? 100 : 20, 6).rotateYaw(-renderYawOffset * 0.017453292F));
    }

    private void tickBreath() {
        if (world.isRemote) {
            Vec3d end = getClientBeamEndPosition(1F);
            if (end != null) {
                for (int i = 0; i < 3; i++) {
                    Vec3d p = end.addVector((rand.nextFloat() - 0.5F) * 3F, (rand.nextFloat() - 0.5F) * 3F, (rand.nextFloat() - 0.5F) * 3F);
                    ToxicCaves.fx(ToxicParticleKinds.CLOUD_EXPLOSION, p.x, p.y, p.z, getAltSkin(), 0, 0);
                }
                Vec3d m = getBeamShootFrom(1F);
                ToxicCaves.fx(ToxicParticleKinds.TREMORZILLA_LIGHTNING, m.x, m.y, m.z, getEntityId(), getAltSkin(), 0);
                if (rand.nextFloat() < 0.3F) ToxicCaves.fx(ToxicParticleKinds.TREMORZILLA_PROTON, m.x, m.y, m.z, getEntityId(), getAltSkin(), 0);
            }
            return;
        }
        if (beamServerTarget != null) {
            Vec3d from = getBeamShootFrom(1F);
            Vec3d far = from.add(beamServerTarget.subtract(from).normalize().scale(100));
            RayTraceResult hit = world.rayTraceBlocks(from, far, false, true, false);
            setBeamEndPosition(hit != null ? hit.hitVec : far);
        }
        Vec3d end = getBeamEndPosition();
        if (end != null && beamTime % 3 == 0) {
            Vec3d start = getBeamShootFrom(1F);
            Vec3d step = end.subtract(start).normalize();
            float scale = 5F;
            boolean broke = false;
            float furthest = 10F;
            Vec3d at = start;
            for (float walked = 1F; walked < maxBeamBreakLength; walked += scale) {
                at = at.add(step.scale(scale * 1.5F));
                if (!broke) {
                    broke = breakAround(at, ToxicConfig.devastatingTremorzillaBeam ? scale : scale * 0.75F, true, 0.08F);
                    furthest = (float) at.distanceTo(start);
                }
                hurtAround(at, scale + 1, 20F, 1F, true, true);
            }
            hurtAround(end, 6F, 20F, 1F, true, true);
            if (ToxicConfig.devastatingTremorzillaBeam && beamTime % 6 == 0) breakAround(end, 4F, true, 0.08F);
            if (broke) maxBeamBreakLength = Math.max(furthest, maxBeamBreakLength - 5);
        }
    }

    // ------------------------------------------------------------------ helpers
    private void stompEffect(boolean left, float size, float hurtSize, float forwards, float damage) {
        float radius = 0.3F + size * getScale();
        Vec3d c = getPositionVector().add(new Vec3d(left ? 2.2F : -2.2F, 0, forwards).rotateYaw(-renderYawOffset * 0.017453292F));
        if (world.isRemote) {
            for (int i = 0; i < 40; i++) {
                double a = rand.nextFloat() * Math.PI * 2;
                double x = c.x + Math.cos(a) * radius * 2, z = c.z + Math.sin(a) * radius * 2;
                BlockPos g = new BlockPos(x, posY - 0.5, z);
                IBlockState s = world.getBlockState(g);
                if (s.getMaterial().isSolid()) world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, g.getY() + 1, z, rand.nextGaussian() * 0.1, 0.1 + rand.nextGaussian() * 0.1, rand.nextGaussian() * 0.1, Block.getStateId(s));
            }
        }
        hurtAround(c, radius + hurtSize, damage, 0.5F, false, false);
    }

    public boolean hurtAround(Vec3d c, float radius, float damage, float knockback, boolean radioactive, boolean stretchY) {
        if (world.isRemote) return false;
        AxisAlignedBB box = new AxisAlignedBB(c.x - radius, stretchY ? posY - 1 : c.y - radius, c.z - radius, c.x + radius, stretchY ? posY + getEyeHeight() + 3 : c.y + radius, c.z + radius);
        DamageSource src = radioactive ? new EntityDamageSource("tremorzilla_beam_0", this).setDamageBypassesArmor() : DamageSource.causeMobDamage(this);
        boolean any = false;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
            if (e == this || isPassenger(e) || e instanceof TremorzillaEntity || (isTamed() && (isOwner(e) || e.isOnSameTeam(this)))) continue;
            if (e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isCreativeMode) continue;
            double dy = stretchY ? 0 : e.posY - c.y;
            if ((e.posX - c.x) * (e.posX - c.x) + dy * dy + (e.posZ - c.z) * (e.posZ - c.z) > radius * radius) continue;
            if (radioactive && world.rayTraceBlocks(c, e.getPositionVector().addVector(0, e.height * 0.5, 0), false, true, false) != null) continue;
            if (e.attackEntityFrom(src, damage)) {
                any = true;
                e.knockBack(this, knockback, posX - e.posX, posZ - e.posZ);
                if (radioactive) e.addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 6000, 2));
            }
        }
        return any;
    }

    public boolean breakAround(Vec3d c, float radius, boolean triggerNukes, float dropChance) {
        if (isChild() || world.isRemote || !world.getGameRules().getBoolean("mobGriefing")) return false;
        boolean any = false;
        for (BlockPos p : BlockPos.getAllInBox(new BlockPos(c.x - radius, c.y - radius, c.z - radius), new BlockPos(c.x + radius, c.y + radius, c.z + radius))) {
            IBlockState s = world.getBlockState(p);
            boolean nuke = s.getBlock() == ToxicBlocks.NUCLEAR_BOMB;
            if (s.getMaterial() == Material.AIR || !s.getMaterial().blocksMovement() || s.getBlock() == Blocks.BEDROCK) continue;
            if (s.getBlock().getExplosionResistance(this) > 15 && !nuke) continue;
            if (p.distanceSqToCenter(c.x, c.y, c.z) >= radius * radius) continue;
            if (rand.nextFloat() <= dropChance && !nuke) world.destroyBlock(p, true);
            else world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
            if (triggerNukes && nuke) {
                NuclearBombEntity b = new NuclearBombEntity(world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                world.spawnEntity(b);
            }
            any = true;
        }
        return any;
    }

    private void breakInBox(float dropChance) {
        if (isChild()) return;
        AxisAlignedBB bb = getEntityBoundingBox().grow(2);
        int up = isTremorzillaSwimming() ? 3 : 1 - (int) getLegSolverBodyOffset();
        for (BlockPos p : BlockPos.getAllInBox(new BlockPos(bb.minX, bb.minY + up, bb.minZ), new BlockPos(bb.maxX, bb.maxY, bb.maxZ))) {
            IBlockState s = world.getBlockState(p);
            if (s.getMaterial() == Material.AIR || s.getBlock() == Blocks.BEDROCK) continue;
            boolean leaves = s.getMaterial() == Material.LEAVES;
            if ((leaves || p.getY() > MathHelper.floor(posY)) && s.getBlock().getExplosionResistance(this) <= 15 && (s.getBlock() == Blocks.WEB || s.getCollisionBoundingBox(world, p) != null)) {
                if (rand.nextFloat() <= dropChance) world.destroyBlock(p, true); else world.setBlockToAir(p);
            }
        }
    }

    public void tryRoar() {
        if (roarCooldown == 0 && getAnimation() == NO_ANIMATION && !isFiring() && !isPotionActive(ACPotions.STUNNED) && !isChild()) {
            tryAnimation(rand.nextBoolean() ? ANIMATION_ROAR_2 : ANIMATION_ROAR_1);
            playSound(ACSounds.get("tremorzilla_roar"), 8F, 1F);
            roarCooldown = 300 + rand.nextInt(400);
        }
    }

    private void scareMobs() {
        boolean fresh = ticksExisted - lastScare > 5;
        lastScare = ticksExisted;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(64, 20, 64))) {
            if (e == this || isPassenger(e) || e instanceof TremorzillaEntity || (isTamed() && isOwner(e))) continue;
            if (e instanceof EntityCreature && !(e instanceof net.minecraft.entity.passive.EntityTameable && ((net.minecraft.entity.passive.EntityTameable) e).isSitting())) {
                EntityCreature m = (EntityCreature) e;
                m.setAttackTarget(null);
                m.setRevengeTarget(null);
                if (m.onGround) { m.motionX = m.motionX * 0.7 + (rand.nextFloat() - 0.5) * 0.1; m.motionZ = m.motionZ * 0.7 + (rand.nextFloat() - 0.5) * 0.1; }
                if (fresh) m.getNavigator().clearPath();
                if (m.getNavigator().noPath()) {
                    Vec3d away = RandomPositionGenerator.findRandomTargetBlockAwayFrom(m, 30, 7, getPositionVector());
                    if (away != null) m.getNavigator().tryMoveToXYZ(away.x, away.y, away.z, 2D);
                }
            }
            if (isTamed()) e.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 200, 0, true, true));
        }
    }

    // ------------------------------------------------------------------ tail
    private void tickMultipart() {
        if (yawPointer == -1) java.util.Arrays.fill(yawBuffer, renderYawOffset);
        if (++yawPointer == yawBuffer.length) yawPointer = 0;
        yawBuffer[yawPointer] = renderYawOffset;
        boolean tail = getAnimation() == ANIMATION_LEFT_TAIL || getAnimation() == ANIMATION_RIGHT_TAIL;
        float speed = tail ? 25F : isTremorzillaSwimming() ? 20F : 5F;
        tailXRot = ACMath.approachDegrees(tailXRot, getTargetTailXRot(), speed) % 360F;
        tailYRot = ACMath.approachDegrees(tailYRot, getTargetTailYRot(), speed) % 360F;
        Vec3d center = getPositionVector().addVector(0, height * 0.5F - getLegSolverBodyOffset(), 0);
        float xs = tailXRot / 5F, ys = tailYRot / 5F;
        float s = getScale();
        tailPart1.setPosCenteredY(rot(new Vec3d(0, isTremorzillaSwimming() ? 0F : -4F, -3.5F).scale(s), xs, renderYawOffset + ys).add(center));
        tailPart2.setPosCenteredY(rot(new Vec3d(0, -0.25F, -3.25F).scale(s), xs, renderYawOffset + ys * 2F).add(tailPart1.centeredPosition()));
        tailPart3.setPosCenteredY(rot(new Vec3d(0, 0, -2.5F).scale(s), xs, renderYawOffset + ys * 3F).add(tailPart2.centeredPosition()));
        tailPart4.setPosCenteredY(rot(new Vec3d(0, 0, -2.5F).scale(s), xs, renderYawOffset + ys * 4F).add(tailPart3.centeredPosition()));
        tailPart5.setPosCenteredY(rot(new Vec3d(0, 0, -2F).scale(s), xs, renderYawOffset + ys * 5F).add(tailPart4.centeredPosition()));
    }

    private static Vec3d rot(Vec3d v, float xRot, float yRot) { return v.rotatePitch(-xRot * 0.017453292F).rotateYaw(-yRot * 0.017453292F); }

    private float yawFromBuffer(int back) {
        int i = yawPointer - back & 127;
        return yawBuffer[i];
    }

    private float getTargetTailXRot() { return isTremorzillaSwimming() ? 0F : (isSitting() ? -10F : 0F); }

    private float getTargetTailYRot() {
        float target = yawFromBuffer(isTremorzillaSwimming() ? 2 : 20) - renderYawOffset;
        float swim = getSwimAmount(1F) * (float) Math.sin(ticksExisted * 0.4F) * 25F;
        float sway = (float) Math.sin(ticksExisted * 0.03F) * 10F;
        if (isSitting()) return target + 90;
        if (getAnimation() == ANIMATION_LEFT_TAIL || getAnimation() == ANIMATION_RIGHT_TAIL) return getAnimationTick() > 15 ? -70F : 70F;
        return target + swim + sway;
    }

    public float getLegSolverBodyOffset() {
        float back = Math.max(legSolver.legs[0].getHeight(1F), legSolver.legs[1].getHeight(1F));
        return back * 0.8F * (1F - getSwimAmount(1F));
    }

    /** Tail segment (TremorzillaPartEntity without being a real entity): position + the angle math the model reads. */
    public static final class TailPart {
        final TremorzillaEntity parent;
        final TailPart connectedTo;
        final float width, height;
        double x, y, z, prevX, prevY, prevZ;
        boolean init;
        TailPart(TremorzillaEntity parent, TailPart to, float w, float h) { this.parent = parent; this.connectedTo = to; this.width = w; this.height = h; }
        void setPosCenteredY(Vec3d c) {
            if (!init) { init = true; x = c.x; y = c.y - height * 0.5F * parent.getScale(); z = c.z; }
            prevX = x; prevY = y; prevZ = z;
            x = c.x; y = c.y - height * 0.5F * parent.getScale(); z = c.z;
        }
        public Vec3d centeredPosition() { return new Vec3d(x, y + height * 0.5F * parent.getScale(), z); }
        public Vec3d centeredPosition(float pt) { return new Vec3d(prevX + (x - prevX) * pt, prevY + (y - prevY) * pt + height * 0.5F * parent.getScale(), prevZ + (z - prevZ) * pt); }
        public float calculateAnimationAngle(float pt, boolean pitch) {
            TremorzillaEntity p = parent;
            Vec3d connection;
            if (connectedTo != null) connection = connectedTo.centeredPosition(pt);
            else connection = new Vec3d(p.prevPosX + (p.posX - p.prevPosX) * pt, p.prevPosY + (p.posY - p.prevPosY) * pt + p.height * 0.5F, p.prevPosZ + (p.posZ - p.prevPosZ) * pt)
                    .addVector(0, p.isTremorzillaSwimming() ? 0F : -4F * p.getScale() - p.getLegSolverBodyOffset(), 0);
            float parentRot = -(p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt) - 90F;
            Vec3d center = centeredPosition(pt);
            Vec3d back = center.add(connection.subtract(center).normalize().scale(-width * p.getScale()));
            double d0 = connection.x - back.x, d1 = connection.y - back.y, d2 = connection.z - back.z;
            if (pitch) return MathHelper.wrapDegrees((float) (-(MathHelper.atan2(d1, MathHelper.sqrt(d0 * d0 + d2 * d2)) * 180F / Math.PI)));
            return (float) (MathHelper.atan2(d2, d0) * 57.2957763671875D) + parentRot;
        }
    }

    // ------------------------------------------------------------------ riding / interaction
    @Override
    public void onRiderKey(EntityPlayerMP rider, int key) {
        if (key == 1) {
            if (getMeterAmount() >= 1F && getAnimation() == NO_ANIMATION && !wantsToUseBeam) {
                renderYawOffset = rider.rotationYawHead; rotationYaw = rider.rotationYawHead;
                wantsToUseBeam = true;
                maxBeamTime = 200;
            }
        } else if (key == 0 && getAnimation() == NO_ANIMATION) {
            rotationYawHead = rider.rotationYawHead;
            float d = rand.nextFloat();
            if (d < 0.33F) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_SCRATCH : ANIMATION_RIGHT_SCRATCH);
            else if (d < 0.66F && !isTremorzillaSwimming()) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_STOMP : ANIMATION_RIGHT_STOMP);
            else tryAnimation(ANIMATION_BITE);
        }
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        Animation a = getAnimation();
        Entity rider = getControllingPassenger();
        if (a == ANIMATION_LEFT_STOMP || a == ANIMATION_RIGHT_STOMP || a == ANIMATION_LEFT_TAIL || a == ANIMATION_RIGHT_TAIL || (isFiring() && rider == null)) {
            super.travel(0, 0, 0);
            return;
        }
        if (rider instanceof EntityLivingBase) {
            EntityLivingBase r = (EntityLivingBase) rider;
            setAttackTarget(null);
            if (r.moveForward != 0 || r.moveStrafing != 0) {
                rotationYaw = r.rotationYaw; prevRotationYaw = rotationYaw;
                rotationPitch = r.rotationPitch * 0.25F;
                rotationYawHead = r.rotationYawHead;
            }
            setAIMoveSpeed((float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
            float f = r.moveForward < 0 ? 0.5F : 1F;
            if (isInWater()) {
                motionY += r.getLookVec().y * 0.05;
                super.travel(r.moveStrafing * 0.25F, 0, r.moveForward * 0.8F * f);
            } else super.travel(r.moveStrafing * 0.35F, 0, r.moveForward * 0.8F * f);
            return;
        }
        if (isInWater()) {
            moveRelative(strafe, vertical, forward, (float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * 0.2F);
            move(MoverType.SELF, motionX, motionY, motionZ);
            if (collidedHorizontally) motionY += 0.05;
            motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
            return;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return getControllingPassenger() instanceof EntityLivingBase; }
    @Override public boolean canOwnerMount(EntityPlayer p) { return !isChild(); }
    @Override public double getMountedYOffset() { return 8.25D * getScale(); }
    @Override public boolean shouldDismountInWater(Entity rider) { return false; }

    @Override
    public void updatePassenger(Entity p) {
        if (!isPassenger(p)) return;
        float swim = getSwimAmount(1F);
        float walkSwing = (float) (Math.cos(limbSwing * 0.25F + 1F) * 0.75F * limbSwingAmount - 1.5F * limbSwingAmount) * (1F - swim);
        Vec3d seat = new Vec3d(0F, 2F - 6.5D * swim, 1.0F + 6 * swim - walkSwing).rotateYaw(-renderYawOffset * 0.017453292F);
        p.fallDistance = 0;
        p.setPosition(posX + seat.x, posY + seat.y + getMountedYOffset() - getLegSolverBodyOffset() + p.getYOffset(), posZ + seat.z);
    }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (!isTamed() && s.getItem() == Item.getItemFromBlock(ToxicBlocks.WASTE_DRUM) && getAnimation() == NO_ANIMATION) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            tryAnimation(ANIMATION_CHEW);
            lastFedPlayer = p;
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override
    public void playLivingSound() { if (getAnimation() == NO_ANIMATION && !world.isRemote && !isFiring()) tryAnimation(ANIMATION_SPEAK); }

    @Override public Animation[] getAnimations() {
        return new Animation[]{ANIMATION_SPEAK, ANIMATION_ROAR_1, ANIMATION_ROAR_2, ANIMATION_RIGHT_SCRATCH, ANIMATION_LEFT_SCRATCH, ANIMATION_RIGHT_TAIL, ANIMATION_LEFT_TAIL, ANIMATION_RIGHT_STOMP, ANIMATION_LEFT_STOMP, ANIMATION_BITE, ANIMATION_PREPARE_BREATH, ANIMATION_CHEW};
    }

    @Override public boolean tamesFromHatching() { return true; }
    @Override public boolean isBreedingItem(ItemStack s) { return isTamed() && s.getItem() == Item.getItemFromBlock(ToxicBlocks.BLOCK_OF_URANIUM); }
    @Override public Block getEggBlock() { return ToxicBlocks.TREMORZILLA_EGG; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithEntity(Entity e) {}
    @Override public int getMaxFallHeight() { return super.getMaxFallHeight() + 10; }
    @Override public void fall(float d, float m) { if (d > 12) super.fall(d - 12, m); }
    @Override public int getVerticalFaceSpeed() { return 3; }
    @Override public int getHorizontalFaceSpeed() { return 3; }
    @Override public float getEyeHeight() { return height * 0.85F; }
    @Override public boolean isNonBoss() { return false; }
    @Override public boolean isInRangeToRenderDist(double d) { return Math.sqrt(d) < 1024D; }
    @Override public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(12); }
    @Override protected int getExperiencePoints(EntityPlayer p) { return 50; }
    @Override public boolean isEntityInvulnerable(DamageSource s) { return s == ToxicCaves.RADIATION_DAMAGE || s == ToxicCaves.NUKE_DAMAGE || s == ToxicCaves.ACID_DAMAGE || super.isEntityInvulnerable(s); }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        // limb animation from real horizontal movement (calculateEntityAnimation)
        float d = MathHelper.sqrt((posX - lastStompX) * (posX - lastStompX) + (posZ - lastStompZ) * (posZ - lastStompZ));
        float target = Math.min(d * (isBeingRidden() ? 1.5F : 4F), 1F);
        limbSwingAmount += (target - limbSwingAmount) * 0.4F;
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("tremorzilla_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("tremorzilla_death"); }
    @Override protected float getSoundVolume() { return 4F; }
    @Override protected void playStepSound(BlockPos p, Block b) {}

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        if (isChild()) return;
        dropItem(ToxicItems.URANIUM, 20 + rand.nextInt(21 + looting * 3));
        dropItem(ToxicItems.URANIUM_SHARD, 10 + rand.nextInt(11 + looting * 3));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        t.setInteger("Charge", getCharge());
        t.setFloat("SpikesDownAmount", getSpikesDownAmount());
        t.setBoolean("ServerBeamTrigger", wantsToUseBeam);
        t.setInteger("TameAttempts", tameAttempts);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        setCharge(t.getInteger("Charge"));
        setSpikesDownAmount(t.getFloat("SpikesDownAmount"));
        wantsToUseBeam = t.getBoolean("ServerBeamTrigger");
        tameAttempts = t.getInteger("TameAttempts");
    }

    /** TremorzillaAttackGoal. */
    private class AttackGoal extends EntityAIBase {
        private Vec3d lastNav;
        AttackGoal() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive() && !isBeingRidden(); }
        public void startExecuting() { lastNav = null; }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            double dist = getDistance(t);
            float combined = width + t.width;
            Animation a = getAnimation();
            if (!isFiring()) {
                if (isPowered() && !wantsToUseBeam && rand.nextInt(100) == 0 && !isChild() && !isSitting()) wantsToUseBeam = true;
                if (!wantsToUseBeam && a != ANIMATION_RIGHT_TAIL && a != ANIMATION_LEFT_TAIL && a != ANIMATION_LEFT_STOMP && a != ANIMATION_RIGHT_STOMP) getLookHelper().setLookPosition(t.posX, t.posY + t.getEyeHeight(), t.posZ, 1F, 30F);
                if (lastNav == null || (getNavigator().noPath() && dist > combined + 1) || lastNav.distanceTo(t.getPositionVector()) > width - 1) {
                    getNavigator().tryMoveToEntityLiving(t, 1.0D);
                    lastNav = t.getPositionVector();
                }
            }
            if (dist < combined + 3.0D && !isFiring() && a == NO_ANIMATION) {
                float d = rand.nextFloat();
                if (d < 0.25) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_SCRATCH : ANIMATION_RIGHT_SCRATCH);
                else if (d < 0.5 && !isTremorzillaSwimming() && !isChild()) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_STOMP : ANIMATION_RIGHT_STOMP);
                else if (d < 0.75 && !isTremorzillaSwimming() && !isChild()) tryAnimation(rand.nextBoolean() ? ANIMATION_LEFT_TAIL : ANIMATION_RIGHT_TAIL);
                else tryAnimation(ANIMATION_BITE);
            }
            if (!wantsToUseBeam && !isChild()) tryRoar();
        }
    }
}
