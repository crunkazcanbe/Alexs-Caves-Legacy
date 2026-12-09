package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.citadel.Animation;
import com.pride.alexscaves.citadel.AnimationHandler;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.entity.IAnimatedMob;
import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Deep Ones (DeepOneBaseEntity): amphibious fish-folk with a per-player reputation (world data). They stalk
 * players at 0 reputation, hunt them at -10 and below, keep their distance when neutral and help at 30+.
 * Pearls left on an abyssal altar are taken and traded for a gift (+5 reputation); hurting one costs 5.
 */
public abstract class DeepOneBaseEntity extends SwimmingMob implements IMob, IAnimatedMob {
    private Animation animation = NO_ANIMATION;
    private int animationTick;
    private final Progress swim = new Progress(10F);
    private final PathNavigate waterNav, landNav;
    @Nullable private BlockPos lastAltar;
    private int barterCooldown = 100, disappearCooldown;
    protected ItemStack tradeReward = ItemStack.EMPTY;
    /** Magic conch: who called this deep one and how long it stays (DeepOneBaseEntity.setSummonedBy). */
    @Nullable private java.util.UUID summoner;
    private int summonTime;

    public DeepOneBaseEntity(World w) {
        super(w);
        waterNav = new PathNavigateSwimmer(this, w);
        landNav = new PathNavigateGround(this, w);
        swimAccel = 0.06F;
        experienceValue = 10;
    }

    @Override public PathNavigate getNavigator() { return isInWater() ? waterNav : landNav; }
    @Override protected boolean breathesWater() { return false; }
    @Override protected boolean flopsOnLand() { return false; }
    @Override protected boolean canDespawn() { return summoner == null && world.getDifficulty() != EnumDifficulty.PEACEFUL && !hasCustomName(); }

    public void setSummonedBy(EntityLivingBase by, int time) {
        summoner = by.getUniqueID();
        summonTime = time;
        playSound(ACSounds.get("magic_conch_summon"), 1F, 1F);
        copyTarget(by);
    }
    public boolean isSummoned() { return summoner != null; }

