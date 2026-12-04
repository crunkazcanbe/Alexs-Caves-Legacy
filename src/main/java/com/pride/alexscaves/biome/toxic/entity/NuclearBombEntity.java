package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicConfig;
import com.pride.alexscaves.biome.toxic.ToxicParticleKinds;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/** Primed nuclear bomb: 15 s fuse, ticks louder near the end; shears defuse it; then a NuclearExplosionEntity. */
public class NuclearBombEntity extends Entity {
    private static final DataParameter<Integer> TIME = EntityDataManager.createKey(NuclearBombEntity.class, DataSerializers.VARINT);
    public static final int MAX_TIME = 300;
    private boolean spawnedExplosion;

    public NuclearBombEntity(World w) { super(w); setSize(0.98F, 0.98F); preventEntitySpawning = true; }

    public NuclearBombEntity(World w, double x, double y, double z) {
        this(w);
        setPosition(x, y, z);
        double d0 = w.rand.nextDouble() * Math.PI * 2;
        motionX = -Math.sin(d0) * 0.02; motionY = 0.2; motionZ = -Math.cos(d0) * 0.02;
        prevPosX = x; prevPosY = y; prevPosZ = z;
    }

    @Override protected void entityInit() { dataManager.register(TIME, 0); }
    public int getTime() { return dataManager.get(TIME); }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (!hasNoGravity()) motionY -= 0.04D;
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.98; motionY *= 0.98; motionZ *= 0.98;
        if (onGround) { motionX *= 0.7; motionZ *= 0.7; motionY *= -0.5; }
        int i = getTime() + 1;
        if (i > MAX_TIME) {
            setDead();
            if (!world.isRemote && !spawnedExplosion) { spawnedExplosion = true; explode(); }
            return;
        }
        if (!world.isRemote) dataManager.set(TIME, i);
        handleWaterMovement();
        int left = MAX_TIME - i;
        int beepEvery = left > 200 ? 20 : left > 100 ? 10 : left > 40 ? 5 : 2;
        if (i % beepEvery == 0) world.playSound(null, posX, posY, posZ, net.minecraft.init.SoundEvents.BLOCK_NOTE_PLING, SoundCategory.BLOCKS, 1.2F, 1.4F + (1F - left / (float) MAX_TIME) * 0.6F);
        if (world.isRemote && left > 10 && rand.nextFloat() < 0.3F && onGround) {
            ToxicCaves.fx(ToxicParticleKinds.PROTON, posX, posY + 0.5, posZ, posX, posY + 0.5, posZ);
        }
    }

    private void explode() {
        NuclearExplosionEntity e = new NuclearExplosionEntity(world);
        e.setPosition(posX, posY, posZ);
        e.setSize((float) ToxicConfig.nukeExplosionSizeModifier);
        world.spawnEntity(e);
    }

    @Override
    public void fall(float distance, float mult) {
        if (distance > 20F && !world.isRemote && !isDead) { setDead(); explode(); }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == Items.SHEARS) {
            playSound(ACSounds.get("nuclear_bomb_defuse"), 1F, 1F);
            if (!world.isRemote) {
                setDead();
                entityDropItem(new ItemStack(Item.getItemFromBlock(ToxicBlocks.NUCLEAR_BOMB)), 0.5F);
                s.damageItem(1, p);
            }
            return true;
        }
        return false;
    }

    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override protected boolean canTriggerWalking() { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) { dataManager.set(TIME, t.getInteger("Time")); }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { t.setInteger("Time", getTime()); }
}
