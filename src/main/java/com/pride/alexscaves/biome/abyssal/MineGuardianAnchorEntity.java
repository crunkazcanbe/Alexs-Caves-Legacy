package com.pride.alexscaves.biome.abyssal;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/** The anchor block-like weight on the seafloor the mine guardian's chain is fixed to (not saved: re-made by the guardian). */
public class MineGuardianAnchorEntity extends Entity {
    public MineGuardianEntity guardian;

    public MineGuardianAnchorEntity(World w) { super(w); setSize(0.6F, 1.35F); }

    @Override protected void entityInit() {}
    @Override public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && (guardian == null || guardian.isDead) && ticksExisted > 40) setDead();
        motionY -= 0.04; move(net.minecraft.entity.MoverType.SELF, 0, motionY, 0); motionY *= 0.5;
    }
    @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 128 * 128; }

    /** Client: the guardian this anchor belongs to (nearest one pointing at us). */
    public MineGuardianEntity findGuardian() {
        if (guardian != null && !guardian.isDead) return guardian;
        for (MineGuardianEntity g : world.getEntitiesWithinAABB(MineGuardianEntity.class, getEntityBoundingBox().grow(16))) {
            if (g.getAnchor() == this) { guardian = g; break; }
        }
        return guardian;
    }

}
