package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Candy projectiles in one entity: gumballs (bounce, GumballEntity), the sugar staff's spinning peppermints
 * (orbit the caster, SpinningPeppermintEntity), thrown ice cream scoops, frostmint spears and purple soda rockets.
 */
public class CandyProjectile extends EntityThrowable {
    public static final int GUMBALL = 0, PEPPERMINT = 1, SCOOP_VANILLA = 2, SCOOP_CHOCOLATE = 3, SCOOP_SWEETBERRY = 4, FROSTMINT_SPEAR = 5, SODA_ROCKET = 6;
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(CandyProjectile.class, DataSerializers.VARINT);
    public float damage = 2F;
    public int bounces = 4, life = 200;
    public float orbitAngle;
    /** Sugar staff enchantments (server side): Peppermint Punting rolls mints forward, Seekcandy spirals them into a mob. */
    public boolean straight;
    public net.minecraft.entity.Entity seek;
    private float spinRadius = 3.5F;
    /** Shot gum enchantments: Explosive Flavor (blows up 1 s after its last bounce), Targeted Ricochet, Triple Split. */
    public boolean explosive, ricochet, split;
    private int fuse = -1;
    private final java.util.Set<Integer> hitIds = new java.util.HashSet<>();

    public CandyProjectile(World w) { super(w); setSize(0.35F, 0.35F); }
    public CandyProjectile(World w, EntityLivingBase thrower, int kind) { super(w, thrower); setSize(0.35F, 0.35F); dataManager.set(KIND, kind); }

    /** One registry id per kind like the original (gumball, spinning_peppermint, thrown_ice_cream_scoop, frostmint_spear, soda_bottle_rocket). */
    public static CandyProjectile create(World w, EntityLivingBase thrower, int kind) {
        CandyProjectile p;
        switch (kind) {
            case GUMBALL: p = new Gumball(w); break;
            case PEPPERMINT: p = new SpinningPeppermint(w); break;
            case FROSTMINT_SPEAR: p = new FrostmintSpear(w); break;
            case SODA_ROCKET: p = new SodaBottleRocket(w); break;
            default: p = new IceCreamScoop(w); break;
        }
        p.init(thrower, kind);
        return p;
    }

    private void init(EntityLivingBase thrower, int kind) {
        this.thrower = thrower;
        setPosition(thrower.posX, thrower.posY + thrower.getEyeHeight() - 0.1, thrower.posZ);
        dataManager.set(KIND, kind);
    }

