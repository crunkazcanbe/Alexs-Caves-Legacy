package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * Mine guardian: a living sea mine chained to an anchor on the seafloor. It sweeps a searchlight eye; anything
 * caught in the beam is chased to the end of the chain, and when close it swells up and detonates.
 */
public class MineGuardianEntity extends SwimmingMob implements IMob {
    private static final DataParameter<Boolean> EXPLODING = EntityDataManager.createKey(MineGuardianEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SCANNING = EntityDataManager.createKey(MineGuardianEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> EYE_CLOSED = EntityDataManager.createKey(MineGuardianEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> ANCHOR = EntityDataManager.createKey(MineGuardianEntity.class, DataSerializers.VARINT);
    private final Progress explode = new Progress(20F);
    private final Progress scan = new Progress(5F);
    @Nullable private BlockPos anchorPos;
    private int chainLength = 10, scanTime, sinceTarget;

    public MineGuardianEntity(World w) { super(w); setSize(1.3F, 1.3F); experienceValue = 5; }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(EXPLODING, false);
        dataManager.register(SCANNING, false);
        dataManager.register(EYE_CLOSED, false);
        dataManager.register(ANCHOR, -1);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIBase() {
            { setMutexBits(3); }
            public boolean shouldExecute() { return getAttackTarget() != null && getAttackTarget().isEntityAlive(); }
            public void updateTask() {
                EntityLivingBase t = getAttackTarget();
                getLookHelper().setLookPositionWithEntity(t, 30F, 30F);
                if (ticksExisted % 5 == 0) getNavigator().tryMoveToEntityLiving(t, 1.4);
                if (getDistance(t) < width + 1.5F && !isExploding()) { setExploding(true); playSound(ACSounds.get(isInWater() ? "mine_guardian_explode" : "mine_guardian_land_explode"), 2F, 1F); }
            }
        });
        tasks.addTask(2, new RandomSwimGoal(this, 60, 4, 3, 0.6));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    public boolean isExploding() { return dataManager.get(EXPLODING); }
    public void setExploding(boolean b) { dataManager.set(EXPLODING, b); }
    public boolean isScanning() { return dataManager.get(SCANNING); }
    public boolean isEyeClosed() { return dataManager.get(EYE_CLOSED); }
    public float getExplodeProgress(float pt) { return explode.get(pt); }
    public float getScanProgress(float pt) { return scan.get(pt); }
    @Nullable public Entity getAnchor() { int id = dataManager.get(ANCHOR); return id < 0 ? null : world.getEntityByID(id); }
    /** Model hooks. */
    public Vec3d getEyePosition(float pt) { return getPositionEyes(pt); }
    public Vec3d getViewVector(float pt) { return getLook(pt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        explode.tick(isExploding());
        scan.tick(isScanning());
        if (world.isRemote) return;
        if (isExploding()) {
            motionX *= 0.3; motionZ *= 0.3;
            if (explode.cur >= 20F) {
                setDead();
                DepthChargeEntity.underwaterExplosion(world, this, posX, posY + height * 0.5, posZ, 5F, true);
            }
        }
        // anchor + chain
        if (anchorPos == null) {
            BlockPos p = new BlockPos(this);
            while (p.getY() > 2 && world.getBlockState(p.down()).getMaterial().isLiquid()) p = p.down();
            anchorPos = p;
            chainLength = 7 + rand.nextInt(6);
        }
        Entity anchor = getAnchor();
        if (!(anchor instanceof MineGuardianAnchorEntity) || anchor.isDead) {
            MineGuardianAnchorEntity a = new MineGuardianAnchorEntity(world);
            a.setPosition(anchorPos.getX() + 0.5, anchorPos.getY(), anchorPos.getZ() + 0.5);
            a.guardian = this;
            world.spawnEntity(a);
            dataManager.set(ANCHOR, a.getEntityId());
        } else ((MineGuardianAnchorEntity) anchor).guardian = this;
        double dx = posX - (anchorPos.getX() + 0.5), dy = posY - anchorPos.getY(), dz = posZ - (anchorPos.getZ() + 0.5);
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > chainLength) { // the chain pulls it back
            double pull = (d - chainLength) / d * 0.2;
            motionX -= dx * pull; motionY -= dy * pull; motionZ -= dz * pull;
        } else if (isInWater() && getAttackTarget() == null) motionY += 0.006; // buoyant: the chain hangs taut
        if (!isInWater() && onGround) {
            motionX += (rand.nextFloat() * 2F - 1F) * 0.6F; motionY += 0.6F; motionZ += (rand.nextFloat() * 2F - 1F) * 0.6F;
            rotationYaw = rand.nextFloat() * 360F;
            playSound(ACSounds.get("mine_guardian_flop"), 1F, 1F);
        }
        // searchlight scanning (ScanGoal)
        EntityLivingBase target = getAttackTarget();
        if (target == null || !target.isEntityAlive()) sinceTarget++; else sinceTarget = 0;
        if (target == null && !isScanning() && rand.nextInt(80) == 0) { dataManager.set(SCANNING, true); scanTime = 0; }
        if (isScanning()) {
            dataManager.set(EYE_CLOSED, false);
            rotationYaw += 3F; rotationYawHead = rotationYaw; renderYawOffset = rotationYaw;
            if (scanTime % 20 == 0) playSound(ACSounds.get("mine_guardian_scan"), 1F, 1F);
            if (scanTime % 5 == 0 && scan.cur >= 5F) {
                Vec3d eye = getPositionEyes(1F), end = eye.add(getLook(1F).scale(8));
                RayTraceResult hit = world.rayTraceBlocks(eye, end, false, true, false);
                Vec3d to = hit != null ? hit.hitVec : end;
                for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(to.x - 3.5, to.y - 3.5, to.z - 3.5, to.x + 3.5, to.y + 3.5, to.z + 3.5))) {
                    if (valid(e) && canEntityBeSeen(e)) { setAttackTarget(e); dataManager.set(SCANNING, false); break; }
                }
            }
            if (++scanTime > 120) dataManager.set(SCANNING, false);
        } else if (target == null && sinceTarget > 200 && rand.nextInt(200) == 0) dataManager.set(EYE_CLOSED, !isEyeClosed());
    }

