package com.pride.alexscaves.misc;

import com.pride.alexscaves.biome.forlorn.ForlornItems;
import com.pride.alexscaves.entity.PewenBoatEntity;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The original's ac_boat / ac_chest_boat (one entity per kind, wood type as data: pewen / thornwood). */
public final class MiscBoats {
    private MiscBoats() {}

    public static class Boat extends PewenBoatEntity {
        private static final DataParameter<Boolean> THORNWOOD = EntityDataManager.createKey(Boat.class, DataSerializers.BOOLEAN);
        public Boat(World w) { super(w); }
        public Boat(World w, double x, double y, double z, boolean thornwood) { super(w, x, y, z); dataManager.set(THORNWOOD, thornwood); }
        @Override protected void entityInit() { super.entityInit(); dataManager.register(THORNWOOD, false); }
        public boolean isThornwood() { return dataManager.get(THORNWOOD); }
        @Override public Item getItemBoat() { return isThornwood() ? ForlornItems.THORNWOOD_BOAT : ACItems.PEWEN_BOAT; }
        @Override protected void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setString("ACBoatType", isThornwood() ? "thornwood" : "pewen"); }
        @Override protected void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(THORNWOOD, "thornwood".equals(t.getString("ACBoatType"))); }
    }

    /** Chest boat: one rider (sits forward), 27-slot chest; sneak-use opens it; contents drop when it breaks. */
    public static class ChestBoat extends Boat {
        private final InventoryBasic chest = new InventoryBasic("container.chest", false, 27);
        private boolean dropped;
        public ChestBoat(World w) { super(w); }
        public ChestBoat(World w, double x, double y, double z, boolean thornwood) { super(w, x, y, z, thornwood); }
        @Override public Item getItemBoat() { return isThornwood() ? ACMisc.THORNWOOD_CHEST_BOAT : ACMisc.PEWEN_CHEST_BOAT; }
        @Override protected boolean canFitPassenger(Entity e) { return getPassengers().isEmpty(); }

        @Override
        public boolean processInitialInteract(EntityPlayer p, EnumHand hand) {
            if (p.isSneaking() || isBeingRidden() && !isPassenger(p)) {
                if (!world.isRemote) p.displayGUIChest(chest);
                return true;
            }
            return super.processInitialInteract(p, hand);
        }

        @Override
        public void updatePassenger(Entity passenger) {
            super.updatePassenger(passenger);
            if (isPassenger(passenger)) {
                Vec3d v = new Vec3d(0.2, 0, 0).rotateYaw(-rotationYaw * 0.017453292F - ((float) Math.PI / 2F));
                passenger.setPosition(passenger.posX + v.x, passenger.posY, passenger.posZ + v.z);
            }
        }

        private void dropChest() {
            if (dropped || world.isRemote) return;
            dropped = true;
            InventoryHelper.dropInventoryItems(world, this, chest);
        }

        @Override
        public boolean attackEntityFrom(DamageSource src, float amount) {
            boolean r = super.attackEntityFrom(src, amount);
            if (isDead) dropChest();
            return r;
        }

        @Override
        protected void updateFallState(double y, boolean onGround, net.minecraft.block.state.IBlockState s, net.minecraft.util.math.BlockPos p) {
            super.updateFallState(y, onGround, s, p);
            if (isDead) dropChest();
        }

        @Override protected void writeEntityToNBT(NBTTagCompound t) {
            super.writeEntityToNBT(t);
            NBTTagList l = new NBTTagList();
            for (int i = 0; i < chest.getSizeInventory(); i++) {
                ItemStack s = chest.getStackInSlot(i);
                if (s.isEmpty()) continue;
                NBTTagCompound c = s.writeToNBT(new NBTTagCompound());
                c.setByte("Slot", (byte) i);
                l.appendTag(c);
            }
            t.setTag("Items", l);
        }

        @Override protected void readEntityFromNBT(NBTTagCompound t) {
            super.readEntityFromNBT(t);
            NBTTagList l = t.getTagList("Items", 10);
            for (int i = 0; i < l.tagCount(); i++) {
                NBTTagCompound c = l.getCompoundTagAt(i);
                chest.setInventorySlotContents(c.getByte("Slot") & 255, new ItemStack(c));
            }
        }
    }
}
