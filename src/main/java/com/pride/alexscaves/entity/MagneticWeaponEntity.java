package com.pride.alexscaves.entity;

import com.pride.alexscaves.item.GalenaGauntletItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** A metal weapon lifted by the Galena Gauntlet: hunts what its controller looks at, then returns. */
public class MagneticWeaponEntity extends Entity {
    private static final DataParameter<ItemStack> ITEM = EntityDataManager.createKey(MagneticWeaponEntity.class, DataSerializers.ITEM_STACK);
    private static final DataParameter<Integer> CONTROLLER = EntityDataManager.createKey(MagneticWeaponEntity.class, DataSerializers.VARINT);
    private UUID controllerId;
    private int strikeCooldown, idleTicks;
    public float spin, prevSpin;

    public MagneticWeaponEntity(World w) { super(w); setSize(0.6F, 0.6F); noClip = true; }

    /** Weapon held by a mob (Teletor): no player controller, it chases the mob's attack target. */
    public MagneticWeaponEntity(World w, EntityLivingBase mob, ItemStack stack, boolean byMob) {
        this(w);
        setPosition(mob.posX, mob.posY + 1, mob.posZ);
        controllerId = mob.getUniqueID();
        dataManager.set(CONTROLLER, mob.getEntityId());
        dataManager.set(ITEM, stack);
    }

    public MagneticWeaponEntity(World w, EntityPlayer owner, ItemStack stack) {
        this(w);
        setPosition(owner.posX, owner.posY + 1, owner.posZ);
        controllerId = owner.getUniqueID();
        dataManager.set(CONTROLLER, owner.getEntityId());
        dataManager.set(ITEM, stack);
    }

    @Override
    protected void entityInit() {
        dataManager.register(ITEM, ItemStack.EMPTY);
        dataManager.register(CONTROLLER, -1);
    }

    public ItemStack getItem() { return dataManager.get(ITEM); }

    @Nullable
    public static MagneticWeaponEntity findFor(World w, EntityPlayer p) {
        List<MagneticWeaponEntity> l = w.getEntitiesWithinAABB(MagneticWeaponEntity.class, p.getEntityBoundingBox().grow(64));
        for (MagneticWeaponEntity e : l) if (p.getUniqueID().equals(e.controllerId) || e.dataManager.get(CONTROLLER) == p.getEntityId()) return e;
        return null;
    }

    @Nullable
    private EntityPlayer controller() {
        Entity e = controllerEntity();
        return e instanceof EntityPlayer ? (EntityPlayer) e : null;
    }

    @Nullable
    public Entity controllerEntity() {
        Entity e = world.getEntityByID(dataManager.get(CONTROLLER));
        if (e == null && !world.isRemote && controllerId != null) {
            e = world.getPlayerEntityByUUID(controllerId);
            if (e == null) for (Entity x : world.loadedEntityList) if (controllerId.equals(x.getUniqueID())) { e = x; break; }
            if (e != null) dataManager.set(CONTROLLER, e.getEntityId());
        }
        return e;
    }

