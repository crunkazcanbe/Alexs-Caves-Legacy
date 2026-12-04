package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.client.ClientProxy;
import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderArrow;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Random;

/**
 * Client side of the Forlorn Hollows: renderers, particle sprites, ambient dust, the watcher possession camera
 * (watcher_perspective post shader: blurred red vignette), beholder viewing and the cloak-of-darkness key.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "alexscaves", value = net.minecraftforge.fml.relauncher.Side.CLIENT)
public final class ForlornClient {
    private ForlornClient() {}

    private static final ResourceLocation WATCHER_SHADER = new ResourceLocation("alexscaves", "shaders/post/watcher_perspective.json");
    private static final Random RAND = new Random();
    private static DarknessArmorModel armorModel;
    private static int beholderEyeId = -1;
    private static boolean shaderOn, jumpWasDown, specialWasDown;
    private static float tremor;

    public static void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(GloomothEntity.class, rm -> new ForlornRenderers.Simple<GloomothEntity>(rm, new GloomothModel(), 0.35F, "gloomoth").glowAlpha("gloomoth_eyespots", 0.33F));
        RenderingRegistry.registerEntityRenderingHandler(VesperEntity.class, rm -> new ForlornRenderers.Simple<VesperEntity>(rm, new VesperModel(), 0.35F, "vesper"));
        RenderingRegistry.registerEntityRenderingHandler(CorrodentEntity.class, rm -> new ForlornRenderers.Simple<CorrodentEntity>(rm, new CorrodentModel(), 0.5F, "corrodent").glowAlpha("corrodent_eyes", 1F));
        RenderingRegistry.registerEntityRenderingHandler(UnderzealotEntity.class, ForlornRenderers.Underzealot::new);
        RenderingRegistry.registerEntityRenderingHandler(WatcherEntity.class, ForlornRenderers.Watcher::new);
        RenderingRegistry.registerEntityRenderingHandler(ForsakenEntity.class, ForlornRenderers.Forsaken::new);
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.DarkArrow.class, ForlornRenderers.DarkArrow::new);
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.DesolateDagger.class, ForlornRenderers.Dagger::new);
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.Guano.class, rm -> new RenderSnowball<>(rm, ForlornItems.GUANO, Minecraft.getMinecraft().getRenderItem()));
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.BurrowingArrow.class, rm -> new RenderArrow<ForlornProjectiles.BurrowingArrow>(rm) {
            @Override protected ResourceLocation getEntityTexture(ForlornProjectiles.BurrowingArrow e) { return ForlornRenderers.tex("burrowing_arrow"); }
        });
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.DarkCloud.class, ForlornRenderers.Nothing::new);
        RenderingRegistry.registerEntityRenderingHandler(ForlornProjectiles.BeholderEye.class, ForlornRenderers.Nothing::new);
        ClientRegistry.bindTileEntitySpecialRenderer(BeholderTile.class, new ForlornRenderers.Beholder());
    }

    @SubscribeEvent
    public static void models(net.minecraftforge.client.event.ModelRegistryEvent e) {
        net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(ForlornBlocks.THORNWOOD_FENCE_GATE, new net.minecraft.client.renderer.block.statemap.StateMap.Builder().ignore(net.minecraft.block.BlockFenceGate.POWERED).build());
        net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(ForlornBlocks.THORNWOOD_DOOR, new net.minecraft.client.renderer.block.statemap.StateMap.Builder().ignore(net.minecraft.block.BlockDoor.POWERED).build());
        net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(ForlornBlocks.THORNWOOD_TRAPDOOR, new net.minecraft.client.renderer.block.statemap.StateMap.Builder().build());
        net.minecraft.item.Item.getItemFromBlock(ForlornBlocks.BEHOLDER).setTileEntityItemStackRenderer(new net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer() {
            private final BeholderTile dummy = new BeholderTile();
            @Override public void renderByItem(net.minecraft.item.ItemStack stack) {
                net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.instance.render(dummy, 0, 0, 0, Minecraft.getMinecraft().getRenderPartialTicks());
            }
        });
    }

    public static void stitch(TextureMap map) { ForlornFx.stitch(map); }

    /** Every client tick inside the biome: dark dust drifting in the canyon air. */
    public static void tick(Minecraft mc, EntityPlayerSP p) {
        for (int i = 0; i < 2; i++) ForlornParticles.dust(mc.world, p.posX + RAND.nextGaussian() * 10, p.posY + RAND.nextGaussian() * 5, p.posZ + RAND.nextGaussian() * 10);
    }

    static ModelBiped darknessArmorModel(EntityLivingBase e, EntityEquipmentSlot slot, ModelBiped def) {
        if (armorModel == null) armorModel = new DarknessArmorModel();
        armorModel.bipedHead.showModel = slot == EntityEquipmentSlot.HEAD;
        armorModel.bipedBody.showModel = slot == EntityEquipmentSlot.CHEST;
        armorModel.setModelAttributes(def);
        return armorModel;
    }

    /** Server told us to look through a beholder. */
    static void beholderView(int eyeId) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            beholderEyeId = eyeId;
            Entity e = Minecraft.getMinecraft().world.getEntityByID(eyeId);
            if (e != null) Minecraft.getMinecraft().setRenderViewEntity(e);
        });
    }

    private static WatcherEntity possessor(Minecraft mc) {
        for (WatcherEntity w : mc.world.getEntitiesWithinAABB(WatcherEntity.class, mc.player.getEntityBoundingBox().grow(160))) if (w.getPossessedEntity() == mc.player) return w;
        return null;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) { beholderEyeId = -1; return; }
        Entity view = mc.getRenderViewEntity();
        WatcherEntity w = possessor(mc);
        boolean jump = mc.gameSettings.keyBindJump.isKeyDown();
        if (w != null) {
            if (view != w) mc.setRenderViewEntity(w);
            if (jump && !jumpWasDown) ForlornNetwork.sendKey(0, w.getEntityId());
            tremor = 1F - w.getPossessionStrength();
        } else if (view instanceof WatcherEntity) { mc.setRenderViewEntity(mc.player); tremor = 0; }
        // beholder view: sneak leaves; ends when the eye entity is gone
        if (beholderEyeId >= 0) {
            Entity eye = mc.world.getEntityByID(beholderEyeId);
            if (eye == null || !eye.isEntityAlive() || mc.gameSettings.keyBindSneak.isKeyDown()) {
                if (eye != null) { ForlornNetwork.sendKey(1, beholderEyeId); mc.world.playSound(eye.posX, eye.posY, eye.posZ, ACSounds.get("beholder_exit"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F, false); }
                beholderEyeId = -1;
                if (mc.getRenderViewEntity() instanceof ForlornProjectiles.BeholderEye) mc.setRenderViewEntity(mc.player);
            } else {
                // turn the eye with the player's mouse
                eye.prevRotationYaw = eye.rotationYaw; eye.prevRotationPitch = eye.rotationPitch;
                eye.rotationYaw = mc.player.rotationYaw; eye.rotationPitch = mc.player.rotationPitch;
                if (mc.getRenderViewEntity() != eye) mc.setRenderViewEntity(eye);
            }
        }
        jumpWasDown = jump;
        // cloak of darkness ability key
        boolean sp = ClientProxy.SPECIAL.isKeyDown();
        if (sp && !specialWasDown && mc.player.getRidingEntity() == null && mc.player.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == ForlornItems.CLOAK_OF_DARKNESS) ForlornNetwork.sendKey(2, 0);
        specialWasDown = sp;
        // watcher_perspective post effect while possessed / looking through a beholder / darkness incarnate
        boolean want = mc.getRenderViewEntity() instanceof WatcherEntity || mc.getRenderViewEntity() instanceof ForlornProjectiles.BeholderEye || mc.player.isPotionActive(DarknessIncarnate.POTION);
        if (want != shaderOn && net.minecraft.client.renderer.OpenGlHelper.shadersSupported) {
            shaderOn = want;
            if (want) mc.entityRenderer.loadShader(WATCHER_SHADER);
            else mc.entityRenderer.stopUseShader();
        }
        if (mc.player.isPotionActive(DarknessIncarnate.POTION) || w != null) for (int i = 0; i < 2; i++) ForlornParticles.magic(mc.world, mc.player.posX + RAND.nextGaussian(), mc.player.posY + RAND.nextFloat() * 2, mc.player.posZ + RAND.nextGaussian());
    }

    /** Possessed players can't move (WatcherEntity zeroes their input). */
    @SubscribeEvent
    public static void input(InputUpdateEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getRenderViewEntity() instanceof WatcherEntity || mc.getRenderViewEntity() instanceof ForlornProjectiles.BeholderEye) {
            e.getMovementInput().moveForward = 0; e.getMovementInput().moveStrafe = 0; e.getMovementInput().jump = false; e.getMovementInput().sneak = false;
        }
    }

    @SubscribeEvent
    public static void camera(EntityViewRenderEvent.CameraSetup e) {
        if (!(Minecraft.getMinecraft().getRenderViewEntity() instanceof WatcherEntity) || tremor <= 0) return;
        float t = Minecraft.getMinecraft().player.ticksExisted + (float) e.getRenderPartialTicks();
        e.setRoll(e.getRoll() + (float) Math.sin(t * 2.7F) * tremor * 3F);
        e.setPitch(e.getPitch() + (float) Math.sin(t * 1.9F) * tremor * 2F);
    }

    @SubscribeEvent
    public static void overlay(RenderGameOverlayEvent.Pre e) {
        Entity v = Minecraft.getMinecraft().getRenderViewEntity();
        if ((v instanceof WatcherEntity || v instanceof ForlornProjectiles.BeholderEye) && (e.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS || e.getType() == RenderGameOverlayEvent.ElementType.EXPERIENCE || e.getType() == RenderGameOverlayEvent.ElementType.HOTBAR)) e.setCanceled(true);
    }

    /** Forsaken screech / ground smash shakes the camera of everyone nearby. */
    @SubscribeEvent
    public static void shake(EntityViewRenderEvent.CameraSetup e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        float amount = 0;
        for (ForsakenEntity f : mc.world.getEntitiesWithinAABB(ForsakenEntity.class, mc.player.getEntityBoundingBox().grow(32))) {
            amount = Math.max(amount, f.getScreenShakeAmount((float) e.getRenderPartialTicks()) * (1F - mc.player.getDistance(f) / 32F));
        }
        if (amount <= 0.01F) return;
        float t = mc.player.ticksExisted + (float) e.getRenderPartialTicks();
        e.setPitch(e.getPitch() + (float) Math.sin(t * 2.1F) * amount * 2F);
        e.setYaw(e.getYaw() + (float) Math.cos(t * 2.6F) * amount * 2F);
    }


    // ------------------------------------------------------------ bloom-like halos (no shaders in 1.12)
    private static final ResourceLocation GLOW = new ResourceLocation("alexscaves", "textures/misc/soft_glow.png");
    private static final java.util.List<float[]> HALOS = new java.util.ArrayList<>();
    private static int haloScan;

    /** Rescan nearby light sources (torches, lanterns, idol eyes) every 2 s while in the hollows. */
    private static void scanHalos(Minecraft mc) {
        HALOS.clear();
        if (com.pride.alexscaves.world.CaveBiomeMap.get(mc.world, mc.player.getPosition()) != com.pride.alexscaves.world.CaveBiome.FORLORN_HOLLOWS) return;
        BlockPos me = mc.player.getPosition();
        for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-24, -12, -24), me.add(24, 12, 24))) {
            net.minecraft.block.state.IBlockState st = mc.world.getBlockState(p);
            net.minecraft.block.Block b = st.getBlock();
            if (b == net.minecraft.init.Blocks.TORCH) HALOS.add(new float[]{p.getX() + 0.5F, p.getY() + 0.7F, p.getZ() + 0.5F, 1.1F, 1F, 0.62F, 0.25F, 0.35F});
            else if (b == net.minecraft.init.Blocks.GLOWSTONE || b == net.minecraft.init.Blocks.LIT_PUMPKIN || b == net.minecraft.init.Blocks.SEA_LANTERN) HALOS.add(new float[]{p.getX() + 0.5F, p.getY() + 0.5F, p.getZ() + 0.5F, 2.2F, 1F, 0.75F, 0.45F, 0.3F});
            else if (b == ForlornBlocks.FORSAKEN_IDOL) {
                net.minecraft.util.EnumFacing f = st.getValue(ForlornBlockTypes.Idol.FACING).rotateY();
                for (int side = -1; side <= 1; side += 2)
                    HALOS.add(new float[]{p.getX() + 0.5F + f.getFrontOffsetX() * 0.36F * side, p.getY() + 0.78F, p.getZ() + 0.5F + f.getFrontOffsetZ() * 0.36F * side, 0.28F, 1F, 0.08F, 0.05F, 0.9F});
            }
            if (HALOS.size() > 256) break;
        }
    }

    @SubscribeEvent
    public static void renderHalos(net.minecraftforge.client.event.RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        if (++haloScan % 40 == 0) scanHalos(mc);
        if (HALOS.isEmpty()) return;
        Entity cam = mc.getRenderViewEntity();
        float pt = e.getPartialTicks();
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        float rx = net.minecraft.client.renderer.ActiveRenderInfo.getRotationX(), rz = net.minecraft.client.renderer.ActiveRenderInfo.getRotationZ(), ryz = net.minecraft.client.renderer.ActiveRenderInfo.getRotationYZ(), rxy = net.minecraft.client.renderer.ActiveRenderInfo.getRotationXY(), rxz = net.minecraft.client.renderer.ActiveRenderInfo.getRotationXZ();
        mc.getTextureManager().bindTexture(GLOW);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.blendFunc(net.minecraft.client.renderer.GlStateManager.SourceFactor.SRC_ALPHA, net.minecraft.client.renderer.GlStateManager.DestFactor.ONE);
        net.minecraft.client.renderer.GlStateManager.depthMask(false);
        net.minecraft.client.renderer.GlStateManager.disableLighting();
        net.minecraft.client.renderer.GlStateManager.disableCull();
        net.minecraft.client.renderer.GlStateManager.alphaFunc(516, 0.003921569F);
        net.minecraft.client.renderer.Tessellator t = net.minecraft.client.renderer.Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buf = t.getBuffer();
        buf.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX_COLOR);
        float flicker = 0.9F + 0.1F * (float) Math.sin((mc.player.ticksExisted + pt) * 0.35F);
        for (float[] h : HALOS) {
            double x = h[0] - cx, y = h[1] - cy, z = h[2] - cz;
            float s = h[3] * (h[7] > 0.5F ? 1F : flicker), a = h[7];
            buf.pos(x - rx * s - ryz * s, y - rxz * s, z - rz * s - rxy * s).tex(0, 1).color(h[4], h[5], h[6], a).endVertex();
            buf.pos(x - rx * s + ryz * s, y + rxz * s, z - rz * s + rxy * s).tex(0, 0).color(h[4], h[5], h[6], a).endVertex();
            buf.pos(x + rx * s + ryz * s, y + rxz * s, z + rz * s + rxy * s).tex(1, 0).color(h[4], h[5], h[6], a).endVertex();
            buf.pos(x + rx * s - ryz * s, y - rxz * s, z + rz * s - rxy * s).tex(1, 1).color(h[4], h[5], h[6], a).endVertex();
        }
        t.draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        net.minecraft.client.renderer.GlStateManager.alphaFunc(516, 0.1F);
        net.minecraft.client.renderer.GlStateManager.enableCull();
        net.minecraft.client.renderer.GlStateManager.depthMask(true);
        net.minecraft.client.renderer.GlStateManager.blendFunc(net.minecraft.client.renderer.GlStateManager.SourceFactor.SRC_ALPHA, net.minecraft.client.renderer.GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        net.minecraft.client.renderer.GlStateManager.disableBlend();
    }
}
