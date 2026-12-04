package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Corrodent: a burrowing worm-rodent that swims through stone and dirt, bursts out to bite and dives back in;
 * afraid of bright light. The model trails its hips/tail along the dig path (trail ring buffer like the original).
 */
public class CorrodentEntity extends ForlornMob {
    private static final DataParameter<Boolean> DIGGING = EntityDataManager.createKey(CorrodentEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> AFRAID = EntityDataManager.createKey(CorrodentEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Float> DIG_PITCH = EntityDataManager.createKey(CorrodentEntity.class, DataSerializers.FLOAT);
    public static final Animation ANIMATION_BITE = Animation.create(15);
    private final Progress dig = new Progress(5F), fear = new Progress(5F);
    private final float[][] trail = new float[64][2];
    private int trailPointer = -1, timeDigging, burrowCheck, evadeFor, fleeLight, wanderTime;
    private boolean burrowing;
    private float prevDigPitch, fakeYaw;
    private Vec3d goal;

    public CorrodentEntity(World w) { super(w, "corrodent"); setSize(0.9F, 0.9F); experienceValue = 7; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(DIGGING, false); dataManager.register(AFRAID, false); dataManager.register(DIG_PITCH, 0F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1D, 0.01F) { @Override public boolean shouldExecute() { return !isDigging() && super.shouldExecute(); } });
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 12F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, 10, false, false, null));
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_BITE}; }

    public boolean isDigging() { return dataManager.get(DIGGING); }
    void setDigging(boolean b) { dataManager.set(DIGGING, b); }
    public float getDigAmount(float pt) { return dig.get(pt); }
    public float getAfraidAmount(float pt) { return fear.get(pt); }
    public float getDigPitch(float pt) { return prevDigPitch + (dataManager.get(DIG_PITCH) - prevDigPitch) * pt; }

    public float getTrailTransformation(int pointer, int index, float pt) {
        if (trailPointer < 0) return index == 0 ? dataManager.get(DIG_PITCH) : renderYawOffset;
        if (isDead) pt = 1F;
        int i = trailPointer - pointer & 63, j = trailPointer - pointer - 1 & 63;
        float d0 = trail[j][index];
        return d0 + (trail[i][index] - d0) * pt;
    }

    boolean canDig(BlockPos p) {
        IBlockState s = world.getBlockState(p);
        Block b = s.getBlock();
        if (s.getMaterial().isLiquid() || b == Blocks.BEDROCK || b == Blocks.OBSIDIAN || b == Blocks.END_PORTAL_FRAME || b.hasTileEntity(s)) return false;
        float h = s.getBlockHardness(world, p);
        return h >= 0 && h <= 5;
    }

    private boolean inWall() {
        IBlockState s = world.getBlockState(new BlockPos(posX, posY + 0.4, posZ));
        return s.getMaterial().isSolid();
    }

    @Override
    public void onUpdate() {
        prevDigPitch = dataManager.get(DIG_PITCH);
        noClip = isDigging();
        super.onUpdate();
        renderYawOffset = approachDegrees(prevRenderYawOffset, renderYawOffset, 10);
        boolean moving = Math.abs(posX - prevPosX) + Math.abs(posY - prevPosY) + Math.abs(posZ - prevPosZ) > 0.1;
        if (!isDigging() || !moving) dataManager.set(DIG_PITCH, approachDegrees(dataManager.get(DIG_PITCH), 0, 10));
        // trail for the model's hips/tail
        float dp = dataManager.get(DIG_PITCH);
        if (trailPointer == -1) { fakeYaw = renderYawOffset; for (float[] t : trail) { t[0] = dp; t[1] = fakeYaw; } }
        fakeYaw = approachDegrees(fakeYaw, renderYawOffset, 10);
        if (++trailPointer == trail.length) trailPointer = 0;
        trail[trailPointer][0] = dp; trail[trailPointer][1] = fakeYaw;
        if (dig.cur == 5F && !isDigging()) playSound(ACSounds.get("corrodent_dig_stop"), 1F, 1F);
        dig.tick(isDigging());
        fear.tick(dataManager.get(AFRAID));
        if (world.isRemote) {
            if (isDigging() && moving) {
                BlockPos surf = new BlockPos(this);
                for (int k = 0; k < 6 && world.getBlockState(surf).getMaterial().isSolid(); k++) surf = surf.up();
                IBlockState ss = world.getBlockState(surf.down());
                if (ss.getMaterial().isSolid()) for (int i = 0; i < 4; i++)
                    world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + (rand.nextFloat() - 0.5), surf.getY() + 0.1, posZ + (rand.nextFloat() - 0.5), rand.nextFloat() - 0.5, rand.nextFloat() + 0.5, rand.nextFloat() - 0.5, Block.getStateId(ss));
                if (ticksExisted % 20 == 0) world.playSound(posX, posY, posZ, ACSounds.get("corrodent_dig_loop"), getSoundCategory(), 0.6F, 1F, false);
            }
            return;
        }
        // fear of light (CorrodentFearLightGoal): bright light makes it dive away
        int light = world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, new BlockPos(posX, posY + 0.5, posZ));
        dataManager.set(AFRAID, light > 8 && !isDigging());
        if (light > 8 && fleeLight <= 0) { fleeLight = 60; evadeFor = 60; }
        if (fleeLight > 0) fleeLight--;
        if (isDigging()) {
            timeDigging++;
            setNoGravity(inWall());
            if (dataManager.get(DIG_PITCH) == 0 && timeDigging < 3) dataManager.set(DIG_PITCH, 90F);
            if (timeDigging > 40 && !inWall() && evadeFor <= 0 && !burrowing) { setDigging(false); motionY += 0.35; dataManager.set(DIG_PITCH, -90F); }
        } else { timeDigging = 0; setNoGravity(false); }
        tickAttack();
        if (isDigging() && goal != null) {
            Vec3d d = goal.subtract(getPositionVector());
            double len = d.lengthVector();
            if (len > 0.5) {
                d = d.scale(0.06 / len);
                BlockPos next = new BlockPos(posX + d.x * 8, posY + 0.4 + d.y * 8, posZ + d.z * 8);
                if (world.isAirBlock(next) || canDig(next)) { motionX += d.x; motionY += d.y; motionZ += d.z; }
                float yaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90F;
                rotationYaw = renderYawOffset = approachDegrees(rotationYaw, yaw, 15);
                float pitch = (float) -(MathHelper.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI);
                dataManager.set(DIG_PITCH, approachDegrees(dataManager.get(DIG_PITCH), pitch, 10));
            } else goal = null;
            motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
        }
    }

    @Override public void move(MoverType type, double x, double y, double z) {
        if (isDigging()) { setPosition(posX + x, posY + y, posZ + z); return; }
        super.move(type, x, y, z);
    }

    private void tickAttack() {
        EntityLivingBase t = getAttackTarget();
        if (t == null || !t.isEntityAlive()) {
            burrowing = false;
            if (isDigging() && (goal == null || ++wanderTime > 200)) {
                wanderTime = 0;
                if (timeDigging > 300 || rand.nextInt(4) == 0) goal = new Vec3d(posX + rand.nextInt(10) - 5, posY + 6, posZ + rand.nextInt(10) - 5);
                else goal = new Vec3d(posX + rand.nextInt(16) - 8, posY + rand.nextInt(6) - 3, posZ + rand.nextInt(16) - 8);
            } else if (!isDigging() && onGround && rand.nextInt(400) == 0) { setDigging(true); goal = new Vec3d(posX + rand.nextInt(16) - 8, posY - 3, posZ + rand.nextInt(16) - 8); }
            if (evadeFor > 0) evadeFor--;
            return;
        }
        double dist = getDistance(t);
        float f = width + t.width;
        if (burrowCheck++ > 40 && getAnimation() == NO_ANIMATION) {
            burrowCheck = 0;
            if (!burrowing) { if (onGround && dist > f && (dist > 20 || rand.nextInt(4) == 0)) { burrowing = true; evadeFor = 60 + rand.nextInt(40); } }
            else if (dist < f + 1 || rand.nextInt(10) == 0) { burrowing = false; evadeFor = 0; }
        }
        if (evadeFor > 0) {
            evadeFor--;
            setDigging(true);
            if (goal == null) { Vec3d away = getPositionVector().subtract(t.getPositionVector()).normalize().scale(8); goal = getPositionVector().add(away).addVector(0, -2, 0); }
        } else if (burrowing) {
            if (onGround || inWall()) setDigging(true);
            goal = t.getPositionVector().addVector(0, -0.5, 0);
            if (!inWall() && dist < 4) { setDigging(false); burrowing = false; }
        } else {
            if (!inWall()) { setDigging(false); getNavigator().tryMoveToEntityLiving(t, 1.5); }
            else { setDigging(true); goal = t.getPositionVector().addVector(0, 1, 0); }
        }
        getLookHelper().setLookPositionWithEntity(t, 30, 30);
        if (dist < f + 1F) tryAnimation(ANIMATION_BITE);
        if (getAnimation() == ANIMATION_BITE) {
            setDigging(false);
            if (getAnimationTick() == 8) {
                if (hitIfClose(t, 1.2F, 1.5F)) playSound(ACSounds.get("corrodent_attack"), 1F, 1F);
                if (rand.nextBoolean()) evadeFor = 60 + rand.nextInt(40);
            }
        }
    }

    @Override public boolean isEntityInsideOpaqueBlock() { return !isDigging() && super.isEntityInsideOpaqueBlock(); }
    @Override public boolean attackEntityFrom(DamageSource s, float a) { return s != DamageSource.IN_WALL && super.attackEntityFrom(s, a); }
    @Override public void fall(float d, float m) {}
    @Override protected void dropFewItems(boolean hit, int looting) {
        int t = rand.nextInt(2 + rand.nextInt(1 + looting)); if (t > 0) dropItem(ForlornItems.CORRODENT_TEETH, t);
        int d = rand.nextInt(3 + rand.nextInt(1 + looting)); if (d > 0) entityDropItem(new net.minecraft.item.ItemStack(Blocks.DIRT, d, 1), 0);
    }
}