    private void mobTick(EntityLivingBase mob) {
        EntityLivingBase t = mob instanceof net.minecraft.entity.EntityLiving ? ((net.minecraft.entity.EntityLiving) mob).getAttackTarget() : null;
        Vec3d target = t != null ? t.getPositionVector().addVector(0, t.height * 0.5, 0) : mob.getPositionVector().add(mob.getLookVec().scale(1.5)).addVector(0, mob.height * 0.6, 0);
        spin += t != null ? 30F : 6F;
        Vec3d d = target.subtract(getPositionVector());
        double len = d.lengthVector();
        if (len > 0.01) { Vec3d m = d.normalize().scale(Math.min(len, t != null ? 0.7 : 0.5)); motionX = motionX * 0.5 + m.x * 0.5; motionY = motionY * 0.5 + m.y * 0.5; motionZ = motionZ * 0.5 + m.z * 0.5; }
        move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
        if (world.isRemote) return;
        if (strikeCooldown > 0) strikeCooldown--;
        if (t != null && strikeCooldown == 0 && getEntityBoundingBox().grow(0.6).intersects(t.getEntityBoundingBox())) {
            float dmg = 2F;
            for (AttributeModifier mod : getItem().getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) dmg += (float) mod.getAmount() * 0.6F;
            t.attackEntityFrom(DamageSource.causeMobDamage(mob), dmg);
            strikeCooldown = 20;
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevSpin = spin;
        Entity ctrl = controllerEntity();
        if (ctrl instanceof EntityLivingBase && !(ctrl instanceof EntityPlayer)) {
            if (!ctrl.isEntityAlive()) { if (!world.isRemote) { entityDropItem(getItem(), 0); setDead(); } return; }
            mobTick((EntityLivingBase) ctrl);
            return;
        }
        EntityPlayer p = controller();
        if (p == null) { if (!world.isRemote && ticksExisted > 20) { entityDropItem(getItem(), 0); setDead(); } return; }
        boolean using = p.isHandActive() && p.getActiveItemStack().getItem() instanceof GalenaGauntletItem;
        Vec3d target;
        Entity hit = null;
        ItemStack gauntlet = using ? p.getActiveItemStack() : ItemStack.EMPTY;
        boolean haste = com.pride.alexscaves.enchant.ACEnchants.has(gauntlet, "ferrous_haste");
        if (using) {
            Vec3d eye = p.getPositionEyes(1F), look = p.getLook(1F);
            // upstream: 30 blocks + 5 per Field Extension level
            Vec3d end = eye.add(look.scale(30 + 5 * com.pride.alexscaves.enchant.ACEnchants.level(gauntlet, "field_extension")));
            RayTraceResult blockHit = world.rayTraceBlocks(eye, end, false, true, false);
            if (blockHit != null) end = blockHit.hitVec;
            double best = Double.MAX_VALUE;
            for (Entity e : world.getEntitiesWithinAABBExcludingEntity(p, new AxisAlignedBB(eye, end).grow(1.5))) {
                if (!(e instanceof EntityLivingBase) || e == this) continue;
                RayTraceResult r = e.getEntityBoundingBox().grow(0.6).calculateIntercept(eye, end);
                if (r != null && eye.distanceTo(r.hitVec) < best) { best = eye.distanceTo(r.hitVec); hit = e; }
            }
            target = hit != null ? hit.getPositionVector().addVector(0, hit.height * 0.5, 0) : eye.add(look.scale(3));
            spin += hit != null ? 40F : 12F;
        } else {
            target = p.getPositionVector().addVector(0, 1, 0);
            spin += 20F;
        }
        Vec3d d = target.subtract(getPositionVector());
        double len = d.lengthVector();
        double speed = Math.min(len, using ? 1.1 : 1.4);
        if (len > 0.01) {
            Vec3d m = d.normalize().scale(speed);
            motionX = motionX * 0.4 + m.x * 0.6; motionY = motionY * 0.4 + m.y * 0.6; motionZ = motionZ * 0.4 + m.z * 0.6;
        }
        move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);
        if (world.isRemote) return;
        if (strikeCooldown > 0) strikeCooldown--;
        if (using && hit != null && strikeCooldown == 0 && getEntityBoundingBox().grow(0.8).intersects(hit.getEntityBoundingBox())) {
            float dmg = 1F;
            for (AttributeModifier mod : getItem().getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) dmg += (float) mod.getAmount();
            if (hit.attackEntityFrom(DamageSource.causePlayerDamage(p), dmg)) {
                ItemStack s = getItem().copy();
                if (s.isItemStackDamageable()) { s.attemptDamageItem(1, rand, null); if (s.getItemDamage() >= s.getMaxDamage()) { setDead(); return; } dataManager.set(ITEM, s); }
            }
            strikeCooldown = haste ? 4 : 12; // Ferrous Haste: much faster strikes
        }
        if (!using) idleTicks++; else idleTicks = 0;
        if (!using && (getDistance(p) < 2.6F || idleTicks > 60)) {
            ItemStack s = getItem();
            EnumHand free = p.getHeldItemOffhand().isEmpty() ? EnumHand.OFF_HAND : p.getHeldItemMainhand().isEmpty() ? EnumHand.MAIN_HAND : null;
            if (free != null) p.setHeldItem(free, s);
            else if (!p.inventory.addItemStackToInventory(s)) p.dropItem(s, false);
            setDead();
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound t) {
        dataManager.set(ITEM, new ItemStack(t.getCompoundTag("Item")));
        if (t.hasUniqueId("Controller")) controllerId = t.getUniqueId("Controller");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound t) {
        t.setTag("Item", getItem().writeToNBT(new NBTTagCompound()));
        if (controllerId != null) t.setUniqueId("Controller", controllerId);
    }
}
