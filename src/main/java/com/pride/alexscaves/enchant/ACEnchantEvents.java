package com.pride.alexscaves.enchant;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.entity.SeekingArrowEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Enchantment effects that upstream runs from CommonEvents: Bonking (club) and Arrow Inducting (resistor shield). */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACEnchantEvents {
    private ACEnchantEvents() {}

    /** Bonking: 33% chance a club kill drops the mob's head, like a charged-creeper kill (zombie / skeleton / wither skeleton / creeper). */
    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        EntityLivingBase dead = e.getEntityLiving();
        if (dead.world.isRemote || !(e.getSource().getImmediateSource() instanceof EntityLivingBase)) return;
        ItemStack club = ((EntityLivingBase) e.getSource().getImmediateSource()).getHeldItem(EnumHand.MAIN_HAND);
        if (!"alexscaves:primitive_club".equals(String.valueOf(club.getItem().getRegistryName())) || !ACEnchants.has(club, "bonking") || dead.world.rand.nextFloat() >= 0.33F) return;
        int skull = dead instanceof EntityWitherSkeleton ? 1 : dead instanceof EntitySkeleton ? 0 : dead instanceof EntityZombie ? 2 : dead instanceof EntityCreeper ? 4 : -1;
        if (skull >= 0) dead.entityDropItem(new ItemStack(Items.SKULL, 1, skull), 0F);
    }

    /** Arrow Inducting: arrows blocked by the resistor shield turn into seeking arrows flying back. */
    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        EntityLivingBase l = e.getEntityLiving();
        if (l.world.isRemote || !(e.getSource().getImmediateSource() instanceof EntityArrow) || e.getSource().getImmediateSource() instanceof SeekingArrowEntity) return;
        if (!l.isActiveItemStackBlocking() || !"alexscaves:resistor_shield".equals(String.valueOf(l.getActiveItemStack().getItem().getRegistryName()))) return;
        if (!ACEnchants.has(l.getActiveItemStack(), "arrow_inducting")) return;
        EntityArrow arrow = (EntityArrow) e.getSource().getImmediateSource();
        SeekingArrowEntity s = new SeekingArrowEntity(l.world, l);
        s.setPosition(arrow.posX, arrow.posY, arrow.posZ);
        s.motionX = -arrow.motionX * 0.4; s.motionY = -arrow.motionY * 0.4; s.motionZ = -arrow.motionZ * 0.4;
        s.rotationYaw = arrow.rotationYaw + 180F;
        s.pickupStatus = EntityArrow.PickupStatus.DISALLOWED;
        l.world.spawnEntity(s);
        arrow.setDead();
    }
}
