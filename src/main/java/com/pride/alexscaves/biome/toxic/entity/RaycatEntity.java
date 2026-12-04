package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Raycat: a glowing radioactive cat. Feeds on radiation: it beams the Irradiated effect out of nearby creatures (its owner
 * first) and heals from it. Tame with radgill; sit / follow / wander commands. Nucleepers fear it.
 */
public class RaycatEntity extends EntityTameable {
    private static final DataParameter<Integer> ABSORB_TARGET_ID = EntityDataManager.createKey(RaycatEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> COMMAND = EntityDataManager.createKey(RaycatEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> LAY_TIME = EntityDataManager.createKey(RaycatEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Float> ABSORB_AMOUNT = EntityDataManager.createKey(RaycatEntity.class, DataSerializers.FLOAT);
    private float sitProgress, prevSitProgress, layProgress, prevLayProgress, prevAbsorbAmount;
    private int absorbCooldown;

    public RaycatEntity(World w) { super(w); setSize(0.6F, 0.7F); absorbCooldown = 300 + rand.nextInt(300); }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ABSORB_TARGET_ID, -1);
        dataManager.register(LAY_TIME, 0);
        dataManager.register(COMMAND, 0);
        dataManager.register(ABSORB_AMOUNT, 0F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24D);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1D);
    }

