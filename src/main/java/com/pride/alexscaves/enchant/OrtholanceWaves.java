package com.pride.alexscaves.enchant;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Ortholance waves for the Second Wave / Tsunami / Sea Swing enchantments: a splash front that sweeps forward from the
 * user, hitting and shoving what it passes (stand-in for upstream WaveEntity), optionally after a delay.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class OrtholanceWaves {
    private static final List<Object[]> PENDING = new ArrayList<>();

    private OrtholanceWaves() {}

    /** Sweep a wave `length` blocks along `dir`, `halfWidth` to each side; delay in ticks. */
    public static void wave(EntityLivingBase user, Vec3d dir, double length, double halfWidth, float damage, float knock, int delay) {
        if (!(user.world instanceof WorldServer)) return;
        Object[] w = {user, new Vec3d(dir.x, 0, dir.z).normalize(), user.getPositionVector(), length, halfWidth, damage, knock, delay};
        if (delay <= 0) run(w); else PENDING.add(w);
    }

    private static void run(Object[] w) {
        EntityLivingBase user = (EntityLivingBase) w[0];
        Vec3d dir = (Vec3d) w[1], from = (Vec3d) w[2];
        double len = (double) w[3], hw = (double) w[4];
        float dmg = (float) w[5], knock = (float) w[6];
        WorldServer ws = (WorldServer) user.world;
        Vec3d side = new Vec3d(-dir.z, 0, dir.x);
        for (double d = 0.5; d <= len; d += 0.5)
            for (double s = -hw; s <= hw; s += 0.5) {
                Vec3d p = from.add(dir.scale(d)).add(side.scale(s));
                ws.spawnParticle(EnumParticleTypes.WATER_SPLASH, p.x, p.y + 0.2 + ws.rand.nextFloat() * 0.6, p.z, 3, 0.1, 0.2, 0.1, 0.1);
                if (ws.rand.nextInt(3) == 0) ws.spawnParticle(EnumParticleTypes.WATER_WAKE, p.x, p.y + 0.1, p.z, 1, 0, 0, 0, 0.05);
            }
        user.world.playSound(null, from.x, from.y, from.z, com.pride.alexscaves.registry.ACSounds.get("ortholance_wave"), net.minecraft.util.SoundCategory.PLAYERS, 2F, 1F);
        for (EntityLivingBase t : ws.getEntitiesWithinAABB(EntityLivingBase.class, user.getEntityBoundingBox().grow(len + 1, 2, len + 1))) {
            if (t == user || user.isOnSameTeam(t)) continue;
            Vec3d to = t.getPositionVector().subtract(from);
            double along = to.dotProduct(dir), across = Math.abs(to.dotProduct(side));
            if (along < 0 || along > len + t.width || across > hw + t.width) continue;
            if (dmg > 0) t.attackEntityFrom(DamageSource.causeMobDamage(user), dmg);
            t.dismountRidingEntity();
            t.knockBack(user, knock, -dir.x, -dir.z);
            t.motionY += 0.15 * knock;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        for (Iterator<Object[]> it = PENDING.iterator(); it.hasNext(); ) {
            Object[] w = it.next();
            int left = (int) w[7] - 1;
            w[7] = left;
            if (left > 0) continue;
            it.remove();
            if (((EntityLivingBase) w[0]).isEntityAlive()) run(w);
        }
    }
}
