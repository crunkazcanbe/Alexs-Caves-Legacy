package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** Deep One Knight: armoured in bone, hits harder, lunges and hurls its spear-claw at range. */
public class DeepOneKnightEntity extends DeepOneBaseEntity {
    public static final Animation ANIMATION_THROW = Animation.create(20);
    public static final Animation ANIMATION_BITE = Animation.create(8);
    public static final Animation ANIMATION_SCRATCH = Animation.create(22);
    public static final Animation ANIMATION_TRADE = Animation.create(55);

    public DeepOneKnightEntity(World w) { super(w); setSize(1.15F, 2.5F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(60);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5);
    }

    @Override public Animation getTradingAnimation() { return ANIMATION_TRADE; }

    /** 30% spawn with an ortholance in hand like the original (the other 70% carry a trident, which 1.12 lacks). */
    @Override
    public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, net.minecraft.entity.IEntityLivingData data) {
        data = super.onInitialSpawn(d, data);
        if (rand.nextFloat() > 0.7F) setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, new ItemStack(AbyssalItems.ORTHOLANCE));
        return data;
    }
    @Override protected String soundPrefix() { return "deep_one_knight"; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_THROW, ANIMATION_BITE, ANIMATION_SCRATCH, ANIMATION_TRADE}; }

    @Override
    protected void meleeTick(EntityLivingBase t, double d) {
        if (d < width + t.width + 1.5) tryAnimation(rand.nextBoolean() ? ANIMATION_SCRATCH : ANIMATION_BITE);
        else if (d > 8 && d < 20 && rand.nextInt(60) == 0) tryAnimation(ANIMATION_THROW);
        if (getAnimation() == ANIMATION_SCRATCH && (getAnimationTick() == 8 || getAnimationTick() == 16)) hitIfClose(t, 1F, 0.4F);
        if (getAnimation() == ANIMATION_BITE && getAnimationTick() == 5) hitIfClose(t, 1.5F, 0.2F);
        if (getAnimation() == ANIMATION_THROW && getAnimationTick() == 10) {
            // lunge: dash through the water at the target
            double dx = t.posX - posX, dy = t.posY - posY, dz = t.posZ - posZ, n = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
            motionX += dx / n * 1.4; motionY += dy / n * 0.6; motionZ += dz / n * 1.4;
        }
        if (getAnimation() == ANIMATION_THROW && getAnimationTick() > 12) hitIfClose(t, 1F, 0.6F);
    }

    @Override
    protected ItemStack barterLoot() {
        return pick(rand, new Object[][]{
                {new ItemStack(AbyssalItems.ORTHOLANCE), 10}, {new ItemStack(AbyssalBlocks.HOLLOW_BONE), 4, 1, 3}, {new ItemStack(Items.PRISMARINE_CRYSTALS), 80, 6, 12},
                {new ItemStack(Items.PRISMARINE_SHARD), 70, 6, 12}, {new ItemStack(Items.IRON_BOOTS), 1}, {new ItemStack(Items.IRON_HELMET), 1}, {new ItemStack(Items.BONE), 20, 1, 3},
                {new ItemStack(Items.GOLD_NUGGET), 6, 1, 5}, {new ItemStack(AbyssalItems.DEPTH_CHARGE), 10, 1, 3},
                {new ItemStack(com.pride.alexscaves.misc.ACMisc.MAGIC_CONCH), 10}});
    }
}
