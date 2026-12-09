package com.pride.alexscaves.entity;

import com.google.common.base.Optional;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * DinosaurSpiritEntity (Extinction Spear): a red ghost dinosaur that fades in, does its job, fades out.
 * Subterranodon carries the speared mob up into the air; three Grottoceratops heads orbit the player while the
 * spear is drawn; a Tremorsaurus head lunges and bites what the spear just hit.
 */
public class DinosaurSpiritEntity extends Entity {
    public enum Type { SUBTERRANODON, GROTTOCERATOPS, TREMORSAURUS }

    private static final DataParameter<Optional<UUID>> PLAYER = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.OPTIONAL_UNIQUE_ID);
    private static final DataParameter<Integer> TYPE = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> TARGET = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> DELAY = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> FADING = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> ABILITY = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Float> ROTATE_OFFSET = EntityDataManager.createKey(DinosaurSpiritEntity.class, DataSerializers.FLOAT);

    private float fadeIn, prevFadeIn, abilityProgress, prevAbilityProgress;
    private int duration;
    private boolean dealtDamage;

    public DinosaurSpiritEntity(World w) { super(w); setSize(1F, 1F); noClip = true; }

    @Override
    protected void entityInit() {
        dataManager.register(PLAYER, Optional.absent());
        dataManager.register(TYPE, 0);
        dataManager.register(TARGET, -1);
        dataManager.register(DELAY, 0);
        dataManager.register(FADING, false);
        dataManager.register(ABILITY, false);
        dataManager.register(ROTATE_OFFSET, 0F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevFadeIn = fadeIn;
        prevAbilityProgress = abilityProgress;
        int delay = dataManager.get(DELAY);
        if (delay > 0) {
            if (!world.isRemote) dataManager.set(DELAY, delay - 1);
            fadeIn = 0;
            if (delay == 1) playSound(ACSounds.get("extinction_spear_summon"), 1F, 1F);
            return;
        }
        if (isFading() && fadeIn > 0) fadeIn--;
        if (!isFading() && fadeIn < 10) fadeIn++;
        if (isUsingAbility() && abilityProgress < 5) abilityProgress++;
        if (!isUsingAbility() && abilityProgress > 0) abilityProgress--;
        if (isFading() && fadeIn <= 0 && !world.isRemote) { setDead(); return; }
        if (world.isRemote) world.spawnParticle(EnumParticleTypes.FLAME, posX + (rand.nextFloat() - 0.5) * width, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * width, 0, 0, 0);
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        EntityPlayer p = getPlayer();
        if (p == null) { if (!world.isRemote) setFading(true); return; }
        switch (getType()) {
            case SUBTERRANODON: tickSubterranodon(); break;
            case GROTTOCERATOPS: tickGrottoceratops(p); break;
            case TREMORSAURUS: tickTremorsaurus(p); break;
        }
    }

    private void tickSubterranodon() {
        Entity t = getTarget();
        motionY += 0.03 + 0.005 * enchantLevel; // Plummeting Flight: lifts higher, holds longer
        if (t != null && duration < 40 + enchantLevel * 5) {
            t.motionX = t.motionY = t.motionZ = 0;
            t.fallDistance = 0;
            t.setPositionAndUpdate(posX, posY - t.height, posZ);
            duration++;
        } else if (!world.isRemote) setFading(true);
    }

    private void tickGrottoceratops(EntityPlayer p) {
        float rot = dataManager.get(ROTATE_OFFSET) + p.ticksExisted * 5;
        Vec3d orbit = new Vec3d(0, 1, 2).rotateYaw((float) -Math.toRadians(rot));
        Vec3d to = p.getPositionVector().add(orbit).subtract(getPositionVector());
        rotationPitch = 10;
        motionX = to.x * 0.25; motionY = to.y * 0.25; motionZ = to.z * 0.25;
        if (!world.isRemote && !(p.getActiveItemStack().getItem() instanceof com.pride.alexscaves.item.ExtinctionSpearItem)) setFading(true);
    }

    private void tickTremorsaurus(EntityPlayer p) {
        Entity t = getTarget();
        if (t != null) {
            double dx = t.posX - posX, dz = t.posZ - posZ, dy = t.posY + t.getEyeHeight() - posY;
            rotationYaw = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90F;
            rotationPitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
            boolean inRange = getDistance(t) < t.width + 3.5;
            if (!inRange) {
                Vec3d v = t.getPositionVector().subtract(getPositionVector());
                if (v.lengthVector() > 1) v = v.normalize();
                motionX = v.x * 0.15; motionY = v.y * 0.15; motionZ = v.z * 0.15;
            }
            if (!world.isRemote) setUsingAbility(true);
            if (inRange && abilityProgress >= 5 && !world.isRemote) {
                if (!dealtDamage && t.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, p), 3F + 2F * enchantLevel)) dealtDamage = true;
                setFading(true);
            }
        }
        if (duration++ > 20 && !world.isRemote) setFading(true);
    }

    @Nullable public EntityPlayer getPlayer() { UUID id = dataManager.get(PLAYER).orNull(); return id == null ? null : world.getPlayerEntityByUUID(id); }
    @Nullable public UUID getPlayerId() { return dataManager.get(PLAYER).orNull(); }
    public void setPlayer(EntityPlayer p) { dataManager.set(PLAYER, Optional.of(p.getUniqueID())); }
    public Type getType() { return Type.values()[MathHelper.clamp(dataManager.get(TYPE), 0, 2)]; }
    public void setType(Type t) { dataManager.set(TYPE, t.ordinal()); }
    @Nullable public Entity getTarget() { int id = dataManager.get(TARGET); return id < 0 ? null : world.getEntityByID(id); }
    public void setTarget(Entity e) { dataManager.set(TARGET, e.getEntityId()); }
    public void setDelaySpawn(int t) { dataManager.set(DELAY, t); }
    public void setRotateOffset(float f) { dataManager.set(ROTATE_OFFSET, f); }
    public boolean isFading() { return dataManager.get(FADING); }
    public void setFading(boolean b) { dataManager.set(FADING, b); }
    public boolean isUsingAbility() { return dataManager.get(ABILITY); }
    public void setUsingAbility(boolean b) { dataManager.set(ABILITY, b); }
    public float getFadeIn(float pt) { return (prevFadeIn + (fadeIn - prevFadeIn) * pt) * 0.1F; }
    public float getAbilityProgress(float pt) { return (prevAbilityProgress + (abilityProgress - prevAbilityProgress) * pt) * 0.2F; }

    /** Plummeting Flight (subterranodon) / Chomping Spirit (tremorsaurus) level of the spear that summoned it; server only. */
    public int enchantLevel;
    public void setEnchantmentLevel(int l) { enchantLevel = l; }

    public void lookAt(Entity e) {
        double dx = e.posX - posX, dz = e.posZ - posZ;
        rotationYaw = prevRotationYaw = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90F;
    }

    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 128 * 128; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) { if (t.hasUniqueId("Player")) dataManager.set(PLAYER, Optional.of(t.getUniqueId("Player"))); dataManager.set(TYPE, t.getInteger("DinosaurType")); }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { UUID id = getPlayerId(); if (id != null) t.setUniqueId("Player", id); t.setInteger("DinosaurType", dataManager.get(TYPE)); }
}
