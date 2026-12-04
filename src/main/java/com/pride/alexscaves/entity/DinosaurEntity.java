package com.pride.alexscaves.entity;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * Shared dinosaur behaviour (DinosaurEntity in Alex's Caves): Citadel animations, sit / dance progress,
 * alt skins (Amber Curiosity = retro, Tectonic Shard = tectonic), owner commands (follow / sit / wander),
 * and egg laying instead of live babies.
 */
public abstract class DinosaurEntity extends net.minecraft.entity.passive.EntityTameable implements IAnimatedEntity {
    private static final DataParameter<Integer> COMMAND = EntityDataManager.createKey(DinosaurEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> ALT_SKIN = EntityDataManager.createKey(DinosaurEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> HAS_EGG = EntityDataManager.createKey(DinosaurEntity.class, DataSerializers.BOOLEAN);
    private Animation animation = NO_ANIMATION;
    private int animationTick;
    public final Progress sitProgress = new Progress(10F);
    public final Progress danceProgress = new Progress(5F);

    public DinosaurEntity(World w) { super(w); }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(COMMAND, 0);
        dataManager.register(ALT_SKIN, 0);
        dataManager.register(HAS_EGG, false);
    }

    @Override public int getAnimationTick() { return animationTick; }
    @Override public void setAnimationTick(int t) { animationTick = t; }
    @Override public Animation getAnimation() { return animation; }
    @Override public void setAnimation(Animation a) { animation = a == null ? NO_ANIMATION : a; }

    /** Starts an animation on server and clients (no-op if one is already playing). */
    public boolean tryAnimation(Animation a) {
        if (world.isRemote || getAnimation() != NO_ANIMATION) return false;
        AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }

    public int getCommand() { return dataManager.get(COMMAND); }
    public void setCommand(int c) { dataManager.set(COMMAND, c); }
    public int getAltSkin() { return dataManager.get(ALT_SKIN); }
    public void setAltSkin(int s) { dataManager.set(ALT_SKIN, s); }
    public boolean hasEgg() { return dataManager.get(HAS_EGG); }
    public void setHasEgg(boolean b) { dataManager.set(HAS_EGG, b); }

    public float getSitProgress(float pt) { return sitProgress.get(pt); }
    public float getDanceProgress(float pt) { return danceProgress.get(pt); }
    public float getBuryEggsProgress(float pt) { return 0F; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        sitProgress.tick(isSitting() && !isBeingRidden());
        danceProgress.tick(false);
        AnimationHandler.INSTANCE.updateAnimations(this);
        if (!world.isRemote && hasEgg() && ticksExisted % 40 == 0 && onGround) layEgg();
    }

    /** Egg block placed by this dinosaur after breeding. */
    @Nullable
    public Block getEggBlock() { return null; }

    private void layEgg() {
        Block egg = getEggBlock();
        BlockPos p = new BlockPos(this);
        if (egg != null && world.isAirBlock(p) && world.getBlockState(p.down()).isSideSolid(world, p.down(), net.minecraft.util.EnumFacing.UP)) {
            world.setBlockState(p, egg.getDefaultState());
            world.setBlockState(p.down(), com.pride.alexscaves.registry.ACBlocks.FERN_THATCH.getDefaultState());
            setHasEgg(false);
        }
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        // Dinosaurs lay an egg instead of a live baby.
        setHasEgg(true);
        return null;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        int skin = stack.getItem() == ACItems.AMBER_CURIOSITY ? 1 : stack.getItem() == ACItems.TECTONIC_SHARD ? 2 : 0;
        if (skin > 0) {
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
            playSound(ACSounds.get(skin == 2 ? "tectonic_shard_transform" : "amber_monolith_summon"), 1F, 1F);
            if (!world.isRemote) setAltSkin(getAltSkin() == skin ? 0 : skin);
            for (int i = 0; i < 15; i++) world.spawnParticle(skin == 2 ? EnumParticleTypes.LAVA : EnumParticleTypes.VILLAGER_HAPPY, posX + (rand.nextDouble() - 0.5) * width, posY + rand.nextDouble() * height, posZ + (rand.nextDouble() - 0.5) * width, 0, 0, 0);
            return true;
        }
        if (isTamed() && isOwner(player) && !isBreedingItem(stack)) {
            if (canOwnerMount(player) && !player.isSneaking()) {
                if (!world.isRemote) player.startRiding(this);
                return true;
            }
            if (!world.isRemote) {
                setCommand((getCommand() + 1) % 3);
                setSitting(getCommand() == 1);
                if (aiSit != null) aiSit.setSitting(getCommand() == 1);
                player.sendStatusMessage(new TextComponentTranslation("entity.alexscaves.all.command_" + getCommand(), getDisplayName()), true);
            }
            return true;
        }
        return super.processInteract(player, hand);
    }

    public boolean canOwnerMount(EntityPlayer p) { return false; }

    @Override
    public boolean canMateWith(net.minecraft.entity.passive.EntityAnimal other) {
        return other != this && other.getClass() == getClass() && isInLove() && other.isInLove();
    }

    @Override
    protected boolean canDespawn() { return !isTamed() && !hasCustomName(); }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        t.setInteger("Command", getCommand());
        t.setInteger("AltSkin", getAltSkin());
        t.setBoolean("Egg", hasEgg());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        setCommand(t.getInteger("Command"));
        setAltSkin(t.getInteger("AltSkin"));
        setHasEgg(t.getBoolean("Egg"));
    }

    /** Attack helper for animation-timed hits: damage only lands if the target is still within reach. */
    public boolean hitIfClose(EntityLivingBase target, double extraReach) {
        if (target == null || !target.isEntityAlive()) return false;
        double reach = width * 0.5 + target.width * 0.5 + extraReach;
        if (getDistanceSq(target) <= reach * reach + 1) return attackEntityAsMob(target);
        return false;
    }

    @Override
    public boolean attackEntityAsMob(net.minecraft.entity.Entity e) {
        float dmg = (float) getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        return e.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(this), dmg);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE);
    }

    /** Used by spawn eggs on blocks: baby comes out tamed to the nearest player when the subclass allows it. */
    public boolean tamesFromHatching() { return false; }

    public static boolean isGround(World w, BlockPos p) { return w.getBlockState(p).getBlock() != Blocks.AIR; }
}
