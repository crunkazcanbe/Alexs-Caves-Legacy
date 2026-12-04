package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/** Sweetish Fish: gummy fish (red/green/blue/yellow/pink) of the purple soda lakes; bucketable, flops on land. */
public class SweetishFishEntity extends EntityWaterMob implements ICandyMob {
    private static final DataParameter<Integer> COLOR = EntityDataManager.createKey(SweetishFishEntity.class, DataSerializers.VARINT);
    public static final String[] COLORS = {"red", "green", "blue", "yellow", "pink"};
    private float land, prevLand, pitch, prevPitch;
    private Vec3d swimTarget;

    public SweetishFishEntity(World w) { super(w); setSize(0.7F, 0.45F); }

    @Override protected void entityInit() { super.entityInit(); dataManager.register(COLOR, 0); }
    @Override protected void applyEntityAttributes() { super.applyEntityAttributes(); getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(4); }

    public int getColor() { return dataManager.get(COLOR); }
    public void setColor(int c) { dataManager.set(COLOR, c % 5); }
    public float getLandProgress(float pt) { return (prevLand + (land - prevLand) * pt) * 0.2F; }
    public float getFishPitch(float pt) { return prevPitch + (pitch - prevPitch) * pt; }

    @Override public IEntityLivingData onInitialSpawn(DifficultyInstance d, IEntityLivingData data) { setColor(rand.nextInt(5)); return super.onInitialSpawn(d, data); }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        prevLand = land; prevPitch = pitch;
        boolean wet = isInWater();
        land = MathHelper.clamp(land + (wet ? -1 : 1), 0, 5);
        pitch += (MathHelper.clamp((float) (-motionY * 300), -60F, 60F) - pitch) * 0.3F;
        if (world.isRemote) return;
        if (wet) {
            if (swimTarget == null || getDistanceSq(swimTarget.x, swimTarget.y, swimTarget.z) < 1 || rand.nextInt(80) == 0) {
                Vec3d t = getPositionVector().addVector(rand.nextInt(11) - 5, rand.nextInt(5) - 2, rand.nextInt(11) - 5);
                if (world.getBlockState(new net.minecraft.util.math.BlockPos(t)).getMaterial().isLiquid()) swimTarget = t;
            }
            if (swimTarget != null) {
                Vec3d d = swimTarget.subtract(getPositionVector()).normalize().scale(0.03);
                motionX += d.x; motionY += d.y; motionZ += d.z;
                rotationYaw = renderYawOffset = (float) (MathHelper.atan2(motionZ, motionX) * 180 / Math.PI) - 90F;
            }
            motionX *= 0.9; motionY *= 0.9; motionZ *= 0.9;
        } else if (onGround && rand.nextInt(10) == 0) {
            motionY = 0.35; motionX = (rand.nextFloat() - 0.5) * 0.3; motionZ = (rand.nextFloat() - 0.5) * 0.3;
            playSound(ACSounds.get("sweetish_fish_flop"), 1F, 1F);
        }
    }

    @Override public void travel(float s, float v, float f) { move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ); if (!isInWater()) motionY -= 0.08; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override protected boolean canDespawn() { return !hasCustomName(); }

    @Override
    protected boolean processInteract(EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() == Items.WATER_BUCKET || s.getItem() == CandyItems.PURPLE_SODA_BUCKET) {
            Item bucket = Item.getByNameOrId("alexscaves:sweetish_fish_" + COLORS[getColor()] + "_bucket");
            if (bucket == null) return false;
            playSound(net.minecraft.init.SoundEvents.ITEM_BUCKET_FILL, 1F, 1F);
            s.shrink(1);
            ItemStack out = new ItemStack(bucket);
            if (s.isEmpty()) p.setHeldItem(hand, out); else if (!p.inventory.addItemStackToInventory(out)) p.dropItem(out, false);
            setDead();
            return true;
        }
        return super.processInteract(p, hand);
    }

    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("sweetish_fish_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("sweetish_fish_hurt"); }
    @Override protected void dropFewItems(boolean hit, int looting) { Item i = Item.getByNameOrId("alexscaves:sweetish_fish_" + COLORS[getColor()]); if (i != null) dropItem(i, 1); }
    @Override public void writeEntityToNBT(NBTTagCompound t) { super.writeEntityToNBT(t); t.setInteger("Color", getColor()); }
    @Override public void readEntityFromNBT(NBTTagCompound t) { super.readEntityFromNBT(t); setColor(t.getInteger("Color")); }
    static ACItems unused() { return null; }
}