    public static class Gumball extends CandyProjectile { public Gumball(World w) { super(w); } }
    public static class SpinningPeppermint extends CandyProjectile { public SpinningPeppermint(World w) { super(w); } }
    public static class IceCreamScoop extends CandyProjectile { public IceCreamScoop(World w) { super(w); } }
    public static class FrostmintSpear extends CandyProjectile { public FrostmintSpear(World w) { super(w); } }
    public static class SodaBottleRocket extends CandyProjectile { public SodaBottleRocket(World w) { super(w); } }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(KIND, 0); }
    public int getKind() { return dataManager.get(KIND); }

    /** The item this projectile looks like (rendered as a sprite). */
    public ItemStack getRenderStack() {
        switch (getKind()) {
            case PEPPERMINT: return new ItemStack(CandyBlocks.SMALL_PEPPERMINT);
            case SCOOP_VANILLA: return new ItemStack(item("vanilla_ice_cream_scoop"));
            case SCOOP_CHOCOLATE: return new ItemStack(item("chocolate_ice_cream_scoop"));
            case SCOOP_SWEETBERRY: return new ItemStack(item("sweetberry_ice_cream_scoop"));
            case FROSTMINT_SPEAR: return new ItemStack(item("frostmint_spear"));
            case SODA_ROCKET: return new ItemStack(item("purple_soda_bottle_rocket"));
            default: return new ItemStack(CandyItems.GUMBALL_PILE);
        }
    }

    static Item item(String n) { Item i = Item.getByNameOrId("alexscaves:" + n); return i == null ? CandyItems.GUMBALL_PILE : i; }

    @Override protected float getGravityVelocity() { int k = getKind(); return k == PEPPERMINT ? 0F : k == SODA_ROCKET ? -0.01F : k == GUMBALL ? 0.04F : 0.03F; }

    @Override
    public void onUpdate() {
        if (getKind() == PEPPERMINT && straight && !world.isRemote) {
            motionY -= 0.08; motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9; // rolls and bounces along the ground
        } else if (getKind() == PEPPERMINT && getThrower() != null) {
            // spin around the caster at 3.5 blocks, hurting whatever it clips (Seekcandy: spiral into the target)
            orbitAngle += seek != null ? 50F : 12F;
            EntityLivingBase o = getThrower();
            Vec3d centre = o.getPositionVector().addVector(0, o.height * 0.45, 0);
            if (seek != null && seek.isEntityAlive()) { centre = seek.getPositionVector().addVector(0, seek.getEyeHeight(), 0); spinRadius = 4F - 4F * Math.min(1F, ticksExisted / 30F); }
            Vec3d at = centre.add(new Vec3d(0, 0, spinRadius).rotateYaw((float) Math.toRadians(orbitAngle + (seek == null && orbitAngle < 1 ? getEntityId() * 120 : 0))));
            motionX = at.x - posX; motionY = at.y - posY; motionZ = at.z - posZ;
        }
        if (fuse >= 0) { // explosive gumball resting before it pops
            motionX = motionY = motionZ = 0;
            if (!world.isRemote) {
                ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY + 0.4, posZ, 1, 0, 0, 0, 0.02);
                if (++fuse > 20) { world.createExplosion(getThrower() != null ? getThrower() : this, posX, posY + 0.5, posZ, 2F, false); setDead(); }
            }
            return;
        }
        super.onUpdate();
        if (getKind() == SODA_ROCKET && world.isRemote) world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX, posY, posZ, 0, -0.1, 0);
        if (!world.isRemote && --life <= 0) setDead();
    }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (world.isRemote) return;
        int k = getKind();
        if (r.typeOfHit == RayTraceResult.Type.ENTITY && r.entityHit != null) {
            Entity e = r.entityHit;
            if (e == getThrower() || (k == PEPPERMINT && e instanceof ICandyMob && getThrower() instanceof ICandyMob)) return;
            float d = k == FROSTMINT_SPEAR ? 7F : k == PEPPERMINT ? 4F : k >= SCOOP_VANILLA && k <= SCOOP_SWEETBERRY ? 1F : damage;
            e.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()), d);
            if (e instanceof EntityLivingBase) {
                EntityLivingBase l = (EntityLivingBase) e;
                if (k == FROSTMINT_SPEAR) l.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 200, 3));
                if (k >= SCOOP_VANILLA && k <= SCOOP_SWEETBERRY) l.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 100, 1));
            }
            if (k == GUMBALL) playSound(ACSounds.get("gumball_hit"), 1F, 1F);
            hitIds.add(e.getEntityId());
            if (k == GUMBALL && split) {
                Vec3d dir = new Vec3d(motionX, 0, motionZ).normalize();
                for (int i = 0; i < 3; i++) {
                    Vec3d v = dir.scale(explosive ? 0.7 : 1.5).rotateYaw((float) Math.toRadians(30F - 30F * i));
                    CandyProjectile g = CandyProjectile.create(world, getThrower(), GUMBALL);
                    g.setPosition(e.posX + v.x, e.posY + e.getEyeHeight() + v.y, e.posZ + v.z);
                    g.motionX = v.x; g.motionY = v.y; g.motionZ = v.z;
                    g.damage = damage; g.bounces = bounces; g.explosive = explosive; g.ricochet = ricochet;
                    g.hitIds.addAll(hitIds);
                    world.spawnEntity(g);
                }
            }
            if (k == FROSTMINT_SPEAR) playSound(ACSounds.get("frostmint_spear_hit"), 1F, 1F);
            if (k != PEPPERMINT || seek != null) finish();
            return;
        }
        if (r.typeOfHit == RayTraceResult.Type.BLOCK) {
            if (k == PEPPERMINT && straight) { if (r.sideHit == net.minecraft.util.EnumFacing.UP) { motionY = 0.36; motionX *= 0.4; motionZ *= 0.4; return; } finish(); return; }
            if (k == PEPPERMINT) return;
            if (world.getBlockState(r.getBlockPos()).getBlock() instanceof CandyBlocks.Frostmint)
                ((CandyBlocks.Frostmint) world.getBlockState(r.getBlockPos()).getBlock()).knockLoose(world, r.getBlockPos());
            if (k == GUMBALL && explosive && bounces <= 0) { fuse = 0; setPosition(r.hitVec.x, r.hitVec.y, r.hitVec.z); return; }
            if (k == GUMBALL && bounces-- > 0) {
                switch (r.sideHit.getAxis()) { case X: motionX = -motionX * 0.8; break; case Y: motionY = -motionY * 0.8; break; default: motionZ = -motionZ * 0.8; }
                if (ricochet) { // home in on the nearest mob not yet hit
                    EntityLivingBase best = null;
                    for (EntityLivingBase l : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(10))) {
                        if (l == getThrower() || hitIds.contains(l.getEntityId()) || (getThrower() != null && l.isOnSameTeam(getThrower()))) continue;
                        if (best == null || l.getDistance(this) < best.getDistance(this)) best = l;
                    }
                    if (best != null) { Vec3d v = new Vec3d(best.posX - posX, best.posY + best.getEyeHeight() - posY, best.posZ - posZ).normalize().scale(0.8); motionX = v.x; motionY = v.y; motionZ = v.z; }
                }
                playSound(ACSounds.get("gumball_bounce"), 0.6F, 1F + rand.nextFloat() * 0.3F);
                return;
            }
            if (k == SODA_ROCKET) world.createExplosion(this, posX, posY, posZ, 1.5F, false);
            finish();
        }
    }

    private void finish() {
        int k = getKind();
        if (k == FROSTMINT_SPEAR && !(getThrower() instanceof net.minecraft.entity.player.EntityPlayer && ((net.minecraft.entity.player.EntityPlayer) getThrower()).capabilities.isCreativeMode))
            entityDropItem(getRenderStack(), 0.1F);
        world.setEntityState(this, (byte) 3);
        setDead();
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 3) for (int i = 0; i < 8; i++) world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX, posY, posZ, (rand.nextFloat() - 0.5) * 0.2, 0.1, (rand.nextFloat() - 0.5) * 0.2, Item.getIdFromItem(getRenderStack().getItem()));
        else super.handleStatusUpdate(id);
    }

    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Kind", getKind()); t.setFloat("Damage", damage); t.setInteger("Bounces", bounces); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); dataManager.set(KIND, t.getInteger("Kind")); damage = t.getFloat("Damage"); bounces = t.getInteger("Bounces"); }
}
