package com.pride.alexscaves.registry;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACPotions {
    /** Stunned (primitive club, tremorsaurus roar): can't move or act; dizzy stars over the head. */
    public static final Potion STUNNED = new Potion(true, 0xFFF2A5) {
        @Override public boolean isReady(int duration, int amplifier) { return true; }
        @Override public void performEffect(EntityLivingBase e, int amp) {
            e.motionX *= 0.1; e.motionZ *= 0.1;
            if (e.motionY > 0) e.motionY = 0;
            if (e instanceof net.minecraft.entity.EntityLiving) ((net.minecraft.entity.EntityLiving) e).getNavigator().clearPath();
        }
    }.setPotionName("effect.alexscaves.stunned").registerPotionAttributeModifier(SharedMonsterAttributes.MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -1.0D, 2)
            .setRegistryName(new ResourceLocation(AlexsCaves.MODID, "stunned"));

    private ACPotions() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Potion> e) { e.getRegistry().register(STUNNED); }
}
