package com.pride.alexscaves.biome.candy;

import net.minecraft.item.ItemStack;

import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The flying candy cane hook (CandyCaneHookEntity): sticks into blocks, reels its owner in; latches onto gum worms. */
public class CandyCaneHookEntity extends Entity {
    private static final DataParameter<Integer> OWNER = EntityDataManager.createKey(CandyCaneHookEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> STUCK = EntityDataManager.createKey(CandyCaneHookEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> STRAIGHT = EntityDataManager.createKey(CandyCaneHookEntity.class, DataSerializers.BOOLEAN);
    public boolean reeling;
    /** Sharp Cane: 3 damage per level to what it hooks. */
    public float damage;

    public CandyCaneHookEntity(World w) { super(w); setSize(0.4F, 0.4F); }

    public CandyCaneHookEntity(World w, EntityPlayer p) { this(w, p, ItemStack.EMPTY); }

    public CandyCaneHookEntity(World w, EntityPlayer p, ItemStack hook) {
        this(w);
        dataManager.set(OWNER, p.getEntityId());
        Vec3d look = p.getLookVec();
        setPosition(p.posX + look.x, p.posY + p.getEyeHeight() + look.y - 0.2, p.posZ + look.z);
        // Far Flung: launches further (upstream launch distance 0.5 + 0.2 per level)
        double v = 2.2 * (0.5 + 0.2 * com.pride.alexscaves.enchant.ACEnchants.level(hook, "far_flung")) / 0.5;
        motionX = look.x * v; motionY = look.y * v; motionZ = look.z * v;
        damage = com.pride.alexscaves.enchant.ACEnchants.level(hook, "sharp_cane") * 3F;
        dataManager.set(STRAIGHT, com.pride.alexscaves.enchant.ACEnchants.has(hook, "straight_hook")); // Straight Hook: no gravity
    }

    @Override protected void entityInit() { dataManager.register(OWNER, -1); dataManager.register(STUCK, false); dataManager.register(STRAIGHT, false); }
    public EntityPlayer getOwner() { Entity e = world.getEntityByID(dataManager.get(OWNER)); return e instanceof EntityPlayer ? (EntityPlayer) e : null; }
    public boolean isStuck() { return dataManager.get(STUCK); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        EntityPlayer o = getOwner();
        if (o == null || o.isDead || getDistance(o) > 48 || !(o.getHeldItemMainhand().getItem() instanceof CandyCaneHookItem || o.getHeldItemOffhand().getItem() instanceof CandyCaneHookItem)) { if (!world.isRemote) setDead(); return; }
        if (!isStuck()) {
            Vec3d from = getPositionVector(), to = from.addVector(motionX, motionY, motionZ);
            RayTraceResult r = world.rayTraceBlocks(from, to, false, true, false);
            if (!world.isRemote) {
                for (Entity e : world.getEntitiesWithinAABBExcludingEntity(this, getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(0.5))) {
                    GumWormEntity worm = e instanceof GumWormEntity ? (GumWormEntity) e : e instanceof GumWormSegmentEntity ? ((GumWormSegmentEntity) e).getHead() : null;
                    if (worm != null && !worm.isBeingRidden()) { o.startRiding(worm, true); worm.setAttackTarget(null); setDead(); return; }
                    if (worm == null && damage > 0 && e instanceof net.minecraft.entity.EntityLivingBase && e != o) {
                        e.attackEntityFrom(net.minecraft.util.DamageSource.causeIndirectDamage(this, o), damage);
                        damage = 0;
                    }
                }
            }
            if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK) {
                setPosition(r.hitVec.x, r.hitVec.y, r.hitVec.z);
                motionX = motionY = motionZ = 0;
                if (!world.isRemote) dataManager.set(STUCK, true);
                playSound(net.minecraft.init.SoundEvents.ENTITY_ARROW_HIT, 1F, 1.4F);
            } else {
                move(MoverType.SELF, motionX, motionY, motionZ);
                if (!dataManager.get(STRAIGHT)) {
                    motionY -= 0.03;
                    motionX *= 0.99; motionY *= 0.99; motionZ *= 0.99;
                }
            }
        } else if (reeling && !world.isRemote) {
            Vec3d pull = getPositionVector().subtract(o.getPositionVector());
            if (pull.lengthVector() < 1.5) { setDead(); return; }
            Vec3d v = pull.normalize().scale(0.6);
            o.motionX = v.x; o.motionY = v.y + 0.08; o.motionZ = v.z;
            o.fallDistance = 0;
            o.velocityChanged = true;
        }
    }

    @Override public boolean isInRangeToRenderDist(double d) { return d < 4096; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
    @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    static AxisAlignedBB unused() { return null; }
}
