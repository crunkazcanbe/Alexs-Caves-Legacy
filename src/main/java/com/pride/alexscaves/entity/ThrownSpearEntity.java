package com.pride.alexscaves.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.world.World;

public class ThrownSpearEntity extends EntityArrow {
    private static final DataParameter<ItemStack> ITEM = EntityDataManager.createKey(ThrownSpearEntity.class, DataSerializers.ITEM_STACK);

    public ThrownSpearEntity(World w) { super(w); setDamage(3.0D); }

    public ThrownSpearEntity(World w, EntityLivingBase thrower, ItemStack stack) {
        super(w, thrower);
        setDamage(3.0D);
        dataManager.set(ITEM, stack);
        pickupStatus = PickupStatus.ALLOWED;
    }

    @Override
    protected void entityInit() { super.entityInit(); dataManager.register(ITEM, ItemStack.EMPTY); }

    @Override
    protected ItemStack getArrowStack() { return dataManager.get(ITEM).copy(); }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setTag("Spear", dataManager.get(ITEM).writeToNBT(new NBTTagCompound())); }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(ITEM, new ItemStack(t.getCompoundTag("Spear"))); }
}
