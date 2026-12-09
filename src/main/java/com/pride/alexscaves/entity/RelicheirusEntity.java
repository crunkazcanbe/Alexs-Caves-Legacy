package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.LegSolver;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Relicheirus: giant clawed therizinosaur. Pecks pines and leaves from tall trees, scratches, catches trilocaris,
 * and slashes with its huge claws when provoked.
 */
public class RelicheirusEntity extends DinosaurEntity {
    private static final DataParameter<Integer> PECK_Y = EntityDataManager.createKey(RelicheirusEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> PUSHING_TREES_FOR = EntityDataManager.createKey(RelicheirusEntity.class, DataSerializers.VARINT);
    public static final Animation ANIMATION_SPEAK_1 = Animation.create(13);
    public static final Animation ANIMATION_SPEAK_2 = Animation.create(20);
    public static final Animation ANIMATION_EAT_TREE = Animation.create(40);
    public static final Animation ANIMATION_EAT_TRILOCARIS = Animation.create(50);
    public static final Animation ANIMATION_PUSH_TREE = Animation.create(60);
    public static final Animation ANIMATION_SCRATCH_1 = Animation.create(60);
    public static final Animation ANIMATION_SCRATCH_2 = Animation.create(40);
    public static final Animation ANIMATION_SHAKE = Animation.create(30);
    public static final Animation ANIMATION_MELEE_SLASH_1 = Animation.create(20);
    public static final Animation ANIMATION_MELEE_SLASH_2 = Animation.create(20);
    public final LegSolver.Quadruped legSolver = new LegSolver.Quadruped(-0.15F, 0.6F, 0.5F, 0.75F, 1);
    private float raiseArms, prevRaiseArms;
    private BlockPos peckTarget;

    public RelicheirusEntity(World w) { super(w); setSize(2.65F, 5.9F); stepHeight = 1.1F; }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(PECK_Y, 0); dataManager.register(PUSHING_TREES_FOR, 0); }

    public int getPushingTreesFor() { return dataManager.get(PUSHING_TREES_FOR); }
    public void setPushingTreesFor(int t) { dataManager.set(PUSHING_TREES_FOR, t); }

