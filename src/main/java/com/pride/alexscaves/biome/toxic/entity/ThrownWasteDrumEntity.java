package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Waste drum thrown by a brainiac: bounces, burns what it hits, then spills a puddle of acid for a moment. */
public class ThrownWasteDrumEntity extends Entity {
    private static final DataParameter<Integer> ON_GROUND_FOR = EntityDataManager.createKey(ThrownWasteDrumEntity.class, DataSerializers.VARINT);
    public static final int MAX_TIME = 20;
    private BlockPos removeWasteAt;

    public ThrownWasteDrumEntity(World w) { super(w); setSize(0.98F, 0.98F); }

    @Override protected void entityInit() { dataManager.register(ON_GROUND_FOR, 0); }
    public int getOnGroundFor() { return dataManager.get(ON_GROUND_FOR); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!hasNoGravity()) motionY -= 0.08D;
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        if (onGround) {
            if (!world.isRemote) dataManager.set(ON_GROUND_FOR, getOnGroundFor() + 1);
            motionX *= 0.7; motionY *= -0.7; motionZ *= 0.7;
        }
        if (Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ) > 0.03F && !world.isRemote) {
            boolean hit = false;
            for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox())) {
                if (!(e instanceof BrainiacEntity)) { hit = true; e.attackEntityFrom(ToxicCaves.ACID_DAMAGE, 2); }
            }
            if (hit) { motionX *= 0.2; motionZ *= 0.2; }
        }
        if (getOnGroundFor() >= MAX_TIME && !world.isRemote) {
            if (getOnGroundFor() == MAX_TIME) {
                BlockPos landed = new BlockPos(this);
                while (landed.getY() < 255 && !world.isAirBlock(landed)) landed = landed.up();
                removeWasteAt = landed;
                world.setBlockState(removeWasteAt, ToxicBlocks.ACID.getDefaultState());
            }
            if (getOnGroundFor() >= MAX_TIME + 15) {
                setDead();
                if (removeWasteAt != null && world.getBlockState(removeWasteAt).getBlock() == ToxicBlocks.ACID) world.setBlockState(removeWasteAt, Blocks.AIR.getDefaultState());
            }
        }
    }

    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
    @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
}
