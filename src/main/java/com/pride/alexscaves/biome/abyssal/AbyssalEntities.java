package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.registry.ACEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;

/** Abyssal Chasm entity registration (spawn egg colours from ACItemRegistry). */
public final class AbyssalEntities {
    private AbyssalEntities() {}

    public static void register(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.mob(e, "lanternfish", LanternfishEntity.class, 0x182538, 0xECA500, 64);
        ACEntities.mob(e, "sea_pig", SeaPigEntity.class, 0xFFA3B9, 0xF88672, 64);
        ACEntities.plain(e, "submarine", SubmarineEntity.class, 128, 1);
        ACEntities.mob(e, "hullbreaker", HullbreakerEntity.class, 0x182538, 0x76FFFD, 160);
        ACEntities.mob(e, "gossamer_worm", GossamerWormEntity.class, 0xC8F1FF, 0x96DEF6, 80);
        ACEntities.mob(e, "tripodfish", TripodfishEntity.class, 0x34529D, 0x81A1CF, 64);
        ACEntities.mob(e, "deep_one", DeepOneEntity.class, 0x0D2547, 0x0A843B, 80);
        ACEntities.plain(e, "ink_bomb", InkBombEntity.class, 64, 10);
        ACEntities.mob(e, "deep_one_knight", DeepOneKnightEntity.class, 0x472C3B, 0xD4CCC3, 80);
        ACEntities.mob(e, "deep_one_mage", DeepOneMageEntity.class, 0x96DEF6, 0xD1FF00, 80);
        ACEntities.plain(e, "water_bolt", WaterBoltEntity.class, 64, 2);
        ACEntities.mob(e, "mine_guardian", MineGuardianEntity.class, 0x404253, 0xE62008, 80);
        ACEntities.plain(e, "mine_guardian_anchor", MineGuardianAnchorEntity.class, 80, 20);
        ACEntities.plain(e, "depth_charge", DepthChargeEntity.class, 64, 5);
    }

    /** ACTagRegistry.SEAFLOOR_DENIZENS: walk on muck instead of sinking in. */
    public static boolean isSeafloorDenizen(Entity e) {
        return e instanceof SeaPigEntity || e instanceof TripodfishEntity || e instanceof DeepOneBaseEntity || e instanceof HullbreakerEntity;
    }

    /** Water bucket scoops a small fish (ModFishBucketItem). */
    public static boolean bucket(EntityLiving mob, EntityPlayer p, EnumHand hand, Item bucket) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() != Items.WATER_BUCKET || !mob.isEntityAlive()) return false;
        mob.playSound(SoundEvents.ITEM_BUCKET_FILL, 1F, 1F);
        s.shrink(1);
        ItemStack out = new ItemStack(bucket);
        if (mob.hasCustomName()) out.setStackDisplayName(mob.getCustomNameTag());
        if (s.isEmpty()) p.setHeldItem(hand, out);
        else if (!p.inventory.addItemStackToInventory(out)) p.dropItem(out, false);
        mob.setDead();
        return true;
    }
}