    @Override
    protected void initEntityAI() {
        aiSit = new EntityAISit(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, aiSit);
        tasks.addTask(2, new EntityAITempt(this, 1.0D, Items.FISH, false));
        tasks.addTask(3, new EntityAIFollowOwner(this, 1.2D, 5F, 2F) {
            @Override public boolean shouldExecute() { return getCommand() == 2 && super.shouldExecute(); }
        });
        tasks.addTask(5, new EntityAILeapAtTarget(this, 0.3F));
        tasks.addTask(6, new EntityAIOcelotAttack(this));
        tasks.addTask(7, new EntityAIMate(this, 0.8D));
        tasks.addTask(8, new EntityAIWanderAvoidWater(this, 0.8D, 0.01F));
        tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(10, new EntityAILookIdle(this));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevSitProgress = sitProgress;
        prevLayProgress = layProgress;
        prevAbsorbAmount = getAbsorbAmount();
        if (isSitting() && sitProgress < 5F) sitProgress++;
        if (!isSitting() && sitProgress > 0) sitProgress--;
        if (getLayTime() > 0 && layProgress < 5F) layProgress++;
        if (getLayTime() <= 0 && layProgress > 0) layProgress--;
        if (!world.isRemote && getLayTime() > 0) setLayTime(getLayTime() - 1);
        if (!world.isRemote && isSitting() && getLayTime() <= 0 && rand.nextInt(400) == 0) setLayTime(200 + rand.nextInt(400));
        if (isPotionActive(ToxicCaves.IRRADIATED) && ticksExisted % 10 == 0) heal(1);
        if (world.isRemote) return;
        Entity target = getAbsorbTarget();
        if (absorbCooldown > 0) { absorbCooldown--; return; }
        EntityLivingBase owner = getOwner();
        if (target == null) {
            Entity closest = null;
            if (owner != null && owner.getDistance(this) < 20 && owner.isPotionActive(ToxicCaves.IRRADIATED)) closest = owner;
            else {
                for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(9))) {
                    if (!(e instanceof RaycatEntity) && e.isPotionActive(ToxicCaves.IRRADIATED) && (closest == null || closest.getDistance(this) > e.getDistance(this))
                            && (isTamed() || !(e instanceof EntityPlayer))) closest = e;
                }
            }
            dataManager.set(ABSORB_TARGET_ID, closest == null ? -1 : closest.getEntityId());
            absorbCooldown = closest == null ? 300 + rand.nextInt(300) : 0;
        } else if (getAbsorbAmount() <= 0) {
            setAbsorbAmount(1F);
            playSound(ACSounds.get("raycat_absorb"), 1F, 1F);
        } else {
            setAbsorbAmount(Math.max(0, getAbsorbAmount() - 0.05F));
            getLookHelper().setLookPositionWithEntity(target, 30F, 30F);
            if (getAbsorbAmount() <= 0) {
                PotionEffect mine = getActivePotionEffect(ToxicCaves.IRRADIATED);
                heal(10);
                addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 200, mine == null ? 0 : mine.getAmplifier() + 1));
                if (target instanceof EntityLivingBase) {
                    EntityLivingBase l = (EntityLivingBase) target;
                    PotionEffect fx = l.getActivePotionEffect(ToxicCaves.IRRADIATED);
                    if (fx != null) {
                        l.removePotionEffect(ToxicCaves.IRRADIATED);
                        if (fx.getAmplifier() > 0) l.addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, fx.getDuration(), fx.getAmplifier() - 1));
                    }
                }
                dataManager.set(ABSORB_TARGET_ID, -1);
                absorbCooldown = 300 + rand.nextInt(300);
            }
        }
    }

    public Entity getAbsorbTarget() { int id = dataManager.get(ABSORB_TARGET_ID); return id == -1 ? null : world.getEntityByID(id); }
    public float getAbsorbAmount() { return dataManager.get(ABSORB_AMOUNT); }
    public void setAbsorbAmount(float f) { dataManager.set(ABSORB_AMOUNT, f); }
    public float getAbsorbAmount(float pt) { return prevAbsorbAmount + (getAbsorbAmount() - prevAbsorbAmount) * pt; }
    public int getCommand() { return dataManager.get(COMMAND); }
    public void setCommand(int c) { dataManager.set(COMMAND, c); }
    public int getLayTime() { return dataManager.get(LAY_TIME); }
    public void setLayTime(int t) { dataManager.set(LAY_TIME, t); }
    public float getSitProgress(float pt) { return (prevSitProgress + (sitProgress - prevSitProgress) * pt) * 0.2F; }
    public float getLayProgress(float pt) { return (prevLayProgress + (layProgress - prevLayProgress) * pt) * 0.2F; }

    @Override
    public boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == ToxicItems.RADGILL && !isTamed()) {
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            playSound(ACSounds.get("raycat_eat"), 1F, 1F);
            if (!world.isRemote) {
                if (rand.nextInt(3) == 0) { setTamedBy(p); world.setEntityState(this, (byte) 7); }
                else world.setEntityState(this, (byte) 6);
            }
            return true;
        }
        if (isTamed() && isOwner(p) && !isBreedingItem(s) && !p.isSneaking()) {
            if (!world.isRemote) {
                setCommand((getCommand() + 1) % 3);
                setSitting(getCommand() == 1);
                aiSit.setSitting(getCommand() == 1);
                p.sendStatusMessage(new TextComponentTranslation("entity.alexscaves.all.command_" + getCommand(), getDisplayName()), true);
            }
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override public boolean isBreedingItem(ItemStack s) { return s.getItem() == ToxicItems.RADGILL; }
    @Override public EntityAgeable createChild(EntityAgeable mate) { return new RaycatEntity(world); }
    @Override public EnumCreatureAttribute getCreatureAttribute() { return EnumCreatureAttribute.UNDEAD; }
    @Override public boolean getCanSpawnHere() { return world.getBlockState(new BlockPos(this).down()).getBlock() == ToxicBlocks.RADROCK; }
    @Override protected boolean canDespawn() { return !isTamed() && !hasCustomName(); }
    @Override public boolean attackEntityAsMob(Entity e) { return e.attackEntityFrom(DamageSource.causeMobDamage(this), 1F); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Command", getCommand()); t.setInteger("LayTime", getLayTime()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setCommand(t.getInteger("Command")); setLayTime(t.getInteger("LayTime")); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(isTamed() ? "raycat_tame_idle" : "raycat_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("raycat_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("raycat_hurt"); }
    @Override protected void dropFewItems(boolean hit, int looting) { if (rand.nextInt(2) == 0) dropItem(Items.BONE, 1); }
    @Override public boolean isEntityInvulnerable(DamageSource s) { return s == ToxicCaves.RADIATION_DAMAGE || s == ToxicCaves.NUKE_DAMAGE || super.isEntityInvulnerable(s); }
}
