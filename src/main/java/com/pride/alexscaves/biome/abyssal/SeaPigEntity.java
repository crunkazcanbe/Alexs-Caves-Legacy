package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.entity.Progress;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Sea pig: slow pink sea cucumber that trundles over the seafloor; it eats marine snow and muck and every
 * so often "digests" out muck, marine snow or a pearl (gameplay/sea_pig_digestion).
 */
public class SeaPigEntity extends EntityCreature {
    private final Progress squish = new Progress(5F);
    private int digest;

    public SeaPigEntity(World w) { super(w); setSize(0.5F, 0.65F); setPathPriority(PathNodeType.WATER, 0F); }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(8);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.12);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIWander(this, 1.0, 60));
        tasks.addTask(2, new EntityAIWatchClosest(this, EntityPlayer.class, 6F));
        tasks.addTask(3, new EntityAILookIdle(this));
    }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByWater() { return false; }
    @Override public boolean getCanSpawnHere() { return world.getBlockState(new BlockPos(this)).getMaterial() == Material.WATER; }
    @Override protected boolean canDespawn() { return !hasCustomName(); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        squish.tick(!isInWater());
        if (world.isRemote) return;
        if (isInWater()) {
            motionY -= 0.02; // heavy, walks on the seafloor
            if (ticksExisted % 20 == 0) {
                for (EntityItem it : world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(1))) {
                    if (it.getItem().getItem() == AbyssalItems.MARINE_SNOW) { it.getItem().shrink(1); digest += 600; playSound(ACSounds.get("sea_pig_eat"), 1F, 1F); break; }
                }
                if (world.getBlockState(new BlockPos(this).down()).getBlock() == AbyssalBlocks.MUCK && rand.nextInt(60) == 0) digest += 200;
            }
            if (digest > 0 && --digest == 0) {
                int r = rand.nextInt(18);
                ItemStack out = r == 0 ? new ItemStack(AbyssalItems.PEARL) : r < 3 ? new ItemStack(AbyssalBlocks.MUCK, 1 + rand.nextInt(2)) : new ItemStack(AbyssalItems.MARINE_SNOW, 1 + rand.nextInt(2));
                entityDropItem(out, 0.2F);
            }
        } else {
            setAir(getAir() - 1);
            if (getAir() <= -20) { setAir(0); attackEntityFrom(DamageSource.DROWN, 2F); }
        }
    }

    public float getSquishProgress(float pt) { return squish.get(pt); }

    @Override protected boolean processInteract(EntityPlayer p, EnumHand hand) { return AbyssalEntities.bucket(this, p, hand, AbyssalItems.SEA_PIG_BUCKET) || super.processInteract(p, hand); }
    @Override protected SoundEvent getAmbientSound() { return ACSounds.get("sea_pig_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ACSounds.get("sea_pig_hurt"); }
    @Override protected SoundEvent getDeathSound() { return ACSounds.get("sea_pig_death"); }
    @Override protected void dropFewItems(boolean hit, int looting) { dropItem(AbyssalItems.SEA_PIG, 1); }
}
