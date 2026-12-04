package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/** Common hooks for this biome (called from BiomeModules). */
public final class AbyssalChasm {
    private AbyssalChasm() {}

    /** Touch the block holder classes so their static reg(...) calls run before the registry loop. */
    public static void blocks() { AbyssalBlocks.load(); }
    public static void items() { AbyssalItems.load(); }
    public static void entities(RegistryEvent.Register<EntityEntry> e) { AbyssalEntities.register(e); }

    public static void init() {
        GameRegistry.registerTileEntity(AltarTile.class, new net.minecraft.util.ResourceLocation(AlexsCaves.MODID, "abyssal_altar"));
        GameRegistry.addSmelting(AbyssalItems.LANTERNFISH, new ItemStack(AbyssalItems.COOKED_LANTERNFISH), 0.35F);
        GameRegistry.addSmelting(AbyssalItems.TRIPODFISH, new ItemStack(AbyssalItems.COOKED_TRIPODFISH), 0.35F);
        GameRegistry.addSmelting(AbyssalBlocks.MUSSEL, new ItemStack(AbyssalItems.COOKED_MUSSEL), 0.35F);
        net.minecraftforge.common.brewing.BrewingRecipeRegistry.addRecipe(
                net.minecraft.potion.PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), net.minecraft.init.PotionTypes.AWKWARD),
                new ItemStack(AbyssalItems.LANTERNFISH),
                net.minecraft.potion.PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), net.minecraft.init.PotionTypes.NIGHT_VISION));
    }

    /** Cave carving / rock swap for one column inside this biome (like ACCaveGen.primordialColumn). */
    public static void column(World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        AbyssalGen.column(primer, x, z, wx, wz, top, s, rand);
    }

    public static void decorate(World w, Random r, int bx, int bz) { AbyssalGen.decorate(w, r, bx, bz); }

    private static final Object[][] WATER = {
            {"lanternfish", 100, 4, 8}, {"sea_pig", 50, 3, 4}, {"tripodfish", 40, 1, 2}, {"gossamer_worm", 20, 1, 1}, {"hullbreaker", 4, 1, 1},
            {"deep_one", 8, 1, 1}, {"deep_one_knight", 4, 1, 1}, {"deep_one_mage", 2, 1, 1}, {"mine_guardian", 6, 1, 1}};

    public static Object[][] spawns(boolean water) { return water ? WATER : null; }
}
