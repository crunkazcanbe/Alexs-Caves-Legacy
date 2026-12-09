package com.pride.alexscaves.biome.candy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/** Sugar staff / licowitch hex (SugarStaffHexEntity): a glowing sigil on the floor that nibbles everything on it, then bursts. */
public class SugarHexEntity extends Entity {
    private static final DataParameter<Integer> LIFE = EntityDataManager.createKey(SugarHexEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> LIFESPAN = EntityDataManager.createKey(SugarHexEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Float> SCALE = EntityDataManager.createKey(SugarHexEntity.class, DataSerializers.FLOAT);
    public EntityLivingBase owner;
    public int lifespan = 100;
    /** Spell Lasting (+60 ticks/level) and Humungous Hex (+25% size/level), synced for the client fade/render. */
    public void setHex(int lifespan, float scale) { this.lifespan = lifespan; dataManager.set(LIFESPAN, lifespan); dataManager.set(SCALE, scale); }
    public float getScale() { return dataManager.get(SCALE); }

    public SugarHexEntity(World w) { super(w); setSize(4F, 0.5F); noClip = true; }

    @Override protected void entityInit() { dataManager.register(LIFE, 100); dataManager.register(LIFESPAN, 100); dataManager.register(SCALE, 1F); }
    public int getLife() { return dataManager.get(LIFE); }
    public float getFade(float pt) { int l = getLife(); int lifespan = dataManager.get(LIFESPAN); return Math.min(1F, Math.min((lifespan - l + pt) / 10F, (l - pt) / 10F)); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) {
            if (ticksExisted == 1) dataManager.set(LIFE, lifespan);
            int l = getLife() - 1;
            dataManager.set(LIFE, l);
            if (l <= 0) { setDead(); return; }
            boolean last = l < 5;
            if (last || ticksExisted % 10 == 0)
                for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(2 * (getScale() - 1), 1, 2 * (getScale() - 1)))) {
                    if (e == owner || e.getDistance(this) > 4 * getScale() || (owner instanceof ICandyMob && e instanceof ICandyMob)) continue;
                    e.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, owner), last ? 6F : 1F);
                    if (last) e.knockBack(this, 0.9F, posX - e.posX, posZ - e.posZ);
                }
        } else {
            if (getLife() < 5) for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX + (rand.nextFloat() - 0.5) * 4 * getScale(), posY + rand.nextFloat(), posZ + (rand.nextFloat() - 0.5) * 4 * getScale(), 0, 0.2, 0);
            else if (rand.nextFloat() < 0.6F) world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX + (rand.nextFloat() * 4 - 2), posY + 0.1, posZ + (rand.nextFloat() * 4 - 2), 0, 0.1, 0);
        }
    }

    @Override protected void readEntityFromNBT(NBTTagCompound t) { setHex(t.getInteger("Lifespan"), t.hasKey("Scale") ? t.getFloat("Scale") : 1F); dataManager.set(LIFE, t.getInteger("Life")); }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { t.setInteger("Lifespan", lifespan); t.setFloat("Scale", getScale()); t.setInteger("Life", getLife()); }
}
