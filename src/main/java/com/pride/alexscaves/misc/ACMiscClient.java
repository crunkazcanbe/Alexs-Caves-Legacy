package com.pride.alexscaves.misc;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.ACBoatChestModel;
import com.pride.alexscaves.client.model.WaveModel;
import com.pride.alexscaves.client.render.ACBuildingRenderers;
import com.pride.alexscaves.entity.WaveEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class ACMiscClient {
    private ACMiscClient() {}

    public static void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(MiscBoats.Boat.class, BoatRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(MiscBoats.ChestBoat.class, BoatRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(WaveEntity.class, WaveRenderer::new);
        ClientRegistry.bindTileEntitySpecialRenderer(HangingSigns.Tile.class, new HangingSignRenderer());
    }

    @SubscribeEvent
    public static void models(ModelRegistryEvent e) {
        for (net.minecraft.block.Block b : new net.minecraft.block.Block[]{ACMisc.PEWEN_HANGING_SIGN, ACMisc.THORNWOOD_HANGING_SIGN})
            net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(b, new StateMap.Builder().ignore(HangingSigns.Ceiling.ROTATION).build());
        for (net.minecraft.block.Block b : new net.minecraft.block.Block[]{ACMisc.PEWEN_WALL_HANGING_SIGN, ACMisc.THORNWOOD_WALL_HANGING_SIGN})
            net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(b, new StateMap.Builder().ignore(HangingSigns.Wall.FACING).build());
        net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(ACMisc.AMBERSOL_LIGHT, new StateMap.Builder().build());
        net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(ACMisc.FISSURE_PRIMAL_MAGMA, new StateMap.Builder().ignore(MiscBlocks.Fissure.REGEN_HEIGHT).build());
    }

    @SubscribeEvent
    public static void itemColors(ColorHandlerEvent.Item e) {
        e.getItemColors().registerItemColorHandler((s, tint) -> tint == 0 ? MiscItems.GazingPearl.color(s) : -1, ACMisc.GAZING_PEARL);
        e.getItemColors().registerItemColorHandler((s, tint) -> tint == 1 ? MiscItems.BiomeTreat.color(s) : -1, ACMisc.BIOME_TREAT);
    }

    // ------------------------------------------------------------------ boats (AlexsCavesBoatRenderer)
    static class BoatRenderer extends Render<MiscBoats.Boat> {
        private static final ResourceLocation CHEST_TEX = new ResourceLocation(AlexsCaves.MODID, "textures/entity/boat/chest.png");
        private static final ACBoatChestModel CHEST = new ACBoatChestModel();
        private final ACBuildingRenderers.Boat pewen, thornwood;
        BoatRenderer(RenderManager rm) { super(rm); pewen = new ACBuildingRenderers.Boat(rm, false); thornwood = new ACBuildingRenderers.Boat(rm, true); shadowSize = 0.5F; }
        @Override protected ResourceLocation getEntityTexture(MiscBoats.Boat e) { return CHEST_TEX; }
        @Override
        public void doRender(MiscBoats.Boat e, double x, double y, double z, float yaw, float pt) {
            ACBuildingRenderers.Boat r = e.isThornwood() ? thornwood : pewen;
            if (e instanceof MiscBoats.ChestBoat) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y + 1.5, z);
                r.setupRotation(e, yaw, pt);
                GlStateManager.translate(0F, -0.25F, 0.5F);
                bindTexture(CHEST_TEX);
                CHEST.setupAnim(e, 0, 0, pt, 0, 0);
                CHEST.renderParts(0.0625F);
                GlStateManager.popMatrix();
            }
            r.doRender(e, x, y, z, yaw, pt);
        }
    }

    // ------------------------------------------------------------------ wave (WaveRenderer: water-tinted body + foam overlay, 4 frames)
    static class WaveRenderer extends Render<WaveEntity> {
        private static final WaveModel MODEL = new WaveModel();
        WaveRenderer(RenderManager rm) { super(rm); }
        private static ResourceLocation tex(String n, int t) { return new ResourceLocation(AlexsCaves.MODID, "textures/entity/deep_one/" + n + "_" + (t % 12 / 3) + ".png"); }
        @Override protected ResourceLocation getEntityTexture(WaveEntity e) { return tex("wave", e.activeWaveTicks); }
        @Override
        public void doRender(WaveEntity e, double x, double y, double z, float yaw, float pt) {
            if (e.isInvisible()) return;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.5, z);
            GlStateManager.rotate(-(e.getYRot() + 180F), 0F, 1F, 0F);
            float age = e.activeWaveTicks + pt, f = age / 10F;
            GlStateManager.translate(0D, -0.1F + (1 - f) * -1, -0.5D);
            GlStateManager.scale(1F, -(0.2F + f * 0.9F), 1F);
            MODEL.setupAnim(e, 0, 0, age, 0, 0);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            GlStateManager.disableCull();
            int c = e.world.getBiome(new net.minecraft.util.math.BlockPos(e)).getWaterColor();
            GlStateManager.color((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, 1F);
            bindTexture(tex("wave", e.activeWaveTicks));
            MODEL.renderParts(0.0625F);
            GlStateManager.color(1F, 1F, 1F, 1F);
            bindTexture(tex("wave_overlay", e.activeWaveTicks));
            MODEL.renderParts(0.0625F);
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }

    // ------------------------------------------------------------------ hanging signs (HangingSignRenderer)
    static class HangingSignModel extends ModelBase {
        final ModelRenderer board, plank, chainL1, chainL2, chainR1, chainR2, vChains;
        HangingSignModel() {
            textureWidth = 64; textureHeight = 32;
            board = new ModelRenderer(this, 0, 12); board.addBox(-7F, 0F, -1F, 14, 10, 2);
            plank = new ModelRenderer(this, 0, 0); plank.addBox(-8F, -6F, -2F, 16, 2, 4);
            chainL1 = chain(0, -5F, -(float) Math.PI / 4F); chainL2 = chain(6, -5F, (float) Math.PI / 4F);
            chainR1 = chain(0, 5F, -(float) Math.PI / 4F); chainR2 = chain(6, 5F, (float) Math.PI / 4F);
            vChains = new ModelRenderer(this, 14, 6); vChains.addBox(-6F, -6F, 0F, 12, 6, 0);
        }
        private ModelRenderer chain(int u, float x, float rotY) {
            ModelRenderer m = new ModelRenderer(this, u, 6);
            m.addBox(-1.5F, 0F, 0F, 3, 6, 0);
            m.setRotationPoint(x, -6F, 0F);
            m.rotateAngleY = rotY;
            return m;
        }
    }

    static class HangingSignRenderer extends TileEntitySpecialRenderer<HangingSigns.Tile> {
        private static final HangingSignModel MODEL = new HangingSignModel();
        @Override
        public void render(HangingSigns.Tile te, double x, double y, double z, float pt, int destroy, float alpha) {
            IBlockState s = te.hasWorld() ? te.getWorld().getBlockState(te.getPos()) : null;
            if (s == null || !(s.getBlock() instanceof HangingSigns.Base)) return;
            boolean wall = s.getBlock() instanceof HangingSigns.Wall, attached = HangingSigns.attached(te.getWorld(), te.getPos(), s);
            String wood = s.getBlock().getRegistryName().getResourcePath().startsWith("thornwood") ? "thornwood" : "pewen";
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 0.9375, z + 0.5);
            GlStateManager.rotate(HangingSigns.yaw(s), 0F, 1F, 0F);
            GlStateManager.translate(0F, -0.3125F, 0F);
            GlStateManager.pushMatrix();
            GlStateManager.scale(1F, -1F, -1F);
            if (destroy >= 0) {
                bindTexture(DESTROY_STAGES[destroy]);
                GlStateManager.matrixMode(5890); GlStateManager.pushMatrix(); GlStateManager.scale(8F, 4F, 1F); GlStateManager.translate(0.0625F, 0.0625F, 0.0625F); GlStateManager.matrixMode(5888);
            } else bindTexture(new ResourceLocation(AlexsCaves.MODID, "textures/entity/signs/hanging/" + wood + ".png"));
            GlStateManager.enableRescaleNormal();
            GlStateManager.disableCull();
            float sc = 0.0625F;
            MODEL.board.render(sc);
            if (wall) MODEL.plank.render(sc);
            else if (attached) MODEL.vChains.render(sc);
            else { MODEL.chainL1.render(sc); MODEL.chainL2.render(sc); MODEL.chainR1.render(sc); MODEL.chainR2.render(sc); }
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
            if (destroy < 0) {
                for (int side = 0; side < 2; side++) text(te, side == 1);
            } else { GlStateManager.matrixMode(5890); GlStateManager.popMatrix(); GlStateManager.matrixMode(5888); }
            GlStateManager.popMatrix();
        }

        /** 4 lines, 9 px apart, 60 px wide, text scale 0.9 on both faces (TEXT_OFFSET 0, -0.32, 0.073). */
        private void text(HangingSigns.Tile te, boolean back) {
            FontRenderer font = getFontRenderer();
            GlStateManager.pushMatrix();
            if (back) GlStateManager.rotate(180F, 0F, 1F, 0F);
            GlStateManager.translate(0F, -0.32F, 0.073F);
            float f = 0.015625F * 0.9F;
            GlStateManager.scale(f, -f, f);
            GlStateManager.glNormal3f(0F, 0F, -f);
            GlStateManager.depthMask(false);
            for (int i = 0; i < te.signText.length; i++) {
                ITextComponent c = te.signText[i];
                if (c == null) continue;
                java.util.List<ITextComponent> l = net.minecraft.client.gui.GuiUtilRenderComponents.splitText(c, 60, font, false, true);
                String str = l.isEmpty() ? "" : l.get(0).getFormattedText();
                if (!back && i == te.lineBeingEdited) str = "> " + str + " <";
                font.drawString(str, -font.getStringWidth(str) / 2, i * 9 - 18, 0);
            }
            GlStateManager.depthMask(true);
            GlStateManager.popMatrix();
        }
    }

}
