package com.pride.alexscaves.registry;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.entity.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACEntities {
    private static int id;

    private ACEntities() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<EntityEntry> e) {
        // Primordial Caves (spawn egg colours from the original)
        mob(e, "trilocaris", TrilocarisEntity.class, 0x713E0D, 0x8B2010, 64);
        mob(e, "subterranodon", SubterranodonEntity.class, 0x00B1B2, 0xFFF11C, 96);
        mob(e, "vallumraptor", VallumraptorEntity.class, 0x22389A, 0xEEE5AB, 80);
        mob(e, "grottoceratops", GrottoceratopsEntity.class, 0xAC3B03, 0xD39B4E, 96);
        mob(e, "tremorsaurus", TremorsaurusEntity.class, 0x53780E, 0xDFA211, 112);
        mob(e, "relicheirus", RelicheirusEntity.class, 0x6AE4F9, 0x5B2152, 112);
        mob(e, "atlatitan", AtlatitanEntity.class, 0xB67000, 0xBFBAA4, 160);
        mob(e, "luxtructosaurus", LuxtructosaurusEntity.class, 0x1F0E15, 0xB30C03, 160);
        // Magnetic Caves
        mob(e, "teletor", TeletorEntity.class, 0x433B4A, 0x0060EF, 80);
        mob(e, "magnetron", MagnetronEntity.class, 0xFF002A, 0x203070, 80);
        mob(e, "boundroid", BoundroidEntity.class, 0xBB1919, 0xFFFFFF, 80);
        plain(e, "boundroid_winch", BoundroidWinchEntity.class, 80, 3);
        mob(e, "ferrouslime", FerrouslimeEntity.class, 0x26272D, 0x53556C, 64);
        mob(e, "notor", NotorEntity.class, 0x5F5369, 0xC6C6C6, 64);
        // misc
        plain(e, "magnetic_weapon", MagneticWeaponEntity.class, 64, 1);
        plain(e, "limestone_spear", ThrownSpearEntity.class, 64, 20);
        plain(e, "falling_tree", FallingTreeEntity.class, 128, 1);
        plain(e, "tephra", TephraEntity.class, 160, 1);
        plain(e, "pewen_boat", PewenBoatEntity.class, 80, 3);
        plain(e, "thornwood_boat", com.pride.alexscaves.entity.ThornwoodBoatEntity.class, 80, 3);
        plain(e, "seeking_arrow", SeekingArrowEntity.class, 64, 20);
        plain(e, "extinction_spear", com.pride.alexscaves.entity.ExtinctionSpearEntity.class, 64, 20);
        plain(e, "dinosaur_spirit", com.pride.alexscaves.entity.DinosaurSpiritEntity.class, 64, 2);
        com.pride.alexscaves.biome.BiomeModules.entities(e);
    }

    public static void mob(RegistryEvent.Register<EntityEntry> e, String name, Class<? extends Entity> c, int c1, int c2, int range) {
        ResourceLocation rl = new ResourceLocation(AlexsCaves.MODID, name);
        e.getRegistry().register(EntityEntryBuilder.create().entity(c).id(rl, id++).name(AlexsCaves.MODID + "." + name).tracker(range, 3, true).egg(c1, c2).build());
    }

    public static void plain(RegistryEvent.Register<EntityEntry> e, String name, Class<? extends Entity> c, int range, int freq) {
        ResourceLocation rl = new ResourceLocation(AlexsCaves.MODID, name);
        e.getRegistry().register(EntityEntryBuilder.create().entity(c).id(rl, id++).name(AlexsCaves.MODID + "." + name).tracker(range, freq, true).build());
    }
}
