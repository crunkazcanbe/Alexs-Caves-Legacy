package com.pride.alexscaves.entity;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The ceiling winch of a Boundroid; slides along the ceiling after its head and reels the chain. */
public class BoundroidWinchEntity extends EntityLiving implements IMagneticMob {
    private static final DataParameter<Integer> HEAD_ID = EntityDataManager.createKey(BoundroidWinchEntity.class, DataSerializers.VARINT);
    private final Progress latch = new Progress(5F);
    private float chainLength, prevChainLength;

    public BoundroidWinchEntity(World w) { super(w); setSize(0.8F, 1.4F); setNoGravity(true); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(HEAD_ID, -1); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4);
    }

    public void setHead(BoundroidEntity head) { dataManager.set(HEAD_ID, head.getEntityId()); }
    public Entity getHead() { return world.getEntityByID(dataManager.get(HEAD_ID)); }
    public float getChainLength(float pt) { return prevChainLength + (chainLength - prevChainLength) * pt; }
    public float getLatchProgress(float pt) { return latch.get(pt); }

    public void pullTowards(double x, double z, boolean fast) {
        double s = fast ? 0.04 : 0.02;
        motionX += (x - posX) * s; motionZ += (z - posZ) * s;
    }

    public void onHeadDied() { setNoGravity(false); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevChainLength = chainLength;
        Entity head = getHead();
        chainLength = head == null ? 0 : (float) Math.max(0, posY - (head.posY + head.height));
        boolean latched = !world.isAirBlock(new BlockPos(posX, posY + height + 0.2, posZ));
        latch.tick(latched && hasNoGravity());
        if (!world.isRemote) {
            if (head == null && ticksExisted > 40) setNoGravity(false);
            if (hasNoGravity()) {
                motionY = latched ? 0 : 0.05;
                motionX *= 0.8; motionZ *= 0.8;
            }
            if (ticksExisted % 40 == 0 && head != null && Math.abs(motionX) + Math.abs(motionZ) > 0.01) playSound(ACSounds.get("boundroid_chain_loop"), 0.4F, 1F);
        }
    }

    @Override public boolean canBePushed() { return false; }
    @Override protected boolean canDespawn() { return getHead() == null; }
    @Override public void fall(float d, float m) {}
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("boundroid_hurt"); }
}
