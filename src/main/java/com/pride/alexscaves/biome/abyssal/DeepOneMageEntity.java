package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Deep One Mage: floats back, casts homing water bolts, spins out a ring of them, and fades away when hurt. */
public class DeepOneMageEntity extends DeepOneBaseEntity {
    public static final Animation ANIMATION_DISAPPEAR = Animation.create(55);
    public static final Animation ANIMATION_ATTACK = Animation.create(25);
    public static final Animation ANIMATION_SPIN = Animation.create(70);
    public static final Animation ANIMATION_TRADE = Animation.create(75);

    public DeepOneMageEntity(World w) { super(w); setSize(1.35F, 2.5F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(80);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.45);
    }

    @Override public Animation getTradingAnimation() { return ANIMATION_TRADE; }
    @Override protected String soundPrefix() { return "deep_one_mage"; }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_DISAPPEAR, ANIMATION_ATTACK, ANIMATION_SPIN, ANIMATION_TRADE}; }

    /** Model hook (DeepOneMageModel looks at the camera with its eye). */
    public Vec3d getEyePosition(float pt) { return getPositionEyes(pt); }

    @Override
    protected void meleeTick(EntityLivingBase t, double d) {
        if (d < 6) { // keep distance
            double dx = posX - t.posX, dz = posZ - t.posZ, n = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            getNavigator().tryMoveToXYZ(posX + dx / n * 6, posY + 1, posZ + dz / n * 6, 1.2);
        }
        if (d < 24 && canEntityBeSeen(t)) tryAnimation(rand.nextInt(4) == 0 ? ANIMATION_SPIN : ANIMATION_ATTACK);
        if (getAnimation() == ANIMATION_ATTACK && getAnimationTick() == 12) { if (rand.nextBoolean()) waves(t); else shoot(t, 0F); }
        if (getAnimation() == ANIMATION_SPIN && getAnimationTick() > 10 && getAnimationTick() % 10 == 0) for (int i = 0; i < 3; i++) shoot(t, (i - 1) * 25F);
    }

    /** useMagicAttack: half the time five fanned waves roll at the target instead of a water bolt. */
    private void waves(EntityLivingBase t) {
        int life = (int) Math.floor(getDistance(t)) + 10;
        double dx = t.posX - posX, dz = t.posZ - posZ;
        for (int i = -2; i <= 2; i++) {
            com.pride.alexscaves.entity.WaveEntity wave = new com.pride.alexscaves.entity.WaveEntity(world, this);
            wave.setPosition(posX, t.posY, posZ);
            wave.setLifespan(life);
            wave.setYRot(-(float) (Math.atan2(dx, dz) * (180D / Math.PI)) + i * 10);
            world.spawnEntity(wave);
        }
        playSound(com.pride.alexscaves.registry.ACSounds.get("sea_staff_cast"), 1F, 0.8F);
    }

    private void shoot(EntityLivingBase t, float yawOff) {
        WaterBoltEntity bolt = new WaterBoltEntity(world, this);
        double dx = t.posX - posX, dy = t.posY + t.height * 0.5 - bolt.posY, dz = t.posZ - posZ;
        double a = Math.toRadians(yawOff), rx = dx * Math.cos(a) - dz * Math.sin(a), rz = dx * Math.sin(a) + dz * Math.cos(a);
        bolt.shoot(rx, dy, rz, 1.0F, 4F);
        bolt.target = t;
        world.spawnEntity(bolt);
        playSound(com.pride.alexscaves.registry.ACSounds.get("sea_staff_cast"), 1F, 1F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        // upstream: out of water a mage wraps itself in a water bubble (Bubbled), popped again in water
        Potion bubbled = com.pride.alexscaves.potion.ACEffects.BUBBLED;
        if (!world.isRemote && !isInWater() && !isPotionActive(bubbled)) addPotionEffect(new PotionEffect(bubbled, 200));
        if (!world.isRemote && getAnimation() == ANIMATION_DISAPPEAR && getAnimationTick() == 40) {
            addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, 200, 0, false, false));
            for (int i = 0; i < 16; i++) {
                double x = posX + (rand.nextDouble() - 0.5) * 24, y = posY + rand.nextInt(8) - 4, z = posZ + (rand.nextDouble() - 0.5) * 24;
                if (attemptTeleport(x, y, z)) break;
            }
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource s, float a) {
        boolean r = super.attackEntityFrom(s, a);
        if (r && !world.isRemote && getHealth() < getMaxHealth() * 0.35F && rand.nextInt(3) == 0) tryAnimation(ANIMATION_DISAPPEAR);
        return r;
    }

    @Override
    protected ItemStack barterLoot() {
        return pick(rand, new Object[][]{
                {new ItemStack(Items.GOLD_INGOT), 10, 1, 2}, {new ItemStack(Items.DIAMOND), 6}, {new ItemStack(AbyssalItems.SEA_STAFF), 12}, {new ItemStack(Items.EXPERIENCE_BOTTLE), 20, 2, 4},
                {new ItemStack(Items.PRISMARINE_SHARD), 50, 6, 12}, {new ItemStack(Items.PRISMARINE_CRYSTALS), 30, 6, 12}, {new ItemStack(Blocks.PRISMARINE), 60, 10, 13},
                {new ItemStack(Blocks.PRISMARINE, 1, 2), 25, 5, 10}, {new ItemStack(Items.DYE, 1, 4), 15, 2, 7}});
    }
}
