package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Random;
import java.util.UUID;

/** Small Forlorn Hollows entities: dark arrows, desolate daggers, thrown guano, burrowing arrows, the ritual dark cloud, the beholder eye. */
public final class ForlornProjectiles {
    private ForlornProjectiles() {}

    /** Dreadbow's shadow arrow: no gravity-ish, fades out on impact, magic damage. */
    public static class DarkArrow extends EntityArrow {
        private static final DataParameter<Float> DAMAGE = EntityDataManager.createKey(DarkArrow.class, DataSerializers.FLOAT);
        private float fadeOut, prevFadeOut;
        private boolean fading;
        public DarkArrow(World w) { super(w); setSize(0.5F, 0.5F); }
        public DarkArrow(World w, EntityLivingBase shooter) { super(w, shooter); setSize(0.5F, 0.5F); pickupStatus = PickupStatus.DISALLOWED; }
        @Override protected void entityInit() { super.entityInit(); dataManager.register(DAMAGE, 3F); }
        public void setShadowDamage(float f) { dataManager.set(DAMAGE, f); }
        public float getFadeOut(float pt) { return prevFadeOut + (fadeOut - prevFadeOut) * pt; }
        @Override public void onUpdate() {
            prevFadeOut = fadeOut;
            if (fading) {
                motionX *= 0.7; motionY *= 0.7; motionZ *= 0.7;
                setPosition(posX + motionX, posY + motionY, posZ + motionZ);
                if (fadeOut++ > 5F) setDead();
                ticksExisted++;
                return;
            }
            super.onUpdate();
            if (inGround) fading = true;
            if (world.isRemote && rand.nextInt(3) == 0) ForlornParticles.magic(world, posX, posY, posZ);
        }
        @Override protected void onHit(RayTraceResult r) {
            if (r.entityHit != null) {
                Entity owner = shootingEntity;
                if (!fading && r.entityHit != owner && r.entityHit.attackEntityFrom(new EntityDamageSourceIndirect("dark_arrow", this, owner == null ? this : owner).setMagicDamage(), dataManager.get(DAMAGE))) fading = true;
                if (!fading) fading = true;
                return;
            }
            super.onHit(r);
            fading = true;
        }
        @Override protected ItemStack getArrowStack() { return ItemStack.EMPTY; }
        @Override public boolean hasNoGravity() { return true; }
    }

