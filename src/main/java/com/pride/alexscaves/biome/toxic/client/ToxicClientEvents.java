package com.pride.alexscaves.biome.toxic.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.*;
import com.pride.alexscaves.biome.toxic.entity.TremorzillaEntity;
import com.pride.alexscaves.client.model.NuclearFurnaceModel;
import com.pride.alexscaves.client.model.RaygunModel;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Toxic Caves client: nuke show, raygun beams, light-source bloom halos (stand-in for the IRRADIATED blur shader),
 * screen shake, acid fog + under_acid overlay, irradiated hearts, the acid fluid model, raygun / nuclear furnace renders.
 */
public class ToxicClientEvents {
    private static final ResourceLocation UNDER_ACID = new ResourceLocation(AlexsCaves.MODID, "textures/misc/under_acid.png");
    private static final ResourceLocation HUD = new ResourceLocation(AlexsCaves.MODID, "textures/misc/potion_effect_hud_overlays.png");
    private static final Random RAND = new Random();
    private final List<double[]> halos = new ArrayList<>();
    private int haloScan;
    private final float[] tremor = new float[3];

    @SubscribeEvent
    public void models(ModelRegistryEvent e) {
        ModelLoader.setCustomStateMapper(ToxicBlocks.ACID, new StateMapperBase() {
            @Override protected ModelResourceLocation getModelResourceLocation(IBlockState s) { return new ModelResourceLocation(new ResourceLocation(AlexsCaves.MODID, "acid"), "fluid"); }
        });
        ToxicItems.RAYGUN.setTileEntityItemStackRenderer(new RaygunRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(NuclearFurnace.Tile.class, new FurnaceRenderer());
    }

    // ------------------------------------------------------------------ ticking
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isGamePaused()) return;
        NukeFx.tick(mc);
        if (mc.world == null || mc.player == null) { halos.clear(); return; }
        if (--haloScan <= 0) { haloScan = 40; scanHalos(mc); }
        Entity v = mc.getRenderViewEntity();
        if (v != null && v.ticksExisted % 1 == 0) { tremor[0] = RAND.nextFloat() - 0.5F; tremor[1] = RAND.nextFloat() - 0.5F; tremor[2] = RAND.nextFloat() - 0.5F; }
    }

    /** Glowing blocks near the player (uranium, radon lamps, waste, acidic radrock) get an additive halo billboard. */
    private void scanHalos(Minecraft mc) {
        halos.clear();
        BlockPos c = new BlockPos(mc.player);
        if (CaveBiomeMap.get(mc.world, c) != CaveBiome.TOXIC_CAVES && !nearToxicBlocks(mc, c)) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -20; dx <= 20; dx++) for (int dy = -12; dy <= 12; dy++) for (int dz = -20; dz <= 20; dz++) {
            p.setPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            Block b = mc.world.getBlockState(p).getBlock();
            int color = haloColor(b);
            if (color == 0) continue;
            float size = b == ToxicBlocks.URANIUM_ROD || b == ToxicBlocks.BLOCK_OF_URANIUM ? 1.6F : b instanceof ToxicBlockTypes.Emissive ? 2.2F : 0.9F;
            halos.add(new double[]{p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, color, size});
            if (halos.size() >= 96) return;
        }
    }

    private boolean nearToxicBlocks(Minecraft mc, BlockPos c) { return false; }

    private static int haloColor(Block b) {
        if (b == ToxicBlocks.URANIUM_ROD || b == ToxicBlocks.BLOCK_OF_URANIUM || b == ToxicBlocks.RADROCK_URANIUM_ORE) return 0x6CFF1A;
        if (b == ToxicBlocks.UNREFINED_WASTE) return 0x33EE00;
        if (b == ToxicBlocks.ACIDIC_RADROCK) return 0x9DFF2E;
        if (b instanceof ToxicBlockTypes.Emissive) {
            String n = b.getRegistryName().getResourcePath().replace("radon_lamp_", "");
            switch (n) {
                case "white": return 0xFFFFFF; case "orange": return 0xFF9A1F; case "magenta": return 0xE04BE0; case "light_blue": return 0x6CC8FF;
                case "yellow": return 0xFFE83A; case "lime": return 0x8CFF2E; case "pink": return 0xFF8FC4; case "gray": return 0x8C8C8C;
                case "light_gray": return 0xC8C8C8; case "cyan": return 0x2EE0E0; case "purple": return 0xA040FF; case "blue": return 0x3A5CFF;
                case "brown": return 0xA86A3A; case "green": return 0x3AB83A; case "red": return 0xFF3A3A; default: return 0x444444;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ world render
    @SubscribeEvent
    public void renderWorld(RenderWorldLastEvent e) {
        float pt = e.getPartialTicks();
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null) return;
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
        renderHalos(mc, cx, cy, cz, pt);
        renderRaygunBeams(mc, cx, cy, cz, pt);
        NukeFx.render(pt);
    }

    private void renderHalos(Minecraft mc, double cx, double cy, double cz, float pt) {
        if (halos.isEmpty()) return;
        mc.entityRenderer.disableLightmap();
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        float flicker = 0.85F + 0.15F * MathHelper.sin((mc.player.ticksExisted + pt) * 0.15F);
        for (double[] h : halos) {
            int c = (int) h[3];
            double dist = Math.sqrt((h[0] - cx) * (h[0] - cx) + (h[1] - cy) * (h[1] - cy) + (h[2] - cz) * (h[2] - cz));
            float fade = (float) MathHelper.clamp(dist / 3.0, 0.2, 1.0); // don't blind up close
            NukeFx.billboardGlow(h[0] - cx, h[1] - cy, h[2] - cz, (float) h[4], (c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, 0.22F * flicker * fade);
        }
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
    }

    /** RaygunItem beam: a scrolling raygun_ray tube from the muzzle to the hit point, plus scorch / blast particles. */
    private void renderRaygunBeams(Minecraft mc, double cx, double cy, double cz, float pt) {
        for (EntityPlayer p : mc.world.playerEntities) {
            ItemStack use = p.getActiveItemStack();
            if (!p.isHandActive() || !(use.getItem() instanceof RaygunItem) || !RaygunItem.hasCharge(use)) continue;
            int used = p.getItemInUseMaxCount();
            RayTraceResult r = RaygunItem.trace(p, used);
            Vec3d end = r.hitVec;
            boolean first = p == mc.getRenderViewEntity() && mc.gameSettings.thirdPersonView == 0;
            Vec3d eye = new Vec3d(p.prevPosX + (p.posX - p.prevPosX) * pt, p.prevPosY + (p.posY - p.prevPosY) * pt + p.getEyeHeight(), p.prevPosZ + (p.posZ - p.prevPosZ) * pt);
            float yaw = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt, pitch = p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt;
            boolean right = (p.getActiveHand() == net.minecraft.util.EnumHand.MAIN_HAND) == (p.getPrimaryHand() == EnumHandSide.RIGHT);
            Vec3d muzzle = new Vec3d(right ? -0.3 : 0.3, first ? -0.25 : -0.45, first ? 0.6 : 0.8).rotatePitch(-pitch * 0.017453292F).rotateYaw(-yaw * 0.017453292F).add(eye);
            Vec3d ray = end.subtract(muzzle);
            float age = p.ticksExisted + pt;
            float grow = Math.min(1F, used / 5F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(muzzle.x - cx, muzzle.y - cy, muzzle.z - cz);
            ToxicRenderers.orientZ(ray);
            ToxicRenderers.beginGlow(true, false);
            GlStateManager.disableCull();
            boolean gamma = com.pride.alexscaves.enchant.ACEnchants.has(use, "gamma_ray");
            mc.getTextureManager().bindTexture(ToxicRenderers.tex(gamma ? "raygun/raygun_blue_ray" : "raygun/raygun_ray"));
            ToxicRenderers.tube(6, 0.09F * grow, (float) ray.lengthVector(), age * -0.3F, (float) ray.lengthVector() * 0.5F, 1F, 1F);
            GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            if (gamma) GlStateManager.color(0.1F, 0.5F, 1F, 1F); else GlStateManager.color(0.3F, 1F, 0.1F, 1F);
            ToxicRenderers.tube(6, 0.3F * grow, (float) ray.lengthVector(), 0, 0, 0.18F, 0.12F);
            GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            GlStateManager.enableCull();
            ToxicRenderers.endGlow(p);
            GlStateManager.popMatrix();
            if (RAND.nextInt(2) == 0 && !mc.isGamePaused()) {
                ToxicCaves.fx(used >= 15 && RAND.nextBoolean() ? ToxicParticleKinds.CLOUD_EXPLOSION : ToxicParticleKinds.HAZMAT_BREATHE,
                        end.x + (RAND.nextFloat() - 0.5F) * 0.45F, end.y + 0.2F, end.z + (RAND.nextFloat() - 0.5F) * 0.45F, (RAND.nextFloat() - 0.5F) * 0.1F, 0.02, (RAND.nextFloat() - 0.5F) * 0.1F);
            }
        }
    }

    // ------------------------------------------------------------------ camera
    @SubscribeEvent
    public void camera(EntityViewRenderEvent.CameraSetup e) {
        float pt = (float) e.getRenderPartialTicks();
        Minecraft mc = Minecraft.getMinecraft();
        Entity player = mc.getRenderViewEntity();
        if (player == null || mc.world == null) return;
        float amount = NukeFx.shake(pt);
        if (amount <= 0) {
            for (TremorzillaEntity t : mc.world.getEntitiesWithinAABB(TremorzillaEntity.class, player.getEntityBoundingBox().grow(64))) {
                float d = player.getDistance(t);
                amount = Math.max(amount, Math.min((1F - Math.min(1F, d / 64F)) * Math.max(t.getScreenShakeAmount(pt), 0F), 2F));
            }
        }
        if (amount > 0) GlStateManager.translate(tremor[0] * 0.2F * amount, tremor[1] * 0.2F * amount, tremor[2] * 0.5F * amount);
    }

    // ------------------------------------------------------------------ fog
    private static boolean inAcid(Minecraft mc, float pt) {
        Entity v = mc.getRenderViewEntity();
        if (v == null) return false;
        BlockPos p = new BlockPos(v.posX, v.posY + v.getEyeHeight(), v.posZ);
        return mc.world.getBlockState(p).getBlock() == ToxicBlocks.ACID;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fogColor(EntityViewRenderEvent.FogColors e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (inAcid(mc, (float) e.getRenderPartialTicks())) { e.setRed(0.47F); e.setGreen(0.84F); e.setBlue(0.06F); return; }
        float dark = NukeFx.skyDark();
        if (dark > 0) { e.setRed(e.getRed() * (1 - dark * 0.6F) + 0.25F * dark); e.setGreen(e.getGreen() * (1 - dark * 0.7F) + 0.12F * dark); e.setBlue(e.getBlue() * (1 - dark * 0.8F) + 0.05F * dark); }
    }

    @SubscribeEvent(priority = EventPriority.LOW) // before ACEffectsClient's LOWEST deepsight scaling
    public void fog(EntityViewRenderEvent.FogDensity e) {
        if (inAcid(Minecraft.getMinecraft(), (float) e.getRenderPartialTicks())) {
            GlStateManager.setFog(GlStateManager.FogMode.EXP);
            e.setDensity(0.35F);
            e.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ HUD
    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution res = e.getResolution();
        if (e.getType() == RenderGameOverlayEvent.ElementType.HEALTH && mc.player != null && mc.player.isPotionActive(ToxicCaves.IRRADIATED) && mc.playerController.gameIsSurvivalOrAdventure()) irradiatedHearts(mc, res);
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        if (inAcid(mc, e.getPartialTicks())) fullscreen(mc, res, UNDER_ACID, 0.55F, 1F, 1F, 1F);
        float flash = NukeFx.flash(e.getPartialTicks());
        if (flash > 0 && ToxicConfig.nuclearBombFlash) { // plain white (bomb_flash.png is a white square); drawRect manages texture/colour state itself
            net.minecraft.client.gui.Gui.drawRect(0, 0, res.getScaledWidth(), res.getScaledHeight(), (Math.min(255, (int) (flash * 255F)) << 24) | 0xFFFFFF);
            GlStateManager.color(1F, 1F, 1F, 1F);
        }
    }

    private static void fullscreen(Minecraft mc, ScaledResolution res, ResourceLocation tex, float a, float r, float g, float b) {
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.disableAlpha();
        GlStateManager.color(r, g, b, a);
        mc.getTextureManager().bindTexture(tex);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder buf = t.getBuffer();
        buf.begin(GL11.GL_QUADS, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        buf.pos(0, res.getScaledHeight(), -90).tex(0, 1).endVertex();
        buf.pos(res.getScaledWidth(), res.getScaledHeight(), -90).tex(1, 1).endVertex();
        buf.pos(res.getScaledWidth(), 0, -90).tex(1, 0).endVertex();
        buf.pos(0, 0, -90).tex(0, 0).endVertex();
        t.draw();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Green radioactive hearts over the vanilla ones (potion_effect_hud_overlays, irradiated row). */
    private static void irradiatedHearts(Minecraft mc, ScaledResolution res) {
        EntityPlayer p = mc.player;
        int health = MathHelper.ceil(p.getHealth());
        float max = p.getMaxHealth(), absorb = MathHelper.ceil(p.getAbsorptionAmount());
        int rows = MathHelper.ceil((max + absorb) / 2F / 10F);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        int left = res.getScaledWidth() / 2 - 91, top = res.getScaledHeight() - 39;
        int heartV = mc.world.getWorldInfo().isHardcoreModeEnabled() ? 9 : 0;
        RAND.setSeed(mc.ingameGUI.getUpdateCounter() * 312871L);
        mc.getTextureManager().bindTexture(HUD);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
        for (int i = MathHelper.ceil((max + absorb) / 2F) - 1; i >= 0; --i) {
            int row = MathHelper.ceil((i + 1) / 10F) - 1;
            int x = left + i % 10 * 8, y = top - row * rowHeight;
            if (health <= 4) y += RAND.nextInt(2);
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, heartV + 18, 9, 9, 32, 32);
            if (i * 2 + 1 < health) Gui.drawModalRectWithCustomSizedTexture(x, y, 0, heartV, 9, 9, 32, 32);
            else if (i * 2 + 1 == health) Gui.drawModalRectWithCustomSizedTexture(x, y, 9, heartV, 9, 9, 32, 32);
        }
        GlStateManager.disableBlend();
        mc.getTextureManager().bindTexture(Gui.ICONS);
    }

    // ------------------------------------------------------------------ item / tile renderers
    static class RaygunRenderer extends TileEntityItemStackRenderer {
        private final RaygunModel model = new RaygunModel();
        @Override
        public void renderByItem(ItemStack stack, float pt) {
            Minecraft mc = Minecraft.getMinecraft();
            float age = mc.player == null ? 0 : mc.player.ticksExisted + pt;
            boolean using = mc.player != null && mc.player.getActiveItemStack() == stack && mc.player.isHandActive();
            float use = using ? Math.min(1F, mc.player.getItemInUseMaxCount() / 5F) : 0F;
            float pulse = use * (0.25F + 0.25F * (1F + MathHelper.sin(age * 0.8F)));
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.5F, 1.5F, 0.5F);
            GlStateManager.rotate(-180, 1, 0, 0);
            GlStateManager.rotate(180, 0, 1, 0);
            GlStateManager.scale(0.9F, 0.9F, 0.9F);
            model.setupAnim(null, use, age, 0, 0, 0);
            boolean gamma = com.pride.alexscaves.enchant.ACEnchants.has(stack, "gamma_ray");
            mc.getTextureManager().bindTexture(ToxicRenderers.tex(gamma ? "raygun/raygun_blue" : "raygun/raygun"));
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            if (pulse > 0) {
                mc.getTextureManager().bindTexture(ToxicRenderers.tex(gamma ? "raygun/raygun_blue_active" : "raygun/raygun_active"));
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.depthMask(false);
                int prevX = (int) OpenGlHelper.lastBrightnessX, prevY = (int) OpenGlHelper.lastBrightnessY;
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
                GlStateManager.color(1, 1, 1, pulse);
                model.renderParts(0.0625F);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
                GlStateManager.color(1, 1, 1, 1);
                GlStateManager.depthMask(true);
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
            }
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
    }

    /** NuclearFurnaceBlockRenderer: the 2x2x2 reactor model, its state texture plus a full-bright glow pass. */
    static class FurnaceRenderer extends TileEntitySpecialRenderer<NuclearFurnace.Tile> {
        private final NuclearFurnaceModel model = new NuclearFurnaceModel();
        @Override
        public void render(NuclearFurnace.Tile t, double x, double y, double z, float pt, int destroy, float alpha) {
            int crit = t.getCriticality();
            String state = !t.isUndergoingFission() && crit <= 0 ? "off" : crit == 1 ? "subcritical" : crit == 2 ? "critical" : crit >= 3 ? "supercritical" : "on";
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 1, y, z + 1);
            GlStateManager.rotate(180, 0, 0, 1);
            GlStateManager.translate(0F, -1.5F, 0F);
            model.setupAnim(null, t.facing.getHorizontalAngle() - 180, crit, t.age + pt, t.getWasteScale(), 0);
            bindTexture(ToxicRenderers.tex("nuclear_furnace/nuclear_furnace_" + state));
            GlStateManager.disableCull();
            GlStateManager.enableRescaleNormal();
            model.renderParts(0.0625F);
            bindTexture(ToxicRenderers.tex("nuclear_furnace/nuclear_furnace_" + state + "_glow"));
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            GlStateManager.disableLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            model.renderParts(0.0625F);
            GlStateManager.enableLighting();
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
        @Override public boolean isGlobalRenderer(NuclearFurnace.Tile t) { return true; }
    }
}
