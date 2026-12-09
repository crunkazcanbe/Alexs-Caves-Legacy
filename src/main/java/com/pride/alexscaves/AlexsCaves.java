package com.pride.alexscaves;

import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.world.ACCommand;
import com.pride.alexscaves.world.ACWorldEvents;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Alex's Caves Legacy: an unofficial Forge 1.12.2 / Cleanroom port of Alex's Caves by AlexModGuy (Alexthe668),
 * art by Noonyeyz, LGPL-3.0. Made with AI (Claude Opus 5.5), directed by Josie.
 */
@Mod(modid = AlexsCaves.MODID, name = "Alex's Caves Legacy", version = "@VERSION@", acceptedMinecraftVersions = "[1.12.2]")
public class AlexsCaves {
    public static final String MODID = "alexscaves";
    public static final Logger LOGGER = LogManager.getLogger("AlexsCavesLegacy");

    @SidedProxy(clientSide = "com.pride.alexscaves.client.ClientProxy", serverSide = "com.pride.alexscaves.CommonProxy")
    public static CommonProxy PROXY;

    @Mod.Instance(MODID)
    public static AlexsCaves INSTANCE;

    /** Items/blocks point here (search tab); the six real tabs list the original layout, see ACTabs. */
    public static final CreativeTabs TAB = ACTabs.main();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        ACNetwork.init();
        MinecraftForge.EVENT_BUS.register(new ACWorldEvents());
        MinecraftForge.TERRAIN_GEN_BUS.register(new ACWorldEvents.Terrain());
        PROXY.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        PROXY.init();
        com.pride.alexscaves.biome.BiomeModules.init();
        com.pride.alexscaves.potion.ACEffects.brewing();
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(com.pride.alexscaves.registry.ACItems.DINOSAUR_CHOP, new ItemStack(com.pride.alexscaves.registry.ACItems.COOKED_DINOSAUR_CHOP), 0.35F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(com.pride.alexscaves.registry.ACItems.TRILOCARIS_TAIL, new ItemStack(com.pride.alexscaves.registry.ACItems.COOKED_TRILOCARIS_TAIL), 0.35F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(com.pride.alexscaves.registry.ACBlocks.GALENA_IRON_ORE, new ItemStack(net.minecraft.init.Items.IRON_INGOT), 0.7F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(com.pride.alexscaves.registry.ACBlocks.LIMESTONE, new ItemStack(com.pride.alexscaves.registry.ACBlocks.SMOOTH_LIMESTONE), 0.1F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(com.pride.alexscaves.registry.ACBlocks.PEWEN_LOG, new ItemStack(net.minecraft.init.Items.COAL, 1, 1), 0.15F);
    }

    @Mod.EventHandler
    public void postInit(net.minecraftforge.fml.common.event.FMLPostInitializationEvent e) {
        com.pride.alexscaves.copper.ACCopper.postInit();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new ACCommand());
    }
}
