package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;

/**
 * Gum Worm: a giant bubblegum worm that swims through the candy rock (noclip while dug in), bursts out in a leap
 * to bite whatever made noise, and drags a chain of segments behind it. Hook a segment with a candy cane hook to
 * ride it: it then digs and leaps where you look (GumWormRidingGoal, simplified).
 */
public class GumWormEntity extends CandyMob {
    public static final int SEGMENTS = 8;
    private final List<GumWormSegmentEntity> segments = new ArrayList<>();
    private float zRot, prevZRot, mouth, prevMouth;
    private Vec3d target;
    private int leapCooldown, digSound, biteCooldown;

    public GumWormEntity(World w) { super(w, "gum_worm", 3.5F, 2.7F); noClip = true; setNoGravity(true); isImmuneToFire = true; }

    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); attrs(150, 0.25, 9, 128, 10); }
    @Override protected void initEntityAI() { targetTasks.addTask(1, new EntityAIHurtByTarget(this, false)); }

    public float getBodyZRot(float pt) { return prevZRot + (zRot - prevZRot) * pt; }
    public float getMouthOpenProgress(float pt) { return (prevMouth + (mouth - prevMouth) * pt) * 0.2F; }
    public boolean isDigging() { return !world.getBlockState(new BlockPos(posX, posY + 1, posZ)).getBlock().isAir(world.getBlockState(new BlockPos(posX, posY + 1, posZ)), world, new BlockPos(posX, posY + 1, posZ)); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevZRot = zRot; prevMouth = mouth;
        boolean digging = isDigging();
        zRot += digging ? 6F : 1.5F;
        boolean biting = getAttackTarget() != null && getDistance(getAttackTarget()) < 6;
        mouth = MathHelper.clamp(mouth + (biting ? 1 : -1), 0, 5);
        if (world.isRemote) {
            if (digging && ticksExisted % 2 == 0) {
                IBlockState s = world.getBlockState(new BlockPos(posX, posY + 1, posZ));
                for (int i = 0; i < 4; i++) world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + (rand.nextFloat() - 0.5) * 3, posY + rand.nextFloat() * 2.5, posZ + (rand.nextFloat() - 0.5) * 3, 0, 0.1, 0, net.minecraft.block.Block.getStateId(s));
            }
            return;
        }
        if (ticksExisted == 2 && !isBeingRidden() && !world.getEntitiesWithinAABB(GumWormEntity.class, getEntityBoundingBox().grow(96), w -> w != this).isEmpty()) { setDead(); return; } // one worm per area
        if (segments.isEmpty() && ticksExisted > 1) spawnSegments();
        if (leapCooldown > 0) leapCooldown--;
        if (biteCooldown > 0) biteCooldown--;
        Entity rider = getControllingPassenger();
        EntityLivingBase t = getAttackTarget();
        if (rider instanceof EntityPlayer) {
            Vec3d look = rider.getLookVec();
            target = getPositionVector().add(look.scale(8));
        } else if (t != null && t.isEntityAlive()) {
            target = t.getPositionVector();
            if (getDistanceSq(t) < 9 && biteCooldown <= 0) {
                t.attackEntityFrom(DamageSource.causeMobDamage(this), damage());
                playSound(ACSounds.get("gum_worm_attack"), 2F, 1F);
                biteCooldown = 20;
            }
        } else if (target == null || getDistanceSq(target.x, target.y, target.z) < 9 || rand.nextInt(200) == 0) {
            // dig randomly through the cavity, mostly underground
            target = getPositionVector().addVector(rand.nextInt(41) - 20, rand.nextInt(13) - 8, rand.nextInt(41) - 20);
        }
        if (digging) {
            setNoGravity(true);
            Vec3d d = target.subtract(getPositionVector());
            double len = d.lengthVector();
            // leap out at a target that's in the open above us
            if (leapCooldown <= 0 && (t != null || rider != null) && d.y > -1 && len < 14 && rand.nextInt(rider != null ? 30 : 15) == 0) {
                Vec3d j = d.normalize();
                motionX = j.x * 0.9; motionY = 1.1; motionZ = j.z * 0.9;
                leapCooldown = 60;
                playSound(ACSounds.get("gum_worm_dig_stop"), 2F, 1F);
            } else if (len > 0.5) {
                Vec3d m = d.normalize().scale(0.18);
                motionX += (m.x - motionX) * 0.2; motionY += (m.y - motionY) * 0.2; motionZ += (m.z - motionZ) * 0.2;
            }
            if (--digSound <= 0) { playSound(ACSounds.get("gum_worm_dig_loop"), 1.5F, 1F); digSound = 20; }
        } else {
            // airborne: arc and dive back in
            motionY -= 0.06;
            motionX *= 0.98; motionZ *= 0.98;
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        double h = Math.sqrt(motionX * motionX + motionZ * motionZ);
        if (h > 0.01 || Math.abs(motionY) > 0.01) {
            rotationYaw = renderYawOffset = rotationYawHead = (float) (MathHelper.atan2(motionZ, motionX) * 180 / Math.PI) - 90F;
            rotationPitch = (float) (-MathHelper.atan2(motionY, h) * 180 / Math.PI);
        }
        if (posY < 3) motionY = 0.2;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox()))
            if (e != this && e != rider && !(((Object) e) instanceof GumWormSegmentEntity) && !digging && biteCooldown <= 0) { e.attackEntityFrom(DamageSource.causeMobDamage(this), damage() * 0.5F); biteCooldown = 10; }
        // the worm hunts whatever made noise nearby (players sprinting/attacking)
        if (t == null && ticksExisted % 20 == 0) {
            EntityPlayer p = world.getClosestPlayerToEntity(this, 24);
            if (p != null && !p.capabilities.isCreativeMode && !p.isSneaking() && (p.isSprinting() || p.swingProgress > 0) && p != rider) setAttackTarget(p);
        }
    }

    private void spawnSegments() {
        Entity front = this;
        for (int i = 0; i < SEGMENTS; i++) {
            GumWormSegmentEntity s = new GumWormSegmentEntity(world);
            s.setup(this, front, i);
            s.setLocationAndAngles(posX, posY, posZ, rotationYaw, rotationPitch);
            world.spawnEntity(s);
            segments.add(s);
            front = s;
        }
    }

    @Override
    public void setDead() {
        super.setDead();
        for (GumWormSegmentEntity s : segments) s.setDead();
    }

    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (world instanceof WorldServer) ((WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, posX, posY + 1, posZ, 6, 2D, 1D, 2D, 0D);
    }

    /** movement is done in onUpdate (dig/leap), not by the vanilla walker */
    @Override public void travel(float s, float v, float f) {}
    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canBeSteered() { return true; }
    @Override public double getMountedYOffset() { return height + 0.2; }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean canBePushed() { return false; }
    @Override public boolean isEntityInsideOpaqueBlock() { return false; }
    @Override public void fall(float d, float m) {}
    @Override protected boolean canDespawn() { return !isBeingRidden() && super.canDespawn(); }
    @Override public boolean isPushedByWater() { return false; }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(CandyItems.SWEET_TOOTH, 1 + rand.nextInt(2)); dropItem(CandyItems.GUMBALL_PILE, 3 + rand.nextInt(4)); }
    @Override public com.pride.alexscaves.citadel.Animation[] getAnimations() { return new com.pride.alexscaves.citadel.Animation[0]; }
    static Blocks unused() { return null; }
}