    /** Primordial Soup makes it go push trees over for a minute (onFeedMixture in the original). */
    @Override
    public boolean processInteract(EntityPlayer p, net.minecraft.util.EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == ACItems.PRIMORDIAL_SOUP && !isChild()) {
            if (!p.capabilities.isCreativeMode) { s.shrink(1); p.inventory.addItemStackToInventory(new ItemStack(net.minecraft.init.Items.BOWL)); }
            if (!world.isRemote) setPushingTreesFor(1200);
            for (int i = 0; i < 8; i++) world.spawnParticle(net.minecraft.util.EnumParticleTypes.VILLAGER_HAPPY, posX + (rand.nextDouble() - 0.5) * width, posY + height * 0.8 + rand.nextDouble(), posZ + (rand.nextDouble() - 0.5) * width, 0, 0, 0);
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override
    public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("PushingTreesFor", getPushingTreesFor()); }
    @Override
    public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound t) { super.readEntityFromNBT(t); setPushingTreesFor(t.getInteger("PushingTreesFor")); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(12);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(120);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) {
                if (t instanceof TrilocarisEntity) return new Object[][]{{ANIMATION_EAT_TRILOCARIS, 20}};
                return new Object[][]{{ANIMATION_MELEE_SLASH_1, 9}, {ANIMATION_MELEE_SLASH_2, 9}};
            }
            public void onHit(EntityLivingBase t, Animation a) {
                playSound(ACSounds.get("relicheirus_scratch"), 1F, getSoundPitch());
                if (a == ANIMATION_EAT_TRILOCARIS) { t.setDead(); heal(10); return; }
                if (attackEntityAsMob(t)) t.knockBack(RelicheirusEntity.this, 0.5F, posX - t.posX, posZ - t.posZ);
            }
        }, 1.2, 1.6));
        tasks.addTask(2, new EntityAIMate(this, 1.0D));
        tasks.addTask(3, new PushTreesGoal());
        tasks.addTask(4, new PeckTreesGoal());
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D, 0.008F));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 12.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, TrilocarisEntity.class, 200, true, false, null));
    }

    /** RelicheirusNibblePewensGoal: walk to a pewen/ancient canopy and peck at it, eating pines. */
    private class PeckTreesGoal extends EntityAIBase {
        int time;
        PeckTreesGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (rand.nextInt(120) != 0 || getAttackTarget() != null || isChild()) return false;
            for (int i = 0; i < 30; i++) {
                BlockPos p = new BlockPos(RelicheirusEntity.this).add(rand.nextInt(16) - 8, 3 + rand.nextInt(5), rand.nextInt(16) - 8);
                Block b = world.getBlockState(p).getBlock();
                if (b == ACBlocks.PEWEN_BRANCH || b == ACBlocks.PEWEN_PINES || b == ACBlocks.ANCIENT_LEAVES || world.getBlockState(p).getMaterial() == Material.LEAVES) { peckTarget = p; time = 0; return true; }
            }
            return false;
        }
        public boolean shouldContinueExecuting() { return peckTarget != null && time < 200 && getAttackTarget() == null; }
        public void resetTask() { peckTarget = null; }
        public void updateTask() {
            time++;
            getLookHelper().setLookPosition(peckTarget.getX() + 0.5, peckTarget.getY() + 0.5, peckTarget.getZ() + 0.5, 30, 30);
            double d = getDistanceSq(peckTarget.getX() + 0.5, posY, peckTarget.getZ() + 0.5);
            if (d > 9) getNavigator().tryMoveToXYZ(peckTarget.getX() + 0.5, peckTarget.getY(), peckTarget.getZ() + 0.5, 1.0);
            else {
                getNavigator().clearPath();
                dataManager.set(PECK_Y, peckTarget.getY());
                if (tryAnimation(ANIMATION_EAT_TREE)) {
                    if (world.getBlockState(peckTarget).getBlock() == ACBlocks.PEWEN_BRANCH || world.getBlockState(peckTarget).getBlock() == ACBlocks.PEWEN_PINES) entityDropItem(new ItemStack(ACItems.PINE_NUTS), 0);
                    heal(4);
                    peckTarget = null;
                }
            }
        }
    }

    /** RelicheirusPushTreesGoal: walk up to a trunk, shove it with both arms; the tree topples as a FallingTreeEntity. */
    private class PushTreesGoal extends EntityAIBase {
        BlockPos trunk;
        int time;
        boolean pushed;
        PushTreesGoal() { setMutexBits(3); }
        public boolean shouldExecute() {
            if (getPushingTreesFor() <= 0 || isChild() || getAttackTarget() != null || rand.nextInt(20) != 0) return false;
            BlockPos me = new BlockPos(RelicheirusEntity.this);
            for (int i = 0; i < 60; i++) {
                BlockPos p = me.add(rand.nextInt(25) - 12, rand.nextInt(7) - 3, rand.nextInt(25) - 12);
                if (!isLog(world.getBlockState(p))) continue;
                while (isLog(world.getBlockState(p.down())) && p.getY() > 1) p = p.down();
                BlockPos top = p;
                while (isLog(world.getBlockState(top.up())) && top.getY() < 250) top = top.up();
                if (top.getY() - p.getY() < 3 || !isTreePart(world.getBlockState(top.up())) && !hasLeavesAround(top)) continue;
                trunk = p.up(Math.min(2, top.getY() - p.getY()));
                time = 0; pushed = false;
                return true;
            }
            return false;
        }
        public boolean shouldContinueExecuting() { return trunk != null && time < 300 && !pushed && isLog(world.getBlockState(trunk)); }
        public void resetTask() { trunk = null; }
        public void updateTask() {
            time++;
            double dx = trunk.getX() + 0.5 - posX, dz = trunk.getZ() + 0.5 - posZ;
            double d = Math.sqrt(dx * dx + dz * dz);
            getLookHelper().setLookPosition(trunk.getX() + 0.5, trunk.getY() + 0.5, trunk.getZ() + 0.5, 30, 30);
            if (d > 3.5) {
                if (getNavigator().noPath() || time % 20 == 0) getNavigator().tryMoveToXYZ(trunk.getX() + 0.5 - dx / d * 2.5, posY, trunk.getZ() + 0.5 - dz / d * 2.5, 1.0);
                return;
            }
            getNavigator().clearPath();
            float yaw = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90F;
            rotationYaw = renderYawOffset = rotationYawHead = MathHelper.wrapDegrees(yaw);
            if (getAnimation() == NO_ANIMATION) { dataManager.set(PECK_Y, trunk.getY()); tryAnimation(ANIMATION_PUSH_TREE); }
            else if (getAnimation() == ANIMATION_PUSH_TREE && getAnimationTick() >= 35 && !pushed) {
                pushed = true;
                topple(trunk, net.minecraft.util.EnumFacing.fromAngle(yaw));
            }
        }
    }


    private boolean hasLeavesAround(BlockPos top) {
        for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.HORIZONTALS) if (isTreePart(world.getBlockState(top.offset(f)))) return true;
        return false;
    }

    private static boolean isLog(net.minecraft.block.state.IBlockState st) {
        return st.getBlock() instanceof net.minecraft.block.BlockLog || st.getBlock() == ACBlocks.PEWEN_LOG || st.getBlock() == ACBlocks.PEWEN_WOOD;
    }

    private static boolean isTreePart(net.minecraft.block.state.IBlockState st) {
        Block b = st.getBlock();
        return isLog(st) || st.getMaterial() == Material.LEAVES || b == ACBlocks.PEWEN_BRANCH || b == ACBlocks.PEWEN_PINES || b == ACBlocks.TREE_STAR || b == ACBlocks.ANCIENT_LEAVES || b == ACBlocks.ARCHAIC_VINE || b == ACBlocks.ARCHAIC_VINE_PLANT;
    }

    private void topple(BlockPos base, net.minecraft.util.EnumFacing dir) {
        playSound(ACSounds.get("relicheirus_topple"), 2F, 1F);
        if (!net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this)) return;
        java.util.List<BlockPos> list = new java.util.ArrayList<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        todo.add(base); seen.add(base);
        while (!todo.isEmpty() && list.size() < 300) {
            BlockPos p = todo.poll();
            list.add(p);
            for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -1, -1), p.add(1, 1, 1))) {
                if (q.getY() < base.getY() || seen.contains(q)) continue;
                double hx = q.getX() - base.getX(), hz = q.getZ() - base.getZ();
                if (hx * hx + hz * hz >= 12 * 12 || !isTreePart(world.getBlockState(q))) continue;
                BlockPos iq = q.toImmutable();
                seen.add(iq); todo.add(iq);
            }
        }
        FallingTreeEntity tree = new FallingTreeEntity.TreeBlock(world, base, dir, list);
        for (int i = list.size() - 1; i >= 0; i--) world.setBlockState(list.get(i), net.minecraft.init.Blocks.AIR.getDefaultState(), 2 | 16);
        for (BlockPos p : list) world.notifyNeighborsRespectDebug(p, net.minecraft.init.Blocks.AIR, false);
        world.spawnEntity(tree);
    }

    public boolean shouldRaiseArms() { return getAnimation() == ANIMATION_PUSH_TREE || getAnimation() == ANIMATION_EAT_TREE; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevRaiseArms = raiseArms;
        if (shouldRaiseArms() && raiseArms < 5F) raiseArms++;
        if (!shouldRaiseArms() && raiseArms > 0F) raiseArms--;
        if (ticksExisted % 100 == 0 && getHealth() < getMaxHealth()) heal(2);
        if (!world.isRemote && getPushingTreesFor() > 0) setPushingTreesFor(getPushingTreesFor() - 1);
        if ((getAnimation() == ANIMATION_SPEAK_1 || getAnimation() == ANIMATION_SPEAK_2) && getAnimationTick() == 3) playSound(ACSounds.get("relicheirus_idle"), getSoundVolume(), getSoundPitch());
        if ((getAnimation() == ANIMATION_SCRATCH_1 || getAnimation() == ANIMATION_SCRATCH_2) && getAnimationTick() == 10) playSound(ACSounds.get("relicheirus_scratch"), 1F, getSoundPitch());
        legSolver.update(this, isChild() ? 0.5F : 1F);
    }

    public int getPeckY() { return dataManager.get(PECK_Y); }
    public float getRaiseArmsAmount(float pt) { return (prevRaiseArms + (raiseArms - prevRaiseArms) * pt) * 0.2F; }
    public float getScale() { return isChild() ? 0.5F : 1F; }
    public Vec3d getEyePosition(float pt) { return getPositionEyes(pt); }

    @Override
    public void playLivingSound() {
        int r = rand.nextInt(5);
        if (r < 2) tryAnimation(r == 0 ? ANIMATION_SPEAK_1 : ANIMATION_SPEAK_2);
        else if (r < 4) tryAnimation(r == 2 ? ANIMATION_SCRATCH_1 : ANIMATION_SCRATCH_2);
        else tryAnimation(ANIMATION_SHAKE);
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SPEAK_1, ANIMATION_SPEAK_2, ANIMATION_EAT_TREE, ANIMATION_EAT_TRILOCARIS, ANIMATION_PUSH_TREE, ANIMATION_SCRATCH_1, ANIMATION_SCRATCH_2, ANIMATION_SHAKE, ANIMATION_MELEE_SLASH_1, ANIMATION_MELEE_SLASH_2}; }
    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == ACItems.PINE_NUTS; }
    @Override public Block getEggBlock() { return ACBlocks.RELICHEIRUS_EGG; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("relicheirus_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("relicheirus_death"); }
    @Override protected void playStepSound(BlockPos p, Block b) { if (!isChild()) playSound(ACSounds.get("relicheirus_step"), 0.6F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) {
        dropItem(isBurning() ? ACItems.COOKED_DINOSAUR_CHOP : ACItems.DINOSAUR_CHOP, 2 + rand.nextInt(2 + looting));
        if (rand.nextBoolean()) dropItem(ACItems.TOUGH_HIDE, 1);
    }
    @Override public float getEyeHeight() { return height * 0.9F; }
}
