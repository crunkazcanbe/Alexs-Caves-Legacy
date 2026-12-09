package com.pride.alexscaves.client;

import com.pride.alexscaves.client.fx.LightningBolt;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.CommonProxy;
import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.client.particle.ACParticle;
import com.pride.alexscaves.client.render.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACItems;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public class ClientProxy extends CommonProxy {
    public static final KeyBinding SPECIAL = new KeyBinding("key.alexscaves.special_ability", Keyboard.KEY_R, "key.categories.alexscaves");

    @Override
    public void preInit() {
        ClientRegistry.registerKeyBinding(SPECIAL);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        RenderingRegistry.registerEntityRenderingHandler(TrilocarisEntity.class, rm -> new ACMobRenderer<TrilocarisEntity>(rm, new TrilocarisModel(), 0.3F, e -> "trilocaris"));
        RenderingRegistry.registerEntityRenderingHandler(GrottoceratopsEntity.class, rm -> new ACMobRenderer<GrottoceratopsEntity>(rm, new GrottoceratopsModel(), 1.1F, e -> "grottoceratops" + skin(e.getAltSkin()) + (e.isChild() ? "_baby" : "")));
        RenderingRegistry.registerEntityRenderingHandler(VallumraptorEntity.class, rm -> new ACMobRenderer<VallumraptorEntity>(rm, new VallumraptorModel(), 0.4F, e -> "vallumraptor" + skin(e.getAltSkin()) + (e.isElder() ? "_elder" : "")).size(e -> e.isElder() ? 1.1F : 1F).alpha(e -> e.getCamoAlpha(net.minecraft.client.Minecraft.getMinecraft().getRenderPartialTicks())));
        RenderingRegistry.registerEntityRenderingHandler(SubterranodonEntity.class, rm -> new ACMobRenderer<SubterranodonEntity>(rm, new SubterranodonModel(), 0.5F, e -> "subterranodon" + skin(e.getAltSkin())));
        RenderingRegistry.registerEntityRenderingHandler(TremorsaurusEntity.class, rm -> new ACMobRenderer<TremorsaurusEntity>(rm, new TremorsaurusModel(), 1.1F, e -> "tremorsaurus" + skin(e.getAltSkin())));
        RenderingRegistry.registerEntityRenderingHandler(RelicheirusEntity.class, rm -> new ACMobRenderer<RelicheirusEntity>(rm, new RelicheirusModel(), 1.0F, e -> "relicheirus" + skin(e.getAltSkin())));
        RenderingRegistry.registerEntityRenderingHandler(AtlatitanEntity.class, rm -> new ACMobRenderer<AtlatitanEntity>(rm, new AtlatitanModel(), 4.0F, e -> "atlatitan" + skin(e.getAltSkin())));
        RenderingRegistry.registerEntityRenderingHandler(LuxtructosaurusEntity.class, rm -> new ACMobRenderer<LuxtructosaurusEntity>(rm, new LuxtructosaurusModel(), 4.0F, e -> e.isEnraged() ? "luxtructosaurus_enraged" : "luxtructosaurus").glow(e -> e.getEnragedProgress(1F) > 0 ? "luxtructosaurus_enraged_glow" : null,
                (e, age) -> (MathHelper.sin(e.ticksExisted * 0.2F) * 0.15F + 0.85F) * e.getEnragedProgress(Minecraft.getMinecraft().getRenderPartialTicks())).noDeathFlip());
        RenderingRegistry.registerEntityRenderingHandler(TeletorEntity.class, rm -> new ACMobRenderer<TeletorEntity>(rm, new TeletorModel(), 0.5F, e -> "teletor").scale(0.9F).glow(e -> "teletor_glow", (e, age) -> (1F + MathHelper.sin(age * 0.3F)) * 0.1F + 0.8F));
        RenderingRegistry.registerEntityRenderingHandler(NotorEntity.class, rm -> new ACMobRenderer<NotorEntity>(rm, new NotorModel(), 0.25F, e -> "notor").glow(e -> "notor_glow").glow(e -> "notor_eyes"));
        RenderingRegistry.registerEntityRenderingHandler(BoundroidEntity.class, rm -> new ACMobRenderer<BoundroidEntity>(rm, new BoundroidModel(), 0.8F, e -> e.isScared() ? "boundroid_scared" : "boundroid"));
        RenderingRegistry.registerEntityRenderingHandler(BoundroidWinchEntity.class, MagneticExtrasRenderers.Winch::new);
        RenderingRegistry.registerEntityRenderingHandler(FerrouslimeEntity.class, MagneticExtrasRenderers.Ferrouslime::new);
        RenderingRegistry.registerEntityRenderingHandler(MagnetronEntity.class, MagneticExtrasRenderers.Magnetron::new);
        RenderingRegistry.registerEntityRenderingHandler(MagneticWeaponEntity.class, MagneticWeaponRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(ThrownSpearEntity.class, SpearRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(com.pride.alexscaves.entity.ExtinctionSpearEntity.class, rm -> new SpearRenderer(rm, true));
        RenderingRegistry.registerEntityRenderingHandler(com.pride.alexscaves.entity.DinosaurSpiritEntity.class, com.pride.alexscaves.client.render.DinosaurSpiritRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(FallingTreeEntity.class, FallingTreeRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(TephraEntity.class, TephraRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(PewenBoatEntity.class, ACBuildingRenderers.Boat::new);
        RenderingRegistry.registerEntityRenderingHandler(com.pride.alexscaves.entity.ThornwoodBoatEntity.class, rm -> new ACBuildingRenderers.Boat(rm, true));
        RenderingRegistry.registerEntityRenderingHandler(SeekingArrowEntity.class, rm -> new net.minecraft.client.renderer.entity.RenderArrow<SeekingArrowEntity>(rm) {
            @Override protected ResourceLocation getEntityTexture(SeekingArrowEntity e) { return ACMobRenderer.tex("seeking_arrow"); }
        });
        ACItems.RESISTOR_SHIELD.setTileEntityItemStackRenderer(new ResistorShieldRenderer());
        net.minecraftforge.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(com.pride.alexscaves.block.ACBuilding.SignTile.class, new ACBuildingRenderers.Sign());
        com.pride.alexscaves.biome.BiomeModulesClient.preInit();
        // /acfps: prints the current frame rate and particle count to chat (play-testing aid)
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new net.minecraft.command.CommandBase() {
            @Override public String getName() { return "acfps"; }
            @Override public String getUsage(net.minecraft.command.ICommandSender s) { return "/acfps"; }
            @Override public int getRequiredPermissionLevel() { return 0; }
            @Override public void execute(net.minecraft.server.MinecraftServer srv, net.minecraft.command.ICommandSender s, String[] a) {
                Minecraft mc = Minecraft.getMinecraft();
                s.sendMessage(new net.minecraft.util.text.TextComponentString("FPS " + Minecraft.getDebugFPS() + " | particles " + mc.effectRenderer.getStatistics() + " | entities " + mc.world.loadedEntityList.size()));
            }
        });
    }

    @Override
    public void init() {
        Minecraft.getMinecraft().getItemColors().registerItemColorHandler((s, tint) -> tint != 1 ? -1 : com.pride.alexscaves.item.CaveItems.tabletColor(s), ACItems.CAVE_TABLET, ACItems.CAVE_CODEX);
        // 1.12 biomes are the surface biome: give grass / ferns / water the cave biome's own colours (biome json grass_color, water_color)
        net.minecraft.client.renderer.color.BlockColors bc = Minecraft.getMinecraft().getBlockColors();
        bc.registerBlockColorHandler((st, w, pos, tint) -> {
            int c = caveColor(pos, 0);
            return c >= 0 ? c : w != null && pos != null ? net.minecraft.world.biome.BiomeColorHelper.getGrassColorAtPos(w, pos) : net.minecraft.world.ColorizerGrass.getGrassColor(0.5D, 1.0D);
        }, net.minecraft.init.Blocks.GRASS, net.minecraft.init.Blocks.TALLGRASS);
        bc.registerBlockColorHandler((st, w, pos, tint) -> {
            int c = caveColor(pos, 1);
            return c >= 0 ? c : w != null && pos != null ? net.minecraft.world.biome.BiomeColorHelper.getWaterColorAtPos(w, pos) : -1;
        }, net.minecraft.init.Blocks.WATER, net.minecraft.init.Blocks.FLOWING_WATER);
    }

    /** Original biome json colours: 0 = grass_color, 1 = water_color; -1 when not in a cave biome / no override. */
    static int caveColor(net.minecraft.util.math.BlockPos pos, int which) {
        net.minecraft.world.World w = Minecraft.getMinecraft().world;
        if (w == null || pos == null) return -1;
        com.pride.alexscaves.world.CaveBiome b = com.pride.alexscaves.world.CaveBiomeMap.get(w, pos);
        if (b == null) return -1;
        switch (b) {
            case PRIMORDIAL_CAVES: return which == 0 ? 11785728 : 370073;
            case CANDY_CAVITY: return which == 0 ? 16748219 : 16402936;
            case TOXIC_CAVES: return which == 0 ? -1 : 4944498;
            case ABYSSAL_CHASM: return which == 0 ? -1 : 5451;
            case FORLORN_HOLLOWS: return which == 0 ? -1 : 6122116;
            case MAGNETIC_CAVES: return which == 0 ? -1 : 6320065;
            default: return -1;
        }
    }

    @Override
    public String fpsInfo() {
        Minecraft mc = Minecraft.getMinecraft();
        return "FPS " + Minecraft.getDebugFPS() + " | particles " + mc.effectRenderer.getStatistics() + " | entities " + (mc.world == null ? 0 : mc.world.loadedEntityList.size());
    }

    static String skin(int alt) { return alt == 1 ? "_retro" : alt == 2 ? "_tectonic" : ""; }

    @Override
    public EntityPlayer clientPlayer() { return Minecraft.getMinecraft().player; }

    @Override
    public void particle(int type, double x, double y, double z, double a, double b, double c) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.effectRenderer == null) return;
        if (type >= 60 && type < 70) { com.pride.alexscaves.client.particle.DinoParticle.spawn(mc.world, type, x, y, z, a, b, c); return; }
        if (type == 0 || type == 1) { ACAmbientFx.flow(mc.world, type == 1, x, y, z, a, b, c); return; }
        if (type == 6 || type == 7) { LightningBolt.shield(new net.minecraft.util.math.Vec3d(x, y, z), new net.minecraft.util.math.Vec3d(a, b, c), type == 7).spawn(); return; }
        mc.effectRenderer.addEffect(new ACParticle(mc.world, type, x, y, z, a, b, c));
    }

    @SubscribeEvent
    public static void models(ModelRegistryEvent e) {
        for (Block b : ACBlocks.BLOCKS) {
            if (ACBlocks.NO_ITEM.contains(b)) continue;
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(b), 0, new ModelResourceLocation(b.getRegistryName(), "inventory"));
        }
        for (Item i : ACItems.ITEMS) ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
        ModelLoader.setCustomStateMapper(ACBlocks.ARCHAIC_VINE_PLANT, new StateMap.Builder().build());
        com.pride.alexscaves.copper.client.CopperClient.models();
        for (Block w : new Block[]{ACBlocks.LIMESTONE_WALL, ACBlocks.SMOOTH_LIMESTONE_WALL, ACBlocks.GALENA_WALL, ACBlocks.GALENA_BRICK_WALL})
            ModelLoader.setCustomStateMapper(w, new StateMap.Builder().ignore(net.minecraft.block.BlockWall.VARIANT).build());
        ModelLoader.setCustomStateMapper(ACBlocks.PEWEN_DOOR, new StateMap.Builder().ignore(net.minecraft.block.BlockDoor.POWERED).build());
        ModelLoader.setCustomStateMapper(ACBlocks.PEWEN_FENCE_GATE, new StateMap.Builder().ignore(net.minecraft.block.BlockFenceGate.POWERED).build());
        ModelLoader.setCustomStateMapper(ACBlocks.PEWEN_SIGN, new StateMap.Builder().ignore(net.minecraft.block.BlockStandingSign.ROTATION).build());
        ModelLoader.setCustomStateMapper(ACBlocks.PEWEN_WALL_SIGN, new StateMap.Builder().ignore(net.minecraft.block.BlockWallSign.FACING).build());
        ModelLoader.setCustomStateMapper(com.pride.alexscaves.biome.forlorn.ForlornBlocks.THORNWOOD_SIGN, new StateMap.Builder().ignore(net.minecraft.block.BlockStandingSign.ROTATION).build());
        ModelLoader.setCustomStateMapper(com.pride.alexscaves.biome.forlorn.ForlornBlocks.THORNWOOD_WALL_SIGN, new StateMap.Builder().ignore(net.minecraft.block.BlockWallSign.FACING).build());
    }

    @SubscribeEvent
    public static void stitch(TextureStitchEvent.Pre e) {
        String[] sprites = {"alexscaves:particle/galena_debris_0", "alexscaves:particle/galena_debris_1", "alexscaves:particle/galena_debris_2", "alexscaves:particle/galena_debris_3",
                "alexscaves:particle/stun_star", "alexscaves:particle/spark"};
        for (String s : sprites) ACParticle.SPRITES.put(s, e.getMap().registerSprite(new ResourceLocation(s)));
        com.pride.alexscaves.biome.BiomeModulesClient.stitch(e.getMap());
        com.pride.alexscaves.client.particle.SpriteFx.stitch(e.getMap());
        for (int i = 0; i < 4; i++) ACParticle.SPRITES.put("minecraft:particle/generic_" + i, ACParticle.SPRITES.get("alexscaves:particle/spark"));
    }
}
