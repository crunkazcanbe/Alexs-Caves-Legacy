package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Caramel Cube: a wrapped caramel jelly that hops like a slime (EntitySlime does the hop/size logic), jiggles
 * when it lands, oozes sticky melted caramel when hurt and splits into smaller cubes when it dies. Sizes 0..2.
 */
public class CaramelCubeEntity extends EntitySlime implements ICandyMob {
    private float squish, prevSquish, jiggle, prevJiggle, jump, prevJump;
    private boolean wasOnGround;

    public CaramelCubeEntity(World w) { super(w); }

    /** 0 small, 1 medium, 2 large (EntitySlime sizes 1, 2, 4). */
    public int getCubeSize() { int s = getSlimeSize(); return s >= 4 ? 2 : s >= 2 ? 1 : 0; }

    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) {
        IEntityLivingData r = super.onInitialSpawn(d, data);
        setSlimeSize(1 << rand.nextInt(3), true);
        return r;
    }

    @Override
    protected void setSlimeSize(int size, boolean heal) {
        super.setSlimeSize(size, heal);
        int s = getCubeSize();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(4 + s * 6);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25 + 0.05 * s);
        if (heal) setHealth(getMaxHealth());
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevSquish = squish; prevJiggle = jiggle; prevJump = jump;
        boolean squishing = onGround && !wasOnGround;
        if (squishing) { jiggle = 5; if (world.isRemote) landParticles(); }
        else if (jiggle > 0) jiggle--;
        squish = MathHelper.clamp(squish + (onGround ? 1 : -1), 0, 5);
        jump = MathHelper.clamp(jump + (!onGround ? 1 : -1), 0, 5);
        wasOnGround = onGround;
    }

    private void landParticles() {
        int i = 1 + getCubeSize();
        for (int j = 0; j < i * 6; j++) {
            float a = rand.nextFloat() * (float) Math.PI * 2F, f = rand.nextFloat() * 0.5F + 0.65F;
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + MathHelper.sin(a) * i * 0.5F * f, posY + 0.15, posZ + MathHelper.cos(a) * i * 0.5F * f, 0, 0, 0,
                    net.minecraft.block.Block.getStateId(net.minecraft.init.Blocks.HARDENED_CLAY.getStateFromMeta(1)));
        }
    }

    public float getSquishProgress(float pt) { return (prevSquish + (squish - prevSquish) * pt) * 0.2F; }
    public float getJiggleTime(float pt) { return (prevJiggle + (jiggle - prevJiggle) * pt) * 0.2F; }
    public float getJumpProgress(float pt) { return (prevJump + (jump - prevJump) * pt) * 0.2F; }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        boolean hurt = super.attackEntityFrom(src, amount);
        if (hurt && !world.isRemote) for (int j = 0; j < 1 + getCubeSize(); j++) {
            MeltedCaramelEntity m = new MeltedCaramelEntity(world);
            float a = rand.nextFloat() * (float) Math.PI * 2F;
            m.setPosition(posX + MathHelper.sin(a) * (1 + getCubeSize()) * 0.5, posY + 0.02, posZ + MathHelper.cos(a) * (1 + getCubeSize()) * 0.5);
            m.life = 40 + getCubeSize() * 40;
            world.spawnEntity(m);
        }
        return hurt;
    }

    @Override protected EntitySlime createInstance() { return new CaramelCubeEntity(world); }
    @Override protected EnumParticleTypes getParticleType() { return EnumParticleTypes.BLOCK_CRACK; }
    @Override protected boolean spawnCustomParticles() { return true; }
    @Override protected boolean canDamagePlayer() { return true; }
    @Override protected int getAttackStrength() { return 2 + getCubeSize(); }
    @Override protected SoundEvent getSquishSound() { return ACSounds.get(getCubeSize() > 0 ? "caramel_cube_big" : "caramel_cube_small"); }
    @Override protected SoundEvent getJumpSound() { return getSquishSound(); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return getSquishSound(); }
    @Override protected SoundEvent getDeathSound() { return getSquishSound(); }
    @Override protected void dealDamage(EntityLivingBase e) {
        if (e instanceof EntityPlayer || e instanceof net.minecraft.entity.monster.EntityHusk) {
            super.dealDamage(e);
        }
    }
    @Override public boolean getCanSpawnHere() { return true; }
    @Override protected net.minecraft.util.ResourceLocation getLootTable() { return null; }
    @Override protected void dropFewItems(boolean hit, int looting) { if (getCubeSize() == 0) dropItem(CandyItems.CARAMEL, 1 + rand.nextInt(1 + looting)); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); }
}
