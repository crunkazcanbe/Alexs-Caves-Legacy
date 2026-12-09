package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** Deep One: the common fish-folk; scratches and bites. */
public class DeepOneEntity extends DeepOneBaseEntity {
    public static final Animation ANIMATION_THROW = Animation.create(20);
    public static final Animation ANIMATION_BITE = Animation.create(8);
    public static final Animation ANIMATION_SCRATCH = Animation.create(22);
    public static final Animation ANIMATION_TRADE = Animation.create(55);

    public DeepOneEntity(World w) { super(w); setSize(0.9F, 2.2F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5);
    }

    @Override public Animation getTradingAnimation() { return ANIMATION_TRADE; }
    @Override protected String soundPrefix() { return "deep_one"; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_THROW, ANIMATION_BITE, ANIMATION_SCRATCH, ANIMATION_TRADE}; }

    @Override
    protected void meleeTick(EntityLivingBase t, double d) {
        if (d < width + t.width + 1.5) tryAnimation(rand.nextBoolean() ? ANIMATION_SCRATCH : ANIMATION_BITE);
        if (getAnimation() == ANIMATION_SCRATCH && (getAnimationTick() == 8 || getAnimationTick() == 16)) hitIfClose(t, 1F, 0.25F);
        if (getAnimation() == ANIMATION_BITE && getAnimationTick() == 5) hitIfClose(t, 1.5F, 0.1F);
    }

    /** Holds an ink bomb up for the throw animation before hurling it (startDisappearBehavior). */
    private net.minecraft.entity.player.EntityPlayer inkTarget;
    @Override
    protected void disappear(net.minecraft.entity.player.EntityPlayer p) {
        if (getHeldItemMainhand().isEmpty()) setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, new ItemStack(AbyssalItems.INK_BOMB));
        inkTarget = p;
        tryAnimation(ANIMATION_THROW);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (inkTarget != null && !world.isRemote && (getAnimation() != ANIMATION_THROW || getAnimationTick() > 10)) {
            if (getHeldItemMainhand().getItem() == AbyssalItems.INK_BOMB) setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
            super.disappear(inkTarget);
            inkTarget = null;
        }
    }

    @Override
    protected ItemStack barterLoot() {
        return pick(rand, new Object[][]{
                {new ItemStack(Items.FISH), 70, 1, 3}, {new ItemStack(Items.FISHING_ROD), 7}, {new ItemStack(Items.WATER_BUCKET), 3}, {new ItemStack(Blocks.SPONGE), 20},
                {new ItemStack(AbyssalBlocks.PING_PONG_SPONGE), 20}, {new ItemStack(AbyssalBlocks.DUSK_ANEMONE), 20}, {new ItemStack(AbyssalBlocks.TWILIGHT_ANEMONE), 20},
                {new ItemStack(AbyssalBlocks.MIDNIGHT_ANEMONE), 20}, {new ItemStack(AbyssalBlocks.MUSSEL), 25, 1, 2}, {new ItemStack(AbyssalBlocks.ABYSSMARINE), 20, 5, 15},
                {new ItemStack(Items.DYE, 1, 0), 10}, {new ItemStack(AbyssalItems.INK_BOMB), 35, 2, 5}, {new ItemStack(Items.CLAY_BALL), 60}, {new ItemStack(AbyssalItems.GLOW_INK_BOMB), 20, 1, 3},
                {new ItemStack(AbyssalItems.DIVING_HELMET), 3}, {new ItemStack(AbyssalItems.DIVING_CHESTPLATE), 3}, {new ItemStack(AbyssalItems.DIVING_LEGGINGS), 3}, {new ItemStack(AbyssalItems.DIVING_BOOTS), 3},
                {new ItemStack(com.pride.alexscaves.misc.ACMisc.GAZING_PEARL), 26}});
    }
}