    private boolean valid(EntityLivingBase e) {
        if (e == this || e instanceof MineGuardianEntity || e instanceof DeepOneBaseEntity) return false;
        if (e instanceof EntityPlayer) return !((EntityPlayer) e).capabilities.isCreativeMode && !((EntityPlayer) e).isSpectator();
        return e.width > 0.9F && !(e instanceof SwimmingMob);
    }

    @Override public boolean attackEntityAsMob(Entity e) { return false; }
    @Override protected boolean breathesWater() { return false; }
    @Override protected boolean flopsOnLand() { return false; }
    @Override protected double sinkSpeed() { return 0; }
    @Override public boolean getCanSpawnHere() { return world.getDifficulty() != net.minecraft.world.EnumDifficulty.PEACEFUL && world.getBlockState(new BlockPos(this)).getMaterial() == Material.WATER; }
    @Override public void setDead() { super.setDead(); Entity a = getAnchor(); if (a != null && !world.isRemote) a.setDead(); }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(isInWater() ? "mine_guardian_idle" : "mine_guardian_land_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get(isInWater() ? "mine_guardian_hurt" : "mine_guardian_land_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get(isInWater() ? "mine_guardian_death" : "mine_guardian_land_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { int n = rand.nextInt(3 + looting); if (n > 0) dropItem(AbyssalItems.DEPTH_CHARGE, n); }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        if (anchorPos != null) t.setLong("AnchorPos", anchorPos.toLong());
        t.setInteger("ChainLength", chainLength);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        if (t.hasKey("AnchorPos")) anchorPos = BlockPos.fromLong(t.getLong("AnchorPos"));
        if (t.hasKey("ChainLength")) chainLength = t.getInteger("ChainLength");
    }
}
