package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** Gossamer worm: a drifting, glowing deep sea worm whose frilly tail follows its own path (trail buffer). */
public class GossamerWormEntity extends SwimmingMob {
    private final Progress squish = new Progress(5F);
    private final float[][] trail = new float[128][2];
    private int trailPointer = -1;
    private float fakeYRot;
    private int fleeFor;

    public GossamerWormEntity(World w) { super(w); setSize(1.15F, 0.5F); swimAccel = 0.04F; }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAIBase() {
            { setMutexBits(1); }
            public boolean shouldExecute() { return fleeFor > 0 && getRevengeTarget() != null; }
            public void startExecuting() {
                double dx = posX - getRevengeTarget().posX, dz = posZ - getRevengeTarget().posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                getNavigator().tryMoveToXYZ(posX + dx / d * 12, posY + rand.nextInt(5) - 2, posZ + dz / d * 12, 2.0);
            }
        });
        tasks.addTask(1, new RandomSwimGoal(this, 3, 12, 20, 1.0));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        renderYawOffset = ACMath.approachDegrees(prevRenderYawOffset, renderYawOffset, 4F);
        fakeYRot = ACMath.approachDegrees(fakeYRot, renderYawOffset, 10F);
        if (trailPointer == -1) { fakeYRot = renderYawOffset; for (float[] t : trail) { t[0] = fishPitch; t[1] = fakeYRot; } }
        if (++trailPointer == trail.length) trailPointer = 0;
        trail[trailPointer][0] = fishPitch;
        trail[trailPointer][1] = fakeYRot;
        squish.tick(!isInWater());
        if (fleeFor > 0) fleeFor--;
    }

    @Override protected double sinkSpeed() { return 0.0D; }

    public float getSquishProgress(float pt) { return squish.get(pt); }

    public float getTrailTransformation(int pointer, int index, float pt) {
        if (isDead) pt = 1F;
        int i = trailPointer - pointer & 127, j = trailPointer - pointer - 1 & 127;
        float d0 = trail[j][index];
        return d0 + (trail[i][index] - d0) * pt;
    }

    @Override
    public boolean attackEntityFrom(DamageSource s, float a) {
        boolean r = super.attackEntityFrom(s, a);
        if (r) fleeFor = 40 + rand.nextInt(40);
        return r;
    }

    @Override protected boolean processInteract(EntityPlayer p, EnumHand hand) { return AbyssalEntities.bucket(this, p, hand, AbyssalItems.GOSSAMER_WORM_BUCKET) || super.processInteract(p, hand); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("gossamer_worm_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("gossamer_worm_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("gossamer_worm_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { int n = rand.nextInt(4 + looting); if (n > 0) dropItem(AbyssalItems.BIOLUMINESSCENCE, n); }
}
