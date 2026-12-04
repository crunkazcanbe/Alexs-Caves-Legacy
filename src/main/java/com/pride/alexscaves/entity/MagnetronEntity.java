package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Magnetron: a rolling magnetic core. When it spots prey it tears nearby blocks out of the cave and
 * assembles a body from them (10 joints held together by magnetic arcs), then stomps over and punches.
 * When it dies the blocks drop.
 */
public class MagnetronEntity extends EntityMob implements IMagneticMob {
    private static final DataParameter<Boolean> FORMED = EntityDataManager.createKey(MagnetronEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<String> PART_STATES = EntityDataManager.createKey(MagnetronEntity.class, DataSerializers.STRING);
    private static final DataParameter<Integer> PUNCH = EntityDataManager.createKey(MagnetronEntity.class, DataSerializers.VARINT);
    public float clientRoll;
    private float formProgress, prevFormProgress, rollPosition, prevRollPosition, wheelYaw, prevWheelYaw, rollLean, prevRollLean;
    private IBlockState[] partCache;
    private String partCacheKey = "";

    public MagnetronEntity(World w) { super(w); setSize(0.8F, 2.0F); experienceValue = 12; }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(FORMED, false);
        dataManager.register(PART_STATES, "");
        dataManager.register(PUNCH, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIBase() {
            int delay;
            { setMutexBits(3); }
            public boolean shouldExecute() { return getAttackTarget() != null && getAttackTarget().isEntityAlive(); }
            public void updateTask() {
                EntityLivingBase t = getAttackTarget();
                if (!isFormed()) { if (getFormProgress(1F) <= 0 && ticksExisted % 10 == 0) form(); return; }
                if (getFormProgress(1F) < 1F) return;
                getLookHelper().setLookPositionWithEntity(t, 30, 30);
                if (--delay <= 0) { delay = 8; getNavigator().tryMoveToEntityLiving(t, 1.0); }
                if (getDistanceSq(t) < 9 && dataManager.get(PUNCH) == 0) {
                    dataManager.set(PUNCH, 15);
                    playSound(ACSounds.get("magnetron_attack"), 1F, 1F);
                }
                if (dataManager.get(PUNCH) == 8 && getDistanceSq(t) < 12) {
                    t.attackEntityFrom(DamageSource.causeMobDamage(MagnetronEntity.this), 4F + partCount() * 0.8F);
                    t.knockBack(MagnetronEntity.this, 1.0F, posX - t.posX, posZ - t.posZ);
                }
            }
            public void resetTask() { getNavigator().clearPath(); }
        });
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.8));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 12F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public boolean isFormed() { return dataManager.get(FORMED); }

    /** Pulls up to 10 blocks from the surrounding cave into the body (galena, metal, stone...). */
    private void form() {
        StringBuilder sb = new StringBuilder();
        BlockPos c = new BlockPos(this);
        int found = 0;
        boolean grief = net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this);
        for (int i = 0; i < 200 && found < 10; i++) {
            BlockPos p = c.add(rand.nextInt(9) - 4, rand.nextInt(7) - 3, rand.nextInt(9) - 4);
            IBlockState s = world.getBlockState(p);
            if (s.getMaterial() == Material.AIR || s.getBlock() == Blocks.BEDROCK || s.getBlock().hasTileEntity(s) || s.getBlockHardness(world, p) < 0 || !s.isFullCube()) continue;
            if (!world.isAirBlock(p.up()) && !world.isAirBlock(p.down()) && !world.isAirBlock(p.north()) && !world.isAirBlock(p.south()) && !world.isAirBlock(p.east()) && !world.isAirBlock(p.west())) continue;
            if (found > 0) sb.append(',');
            sb.append(Block.getStateId(s));
            if (grief) world.setBlockToAir(p);
            found++;
        }
        while (found < 10) { if (found > 0) sb.append(','); sb.append(Block.getStateId((found % 3 == 0 ? ACBlocks.SCRAP_METAL : ACBlocks.GALENA).getDefaultState())); found++; }
        dataManager.set(PART_STATES, sb.toString());
        dataManager.set(FORMED, true);
        playSound(ACSounds.get("magnetron_assemble"), 1.5F, 1F);
        setSize(0.8F, 2.0F);
    }

    private int partCount() { String s = dataManager.get(PART_STATES); return s.isEmpty() ? 0 : s.split(",").length; }

    /** Visual block of joint i: 0-1 shoulders, 2-3 elbows, 4-5 hands, 6-7 knees, 8-9 feet. */
    public IBlockState getPartState(int i) {
        String key = dataManager.get(PART_STATES);
        if (!key.equals(partCacheKey)) {
            partCacheKey = key;
            String[] ids = key.isEmpty() ? new String[0] : key.split(",");
            partCache = new IBlockState[ids.length];
            for (int k = 0; k < ids.length; k++) { try { partCache[k] = Block.getStateById(Integer.parseInt(ids[k])); } catch (NumberFormatException e) { partCache[k] = Blocks.STONE.getDefaultState(); } }
        }
        return partCache == null || i >= partCache.length ? null : partCache[i];
    }

    public float getPunchProgress(float pt) { int p = dataManager.get(PUNCH); return p <= 0 ? 0 : MathHelper.sin((15 - p + pt) / 15F * (float) Math.PI); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevFormProgress = formProgress; prevRollPosition = rollPosition; prevWheelYaw = wheelYaw; prevRollLean = rollLean;
        if (isFormed() && formProgress < 1F) formProgress = Math.min(1F, formProgress + 0.05F);
        if (!isFormed() && formProgress > 0F) formProgress = Math.max(0F, formProgress - 0.05F);
        double speed = Math.sqrt(motionX * motionX + motionZ * motionZ);
        if (!isFormed()) {
            rollPosition += speed * 120F;
            if (speed > 0.01) wheelYaw = (float) (Math.atan2(motionZ, motionX) * 180 / Math.PI) - 90F;
            rollLean += ((speed > 0.02 ? 1F : 0F) - rollLean) * 0.2F;
            if (speed > 0.02 && ticksExisted % 12 == 0) playSound(ACSounds.get("magnetron_roll"), 0.6F, 1F);
        } else if (speed > 0.02 && ticksExisted % 10 == 0) playSound(ACSounds.get("magnetron_step"), 0.8F, 1F);
        int punch = dataManager.get(PUNCH);
        if (punch > 0 && !world.isRemote) dataManager.set(PUNCH, punch - 1);
        if (world.isRemote && isFormed() && rand.nextInt(3) == 0) com.pride.alexscaves.client.ACParticles.ambient(world, posX + (rand.nextDouble() - 0.5), posY + 1 + rand.nextDouble(), posZ + (rand.nextDouble() - 0.5), rand.nextBoolean());
        if (!world.isRemote && isFormed() && getAttackTarget() == null && ticksExisted % 200 == 0 && rand.nextInt(3) == 0) unform(false);
    }

    private void unform(boolean death) {
        for (int i = 0; i < 10; i++) {
            IBlockState s = getPartState(i);
            if (s != null && (death || rand.nextBoolean())) {
                net.minecraft.entity.item.EntityFallingBlock fb = new net.minecraft.entity.item.EntityFallingBlock(world, posX + rand.nextGaussian() * 0.6, posY + 1 + rand.nextDouble(), posZ + rand.nextGaussian() * 0.6, s);
                fb.fallTime = 1;
                fb.shouldDropItem = true;
                world.spawnEntity(fb);
            }
        }
        dataManager.set(FORMED, false);
        dataManager.set(PART_STATES, "");
    }

    @Override
    public void onDeath(DamageSource cause) {
        if (!world.isRemote && isFormed()) unform(true);
        if (!world.isRemote) entityDropItem(new net.minecraft.item.ItemStack(com.pride.alexscaves.registry.ACBlocks.HEART_OF_IRON), 0.5F);
        super.onDeath(cause);
    }

    public float getFormProgress(float pt) { return prevFormProgress + (formProgress - prevFormProgress) * pt; }
    public float getRollPosition(float pt) { return prevRollPosition + (rollPosition - prevRollPosition) * pt; }
    public float getWheelYaw(float pt) { return prevWheelYaw + (wheelYaw - prevWheelYaw) * pt; }
    public float getRollLeanProgress(float pt) { return prevRollLean + (rollLean - prevRollLean) * pt; }

    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("magnetron_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("magnetron_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("magnetron_death"); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setBoolean("Formed", isFormed()); t.setString("Parts", dataManager.get(PART_STATES)); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(FORMED, t.getBoolean("Formed")); dataManager.set(PART_STATES, t.getString("Parts")); if (isFormed()) formProgress = 1F; }
    @Override public boolean getCanSpawnHere() { return true; }
    @Override protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextBoolean()) dropItem(rand.nextBoolean() ? com.pride.alexscaves.registry.ACItems.RAW_SCARLET_NEODYMIUM : com.pride.alexscaves.registry.ACItems.RAW_AZURE_NEODYMIUM, 1 + rand.nextInt(2));
    }
}