    @Nullable private EntityLivingBase summonerEntity() {
        if (summoner == null) return null;
        EntityPlayer p = world.getPlayerEntityByUUID(summoner);
        if (p != null) return p;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(64))) if (summoner.equals(e.getUniqueID())) return e;
        return null;
    }

    /** Fight what the summoner fights (its attacker, or what it last hit). */
    private void copyTarget(EntityLivingBase by) {
        EntityLivingBase t = by.getRevengeTarget() != null ? by.getRevengeTarget() : by.getLastAttackedEntity();
        if (t != null && t != this && !(t instanceof DeepOneBaseEntity) && t.isEntityAlive()) setAttackTarget(t);
    }

    private void summonTick() {
        if (summoner == null) return;
        if (--summonTime <= 0) {
            playSound(ACSounds.get("magic_conch_summon"), 1F, 1F);
            ((net.minecraft.world.WorldServer) world).spawnParticle(net.minecraft.util.EnumParticleTypes.WATER_SPLASH, posX, posY + height * 0.5, posZ, 40, width * 0.5, height * 0.5, width * 0.5, 0.1);
            setDead();
            return;
        }
        EntityLivingBase by = summonerEntity();
        if (by == null) return;
        if (getAttackTarget() == by) setAttackTarget(null);
        if (getAttackTarget() == null || !getAttackTarget().isEntityAlive()) copyTarget(by);
        if (getAttackTarget() == null && ticksExisted % 20 == 0 && getDistance(by) > 10) getNavigator().tryMoveToEntityLiving(by, 1.2);
    }
    @Override public boolean getCanSpawnHere() { return world.getDifficulty() != EnumDifficulty.PEACEFUL && super.getCanSpawnHere(); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new AttackGoal());
        tasks.addTask(1, new BarterGoal());
        tasks.addTask(2, new ReactGoal());
        tasks.addTask(4, new RandomSwimGoal(this, 30, 12, 5, 1.0));
        tasks.addTask(5, new EntityAIWatchClosest(this, EntityPlayer.class, 16F));
        tasks.addTask(5, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        targetTasks.addTask(2, new EntityAIBase() { // DeepOneTargetHostilePlayersGoal
            public boolean shouldExecute() {
                if (summoner != null || getAttackTarget() != null || rand.nextInt(10) != 0) return false;
                for (EntityPlayer p : world.getEntitiesWithinAABB(EntityPlayer.class, getEntityBoundingBox().grow(32))) {
                    if (!p.capabilities.isCreativeMode && !p.isSpectator() && reaction(p) == Reaction.AGGRESSIVE) { setAttackTarget(p); return false; }
                }
                return false;
            }
        });
    }

    // ------------------------------------------------------------ reputation
    public enum Reaction { STALKING(0, 80), AGGRESSIVE(0, 40), NEUTRAL(10, 25), HELPFUL(8, 30);
        final double min, max;
        Reaction(double min, double max) { this.min = min; this.max = max; }
        static Reaction of(int rep) { return rep <= -10 ? AGGRESSIVE : rep <= 10 ? STALKING : rep <= 30 ? NEUTRAL : HELPFUL; }
    }

    public Reaction reaction(EntityPlayer p) { return Reaction.of(DeepOneReputation.get(world).get(p.getUniqueID())); }

    public void addReputation(EntityPlayer p, int amount) {
        if (world.isRemote) return;
        DeepOneReputation rep = DeepOneReputation.get(world);
        Reaction before = Reaction.of(rep.get(p.getUniqueID()));
        rep.add(p.getUniqueID(), amount);
        Reaction after = Reaction.of(rep.get(p.getUniqueID()));
        if (before != after) playSound(after == Reaction.AGGRESSIVE ? hostileSound() : admireSound(), 2F, 1F);
    }

    // ------------------------------------------------------------ animation
    @Override public int getAnimationTick() { return animationTick; }
    @Override public void setAnimationTick(int t) { animationTick = t; }
    @Override public Animation getAnimation() { return animation; }
    @Override public void setAnimation(Animation a) { animation = a == null ? NO_ANIMATION : a; }
    @Override public boolean tryAnimation(Animation a) {
        if (world.isRemote || animation != NO_ANIMATION) return false;
        AnimationHandler.INSTANCE.sendAnimationMessage(this, a);
        return true;
    }
    public abstract Animation getTradingAnimation();
    protected abstract String soundPrefix();
    public SoundEvent admireSound() { return ACSounds.get(soundPrefix() + "_admire"); }
    public SoundEvent hostileSound() { return ACSounds.get(soundPrefix() + "_hostile"); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get(soundPrefix() + "_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get(soundPrefix() + "_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get(soundPrefix() + "_death"); }

    public float getSwimAmount(float pt) { return swim.get(pt); }

    /** Each kind's melee: pick and play an attack animation when close. */
    protected abstract void meleeTick(EntityLivingBase target, double dist);
    /** Gift for a pearl (gameplay/deep_one_*_barter, 1.12 equivalents). */
    protected abstract ItemStack barterLoot();

    protected void hitIfClose(EntityLivingBase target, float mult, float knock) {
        if (canEntityBeSeen(target) && getDistance(target) < width + target.width + 2.5) {
            target.attackEntityFrom(DamageSource.causeMobDamage(this), (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * mult);
            target.knockBack(this, knock * mult, posX - target.posX, posZ - target.posZ);
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        swim.tick(isInWater() && !onGround);
        AnimationHandler.INSTANCE.updateAnimations(this);
        if (!world.isRemote) {
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL) setDead();
            if (disappearCooldown > 0) disappearCooldown--;
            summonTick();
            if (animation == getTradingAnimation() && animationTick == animation.getDuration() - 2) finishTrade();
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        boolean r = super.attackEntityFrom(src, amount);
        if (r && src.getTrueSource() instanceof EntityPlayer && !world.isRemote) addReputation((EntityPlayer) src.getTrueSource(), isEntityAlive() ? -5 : -15);
        return r;
    }

    @Override public boolean attackEntityAsMob(Entity e) { return false; } // damage comes from the animations

    // ------------------------------------------------------------ altar trading
    @Nullable private EntityPlayer tradePlayer;

    private void finishTrade() {
        if (lastAltar == null || !(world.getTileEntity(lastAltar) instanceof AltarTile)) return;
        AltarTile altar = (AltarTile) world.getTileEntity(lastAltar);
        if (!altar.item.isEmpty()) return;
        altar.deepOneGive(barterLoot());
        setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        playSound(admireSound(), 1F, 1F);
        if (altar.placer != null) {
            EntityPlayer p = world.getPlayerEntityByUUID(altar.placer);
            if (p != null) addReputation(p, 5);
            else DeepOneReputation.get(world).add(altar.placer, 5);
        }
    }

    class BarterGoal extends EntityAIBase {
        BlockPos altar;
        BarterGoal() { setMutexBits(3); }
        public boolean shouldExecute() {
            if (getAttackTarget() != null || animation != NO_ANIMATION || barterCooldown-- > 0) return false;
            barterCooldown = 100 + rand.nextInt(60);
            altar = AltarTile.nearestWithPearl(world, new BlockPos(DeepOneBaseEntity.this), 48);
            return altar != null;
        }
        public boolean shouldContinueExecuting() {
            return altar != null && getAttackTarget() == null && (AltarTile.hasPearl(world, altar) || animation == getTradingAnimation());
        }
        public void updateTask() {
            double dx = altar.getX() + 0.5 - posX, dz = altar.getZ() + 0.5 - posZ, d = Math.sqrt(dx * dx + dz * dz);
            getLookHelper().setLookPosition(altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, 10F, 30F);
            if (d > 2.5) {
                if (ticksExisted % 10 == 0) getNavigator().tryMoveToXYZ(altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, 1.0);
            } else {
                getNavigator().clearPath();
                if (world.getTileEntity(altar) instanceof AltarTile) {
                    AltarTile t = (AltarTile) world.getTileEntity(altar);
                    if (t.isPearl()) {
                        setHeldItem(EnumHand.MAIN_HAND, t.deepOneTake());
                        lastAltar = altar;
                        tryAnimation(getTradingAnimation());
                        playSound(admireSound(), 1F, 1F);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ reactions to players
    class ReactGoal extends EntityAIBase {
        EntityPlayer player;
        ReactGoal() { setMutexBits(1); }
        public boolean shouldExecute() {
            if (getAttackTarget() != null || animation != NO_ANIMATION) return false;
            player = world.getClosestPlayerToEntity(DeepOneBaseEntity.this, 40);
            return player != null && !player.isSpectator() && reaction(player) != Reaction.AGGRESSIVE;
        }
        public boolean shouldContinueExecuting() { return getAttackTarget() == null && player != null && player.isEntityAlive() && getDistance(player) < 60; }
        public void updateTask() {
            Reaction r = reaction(player);
            double d = getDistance(player);
            getLookHelper().setLookPositionWithEntity(player, 10F, 30F);
            if (r == Reaction.STALKING && d < 6 && disappearCooldown <= 0 && player.canEntityBeSeen(DeepOneBaseEntity.this)) {
                disappear(player);
                disappearCooldown = 300;
                return;
            }
            if (r == Reaction.HELPFUL && player.getLastAttackedEntity() != null && player.getLastAttackedEntity().isEntityAlive() && !(player.getLastAttackedEntity() instanceof DeepOneBaseEntity)
                    && ticksExisted - player.getLastAttackedEntityTime() < 200) {
                setAttackTarget(player.getLastAttackedEntity());
                return;
            }
            if (ticksExisted % 20 != 0) return;
            if (d > r.max * 0.6) getNavigator().tryMoveToEntityLiving(player, 1.0);
            else if (d < r.min) {
                double dx = posX - player.posX, dz = posZ - player.posZ, n = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                getNavigator().tryMoveToXYZ(posX + dx / n * 8, posY, posZ + dz / n * 8, 1.2);
            }
        }
    }

    /** Throws an ink bomb in the player's face and swims off (DeepOneDisappearGoal). */
    protected void disappear(EntityPlayer p) {
        InkBombEntity ink = new InkBombEntity(world, this, false);
        double dx = p.posX - posX, dy = p.posY + p.getEyeHeight() - posY - getEyeHeight(), dz = p.posZ - posZ;
        ink.shoot(dx, dy, dz, 0.8F, 6F);
        world.spawnEntity(ink);
        playSound(SoundEvents.ENTITY_WITCH_THROW, 1F, 0.8F + rand.nextFloat() * 0.4F);
        addReputation(p, -1);
        double n = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        getNavigator().tryMoveToXYZ(posX - dx / n * 16, posY - 4, posZ - dz / n * 16, 1.6);
    }

    class AttackGoal extends EntityAIBase {
        int path;
        AttackGoal() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void resetTask() { getNavigator().clearPath(); }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            getLookHelper().setLookPositionWithEntity(t, 30F, 30F);
            if (--path <= 0) { path = 5 + rand.nextInt(5); getNavigator().tryMoveToEntityLiving(t, 1.3); }
            meleeTick(t, getDistance(t));
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        if (lastAltar != null) t.setTag("Altar", NBTUtil.createPosTag(lastAltar));
        if (summoner != null) { t.setUniqueId("SummonerUUID", summoner); t.setInteger("SummonTime", summonTime); }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        if (t.hasKey("Altar")) lastAltar = NBTUtil.getPosFromTag(t.getCompoundTag("Altar"));
        if (t.hasUniqueId("SummonerUUID")) { summoner = t.getUniqueId("SummonerUUID"); summonTime = t.getInteger("SummonTime"); }
    }

    static ItemStack pick(java.util.Random r, Object[][] table) {
        int total = 0;
        for (Object[] o : table) total += (int) o[1];
        int k = r.nextInt(total);
        for (Object[] o : table) {
            k -= (int) o[1];
            if (k < 0) {
                ItemStack s = ((ItemStack) o[0]).copy();
                if (o.length > 2) s.setCount((int) o[2] + r.nextInt((int) o[3] - (int) o[2] + 1));
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isOnSameTeam(Entity e) { return e instanceof DeepOneBaseEntity || super.isOnSameTeam(e); }

    static List<DeepOneBaseEntity> near(World w, Entity e, double r) { return w.getEntitiesWithinAABB(DeepOneBaseEntity.class, e.getEntityBoundingBox().grow(r)); }
}
