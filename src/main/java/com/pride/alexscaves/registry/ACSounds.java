package com.pride.alexscaves.registry;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** Sound events copied from the original sounds.json (same names). */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACSounds {
    private static final Map<String, SoundEvent> ALL = new LinkedHashMap<>();

    public static SoundEvent get(String name) {
        return ALL.computeIfAbsent(name, n -> {
            ResourceLocation rl = new ResourceLocation(AlexsCaves.MODID, n);
            return new SoundEvent(rl).setRegistryName(rl);
        });
    }

    static {
        for (String s : ACSoundList.NAMES) get(s);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> e) {
        for (SoundEvent s : ALL.values()) e.getRegistry().register(s);
    }
}
