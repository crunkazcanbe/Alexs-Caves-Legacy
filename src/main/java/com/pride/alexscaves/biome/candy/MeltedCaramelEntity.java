package com.pride.alexscaves.biome.candy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/** Melted caramel puddle left by hurt caramel cubes: anything (but candy mobs) walking through gets stuck. */
public class MeltedCaramelEntity extends Entity {
    public int life = 80, maxLife = -1;

    public MeltedCaramelEntity(World w) { super(w); setSize(1.2F, 0.1F); }

    @Override protected void entityInit() {}

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (maxLife < 0) maxLife = life;
        if (!world.isRemote && --life <= 0) { setDead(); return; }
        if (!onGround) { motionY -= 0.04; move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ); motionX *= 0.8; motionZ *= 0.8; }
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(0, 0.3, 0)))
            if (!(e instanceof ICandyMob)) { e.setInWeb(); }
    }

    public float getFade(float pt) { return maxLife <= 0 ? 1F : Math.min(1F, (life - pt) / 20F); }

    @Override protected void readEntityFromNBT(NBTTagCompound t) { life = t.getInteger("Life"); }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { t.setInteger("Life", life); }
}
