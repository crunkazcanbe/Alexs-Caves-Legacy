package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.entity.AnimatedMeleeGoal;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Gummy Bear: a big translucent jelly bear. It fishes sweetish fish of its own colour, naps, and if you feed it a
 * potion its belly glows that colour; after a long sleep it scratches its back and drops jelly beans that carry
 * the potion's effect (GummyBearEntity digest cycle). Mauls whatever hurts it or its cubs.
 */
public class GummyBearEntity extends EntityAnimal implements IAnimatedMob, ICandyMob {
    public static final Animation ANIMATION_FISH = Animation.create(35), ANIMATION_EAT = Animation.create(40), ANIMATION_BACKSCRATCH = Animation.create(90),
            ANIMATION_MAUL = Animation.create(25), ANIMATION_SWIPE = Animation.create(25);
    public static final String[] COLORS = {"red", "green", "yellow", "blue", "pink"};
    private static final int[] FISH_FOR_COLOR = {0, 1, 3, 2, 4}; // index into SweetishFishEntity.COLORS
    private static final DataParameter<Integer> COLOR = EntityDataManager.createKey(GummyBearEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> STOMACH = EntityDataManager.createKey(GummyBearEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> DIGESTING = EntityDataManager.createKey(GummyBearEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Byte> POSE = EntityDataManager.createKey(GummyBearEntity.class, DataSerializers.BYTE); // 0 none 1 sit 2 sleep 3 stand
    private final Progress sit = new Progress(5F), sleep = new Progress(5F), stand = new Progress(5F), dance = new Progress(5F);
    private float stomachAlpha, prevStomachAlpha;
    private String digestPotion;
    private int jellyBeans, sleepFor, sitFor, standFor;
    private Animation anim = NO_ANIMATION;
    private int animTick;

    /** Easter egg: dances on November 13th (gummy bear album release day). */
    public final boolean lookForTheGummyBearAlbumInStoresOnNovember13th = java.time.LocalDate.now().getMonthValue() == 11 && java.time.LocalDate.now().getDayOfMonth() == 13;

    public GummyBearEntity(World w) { super(w); setSize(1.45F, 1.2F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(COLOR, 0); dataManager.register(STOMACH, 0xFFFFFF); dataManager.register(DIGESTING, false); dataManager.register(POSE, (byte) 0); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(36);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(2, new AnimatedMeleeGoal<>(this, new AnimatedMeleeGoal.Attacks() {
            public Object[][] attacks(EntityLivingBase t) { return new Object[][]{{ANIMATION_MAUL, 12}, {ANIMATION_SWIPE, 10}}; }
            public void onHit(EntityLivingBase t, Animation a) {
                if (t instanceof SweetishFishEntity) { t.setDead(); setHeldItem(EnumHand.MAIN_HAND, new ItemStack(fishItem())); tryEat(); return; }
                t.attackEntityFrom(DamageSource.causeMobDamage(GummyBearEntity.this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
            }
        }, 1.2, 0.5));
        tasks.addTask(3, new EntityAIPanic(this, 1.4) { @Override public boolean shouldExecute() { return isChild() && super.shouldExecute(); } });
        tasks.addTask(5, new EntityAIMate(this, 1.0));
        tasks.addTask(6, new EntityAIFollowParent(this, 1.0));
        tasks.addTask(7, new EntityAIWanderAvoidWater(this, 1.0) { @Override public boolean shouldExecute() { return !resting() && super.shouldExecute(); } });
        tasks.addTask(8, new EntityAITempt(this, 1.1, Items.POTIONITEM, false));
        tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8F) { @Override public boolean shouldExecute() { return !resting() && super.shouldExecute(); } });
        tasks.addTask(10, new EntityAILookIdle(this) { @Override public boolean shouldExecute() { return !resting() && super.shouldExecute(); } });
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, SweetishFishEntity.class, 100, true, false, f -> f != null && f.getColor() == FISH_FOR_COLOR[getGummyColor()] && !isChild()));
    }

    public int getGummyColor() { return dataManager.get(COLOR); }
    Item fishItem() { return CandyItems.SWEETISH_FISH[FISH_FOR_COLOR[getGummyColor()]]; }
    boolean resting() { return dataManager.get(POSE) == 2 || dataManager.get(POSE) == 1; }
    public float getStomachRed() { return (dataManager.get(STOMACH) >> 16 & 255) / 255F; }
    public float getStomachGreen() { return (dataManager.get(STOMACH) >> 8 & 255) / 255F; }
    public float getStomachBlue() { return (dataManager.get(STOMACH) & 255) / 255F; }
    public float getStomachAlpha(float pt) { return prevStomachAlpha + (stomachAlpha - prevStomachAlpha) * pt; }
    public float getSitProgress(float pt) { return sit.get(pt); }
    public float getSleepProgress(float pt) { return sleep.get(pt); }
    public float getStandProgress(float pt) { return stand.get(pt); }
    public float getDanceProgress(float pt) { return dance.get(pt); }

    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
        dataManager.set(COLOR, rand.nextInt(5));
        if (rand.nextFloat() < 0.25F) setGrowingAge(-24000);
        return super.onInitialSpawn(d, data);
    }

    private void tryEat() { tryAnimation(ANIMATION_EAT); playSound(ACSounds.get("gummy_bear_eat"), 1F, 1F); heal(4); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        AnimationHandler.INSTANCE.updateAnimations(this);
        byte pose = dataManager.get(POSE);
        sit.tick(pose == 1); sleep.tick(pose == 2); stand.tick(pose == 3); dance.tick(lookForTheGummyBearAlbumInStoresOnNovember13th && pose == 3);
        prevStomachAlpha = stomachAlpha;
        stomachAlpha += ((dataManager.get(DIGESTING) ? 1F : 0F) - stomachAlpha) * 0.05F;
        if (world.isRemote) return;
        if (getAnimation() == ANIMATION_EAT && getAnimationTick() == 30) setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        boolean busy = getAttackTarget() != null || isBeingRidden();
        if (busy) { sleepFor = sitFor = standFor = 0; }
        if (sleepFor > 0) { sleepFor--; pose = 2; getNavigator().clearPath(); if (ticksExisted % 80 == 0) playSound(ACSounds.get("gummy_bear_snore"), 0.6F, 1F); }
        else if (sitFor > 0) { sitFor--; pose = 1; getNavigator().clearPath(); }
        else if (standFor > 0) { standFor--; pose = 3; }
        else {
            pose = 0;
            if (!busy && dataManager.get(DIGESTING)) { if (getAnimation() == NO_ANIMATION) tryAnimation(ANIMATION_BACKSCRATCH); }
            else if (!busy && rand.nextInt(1500) == 0) sitFor = 200 + rand.nextInt(400);
            else if (!busy && rand.nextInt(3000) == 0) sleepFor = 1200 + rand.nextInt(1200);
            else if (!busy && rand.nextInt(800) == 0) standFor = 40 + rand.nextInt(40);
        }
        dataManager.set(POSE, pose);
        if (getAnimation() == ANIMATION_BACKSCRATCH && getAnimationTick() % 15 == 0 && getAnimationTick() > 0) {
            if (jellyBeans > 0) { entityDropItem(CandyItems.jellyBean(digestPotion), 1F + rand.nextFloat()); jellyBeans--; }
            if (jellyBeans <= 0 || getAnimationTick() > 85) { dataManager.set(DIGESTING, false); digestPotion = null; }
        }
        if (getAnimation() == NO_ANIMATION && !busy && isInsideOfMaterial(net.minecraft.block.material.Material.WATER) == false && rand.nextInt(600) == 0 && world.getBlockState(getPosition().down()).getBlock() == CandyBlocks.PURPLE_SODA) tryAnimation(ANIMATION_FISH);
    }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == Items.POTIONITEM && !dataManager.get(DIGESTING)) {
            PotionType type = PotionUtils.getPotionFromItem(s);
            if (!type.getEffects().isEmpty() && !type.hasInstantEffect()) {
                digestPotion = PotionType.REGISTRY.getNameForObject(type).toString();
                dataManager.set(STOMACH, PotionUtils.getPotionColor(type));
                dataManager.set(DIGESTING, true);
                jellyBeans = 3 + rand.nextInt(2);
                // ponytail: the original sleeps 2-3 whole days before making beans; 5-7 minutes here keeps it playable
                sleepFor = 6000 + rand.nextInt(3000);
                if (!p.capabilities.isCreativeMode) { s.shrink(1); p.inventory.addItemStackToInventory(new ItemStack(Items.GLASS_BOTTLE)); }
                playSound(ACSounds.get("gummy_bear_eat"), 1F, 1F);
                return true;
            }
        }
        return super.processInteract(p, hand);
    }

    @Override public boolean attackEntityFrom(DamageSource src, float amount) { sleepFor = 0; sitFor = 0; return super.attackEntityFrom(src, amount); }
    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == fishItem(); }
    @Override public EntityAgeable createChild(EntityAgeable other) { GummyBearEntity c = new GummyBearEntity(world); c.dataManager.set(COLOR, rand.nextBoolean() ? getGummyColor() : ((GummyBearEntity) other).getGummyColor()); return c; }
    @Override protected SoundEvent getAmbientSound() { return resting() ? null : ACSounds.get("gummy_bear_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("gummy_bear_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("gummy_bear_death"); }
    @Override protected void playStepSound(net.minecraft.util.math.BlockPos p, net.minecraft.block.Block b) { playSound(ACSounds.get("gummy_bear_step"), 0.4F, 1F); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(CandyItems.GELATIN[getGummyColor()], 1 + rand.nextInt(2 + looting)); }
    @Override public boolean getCanSpawnHere() { return true; }

    @Override public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        t.setInteger("Color", getGummyColor()); t.setInteger("Stomach", dataManager.get(STOMACH)); t.setBoolean("Digesting", dataManager.get(DIGESTING));
        if (digestPotion != null) t.setString("DigestingEffect", digestPotion);
        t.setInteger("JellyBeans", jellyBeans); t.setInteger("SleepTime", sleepFor);
    }
    @Override public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        dataManager.set(COLOR, t.getInteger("Color")); dataManager.set(STOMACH, t.getInteger("Stomach")); dataManager.set(DIGESTING, t.getBoolean("Digesting"));
        digestPotion = t.hasKey("DigestingEffect") ? t.getString("DigestingEffect") : null;
        jellyBeans = t.getInteger("JellyBeans"); sleepFor = t.getInteger("SleepTime");
    }

    @Override public int getAnimationTick() { return animTick; }
    @Override public void setAnimationTick(int t) { animTick = t; }
    @Override public Animation getAnimation() { return anim; }
    @Override public void setAnimation(Animation a) { anim = a == null ? NO_ANIMATION : a; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_FISH, ANIMATION_EAT, ANIMATION_BACKSCRATCH, ANIMATION_MAUL, ANIMATION_SWIPE}; }
    @Override public boolean tryAnimation(Animation a) { if (anim != NO_ANIMATION) return false; if (!world.isRemote) AnimationHandler.INSTANCE.sendAnimationMessage(this, a); return true; }
}
