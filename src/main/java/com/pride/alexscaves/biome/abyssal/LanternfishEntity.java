package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

import java.util.List;

/** Lanternfish: tiny glowing fish that swims in big schools behind a leader (SwimInSchoolGoal/JoinSchoolGoal). */
public class LanternfishEntity extends SwimmingMob {
    private LanternfishEntity leader;
    private int schoolSize = 1;

    public LanternfishEntity(World w) { super(w); setSize(0.5F, 0.4F); swimAccel = 0.05F; }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.6);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAIBase() { // swim in school
            { setMutexBits(1); }
            public boolean shouldExecute() { return leader != null && leader.isEntityAlive() && isInWater(); }
            public void updateTask() {
                if (ticksExisted % 10 != 0) return;
                double ox = (getEntityId() % 7 - 3) * 0.6, oy = (getEntityId() % 5 - 2) * 0.4, oz = (getEntityId() % 3 - 1) * 0.8;
                getNavigator().tryMoveToXYZ(leader.posX + ox, leader.posY + oy, leader.posZ + oz, 1.2);
            }
            public void resetTask() { leader = null; }
        });
        tasks.addTask(1, new EntityAIBase() { // join school
            { setMutexBits(1); }
            public boolean shouldExecute() {
                if (leader != null || rand.nextInt(40) != 0) return false;
                List<LanternfishEntity> near = world.getEntitiesWithinAABB(LanternfishEntity.class, getEntityBoundingBox().grow(8));
                for (LanternfishEntity f : near) if (f != LanternfishEntity.this && f.leader == null && f.schoolSize < 20 && f.schoolSize >= schoolSize) { leader = f; f.schoolSize++; return false; }
                return false;
            }
        });
        tasks.addTask(2, new RandomSwimGoal(this, 40, 10, 5, 1.0));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 6F));
        tasks.addTask(4, new EntityAILookIdle(this));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (leader != null && !leader.isEntityAlive()) leader = null;
    }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        return AbyssalEntities.bucket(this, p, hand, AbyssalItems.LANTERNFISH_BUCKET) || super.processInteract(p, hand);
    }

    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("lanternfish_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("lanternfish_hurt"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(isBurning() ? AbyssalItems.COOKED_LANTERNFISH : AbyssalItems.LANTERNFISH, 1); }
}
