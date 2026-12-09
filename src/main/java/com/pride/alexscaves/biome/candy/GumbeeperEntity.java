package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Gumbeeper: a gumball-machine creeper. It strafes and fires gumballs from its chute until empty, then waddles
 * up and bursts into a spray of bouncing gumballs (twice as many when charged by lightning). Scared of cats.
 */
public class GumbeeperEntity extends CandyMob {
    private static final DataParameter<Integer> GUMBALLS = EntityDataManager.createKey(GumbeeperEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> EXPLODING = EntityDataManager.createKey(GumbeeperEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SHOOTING = EntityDataManager.createKey(GumbeeperEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CHARGED = EntityDataManager.createKey(GumbeeperEntity.class, DataSerializers.BOOLEAN);
    private float explode, prevExplode, shoot, prevShoot, dial, prevDial;
    private int postShoot;
    private boolean exploded;

    public GumbeeperEntity(World w) { super(w, "gumbeeper", 0.8F, 1.6F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(GUMBALLS, 3 + rand.nextInt(3)); dataManager.register(EXPLODING, false); dataManager.register(SHOOTING, false); dataManager.register(CHARGED, false); }
    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); attrs(14, 0.2, 4, 32, 4); }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIAvoidEntity<>(this, EntityOcelot.class, 10F, 1.0, 1.2));
        tasks.addTask(2, new Attack());
        tasks.addTask(3, new EntityAIWanderAvoidWater(this, 1.0));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 15F));
        tasks.addTask(5, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    public int getGumballsLeft() { return dataManager.get(GUMBALLS); }
    public boolean isCharged() { return dataManager.get(CHARGED); }
    public float getExplodeProgress(float pt) { return (prevExplode + (explode - prevExplode) * pt) * 0.05F; }
    public float getShootProgress(float pt) { return (prevShoot + (shoot - prevShoot) * pt) * 0.2F; }
    public float getDialRot(float pt) { return prevDial + (dial - prevDial) * pt; }

    @Override public void onStruckByLightning(EntityLightningBolt b) { super.onStruckByLightning(b); dataManager.set(CHARGED, true); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevExplode = explode; prevShoot = shoot; prevDial = dial;
        boolean exploding = dataManager.get(EXPLODING);
        explode = MathHelper.clamp(explode + (exploding ? 1 : -1), 0, 20);
        shoot = dataManager.get(SHOOTING) ? Math.min(5F, shoot + 2.5F) : Math.max(0F, shoot - 1);
        dial += dataManager.get(SHOOTING) ? 30 : exploding ? 45 : 0;
        if (postShoot > 0) postShoot--; else if (!world.isRemote) dataManager.set(SHOOTING, false);
        if (exploding) {
            if (world.isRemote && explode >= 18) for (int i = 0; i < 3; i++) world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, posX + (rand.nextFloat() - 0.5) * 0.6, posY + rand.nextFloat() * height, posZ + (rand.nextFloat() - 0.5) * 0.6, 0, 0, 0);
            if (explode >= 20 && !world.isRemote && !exploded) {
                exploded = true;
                int n = (isCharged() ? 30 : 15) + rand.nextInt(5);
                for (int i = 0; i < n; i++) {
                    CandyProjectile g = CandyProjectile.create(world, this, CandyProjectile.GUMBALL);
                    g.setPosition(posX + (rand.nextFloat() - 0.5) * 0.6, posY + 0.7 + rand.nextFloat() * 0.5, posZ + (rand.nextFloat() - 0.5) * 0.6);
                    Vec3d d = new Vec3d(rand.nextFloat() - 0.5, rand.nextFloat() - 0.25, rand.nextFloat() - 0.5).normalize().scale(rand.nextFloat() * 0.25 + 0.75);
                    g.motionX = d.x; g.motionY = d.y; g.motionZ = d.z;
                    g.damage = damage() + (isCharged() ? 2 : 0); g.bounces = isCharged() ? 10 : 4;
                    world.spawnEntity(g);
                }
                playSound(ACSounds.get("gumbeeper_explode"), 2F, 1F);
                setDead();
            }
        }
        if (isCharged() && ticksExisted % 150 == 0) heal(1);
    }

    void shootAt(EntityLivingBase t) {
        CandyProjectile g = CandyProjectile.create(world, this, CandyProjectile.GUMBALL);
        g.setPosition(posX, posY + 0.9, posZ);
        double dx = t.posX - posX, dy = t.posY + t.height * 0.5 - (posY + 0.9), dz = t.posZ - posZ;
        g.shoot(dx, dy + MathHelper.sqrt(dx * dx + dz * dz) * 0.1, dz, 1.2F, 4F);
        g.damage = damage();
        world.spawnEntity(g);
        playSound(ACSounds.get("gumball_launch"), 1F, 1F);
        dataManager.set(GUMBALLS, getGumballsLeft() - 1);
        dataManager.set(SHOOTING, true);
        postShoot = 10;
    }

    class Attack extends EntityAIBase {
        int cooldown, strafe = -1; boolean clockwise;
        Attack() { setMutexBits(3); }
        public boolean shouldExecute() { EntityLivingBase t = getAttackTarget(); return t != null && t.isEntityAlive(); }
        public void resetTask() { dataManager.set(EXPLODING, false); strafe = -1; }
        public void updateTask() {
            EntityLivingBase t = getAttackTarget();
            if (t == null) return;
            double dist = getDistance(t);
            getLookHelper().setLookPositionWithEntity(t, 30, 30);
            if (getGumballsLeft() <= 0) {
                if (dist < t.width + 1.5F) dataManager.set(EXPLODING, true);
                else { dataManager.set(EXPLODING, false); getNavigator().tryMoveToEntityLiving(t, 1.5); }
            } else if (dist < 16 && canEntityBeSeen(t)) {
                getNavigator().clearPath();
                if (++strafe >= 20) { if (rand.nextFloat() < 0.3F) clockwise = !clockwise; strafe = 0; }
                getMoveHelper().strafe(dist < 5 ? -0.5F : dist > 12 ? 0.5F : 0F, clockwise ? 0.5F : -0.5F);
                if (--cooldown <= 0) { shootAt(t); cooldown = 25 + rand.nextInt(15); }
            } else getNavigator().tryMoveToEntityLiving(t, 1.0);
        }
    }

    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(CandyItems.GUMBALL_PILE, rand.nextInt(2 + looting)); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Gumballs", getGumballsLeft()); t.setBoolean("Charged", isCharged()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(GUMBALLS, t.getInteger("Gumballs")); dataManager.set(CHARGED, t.getBoolean("Charged")); }
    @Override public com.pride.alexscaves.citadel.Animation[] getAnimations() { return new com.pride.alexscaves.citadel.Animation[0]; }
}
