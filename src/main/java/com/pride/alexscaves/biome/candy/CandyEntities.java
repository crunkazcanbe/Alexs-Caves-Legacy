package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.registry.ACEntities;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Candy Cavity mobs + projectiles. */
public final class CandyEntities {
    private CandyEntities() {}

    // sounds (for tools/convert_assets.py): "gingerbread_man_idle" "gingerbread_man_hurt" "gingerbread_man_death" "caniac_idle" "caniac_hurt" "caniac_death"
    // "gumbeeper_idle" "gumbeeper_hurt" "gumbeeper_death" "licowitch_idle" "licowitch_hurt" "licowitch_death" "gum_worm_idle" "gum_worm_hurt" "gum_worm_death"
    static void register(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.mob(e, "sweetish_fish", SweetishFishEntity.class, 0xE9132C, 0xFF364D, 64);
        ACEntities.mob(e, "caniac", CaniacEntity.class, 0xF9F0FF, 0xFF3F56, 80);
        ACEntities.mob(e, "gumbeeper", GumbeeperEntity.class, 0xFF2B44, 0xE7BAFF, 80);
        ACEntities.mob(e, "candicorn", CandicornEntity.class, 0xE86B00, 0xFFEF57, 96);
        ACEntities.mob(e, "gum_worm", GumWormEntity.class, 0x92FFD9, 0xFFA1DC, 128);
        ACEntities.mob(e, "caramel_cube", CaramelCubeEntity.class, 0xCC8015, 0xB86A0D, 64);
        ACEntities.mob(e, "gummy_bear", GummyBearEntity.class, 0xFF463F, 0xFDA09E, 80);
        ACEntities.mob(e, "licowitch", LicowitchEntity.class, 0x681182, 0xFF6CD7, 80);
        ACEntities.mob(e, "gingerbread_man", GingerbreadManEntity.class, 0xBB581D, 0xFFFFFF, 64);
        ACEntities.plain(e, "gum_worm_segment", GumWormSegmentEntity.class, 128, 1);
        ACEntities.plain(e, "candy_projectile", CandyProjectile.class, 64, 5);
        ACEntities.plain(e, "melted_caramel", MeltedCaramelEntity.class, 64, 20);
        ACEntities.plain(e, "sugar_staff_hex", SugarHexEntity.class, 64, 20);
        ACEntities.plain(e, "candy_cane_hook", CandyCaneHookEntity.class, 128, 1);
        // original per-kind ids (candy_projectile stays registered for old saves)
        ACEntities.plain(e, "gumball", CandyProjectile.Gumball.class, 64, 5);
        ACEntities.plain(e, "spinning_peppermint", CandyProjectile.SpinningPeppermint.class, 64, 5);
        ACEntities.plain(e, "thrown_ice_cream_scoop", CandyProjectile.IceCreamScoop.class, 64, 5);
        ACEntities.plain(e, "frostmint_spear", CandyProjectile.FrostmintSpear.class, 64, 5);
        ACEntities.plain(e, "soda_bottle_rocket", CandyProjectile.SodaBottleRocket.class, 64, 5);
        ACEntities.plain(e, "falling_frostmint", com.pride.alexscaves.misc.ACFallingBlock.Frostmint.class, 160, 20);
    }

    /** Drop spawn rows for mobs that aren't registered (keeps the spawner safe while porting). */
    static Object[][] filter(Object[][] rows) {
        List<Object[]> out = new ArrayList<>();
        for (Object[] r : rows) if (ForgeRegistries.ENTITIES.containsKey(new ResourceLocation("alexscaves", (String) r[0]))) out.add(r);
        return out.isEmpty() ? null : out.toArray(new Object[0][]);
    }
}