    /** Desolate dagger spectre: orbits the stabbed mob for a second, then strikes it again. */
    public static class DesolateDagger extends Entity {
        private static final DataParameter<Integer> TARGET = EntityDataManager.createKey(DesolateDagger.class, DataSerializers.VARINT);
        private static final DataParameter<Float> STAB = EntityDataManager.createKey(DesolateDagger.class, DataSerializers.FLOAT);
        public int orbitFor = 20, sated;
        public float damage = 2F;
        private UUID player;
        private float orbitOffset = -1, prevStab;
        private boolean playedSound;
        public DesolateDagger(World w) { super(w); setSize(0.6F, 0.6F); noClip = true; }
        public DesolateDagger(World w, EntityPlayer p, Entity target) { this(w); player = p.getUniqueID(); dataManager.set(TARGET, target.getEntityId()); setPosition(p.posX, p.posY + p.getEyeHeight() * 0.7, p.posZ); }
        @Override protected void entityInit() { dataManager.register(TARGET, -1); dataManager.register(STAB, 0F); }
        public float getStab(float pt) { return prevStab + (dataManager.get(STAB) - prevStab) * pt; }
        @Override public void onUpdate() {
            super.onUpdate();
            prevStab = dataManager.get(STAB);
            Entity t = world.getEntityByID(dataManager.get(TARGET));
            if (world.isRemote) world.spawnParticle(EnumParticleTypes.REDSTONE, posX + (rand.nextFloat() - 0.5) * 0.6, posY + rand.nextFloat() * 0.6, posZ + (rand.nextFloat() - 0.5) * 0.6, 0, 0, 0);
            if (!playedSound) { playSound(ACSounds.get("desolate_dagger_summon"), 1F, 1F); playedSound = true; }
            if (t == null) { if (ticksExisted > 3) setDead(); return; }
            float inv = 1F - dataManager.get(STAB);
            Random r = new Random(getEntityId());
            if (orbitOffset < 0) orbitOffset = r.nextInt(360);
            Vec3d around = t.getPositionVector().addVector(0, t.height * 0.25, 0);
            Vec3d add = new Vec3d(0, (r.nextFloat() + t.height) * inv, (r.nextFloat() + t.width) * inv).rotateYaw((float) Math.toRadians(orbitOffset));
            Vec3d to = around.add(add).subtract(getPositionVector());
            motionX = to.x; motionY = to.y; motionZ = to.z;
            if (!world.isRemote) {
                if (orbitFor > 0 && t.isEntityAlive()) orbitFor--;
                else dataManager.set(STAB, Math.min(dataManager.get(STAB) + 0.2F, 1F));
                if (dataManager.get(STAB) >= 1F) {
                    EntityPlayer p = player == null ? null : world.getPlayerEntityByUUID(player);
                    if (t.attackEntityFrom(new EntityDamageSourceIndirect("desolate_dagger", this, p == null ? this : p).setMagicDamage(), damage)) {
                        playSound(ACSounds.get("desolate_dagger_hit"), 1F, 1F);
                        if (sated > 0 && p != null && p.getFoodStats().getSaturationLevel() < 5F) { // +0.1 saturation per level (setter is client-only -> via NBT)
                            NBTTagCompound f = new NBTTagCompound(); p.getFoodStats().writeNBT(f);
                            f.setFloat("foodSaturationLevel", f.getFloat("foodSaturationLevel") + sated * 0.1F); p.getFoodStats().readNBT(f);
                        }
                    }
                    setDead();
                }
            }
            double dx = t.posX - posX, dz = t.posZ - posZ, dy = t.posY + t.getEyeHeight() - posY;
            rotationYaw = -(float) (MathHelper.atan2(dx, dz) * 180 / Math.PI);
            rotationPitch = -(float) (MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
            move(MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        }
        @Override protected void readEntityFromNBT(NBTTagCompound t) {}
        @Override protected void writeEntityToNBT(NBTTagCompound t) {}
        @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    }

    /** Thrown guano: splats, no damage (like the original), knocks a little. */
    public static class Guano extends EntityThrowable {
        public Guano(World w) { super(w); }
        public Guano(World w, EntityLivingBase thrower) { super(w, thrower); }
        public Guano(World w, double x, double y, double z) { super(w, x, y, z); }
        @Override protected void onImpact(RayTraceResult r) {
            if (r.entityHit != null) r.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), 0F);
            if (!world.isRemote) { world.setEntityState(this, (byte) 3); setDead(); }
        }
        @Override public void handleStatusUpdate(byte id) {
            if (id == 3) for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX, posY, posZ, (rand.nextFloat() - 0.5) * 0.1, rand.nextFloat() * 0.1, (rand.nextFloat() - 0.5) * 0.1, net.minecraft.item.Item.getIdFromItem(ForlornItems.GUANO));
        }
    }

    /** Burrowing arrow: tunnels through up to a few soft blocks (dirt, gravel, guano...) before sticking. */
    public static class BurrowingArrow extends EntityArrow {
        private int burrowed;
        public BurrowingArrow(World w) { super(w); }
        public BurrowingArrow(World w, EntityLivingBase shooter) { super(w, shooter); }
        @Override protected void onHit(RayTraceResult r) {
            if (r.typeOfHit == RayTraceResult.Type.BLOCK && burrowed < 4) {
                BlockPos p = r.getBlockPos();
                IBlockState s = world.getBlockState(p);
                float h = s.getBlockHardness(world, p);
                if (h >= 0 && h <= 1.5F && s.getBlock() != Blocks.BEDROCK) {
                    if (!world.isRemote) world.destroyBlock(p, true);
                    burrowed++;
                    motionX *= 0.8; motionY *= 0.8; motionZ *= 0.8;
                    return;
                }
            }
            super.onHit(r);
        }
        @Override protected ItemStack getArrowStack() { return new ItemStack(ForlornItems.BURROWING_ARROW); }
    }

    /** The black storm cloud that gathers over an underzealot ritual (VoidBeingCloudParticle as an entity). */
    public static class DarkCloud extends Entity {
        private static final DataParameter<Integer> LIFE = EntityDataManager.createKey(DarkCloud.class, DataSerializers.VARINT);
        public DarkCloud(World w) { super(w); setSize(4F, 1.5F); noClip = true; }
        @Override protected void entityInit() { dataManager.register(LIFE, 300); }
        public int life() { return dataManager.get(LIFE); }
        @Override public void onUpdate() {
            super.onUpdate();
            if (world.isRemote) {
                for (int i = 0; i < 4; i++) world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX + rand.nextGaussian() * 2, posY + rand.nextGaussian() * 0.6, posZ + rand.nextGaussian() * 2, 0, 0.01, 0);
                if (rand.nextInt(4) == 0) ForlornParticles.magic(world, posX + rand.nextGaussian() * 2, posY - 0.5, posZ + rand.nextGaussian() * 2);
                return;
            }
            if (ticksExisted % 60 == 0) playSound(ACSounds.get("dark_cloud_idle"), 3F, 1F);
            if (ticksExisted >= life()) { playSound(ACSounds.get("dark_cloud_disappear"), 3F, 1F); setDead(); }
        }
        @Override protected void readEntityFromNBT(NBTTagCompound t) {}
        @Override protected void writeEntityToNBT(NBTTagCompound t) {}
        @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    }

    /** Camera stand-in at a beholder: the occult gem's user sees the world from here and turns it with the mouse. */
    public static class BeholderEye extends Entity {
        private static final DataParameter<Integer> USER = EntityDataManager.createKey(BeholderEye.class, DataSerializers.VARINT);
        public BeholderEye(World w) { super(w); setSize(0.3F, 0.3F); noClip = true; setNoGravity(true); }
        public BeholderEye(World w, BlockPos at, EntityPlayer user) { this(w); setPosition(at.getX() + 0.5, at.getY() + 0.35, at.getZ() + 0.5); dataManager.set(USER, user.getEntityId()); rotationYaw = user.rotationYaw; }
        @Override protected void entityInit() { dataManager.register(USER, -1); }
        @Override public float getEyeHeight() { return 0.15F; }
        public Entity user() { return world.getEntityByID(dataManager.get(USER)); }
        @Override public void onUpdate() {
            super.onUpdate();
            Entity u = user();
            if (!world.isRemote && (u == null || !u.isEntityAlive() || !(world.getBlockState(new BlockPos(this)).getBlock() instanceof ForlornBlockTypes.Beholder)) || ticksExisted > 20 * 120) setDead();
        }
        @Override protected void readEntityFromNBT(NBTTagCompound t) {}
        @Override protected void writeEntityToNBT(NBTTagCompound t) {}
        @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    }
}
