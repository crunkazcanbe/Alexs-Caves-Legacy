package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Licowitch: the licorice witch of the candy towers. Arms folded until she fights; she flings spinning peppermints
 * (spell 0), lays sugar hexes or raises possessed candy mobs (spell 1), throws hunger potions, eats candy to heal and
 * teleports in a swirl of licorice when she can't reach you (LicowitchAttackGoal).
 */
public class LicowitchEntity extends CandyMob {
    public static final Animation ANIMATION_SWING_LEFT = Animation.create(20), ANIMATION_SWING_RIGHT = Animation.create(20), ANIMATION_EAT = Animation.create(100),
            ANIMATION_SPELL_0 = Animation.create(45), ANIMATION_SPELL_1 = Animation.create(50);
    private static final DataParameter<Boolean> CROSSED = EntityDataManager.createKey(LicowitchEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> TELEPORTING = EntityDataManager.createKey(LicowitchEntity.class, DataSerializers.BOOLEAN);
    private final Progress uncross = new Progress(5F);
    private float teleport, prevTeleport;
    private BlockPos teleportTo;
    private int teleportCooldown;

    public LicowitchEntity(World w) { super(w, "licowitch", 0.8F, 1.9F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(CROSSED, true); dataManager.register(TELEPORTING, false); }
    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); attrs(40, 0.25, 3, 48, 0); }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new Attack());
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(5, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, LicowitchEntity.class, EntityWitch.class));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public float getArmsUncrossedProgress(float pt) { return uncross.get(pt); }
    public boolean areArmsVisuallyCrossed(float pt) { return getArmsUncrossedProgress(pt) <= 0F; }
    public float getTeleportingProgress(float pt) { return (prevTeleport + (teleport - prevTeleport) * pt) * 0.025F; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevTeleport = teleport;
        uncross.tick(!dataManager.get(CROSSED) || getAnimation() != NO_ANIMATION);
        teleport = MathHelper.clamp(teleport + (dataManager.get(TELEPORTING) ? 1 : -2), 0, 40);
        if (world.isRemote) {
            if (teleport > 0) for (int i = 0; i < 3; i++) world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX + (rand.nextFloat() - 0.5), posY + rand.nextFloat() * 2, posZ + (rand.nextFloat() - 0.5), 0, 0.1, 0);
            return;
        }
        if (teleportCooldown > 0) teleportCooldown--;
        dataManager.set(CROSSED, getAttackTarget() == null);
        if (teleportTo != null) {
            dataManager.set(TELEPORTING, true);
            getNavigator().clearPath();
            if (teleport >= 40) {
                setPositionAndUpdate(teleportTo.getX() + 0.5, teleportTo.getY(), teleportTo.getZ() + 0.5);
                playSound(net.minecraft.init.SoundEvents.ENTITY_ENDERMEN_TELEPORT, 1F, 0.8F);
                teleportTo = null;
                teleportCooldown = 200;
            }
        } else dataManager.set(TELEPORTING, false);
        // eat candy to heal (ANIMATION_EAT)
        if (getHealth() < getMaxHealth() * 0.5F && getAnimation() == NO_ANIMATION && rand.nextInt(60) == 0) {
            setHeldItem(EnumHand.MAIN_HAND, new ItemStack(CandyBlocks.LARGE_PEPPERMINT));
            tryAnimation(ANIMATION_EAT);
        }
        if (getAnimation() == ANIMATION_EAT && getAnimationTick() % 20 == 10) playSound(net.minecraft.init.SoundEvents.ENTITY_GENERIC_EAT, 0.6F, 1F);
        if (getAnimation() == ANIMATION_EAT && getAnimationTick() == 90) { heal(10); setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY); }
        if (getAttackTarget() == null && getHeldItemMainhand().getItem() != CandyItems2.SUGAR_STAFF && getAnimation() != ANIMATION_EAT)
            setItemStackToSlot(EntityEquipmentSlot.MAINHAND, CandyItems2.SUGAR_STAFF == null ? ItemStack.EMPTY : new ItemStack(CandyItems2.SUGAR_STAFF));
    }

    void tryTeleportNear(BlockPos target) {
        if (teleportCooldown > 0 || teleportTo != null) return;
        for (int i = 0; i < 10; i++) {
            BlockPos p = target.add(rand.nextInt(9) - 4, rand.nextInt(5) - 2, rand.nextInt(9) - 4);
            if (world.isAirBlock(p) && world.isAirBlock(p.up()) && world.getBlockState(p.down()).isFullCube()) { teleportTo = p; return; }
        }
    }

    class Attack extends EntityAIBase {
        int mintCd, hexCd, potionCd, queued, duration;
        Attack() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void resetTask() { queued = 0; duration = 0; }
        public void updateTask() {
            if (mintCd > 0) mintCd--; if (hexCd > 0) hexCd--; if (potionCd > 0) potionCd--;
            EntityLivingBase t = getAttackTarget();
            if (t == null || teleportTo != null) return;
            if (++duration % 100 == 0 && getNavigator().getPathToEntityLiving(t) == null) tryTeleportNear(new BlockPos(t));
            double dist = getDistance(t);
            getLookHelper().setLookPositionWithEntity(t, 30, 30);
            double reach = width + t.width + 5;
            if (getAnimation() == ANIMATION_EAT || queued == 0 && dist < reach - 1) { getNavigator().clearPath(); getMoveHelper().strafe(-0.5F, 0); }
            else if (dist > reach || !canEntityBeSeen(t)) getNavigator().tryMoveToEntityLiving(t, 1.0);
            if (getAnimation() == NO_ANIMATION) {
                if (queued == 0 && canEntityBeSeen(t)) {
                    if (mintCd <= 0 && rand.nextBoolean()) { queued = 1; mintCd = 80; }
                    else if (hexCd <= 0 && rand.nextBoolean()) { queued = 2; hexCd = 200; }
                    else if (potionCd <= 0 && dist < 10 && !t.isPotionActive(MobEffects.HUNGER)) { queued = 3; potionCd = 100; setHeldItem(EnumHand.MAIN_HAND, PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), PotionTypes.LONG_WEAKNESS)); }
                } else if (queued == 1 && dist < 10) tryAnimation(ANIMATION_SPELL_0);
                else if (queued == 2 && dist < 7) tryAnimation(ANIMATION_SPELL_1);
                else if (queued == 3 && dist < 10) tryAnimation(getPrimaryHand() == net.minecraft.util.EnumHandSide.RIGHT ? ANIMATION_SWING_RIGHT : ANIMATION_SWING_LEFT);
            }
            if (queued == 1 && getAnimation() == ANIMATION_SPELL_0 && getAnimationTick() == 18) {
                for (int i = 0; i < 3; i++) {
                    CandyProjectile p = CandyProjectile.create(world, LicowitchEntity.this, CandyProjectile.PEPPERMINT);
                    p.orbitAngle = i * 120; p.life = 80;
                    p.setPosition(posX, posY + height * 0.45, posZ);
                    world.spawnEntity(p);
                }
                playSound(ACSounds.get("licowitch_cast_peppermint"), 1F, 1F);
                queued = 0;
            }
            if (queued == 2 && getAnimation() == ANIMATION_SPELL_1 && getAnimationTick() == 36) { hexOrSummon(t); queued = 0; }
            if (queued == 3 && (getAnimation() == ANIMATION_SWING_RIGHT || getAnimation() == ANIMATION_SWING_LEFT) && getAnimationTick() == 10) {
                EntityPotion p = new EntityPotion(world, LicowitchEntity.this, PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), net.minecraft.potion.PotionType.getPotionTypeForName("alexscaves:hunger") != null ? net.minecraft.potion.PotionType.getPotionTypeForName("alexscaves:hunger") : PotionTypes.WEAKNESS));
                double dx = t.posX + t.motionX - posX, dy = t.posY + t.getEyeHeight() - 1.1 - posY, dz = t.posZ + t.motionZ - posZ;
                p.rotationPitch += 20F;
                p.shoot(dx, dy + MathHelper.sqrt(dx * dx + dz * dz) * 0.2, dz, 0.75F, 8F);
                world.spawnEntity(p);
                playSound(net.minecraft.init.SoundEvents.ENTITY_WITCH_THROW, 1F, 0.8F);
                setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
                queued = 0;
            }
        }
    }

    /** Spell 1: half the time raise a possessed candy mob (max 3 around), else lay a sugar hex under the target. */
    private void hexOrSummon(EntityLivingBase t) {
        int possessed = world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(24), e -> e.getEntityData().getInteger("ACLicowitch") == getEntityId()).size();
        if (possessed < 3 && rand.nextBoolean()) {
            String[] mobs = {"caniac", "gumbeeper", "gummy_bear"};
            net.minecraft.entity.Entity e = net.minecraft.entity.EntityList.createEntityByIDFromName(new net.minecraft.util.ResourceLocation("alexscaves", mobs[rand.nextInt(mobs.length)]), world);
            if (e instanceof EntityLiving) {
                EntityLiving m = (EntityLiving) e;
                m.setLocationAndAngles(t.posX + rand.nextInt(7) - 3, t.posY, t.posZ + rand.nextInt(7) - 3, rand.nextFloat() * 360, 0);
                if (world.getCollisionBoxes(m, m.getEntityBoundingBox()).isEmpty()) {
                    m.onInitialSpawn(world.getDifficultyForLocation(new BlockPos(m)), null);
                    m.getEntityData().setInteger("ACLicowitch", getEntityId());
                    m.setAttackTarget(t);
                    world.spawnEntity(m);
                    ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.SPELL_WITCH, m.posX, m.posY + 1, m.posZ, 40, 0.5, 1, 0.5, 0.1);
                    playSound(ACSounds.get("licowitch_cast_summon"), 0.6F, 1F);
                    return;
                }
            }
        }
        SugarHexEntity h = new SugarHexEntity(world);
        h.owner = this;
        h.setPosition(t.posX, t.posY, t.posZ);
        world.spawnEntity(h);
        playSound(ACSounds.get("licowitch_cast_hex"), 1F, 1F);
    }

    @Override protected void dropFewItems(boolean hit, int looting) {
        if (rand.nextInt(3) == 0) dropItem(CandyItems.LICOWITCH_RADIANT_ESSENCE, 1);
        dropItem(net.minecraft.item.Item.getItemFromBlock(CandyBlocks.LICOROOT), rand.nextInt(2 + looting));
    }
    @Override public Animation[] getAnimations() { return new Animation[]{ANIMATION_SWING_LEFT, ANIMATION_SWING_RIGHT, ANIMATION_EAT, ANIMATION_SPELL_0, ANIMATION_SPELL_1}; }
}
