package com.pride.alexscaves.biome.toxic.entity;

import com.pride.alexscaves.biome.toxic.ToxicBlocks;
import com.pride.alexscaves.biome.toxic.ToxicCaves;
import com.pride.alexscaves.biome.toxic.ToxicConfig;
import com.pride.alexscaves.world.ACMath;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * NuclearExplosionEntity: carves a noisy crater one 16^3 section at a time (outermost first, a few per tick, no lag spike),
 * sets fires, flings and kills, irradiates survivors. The client sees the mushroom cloud, flash, shockwave and shake
 * (ToxicClient / NukeFx) when this entity appears.
 */
public class NuclearExplosionEntity extends Entity {
    private static final DataParameter<Float> SIZE = EntityDataManager.createKey(NuclearExplosionEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> NO_GRIEFING = EntityDataManager.createKey(NuclearExplosionEntity.class, DataSerializers.BOOLEAN);
    private final List<BlockPos> destroyingChunks = new ArrayList<>();
    private boolean queued, clientFx;

    public NuclearExplosionEntity(World w) { super(w); setSize(0.1F, 0.1F); noClip = true; }

    @Override protected void entityInit() { dataManager.register(SIZE, 1F); dataManager.register(NO_GRIEFING, false); }
    public float getSize() { return dataManager.get(SIZE); }
    public void setSize(float f) { dataManager.set(SIZE, f); }
    public boolean isNoGriefing() { return dataManager.get(NO_GRIEFING); }
    public void setNoGriefing(boolean b) { dataManager.set(NO_GRIEFING, b); }
    private int chunksAffected() { return (int) Math.ceil(getSize()); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        int radius = chunksAffected() * 15;
        if (world.isRemote) {
            if (!clientFx) {
                clientFx = true;
                int y = (int) Math.ceil(posY);
                while (y > 1 && y > posY - radius / 2F && destroyable(world.getBlockState(new BlockPos(posX, y, posZ)))) y--;
                NukeEvents.START.accept(new double[]{posX, y + 2, posZ, getSize()});
            }
            return;
        }
        if (ticksExisted > 40 && queued && destroyingChunks.isEmpty()) { setDead(); return; }
        if (!isNoGriefing() && ToxicConfig.nukeMaxBlockExplosionResistance > 0) {
            if (!queued) {
                queued = true;
                BlockPos c = getPosition();
                int n = chunksAffected();
                for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) for (int k = -n; k <= n; k++) destroyingChunks.add(c.add(i * 16, j * 16, k * 16));
                // pop from the end: closest last like the original Stack sorted far -> near... original pops the farthest first
                destroyingChunks.sort((a, b) -> Double.compare(manhattan(a), manhattan(b)));
            } else {
                for (int i = 0; i < ToxicConfig.nukeChunksPerTick && !destroyingChunks.isEmpty(); i++) removeChunk(destroyingChunks.remove(destroyingChunks.size() - 1), radius);
            }
        } else queued = true;
        AxisAlignedBB kill = getEntityBoundingBox().grow(radius + radius * 0.5F, radius * 0.6, radius + radius * 0.5F);
        float fling = getSize() * 0.33F;
        float maxDist = radius + radius * 0.5F + 1;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, kill)) {
            float dist = e.getDistance(this);
            float damage = damage(dist, maxDist);
            Vec3d v = new Vec3d(e.posX - posX, e.posY - posY + 0.3, e.posZ - posZ).normalize();
            float f = e instanceof EntityPlayer ? 0.5F * fling : fling;
            if (damage > 0) {
                if (e instanceof RaycatEntity || e instanceof TremorzillaEntity) { damage = 0; f = 0; }
                else if (ToxicCaves.resistsRadiation(e)) { damage *= 0.25F; f *= 0.1F; }
                if (damage > 0) e.attackEntityFrom(ToxicCaves.NUKE_DAMAGE, damage);
            }
            double s = damage * 0.1F * f;
            if (s > 0) { e.motionX = v.x * s; e.motionY = v.y * s; e.motionZ = v.z * s; e.velocityChanged = true; }
            e.addPotionEffect(new PotionEffect(ToxicCaves.IRRADIATED, 48000, getSize() <= 1.5F ? 1 : 2, false, false));
        }
    }

    private double manhattan(BlockPos p) { return Math.abs(p.getX() - posX) + Math.abs(p.getY() - posY) + Math.abs(p.getZ() - posZ); }

    private float damage(float dist, float max) {
        float revert = (max - dist) / max;
        float base = getSize() <= 1.5F ? 100 : 100 + (getSize() - 1.5F) * 400;
        return revert * base;
    }

    private void removeChunk(BlockPos corner, int radius) {
        BlockPos center = getPosition();
        BlockPos.MutableBlockPos carve = new BlockPos.MutableBlockPos();
        float dropChance = 0.025F / Math.min(1, getSize());
        IBlockState air = Blocks.AIR.getDefaultState();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            boolean lastCarved = false;
            for (int y = 15; y >= -1; y--) {
                int wy = corner.getY() + y;
                if (wy < 1 || wy > 255) { lastCarved = false; continue; }
                carve.setPos(corner.getX() + x, wy, corner.getZ() + z);
                if (!world.isBlockLoaded(carve)) break;
                IBlockState st = world.getBlockState(carve);
                if (lastCarved && rand.nextFloat() < 0.15F && st.getMaterial() != Material.AIR && st.getMaterial().isSolid()) {
                    if (world.isAirBlock(carve.up())) world.setBlockState(carve.up(), Blocks.FIRE.getDefaultState(), 2);
                }
                lastCarved = false;
                if (y < 0) break;
                float widthNoise = (ACMath.sampleNoise3D(carve.getX(), carve.getY(), carve.getZ(), radius) - 0.5F) * 0.45F + 0.55F;
                double yDist = ACMath.smin(0.6F - Math.abs(center.getY() - carve.getY()) / (float) radius, 0.6F, 0.2F);
                double dx = carve.getX() - center.getX(), dz = carve.getZ() - center.getZ();
                double target = yDist * (radius + widthNoise * radius) * radius;
                if (dx * dx + dz * dz > target) continue;
                if (st.getMaterial() == Material.AIR || !destroyable(st)) continue;
                lastCarved = true;
                Block b = st.getBlock();
                if (b == ToxicBlocks.TREMORZILLA_EGG) {
                    world.setBlockState(carve, air, 2);
                    com.pride.alexscaves.entity.ACEntityUtil.spawnBaby(world, "tremorzilla", carve.toImmutable());
                } else if (ToxicConfig.nukesSpawnItemDrops && rand.nextFloat() < dropChance && !st.getMaterial().isLiquid()) {
                    world.destroyBlock(carve.toImmutable(), true);
                } else {
                    world.setBlockState(carve, air, 2);
                }
            }
        }
    }

    private boolean destroyable(IBlockState s) {
        Block b = s.getBlock();
        if (b == Blocks.BEDROCK || b == Blocks.BARRIER || b == Blocks.END_PORTAL_FRAME || b == Blocks.COMMAND_BLOCK) return false;
        return b == ToxicBlocks.TREMORZILLA_EGG || b.getExplosionResistance(this) < ToxicConfig.nukeMaxBlockExplosionResistance;
    }

    @Override public boolean isImmuneToExplosions() { return true; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) { setSize(t.hasKey("Size") ? t.getFloat("Size") : 1F); queued = false; }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { t.setFloat("Size", getSize()); }
}
