package com.pride.alexscaves.tech;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/** FloaterEntity: an inflatable buoy; whoever rides it is pulled up through water at 0.2/tick, pops 5 ticks after leaving water. */
public class FloaterEntity extends Entity {
    public int timeOutOfWater;
    public FloaterEntity(World w) { super(w); setSize(0.98F, 0.98F); }
    @Override protected void entityInit() {}

    @Override public void onUpdate() {
        super.onUpdate();
        if (!hasNoGravity()) motionY -= 0.04;
        if (isInsideOfMaterial(net.minecraft.block.material.Material.WATER) || isInWater()) {
            motionY += 0.2;
            if (world.isRemote) world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX, posY, posZ, 0, -0.1, 0);
        } else if (!world.isRemote && timeOutOfWater++ > 5) {
            world.setEntityState(this, (byte) 3);
            setDead();
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
    }

    @Override public void handleStatusUpdate(byte b) {
        if (b == 3) {
            for (int i = 0; i < 10 + rand.nextInt(4); i++)
                world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX + (rand.nextFloat() - 0.5), posY + rand.nextFloat(), posZ + (rand.nextFloat() - 0.5), (rand.nextFloat() - 0.5) * 0.3, (rand.nextFloat() - 0.5) * 0.3, (rand.nextFloat() - 0.5) * 0.3, Item.getIdFromItem(TechItems.FLOATER));
        } else super.handleStatusUpdate(b);
    }

    @Override public boolean processInitialInteract(EntityPlayer p, EnumHand hand) { if (!world.isRemote) p.startRiding(this); return true; }
    @Override public double getMountedYOffset() { return 0.7; }
    @Override public void updatePassenger(Entity passenger) {
        if (isPassenger(passenger) && passenger instanceof EntityLivingBase) {
            passenger.setPosition(posX, posY + getMountedYOffset() + passenger.getYOffset(), posZ);
            passenger.fallDistance = 0F;
        } else super.updatePassenger(passenger);
    }
    @Override public void fall(float d, float m) {}
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public ItemStack getPickedResult(RayTraceResult t) { return new ItemStack(TechItems.FLOATER); }
    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
}
