package com.pride.alexscaves.tech;

import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * QuarrySmasherEntity: a magnet frame with a boundroid head on a chain. Inactive it sits like an item on the ground;
 * a quarry with a magnetic-light rectangle wakes it: it floats over the highest minable block, slams the head down to
 * break it, pulls the drops up and spits them out at the quarry. 10 damage breaks it into neodymium ingots.
 * The head is not a separate part entity here (no PartEntity in 1.12): its position is simulated for the renderer.
 */
public class QuarrySmasherEntity extends Entity {
    private static final DataParameter<Boolean> INACTIVE = EntityDataManager.createKey(QuarrySmasherEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SLAMMING = EntityDataManager.createKey(QuarrySmasherEntity.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> PULLING = EntityDataManager.createKey(QuarrySmasherEntity.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> QUARRY = EntityDataManager.createKey(QuarrySmasherEntity.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<BlockPos> TARGET = EntityDataManager.createKey(QuarrySmasherEntity.class, DataSerializers.BLOCK_POS);
    private static final BlockPos NONE = new BlockPos(0, -1, 0);

    public AxisAlignedBB lastMiningArea;
    private float inactiveProgress = 10, prevInactiveProgress = 10, headGround, prevHeadGround;
    private int damageSustained, activityTime, breakCooldown;
    public int shakeTime;
    public Vec3d head = Vec3d.ZERO, prevHead = Vec3d.ZERO;
    private final List<EntityItem> pulled = new ArrayList<>();

    public QuarrySmasherEntity(World w) { super(w); setSize(0.9F, 1.2F); }

    @Override protected void entityInit() {
        dataManager.register(INACTIVE, true); dataManager.register(SLAMMING, false); dataManager.register(PULLING, 0);
        dataManager.register(QUARRY, NONE); dataManager.register(TARGET, NONE);
    }

    public boolean isInactive() { return dataManager.get(INACTIVE); }
    public void setInactive(boolean b) { dataManager.set(INACTIVE, b); }
    public boolean isSlamming() { return dataManager.get(SLAMMING); }
    public void setSlamming(boolean b) { dataManager.set(SLAMMING, b); }
    public int pulling() { return dataManager.get(PULLING); }
    public void setPulling(int i) { dataManager.set(PULLING, i); }
    public void setQuarryPos(@Nullable BlockPos p) { dataManager.set(QUARRY, p == null ? NONE : p); }
    @Nullable public BlockPos getQuarryPos() { BlockPos p = dataManager.get(QUARRY); return p.getY() < 0 ? null : p; }
    public void setTargetPos(@Nullable BlockPos p) { dataManager.set(TARGET, p == null ? NONE : p); }
    @Nullable public BlockPos getTargetPos() { BlockPos p = dataManager.get(TARGET); return p.getY() < 0 ? null : p; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        tickHead();
        prevInactiveProgress = inactiveProgress; prevHeadGround = headGround;
        if (isInactive() && inactiveProgress < 10F) inactiveProgress++;
        if (!isInactive() && inactiveProgress > 0F) inactiveProgress--;
        if (isSlamming() && headGround < 5F) headGround++;
        if (!isSlamming() && headGround > 0F) headGround--;
        if (damageSustained > 0 && ticksExisted % 500 == 0) damageSustained--;
        if (world.isRemote && !isInactive() && ticksExisted % 30 == 0) world.playSound(posX, posY, posZ, ACSounds.get("boundroid_chain_loop"), SoundCategory.BLOCKS, 0.4F, 1F, false);
        if (isInactive()) {
            if (!hasNoGravity()) motionY -= 0.2;
        } else {
            BlockPos quarry = getQuarryPos();
            if (activityTime-- < 0) {
                activityTime = 20;
                if (quarry == null || !(world.getBlockState(quarry).getBlock() instanceof TechBlocks.Quarry)) { setQuarryPos(null); setInactive(true); }
                else if (world.getTileEntity(quarry) instanceof TechTiles.QuarryTile) lastMiningArea = ((TechTiles.QuarryTile) world.getTileEntity(quarry)).miningBox;
            }
            BlockPos target = getTargetPos();
            if (!world.isRemote) {
                if (target == null) setTargetPos(findTarget());
                else {
                    Vec3d goal = new Vec3d(target.getX() + 0.5, (quarry == null ? target.getY() : quarry.getY()) + 4, target.getZ() + 0.5);
                    Vec3d dist = goal.subtract(getPositionVector());
                    if (Math.sqrt(dist.x * dist.x + dist.z * dist.z) < 0.5) {
                        if (breakCooldown <= 0) {
                            setSlamming(true);
                            if (head.distanceTo(new Vec3d(target.getX() + 0.5, target.getY(), target.getZ() + 0.5)) < 1.1) {
                                setSlamming(false);
                                world.playSound(null, target, ACSounds.get("boundroid_slam"), SoundCategory.BLOCKS, 1.5F, 1F);
                                world.destroyBlock(target, true);
                                setTargetPos(null);
                                breakCooldown = 35;
                                setPulling(20);
                            }
                        }
                    } else {
                        Vec3d n = dist.normalize();
                        motionX += n.x * 0.1; motionY += n.y * 0.1; motionZ += n.z * 0.1;
                    }
                }
            }
        }
        if (pulling() > 0) {
            int i = pulling() - 1;
            setPulling(i);
            BlockPos quarry = getQuarryPos();
            boolean any = false;
            for (EntityItem it : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(head.x - 2, head.y - 4, head.z - 2, head.x + 2, head.y + 4, head.z + 2))) {
                if (!pulled.contains(it)) pulled.add(it);
                any = true;
            }
            for (EntityItem it : pulled) {
                if (i == 0) {
                    if (quarry != null && world.getBlockState(quarry).getBlock() instanceof TechBlocks.Quarry) {
                        EnumFacing f = world.getBlockState(quarry).getValue(TechBlocks.Quarry.FACING);
                        it.setPosition(quarry.getX() + 0.5, quarry.getY() + 1, quarry.getZ() + 0.5);
                        it.setDefaultPickupDelay();
                        it.motionX = f.getFrontOffsetX() * 0.1; it.motionY = 0.4; it.motionZ = f.getFrontOffsetZ() * 0.1;
                    }
                } else {
                    it.setPosition(head.x, head.y - 0.5, head.z);
                    it.motionX = it.motionY = it.motionZ = 0;
                }
            }
            if (any && quarry != null && world.getTileEntity(quarry) instanceof TechTiles.QuarryTile) {
                ((TechTiles.QuarryTile) world.getTileEntity(quarry)).spinFor = 13;
                world.playSound(null, quarry, ACSounds.get("quarry_crush"), SoundCategory.BLOCKS, 1F, 0.9F + rand.nextFloat() * 0.2F);
            }
            if (i == 0) pulled.clear();
        }
        if (breakCooldown > 0) breakCooldown--;
        if (shakeTime > 0) shakeTime--;
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.7; motionY *= 0.7; motionZ *= 0.7;
    }

    private void tickHead() {
        Vec3d target;
        float fall = 0.05F;
        if (isInactive()) { target = getPositionVector().addVector(0.75, 0, -0.75); fall = 0.5F; }
        else if (isSlamming() && getTargetPos() != null) { BlockPos t = getTargetPos(); target = new Vec3d(t.getX() + 0.5, t.getY() + 1, t.getZ() + 0.5); fall = headGround / 5F * 0.3F; }
        else { target = getPositionVector().addVector(0, -1 + Math.sin(ticksExisted * 0.1) * 0.5, 0); if (pulling() > 5) fall = 0F; }
        prevHead = head;
        if (ticksExisted > 1) head = head.add(target.subtract(head).scale(fall));
        else { head = getPositionVector(); prevHead = head; }
    }

    @Nullable private BlockPos findTarget() {
        BlockPos quarry = getQuarryPos();
        if (quarry != null && world.getTileEntity(quarry) instanceof TechTiles.QuarryTile && ((TechTiles.QuarryTile) world.getTileEntity(quarry)).hasArea)
            return ((TechTiles.QuarryTile) world.getTileEntity(quarry)).findMinable(quarry.getY() + 3);
        return null;
    }

    public float chainLength(float pt) {
        Vec3d h = prevHead.add(head.subtract(prevHead).scale(pt));
        Vec3d me = new Vec3d(prevPosX + (posX - prevPosX) * pt, prevPosY + (posY - prevPosY) * pt, prevPosZ + (posZ - prevPosZ) * pt);
        return (float) h.distanceTo(me);
    }
    public float getChainLength(float pt) { return chainLength(pt); }
    public float getInactiveProgress(float pt) { return (prevInactiveProgress + (inactiveProgress - prevInactiveProgress) * pt) * 0.1F; }
    public boolean isBeingActivated() { return inactiveProgress <= prevInactiveProgress; }
    public float getHeadGroundProgress(float pt) { return (prevHeadGround + (headGround - prevHeadGround) * pt) * 0.2F; }

    @Override public void handleStatusUpdate(byte b) { if (b == 48) shakeTime = 10; else super.handleStatusUpdate(b); }
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public boolean canBePushed() { return false; }
    @Override public ItemStack getPickedResult(RayTraceResult t) { return new ItemStack(TechItems.QUARRY_SMASHER); }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (isEntityInvulnerable(src) || world.isRemote) return false;
        damageSustained += amount;
        world.setEntityState(this, (byte) 48);
        if (damageSustained >= 10) {
            playSound(SoundEvents.ENTITY_ITEM_BREAK, 1F, 1F);
            entityDropItem(new ItemStack(ACItems.AZURE_NEODYMIUM_INGOT), 0F);
            entityDropItem(new ItemStack(ACItems.SCARLET_NEODYMIUM_INGOT), 0F);
            setDead();
        }
        return true;
    }

    @Override protected void readEntityFromNBT(NBTTagCompound t) {}
    @Override protected void writeEntityToNBT(NBTTagCompound t) {}
    @Override public boolean isInRangeToRenderDist(double d) { return d < 128 * 128; }
}
