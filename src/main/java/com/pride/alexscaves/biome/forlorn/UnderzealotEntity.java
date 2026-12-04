package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/**
 * Underzealot: small hooded cultist. Burrows through the ground and pops up elsewhere, snuffs out torches, and in packs
 * captures vespers / gloomoths, carries them to an altar spot and prays around them until a dark cloud transforms the
 * sacrifice (vesper -> Forsaken, gloomoth -> Watcher). Port of UnderzealotEntity + its goals.
 */
public class UnderzealotEntity extends ForlornMob {
    private static final DataParameter<Boolean> BURIED = EntityDataManager.createKey(UnderzealotEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CARRYING = EntityDataManager.createKey(UnderzealotEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> PRAYING = EntityDataManager.createKey(UnderzealotEntity.class, DataSerializers.BOOLEAN);
    public static final Animation ANIMATION_ATTACK_0 = Animation.create(15);
    public static final Animation ANIMATION_ATTACK_1 = Animation.create(15);
    public static final Animation ANIMATION_BREAKTORCH = Animation.create(15);
    public static final int MAX_WORSHIP_TIME = 500;
    private final Progress buried = new Progress(20F), carrying = new Progress(5F), praying = new Progress(5F);
    public int sacrificeCooldown, cloudCooldown;
    private int idleBuryIn = 400, reemergeTime, worship, captureCheck;
    private BlockPos reemergePos, altar, torch;
    private EntityLivingBase sacrifice;
    private UnderzealotEntity leader;

    public UnderzealotEntity(World w) {
        super(w, "underzealot");
        setSize(0.8F, 1.2F);
        buried.cur = buried.prev = 20F;
        idleBuryIn = 400 + rand.nextInt(800);
        experienceValue = 6;
        ((PathNavigateGround) getNavigator()).setBreakDoors(true);
        ((PathNavigateGround) getNavigator()).setEnterDoors(true);
    }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(BURIED, false); dataManager.register(CARRYING, false); dataManager.register(PRAYING, false); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(2, new EntityAIOpenDoor(this, true));
        tasks.addTask(9, new EntityAIWanderAvoidWater(this, 1.0D, 0.01F) { @Override public boolean shouldExecute() { return !busy() && super.shouldExecute(); } });
        tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(10, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, UnderzealotEntity.class));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true, false, null) { @Override public boolean shouldExecute() { return !targetingBlocked() && super.shouldExecute(); } });
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_ATTACK_0, ANIMATION_ATTACK_1, ANIMATION_BREAKTORCH}; }

    public boolean isBuried() { return dataManager.get(BURIED); }
    public boolean isCarrying() { return dataManager.get(CARRYING); }
    public boolean isPraying() { return dataManager.get(PRAYING); }
    public float getBuriedProgress(float pt) { return buried.get(pt); }
    public float getCarryingProgress(float pt) { return carrying.get(pt); }
    public float getPrayingProgress(float pt) { return praying.get(pt); }
    public boolean isDigging() { float b = buried.cur; return b > 0 && b < 20; }

    private boolean busy() { return isBuried() || isDigging() || isCarrying() || isPraying() || leader != null && leader.isCarrying(); }
    private boolean targetingBlocked() { return leader != null && leader.isCarrying() || isCarrying() || isPraying(); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        buried.tick(isBuried(), 1.5F);
        carrying.tick(isCarrying());
        praying.tick(isPraying());
        if ((buried.cur == 0 && buried.prev > 0) || (buried.cur == 20 && buried.prev < 20)) playSound(ACSounds.get("underzealot_dig"), 1F, 1F);
        if (world.isRemote) {
            if (isDigging()) {
                IBlockState on = stateBelow();
                if (on.getMaterial().isSolid()) for (int i = 0; i < 3; i++) world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + (rand.nextFloat() - 0.5) * 0.8, posY, posZ + (rand.nextFloat() - 0.5) * 0.8, rand.nextFloat() - 0.5, rand.nextFloat() + 0.5, rand.nextFloat() - 0.5, Block.getStateId(on));
            }
            if (isPraying() && rand.nextInt(3) == 0) ForlornParticles.magic(world, posX, posY + 1.2, posZ);
            return;
        }
        if (sacrificeCooldown > 0) sacrificeCooldown--;
        if (cloudCooldown > 0) cloudCooldown--;
        dataManager.set(CARRYING, !getPassengers().isEmpty());
        if (isDigging()) { motionX = 0; motionZ = 0; getNavigator().clearPath(); }
        if (isBuried() && buried.cur >= 20F) {
            if (reemergeTime-- < 0) {
                if (reemergePos != null) setPositionAndUpdate(reemergePos.getX() + 0.5, reemergePos.getY(), reemergePos.getZ() + 0.5);
                idleBuryIn = 400 + rand.nextInt(800);
                dataManager.set(BURIED, false);
            }
            return;
        } else if (idleDigs() && idleBuryIn-- < 0 && onGround) {
            bury(findReemerge(new BlockPos(this), 10), 40 + rand.nextInt(60));
        }
        if (isBuried()) return;
        tickPack();
        if (!tickSacrifice() && !tickCapture()) {
            if (!tickMelee()) tickBreakLight();
        }
    }

    private boolean idleDigs() { EntityLivingBase t = getAttackTarget(); return !isCarrying() && leader == null && !isPraying() && getAnimation() == NO_ANIMATION && (t == null || !t.isEntityAlive()); }

    public void bury(BlockPos at, int time) { dataManager.set(BURIED, true); reemergePos = at; reemergeTime = time; getNavigator().clearPath(); }

    BlockPos findReemerge(BlockPos around, int range) {
        for (int i = 0; i < 15; i++) {
            BlockPos p = around.add(rand.nextInt(range * 2) - range, 4, rand.nextInt(range * 2) - range);
            for (int k = 0; k < 10 && world.isAirBlock(p.down()); k++) p = p.down();
            if (world.isAirBlock(p) && world.isAirBlock(p.up()) && world.getBlockState(p.down()).getMaterial().isSolid()) return p;
        }
        return new BlockPos(this);
    }

    // ---- pack (AnimalJoinPackGoal): followers trail the closest carrying zealot
    private void tickPack() {
        if (ticksExisted % 20 != 0) return;
        if (leader != null && (!leader.isEntityAlive() || leader.getDistance(this) > 32 || !leader.isCarrying())) leader = null;
        if (leader == null && !isCarrying()) {
            for (UnderzealotEntity u : world.getEntitiesWithinAABB(UnderzealotEntity.class, getEntityBoundingBox().grow(24))) {
                if (u != this && u.isCarrying()) { leader = u; break; }
            }
        }
    }

    private int prayersAround() {
        int n = 0;
        for (UnderzealotEntity u : world.getEntitiesWithinAABB(UnderzealotEntity.class, getEntityBoundingBox().grow(6))) if (u != this && u.isPraying()) n++;
        return n;
    }

    /** UnderzealotSacrificeGoal: leader walks to an altar spot; followers circle and pray; enough prayer = dark cloud. */
    private boolean tickSacrifice() {
        if (sacrificeCooldown > 0) { dataManager.set(PRAYING, false); return false; }
        if (leader != null) {
            BlockPos c = leader.altar;
            if (c == null || leader.getDistanceSq(c) > 6) { dataManager.set(PRAYING, false); getNavigator().tryMoveToEntityLiving(leader, 1.1); return true; }
            List<UnderzealotEntity> pack = world.getEntitiesWithinAABB(UnderzealotEntity.class, leader.getEntityBoundingBox().grow(24), u -> u.leader == leader);
            int idx = Math.max(0, pack.indexOf(this));
            double a = idx / (double) Math.max(1, pack.size()) * Math.PI * 2;
            Vec3d at = new Vec3d(c.getX() + 0.5 + Math.cos(a) * 2, c.getY() + 1, c.getZ() + 0.5 + Math.sin(a) * 2);
            if (getDistanceSq(at.x, at.y, at.z) < 4) {
                dataManager.set(PRAYING, true);
                getNavigator().clearPath();
                getLookHelper().setLookPosition(c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 0.5, 30, 30);
                if (worship++ % 40 == 0) playSound(ACSounds.get("underzealot_chant"), 1F, 0.9F + rand.nextFloat() * 0.2F);
            } else {
                dataManager.set(PRAYING, false);
                if (!getNavigator().tryMoveToXYZ(at.x, at.y, at.z, 1) && rand.nextInt(60) == 0) bury(new BlockPos(at), 20 + rand.nextInt(20));
            }
            return true;
        }
        if (!isCarrying()) { altar = null; worship = 0; return false; }
        if (altar == null || world.isAirBlock(altar)) altar = findAltar();
        if (altar == null) return true;
        if (getDistanceSq(altar.up()) < 4) {
            getNavigator().clearPath();
            worship++;
            if (worship % 10 == 0) world.setEntityState(this, (byte) 77);
            if (worship > MAX_WORSHIP_TIME - 300 && cloudCooldown <= 0 && prayersAround() >= 3) {
                Entity p = getPassengers().isEmpty() ? null : getPassengers().get(0);
                if (p instanceof Sacrifice) {
                    ((Sacrifice) p).triggerSacrificeIn(300);
                    cloudCooldown = 400;
                    playSound(ACSounds.get("dark_cloud_appear"), 4F, 1F);
                    ForlornProjectiles.DarkCloud cloud = new ForlornProjectiles.DarkCloud(world);
                    cloud.setPosition(altar.getX() + 0.5, altar.getY() + 6, altar.getZ() + 0.5);
                    world.spawnEntity(cloud);
                }
            }
            if (worship > MAX_WORSHIP_TIME + 400) { removePassengers(); sacrificeCooldown = 100; worship = 0; }
        } else getNavigator().tryMoveToXYZ(altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, 1);
        return true;
    }

    private BlockPos findAltar() {
        BlockPos me = new BlockPos(this);
        for (int i = 0; i < 20; i++) {
            BlockPos p = me.add(rand.nextInt(20) - 10, 5, rand.nextInt(20) - 10);
            if (!world.isBlockLoaded(p)) continue;
            for (int k = 0; k < 16 && world.isAirBlock(p); k++) p = p.down();
            int bad = 0;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (world.isAirBlock(p.add(x, 0, z))) bad++;
            if (bad <= 5 && !world.isAirBlock(p)) return p;
        }
        return null;
    }

    /** UnderzealotCaptureSacrificeGoal. */
    private boolean tickCapture() {
        if (isCarrying() || leader != null || sacrificeCooldown > 0) { sacrifice = null; return false; }
        if (sacrifice == null) {
            if (++captureCheck % 10 != 0 || rand.nextInt(3) != 0) return false;
            double best = Double.MAX_VALUE;
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(20), e -> e instanceof Sacrifice && !e.isRiding())) {
                if (!((Sacrifice) e).isValidSacrifice(distToGround(e)) || !(e instanceof VesperEntity || rand.nextInt(4) == 0)) continue;
                double d = e.getDistanceSq(this);
                if (d < best && canEntityBeSeen(e)) { best = d; sacrifice = e; }
            }
            if (sacrifice == null) return false;
        }
        if (!sacrifice.isEntityAlive() || sacrifice.isRiding()) { sacrifice = null; return false; }
        getNavigator().tryMoveToEntityLiving(sacrifice, 1.0);
        if (getDistance(sacrifice) < 1.4F + sacrifice.width * 0.5F) { sacrifice.startRiding(this, true); sacrifice = null; }
        else if (sacrifice.posY - posY > 0.5 && onGround && getDistance(sacrifice) < 2.5F) jump();
        return true;
    }

    private int distToGround(Entity e) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(new BlockPos(e));
        int d = 0;
        while (d < 16 && world.isAirBlock(p)) { p.move(net.minecraft.util.EnumFacing.DOWN); d++; }
        return d;
    }

    private boolean tickMelee() {
        EntityLivingBase t = getAttackTarget();
        if (t == null || !t.isEntityAlive() || targetingBlocked()) return false;
        double dist = getDistance(t);
        if (dist > 12 && onGround && rand.nextInt(80) == 0) { bury(findReemerge(new BlockPos(t), 4), 20 + rand.nextInt(60)); return true; }
        getNavigator().tryMoveToEntityLiving(t, 1.3);
        getLookHelper().setLookPositionWithEntity(t, 30, 30);
        if (dist < width + t.width + 1F) tryAnimation(rand.nextBoolean() ? ANIMATION_ATTACK_0 : ANIMATION_ATTACK_1);
        if ((getAnimation() == ANIMATION_ATTACK_0 || getAnimation() == ANIMATION_ATTACK_1) && getAnimationTick() == 8) {
            if (hitIfClose(t, 1F, 1F)) playSound(ACSounds.get("underzealot_attack"), 1F, 1F);
        }
        return true;
    }

    /** UnderzealotBreakLightGoal: walk to torches / lanterns and smash them. */
    private void tickBreakLight() {
        if (torch == null && ticksExisted % 40 == 0) {
            BlockPos me = new BlockPos(this);
            for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-8, -3, -8), me.add(8, 3, 8))) {
                Block b = world.getBlockState(p).getBlock();
                if (b == Blocks.TORCH || b == Blocks.REDSTONE_TORCH || b == Blocks.LIT_PUMPKIN || b == Blocks.SEA_LANTERN) { torch = p.toImmutable(); break; }
            }
        }
        if (torch == null) return;
        Block b = world.getBlockState(torch).getBlock();
        if (b != Blocks.TORCH && b != Blocks.REDSTONE_TORCH && b != Blocks.LIT_PUMPKIN && b != Blocks.SEA_LANTERN) { torch = null; return; }
        getLookHelper().setLookPosition(torch.getX() + 0.5, torch.getY() + 0.5, torch.getZ() + 0.5, 30, 30);
        if (getDistanceSq(torch) < 4) {
            getNavigator().clearPath();
            tryAnimation(ANIMATION_BREAKTORCH);
            if (getAnimation() == ANIMATION_BREAKTORCH && getAnimationTick() == 10) { world.destroyBlock(torch, true); torch = null; }
        } else getNavigator().tryMoveToXYZ(torch.getX() + 0.5, torch.getY(), torch.getZ() + 0.5, 1);
    }

    public void postSacrifice() {
        playSound(ACSounds.get("underzealot_transformation"), 8F, 1F);
        sacrificeCooldown = 6000 + rand.nextInt(6000);
        worship = 0;
        bury(findReemerge(new BlockPos(this), 10), 40 + rand.nextInt(40));
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 77) for (int i = 0; i < 3; i++) ForlornParticles.magic(world, posX + rand.nextGaussian() * 0.5, posY + 2, posZ + rand.nextGaussian() * 0.5);
        else super.handleStatusUpdate(id);
    }

    @Override public double getMountedYOffset() { return height; }
    @Override public void updatePassenger(Entity p) {
        super.updatePassenger(p);
        p.rotationYaw = renderYawOffset;
        if (p instanceof EntityLivingBase) { ((EntityLivingBase) p).renderYawOffset = renderYawOffset; ((EntityLivingBase) p).rotationYawHead = renderYawOffset; }
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean canBeCollidedWith() { return !isBuried() && super.canBeCollidedWith(); }
    @Override public boolean attackEntityFrom(DamageSource s, float a) { return (!isBuried() || s == DamageSource.OUT_OF_WORLD) && super.attackEntityFrom(s, a); }
    @Override public void travel(float strafe, float up, float fwd) { if (isBuried() || isDigging()) { strafe = 0; fwd = 0; } super.travel(strafe, up, fwd); }
    @Override public boolean isEntityInsideOpaqueBlock() { return !isBuried() && super.isEntityInsideOpaqueBlock(); }
    @Override protected boolean canDespawn() { return !isCarrying(); }
    @Override protected void dropFewItems(boolean hit, int looting) { int n = rand.nextInt(3); if (n > 0) dropItem(ForlornItems.DARK_TATTERS, n); if (hit && rand.nextFloat() < 0.025F + 0.01F * looting) dropItem(ForlornItems.DESOLATE_DAGGER, 1); }
}
