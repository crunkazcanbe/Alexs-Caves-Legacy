package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.AnimatedMeleeGoal;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

import java.util.List;

/**
 * Gingerbread Man: little cookie townsfolk. They wander their towns waving, jumping and falling over, snatch
 * dropped items and stash them in gingerbarrels, gang up on whoever hurts them, and crumble a limb at a time.
 */
public class GingerbreadManEntity extends CandyMob {
    public static final Animation ANIMATION_IDLE_WAVE_LEFT = Animation.create(35), ANIMATION_IDLE_WAVE_RIGHT = Animation.create(35),
            ANIMATION_IDLE_FALL_OVER = Animation.create(50), ANIMATION_IDLE_JUMP = Animation.create(20), ANIMATION_SWING_RIGHT = Animation.create(15), ANIMATION_SWING_LEFT = Animation.create(15);
    private static final DataParameter<Integer> VARIANT = EntityDataManager.createKey(GingerbreadManEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Byte> LIMBS = EntityDataManager.createKey(GingerbreadManEntity.class, DataSerializers.BYTE);
    private static final DataParameter<Boolean> SITTING = EntityDataManager.createKey(GingerbreadManEntity.class, DataSerializers.BOOLEAN);
    private final Progress sit = new Progress(5F), carry = new Progress(5F), dance = new Progress(5F);
    private BlockPos barrel;

    public GingerbreadManEntity(World w) { super(w, "gingerbread_man", 0.5F, 0.9F); setCanPickUpLoot(true); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(VARIANT, 0); dataManager.register(LIMBS, (byte) 0); dataManager.register(SITTING, false); }
    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); attrs(10, 0.45, 2, 48, 0); }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 10F, 1.0, 1.2) {
            @Override public boolean shouldExecute() { return getHealth() < getMaxHealth() * 0.3F && super.shouldExecute(); }
        });
        tasks.addTask(2, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return isLeftHanded() ? new Object[][]{{ANIMATION_SWING_LEFT, 8}} : new Object[][]{{ANIMATION_SWING_RIGHT, 8}}; }
            public void onHit(EntityLivingBase t, Animation a) { if (!hasLostLimb(a == ANIMATION_SWING_LEFT, true)) t.attackEntityFrom(DamageSource.causeMobDamage(GingerbreadManEntity.this), damage()); }
        }, 1.3, 0.2));
        tasks.addTask(3, new StealGoal());
        tasks.addTask(4, new StashGoal());
        tasks.addTask(7, new EntityAIWanderAvoidWater(this, 1.0));
        tasks.addTask(9, new EntityAIWatchClosest(this, EntityLivingBase.class, 8F));
        tasks.addTask(10, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
    }

    public boolean isLeftHanded() { return getEntityId() % 2 == 0; }
    public int getVariant() { return dataManager.get(VARIANT); }
    public boolean hasLostLimb(boolean left, boolean arm) { return (dataManager.get(LIMBS) & (1 << ((arm ? 2 : 0) + (left ? 1 : 0)))) != 0; }
    public void setLostLimb(boolean left, boolean arm, boolean lost) {
        int bit = 1 << ((arm ? 2 : 0) + (left ? 1 : 0));
        byte b = dataManager.get(LIMBS);
        dataManager.set(LIMBS, (byte) (lost ? b | bit : b & ~bit));
    }
    public boolean hasBothLegs() { return !hasLostLimb(true, false) && !hasLostLimb(false, false); }
    public float getSitProgress(float pt) { return sit.get(pt); }
    public float getCarryItemProgress(float pt) { return carry.get(pt); }
    public float getDanceProgress(float pt) { return dance.get(pt); }

    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
        dataManager.set(VARIANT, rand.nextInt(9));
        return super.onInitialSpawn(d, data);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        sit.tick(dataManager.get(SITTING));
        carry.tick(!getHeldItemMainhand().isEmpty());
        dance.tick(false);
        if (world.isRemote) return;
        if (!hasBothLegs()) getNavigator().setSpeed(0.6);
        if (getAttackTarget() == null && getAnimation() == NO_ANIMATION && rand.nextInt(300) == 0) {
            Animation[] idle = {ANIMATION_IDLE_WAVE_LEFT, ANIMATION_IDLE_WAVE_RIGHT, ANIMATION_IDLE_FALL_OVER, ANIMATION_IDLE_JUMP};
            tryAnimation(idle[rand.nextInt(idle.length)]);
        }
        if (getAnimation() == ANIMATION_IDLE_JUMP && getAnimationTick() == 5 && onGround) motionY = 0.4;
        if (rand.nextInt(1200) == 0 && getAttackTarget() == null) dataManager.set(SITTING, !dataManager.get(SITTING));
        if (dataManager.get(SITTING)) { getNavigator().clearPath(); if (getAttackTarget() != null || hurtTime > 0) dataManager.set(SITTING, false); }
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        boolean hurt = super.attackEntityFrom(src, amount);
        if (hurt && amount >= 1 && !world.isRemote) {
            if ((hasBothLegs() || getHealth() <= 0) && rand.nextBoolean()) setLostLimb(rand.nextBoolean(), false, true);
            else if (rand.nextInt(2) == 0) setLostLimb(rand.nextBoolean(), true, true);
            // the whole town comes to help
            if (src.getTrueSource() instanceof EntityLivingBase)
                for (GingerbreadManEntity g : world.getEntitiesWithinAABB(GingerbreadManEntity.class, getEntityBoundingBox().grow(16)))
                    if (g != this && g.getAttackTarget() == null) g.setAttackTarget((EntityLivingBase) src.getTrueSource());
        }
        return hurt;
    }

    @Override public void playLivingSound() { if (rand.nextBoolean()) playSound(ACSounds.get("gingerbread_man_talk"), getSoundVolume(), getSoundPitch()); else super.playLivingSound(); }
    @Override public boolean canPickUpLoot() { return !hasLostLimb(isLeftHanded(), true); }

    @Override
    protected void dropFewItems(boolean hit, int looting) {
        dropItem(CandyItems.GINGERBREAD_CRUMBS, 1 + rand.nextInt(2 + looting));
        if (!getHeldItemMainhand().isEmpty()) { entityDropItem(getHeldItemMainhand(), 0.5F); setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY); }
    }

    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Variant", getVariant()); t.setByte("Limbs", dataManager.get(LIMBS)); t.setBoolean("Sitting", dataManager.get(SITTING)); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(VARIANT, t.getInteger("Variant")); dataManager.set(LIMBS, t.getByte("Limbs")); dataManager.set(SITTING, t.getBoolean("Sitting")); }
    @Override protected boolean canDespawn() { return false; }

    /** MobTargetItemGoal: run to a dropped item and grab it. */
    class StealGoal extends EntityAIBase {
        EntityItem target;
        StealGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (!canPickUpLoot() || !getHeldItemMainhand().isEmpty() || getAttackTarget() != null || rand.nextInt(10) != 0) return false;
            List<EntityItem> l = world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(10, 4, 10), e -> !e.cannotPickup());
            target = l.isEmpty() ? null : l.get(0);
            return target != null;
        }
        public boolean shouldContinueExecuting() { return target != null && !target.isDead && getHeldItemMainhand().isEmpty(); }
        public void updateTask() {
            getNavigator().tryMoveToEntityLiving(target, 1.2);
            if (getDistanceSq(target) < 2) {
                ItemStack s = target.getItem();
                setItemStackToSlot(EntityEquipmentSlot.MAINHAND, s.splitStack(1));
                if (s.isEmpty()) target.setDead();
                setDropChance(EntityEquipmentSlot.MAINHAND, 2F);
                playSound(ACSounds.get("gingerbread_man_talk"), 1F, 1.4F);
                target = null;
            }
        }
    }

    /** GingerbreadManStoreStolenItemsGoal: carry loot to the nearest gingerbarrel. */
    class StashGoal extends EntityAIBase {
        StashGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (getHeldItemMainhand().isEmpty() || getAttackTarget() != null) return false;
            if (barrel == null || !(world.getTileEntity(barrel) instanceof CandyBlocks.GingerbarrelTile)) barrel = findBarrel();
            return barrel != null;
        }
        BlockPos findBarrel() {
            BlockPos me = getPosition();
            for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-16, -4, -16), me.add(16, 4, 16)))
                if (world.getBlockState(p).getBlock() == CandyBlocks.GINGERBARREL) return p.toImmutable();
            return null;
        }
        public void updateTask() {
            getNavigator().tryMoveToXYZ(barrel.getX() + 0.5, barrel.getY(), barrel.getZ() + 0.5, 1.0);
            if (getDistanceSq(barrel) < 4) {
                TileEntity te = world.getTileEntity(barrel);
                if (te instanceof CandyBlocks.GingerbarrelTile) {
                    CandyBlocks.GingerbarrelTile t = (CandyBlocks.GingerbarrelTile) te;
                    ItemStack held = getHeldItemMainhand();
                    for (int i = 0; i < t.getSizeInventory() && !held.isEmpty(); i++) if (t.getStackInSlot(i).isEmpty()) { t.setInventorySlotContents(i, held.copy()); held.setCount(0); }
                    setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
                    world.playSound(null, barrel, net.minecraft.init.SoundEvents.BLOCK_CHEST_CLOSE, net.minecraft.util.SoundCategory.BLOCKS, 0.4F, 1.3F);
                }
                barrel = null;
            }
        }
    }

    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_IDLE_WAVE_LEFT, ANIMATION_IDLE_WAVE_RIGHT, ANIMATION_IDLE_FALL_OVER, ANIMATION_IDLE_JUMP, ANIMATION_SWING_RIGHT, ANIMATION_SWING_LEFT}; }
}
