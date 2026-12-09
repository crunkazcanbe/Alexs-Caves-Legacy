package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.client.render.ACMobRenderer;
import com.pride.alexscaves.citadel.AdvancedEntityModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.Random;
import java.util.function.Function;

/**
 * Client hooks for the Candy Cavity: renderers (translucent jelly layers for gummy bears / caramel cubes / gumbeeper
 * glass, additive explode glow, gum worm segments with gum strands, flat sigils and puddles), particle sprites and
 * the ambient sugar-flake snow.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class CandyClient {
    private CandyClient() {}
    private static final Random RAND = new Random();

    public static void preInit() {
        CandyClientHooks.SINK = CandyParticle::add;
        RenderingRegistry.registerEntityRenderingHandler(SweetishFishEntity.class, rm -> new ACMobRenderer<SweetishFishEntity>(rm, new SweetishFishModel(), 0.3F, e -> "sweetish_fish_" + SweetishFishEntity.COLORS[e.getColor()]));
        RenderingRegistry.registerEntityRenderingHandler(CaniacEntity.class, rm -> new ACMobRenderer<CaniacEntity>(rm, new CaniacModel(), 0.6F, e -> "caniac"));
        RenderingRegistry.registerEntityRenderingHandler(CandicornEntity.class, rm -> new ACMobRenderer<CandicornEntity>(rm, new CandicornModel(), 1.0F, e -> "candicorn_" + e.getVariant()));
        RenderingRegistry.registerEntityRenderingHandler(GingerbreadManEntity.class, rm -> new ACMobRenderer<GingerbreadManEntity>(rm, new GingerbreadManModel(), 0.3F, e -> "gingerbread_man/gingerbread_man_" + e.getVariant()));
        RenderingRegistry.registerEntityRenderingHandler(LicowitchEntity.class, rm -> new ACMobRenderer<LicowitchEntity>(rm, new LicowitchModel(), 0.5F, e -> "licowitch").scale(0.9375F));
        RenderingRegistry.registerEntityRenderingHandler(GumbeeperEntity.class, Gumbeeper::new);
        RenderingRegistry.registerEntityRenderingHandler(GummyBearEntity.class, GummyBear::new);
        RenderingRegistry.registerEntityRenderingHandler(CaramelCubeEntity.class, CaramelCube::new);
        RenderingRegistry.registerEntityRenderingHandler(GumWormEntity.class, GumWorm::new);
        RenderingRegistry.registerEntityRenderingHandler(GumWormSegmentEntity.class, Segment::new);
        RenderingRegistry.registerEntityRenderingHandler(CandyProjectile.class, rm -> new net.minecraft.client.renderer.entity.RenderSnowball<CandyProjectile>(rm, CandyItems.GUMBALL_PILE, Minecraft.getMinecraft().getRenderItem()) {
            @Override public net.minecraft.item.ItemStack getStackToRender(CandyProjectile e) { return e.getRenderStack(); }
        });
        RenderingRegistry.registerEntityRenderingHandler(MeltedCaramelEntity.class, rm -> new Decal<MeltedCaramelEntity>(rm, "caramel_cube/melted_caramel", false, (e, pt) -> e.getFade(pt), 1.4F));
        RenderingRegistry.registerEntityRenderingHandler(SugarHexEntity.class, rm -> new Decal<SugarHexEntity>(rm, "sugar_staff_hex", true, (e, pt) -> e.getFade(pt), 4.5F));
        RenderingRegistry.registerEntityRenderingHandler(CandyCaneHookEntity.class, Hook::new);
    }

    public static void stitch(TextureMap map) { CandyParticle.stitch(map); }

    /** Ambient: sugar flakes drifting down from the frosting ceiling (the original's sugar_flake ambient particle). */
    public static void tick(Minecraft mc, EntityPlayerSP p) {
        if (mc.gameSettings.particleSetting == 2) return;
        for (int i = 0; i < 2; i++) {
            BlockPos at = new BlockPos(p.posX + RAND.nextInt(32) - 16, p.posY + RAND.nextInt(12), p.posZ + RAND.nextInt(32) - 16);
            if (mc.world.isAirBlock(at)) CandyParticle.add(mc.world, CandyClientHooks.SUGAR_FLAKE, at.getX() + RAND.nextDouble(), at.getY() + RAND.nextDouble(), at.getZ() + RAND.nextDouble(), 0, 0, 0);
        }
    }

    @SubscribeEvent
    public static void models(ModelRegistryEvent e) {
        ModelLoader.setCustomStateMapper(CandyBlocks.PURPLE_SODA, new StateMap.Builder().ignore(BlockFluidBase.LEVEL).build());
    }

    static ResourceLocation tex(String n) { return ACMobRenderer.tex(n); }

    /** Renders a second model/texture over the entity: translucent (jelly, glass) or additive full-bright (glow). */
    static <T extends EntityLiving> LayerRenderer<T> overlay(ACMobRenderer<T> r, ModelBase model, Function<T, String> texture, Function<T, Float> alpha, boolean additive) {
        return new LayerRenderer<T>() {
            public void doRenderLayer(T e, float ls, float la, float pt, float age, float yaw, float pitch, float s) {
                String t = texture.apply(e);
                float a = alpha.apply(e);
                if (t == null || a <= 0.01F || e.isInvisible()) return;
                Minecraft.getMinecraft().getTextureManager().bindTexture(tex(t));
                GlStateManager.enableBlend();
                GlStateManager.enableAlpha();
                if (additive) {
                    GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                    GlStateManager.disableLighting();
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
                } else GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                GlStateManager.depthMask(!additive);
                GlStateManager.color(1F, 1F, 1F, a);
                if (model != r.getMainModel()) model.setModelAttributes(r.getMainModel());
                model.render(e, ls, la, age, yaw, pitch, s);
                GlStateManager.color(1F, 1F, 1F, 1F);
                GlStateManager.depthMask(true);
                if (additive) { int b = e.getBrightnessForRender(); OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, b % 65536, b / 65536F); GlStateManager.enableLighting(); }
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
            }
            public boolean shouldCombineTextures() { return false; }
        };
    }

    /** Gumbeeper: gumball machine body + translucent glass dome + additive "about to pop" glow (LayerGlow). */
    static class Gumbeeper extends ACMobRenderer<GumbeeperEntity> {
        Gumbeeper(RenderManager rm) {
            super(rm, new GumbeeperModel(0F), 0.5F, e -> "gumbeeper");
            addLayer(overlay(this, getMainModel(), e -> "gumbeeper_glass", e -> 0.75F, false));
            addLayer(overlay(this, getMainModel(), e -> "gumbeeper_explode", e -> e.getExplodeProgress(Minecraft.getMinecraft().getRenderPartialTicks()), true));
            addLayer(overlay(this, new GumbeeperModel(0.5F), e -> e.isCharged() ? "gumbeeper_charged" : null, e -> 0.6F + 0.4F * MathHelper.sin(e.ticksExisted * 0.3F), true));
        }
    }

    /**
     * Gummy bear: the gooey innards (inset model, tinted by the digested potion, translucent) seen through the
     * coloured jelly shell (full model, entityTranslucent).
     */
    static class GummyBear extends ACMobRenderer<GummyBearEntity> {
        private final GummyBearModel outside = new GummyBearModel(0F);
        GummyBear(RenderManager rm) {
            super(rm, new GummyBearModel(-1.8F), 0.85F, e -> "gummy_bear_innards");
            addLayer(overlay(this, outside, e -> "gummy_bear_" + GummyBearEntity.COLORS[e.getGummyColor()], e -> 0.82F, false));
        }
        @Override
        protected void renderModel(GummyBearEntity e, float ls, float la, float age, float yaw, float pitch, float s) {
            float pt = Minecraft.getMinecraft().getRenderPartialTicks();
            float a = e.getStomachAlpha(pt);
            // innards only show while digesting a potion, tinted its colour (GummyBearRenderer.scale -> model.setColor)
            if (a > 0.01F) {
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                GlStateManager.color(e.getStomachRed(), e.getStomachGreen(), e.getStomachBlue(), a);
                bindEntityTexture(e);
                getMainModel().render(e, ls, la, age, yaw, pitch, s);
            }
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.disableBlend();
            outside.setModelAttributes(getMainModel());
            outside.setLivingAnimations(e, ls, la, Minecraft.getMinecraft().getRenderPartialTicks());
        }
    }

    /** Caramel cube: solid caramel core inside a translucent wrapper ("_outside"), scaled 1/2/4 by size. */
    static class CaramelCube extends ACMobRenderer<CaramelCubeEntity> {
        static final String[] SIZE = {"small", "medium", "large"};
        CaramelCube(RenderManager rm) {
            super(rm, new CaramelCubeModel(), 0.4F, e -> "caramel_cube/caramel_cube_" + SIZE[e.getCubeSize()]);
            addLayer(overlay(this, getMainModel(), e -> "caramel_cube/caramel_cube_" + SIZE[e.getCubeSize()] + "_outside", e -> 0.85F, false));
        }
        @Override protected void preRenderCallback(CaramelCubeEntity e, float pt) { float s = e.getCubeSize() == 2 ? 4 : e.getCubeSize() == 1 ? 2 : 1; GlStateManager.scale(s, s, s); shadowSize = 0.4F * s; }
    }

    /** Gum worm head: yaw + pitch around its neck (GumWormRenderer.setupRotations). */
    static class GumWorm extends ACMobRenderer<GumWormEntity> {
        GumWorm(RenderManager rm) { super(rm, new GumWormModel(), 1.8F, e -> "gum_worm"); }
        @Override
        protected void applyRotations(GumWormEntity e, float bob, float yaw, float pt) {
            GlStateManager.rotate(180F - yaw, 0, 1, 0);
            GlStateManager.translate(0, 1, 0);
            GlStateManager.rotate(-(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt), 1, 0, 0);
            GlStateManager.translate(0, -1, 0);
        }
        @Override protected float getDeathMaxRotation(GumWormEntity e) { return 0F; }
    }

    /** Gum worm segments + the stretched gum strand to the segment in front (GumWormSegmentRenderer.renderGum). */
    static class Segment extends Render<GumWormSegmentEntity> {
        private static final GumWormSegmentModel MODEL = new GumWormSegmentModel();
        Segment(RenderManager rm) { super(rm); shadowSize = 1.0F; }

        @Override
        public void doRender(GumWormSegmentEntity e, double x, double y, double z, float yaw, float pt) {
            float yr = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt, xr = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1, z);
            GlStateManager.rotate(-yr, 0, 1, 0);
            GlStateManager.rotate(xr + 180, 1, 0, 0);
            GlStateManager.translate(0, -0.5, 0);
            bindEntityTexture(e);
            if (e.hurtFlash > 0) GlStateManager.color(1F, 0.6F, 0.6F, 1F);
            MODEL.setGumVisible(e.getFrontEntity() != null, true);
            MODEL.setupAnim(e, 0, 0, e.ticksExisted + pt, 0, 0);
            MODEL.renderParts(0.0625F);
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.popMatrix();
            Entity front = e.getFrontEntity();
            if (front != null) {
                Vec3d me = new Vec3d(e.prevPosX + (e.posX - e.prevPosX) * pt, e.prevPosY + (e.posY - e.prevPosY) * pt, e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
                Vec3d them = new Vec3d(front.prevPosX + (front.posX - front.prevPosX) * pt, front.prevPosY + (front.posY - front.prevPosY) * pt + e.height * 0.5, front.prevPosZ + (front.posZ - front.prevPosZ) * pt);
                Vec3d to = them.subtract(me).subtract(0, e.height * 0.5, 0);
                bindTexture(tex("gum_worm_connection"));
                GlStateManager.disableCull();
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y + e.height * 0.5, z);
                double d = Math.sqrt(to.x * to.x + to.z * to.z);
                GlStateManager.rotate((float) (MathHelper.atan2(to.x, to.z) * 180 / Math.PI), 0, 1, 0);
                GlStateManager.rotate((float) (-(MathHelper.atan2(to.y, d) * 180 / Math.PI)) - 90F, 1, 0, 0);
                float len = (float) to.lengthVector();
                BufferBuilder b = Tessellator.getInstance().getBuffer();
                b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
                for (int k = 0; k < 2; k++) { // two crossed strands so it reads from every side
                    float ax = k == 0 ? 0.5F : 0, az = k == 0 ? 0 : 0.5F;
                    b.pos(-ax, 0, -az).tex(0, 0).endVertex(); b.pos(ax, 0, az).tex(1, 0).endVertex();
                    b.pos(ax, -len, az).tex(1, 1).endVertex(); b.pos(-ax, -len, -az).tex(0, 1).endVertex();
                }
                Tessellator.getInstance().draw();
                net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
                GlStateManager.popMatrix();
                GlStateManager.enableCull();
            }
            super.doRender(e, x, y, z, yaw, pt);
        }

        @Override protected ResourceLocation getEntityTexture(GumWormSegmentEntity e) { return tex("gum_worm_segment_" + (e.getIndex() % 3)); }
    }

    interface Fade<T> { float get(T e, float pt); }

    /** A flat textured quad on the ground: melted caramel puddles (translucent) or the sugar hex sigil (additive, spinning). */
    static class Decal<T extends Entity> extends Render<T> {
        private final ResourceLocation texture; private final boolean glow; private final Fade<T> fade; private final float size;
        Decal(RenderManager rm, String tex, boolean glow, Fade<T> fade, float size) { super(rm); texture = tex(tex); this.glow = glow; this.fade = fade; this.size = size; }

        @Override
        public void doRender(T e, double x, double y, double z, float yaw, float pt) {
            float a = MathHelper.clamp(fade.get(e, pt), 0F, 1F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 0.02, z);
            if (glow) GlStateManager.rotate((e.ticksExisted + pt) * 2F, 0, 1, 0);
            bindTexture(texture);
            GlStateManager.enableBlend();
            GlStateManager.disableCull();
            if (glow) { GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE); GlStateManager.disableLighting(); OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F); GlStateManager.depthMask(false); }
            else GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.color(1F, 1F, 1F, a);
            float h = size / 2 * (e instanceof SugarHexEntity ? ((SugarHexEntity) e).getScale() : 1F);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            b.pos(-h, 0, -h).tex(0, 0).endVertex(); b.pos(-h, 0, h).tex(0, 1).endVertex(); b.pos(h, 0, h).tex(1, 1).endVertex(); b.pos(h, 0, -h).tex(1, 0).endVertex();
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }

        @Override protected ResourceLocation getEntityTexture(T e) { return texture; }
    }

    /** Candy cane hook: the hook sprite plus a red/white line back to the owner's hand. */
    static class Hook extends Render<CandyCaneHookEntity> {
        Hook(RenderManager rm) { super(rm); }
        @Override
        public void doRender(CandyCaneHookEntity e, double x, double y, double z, float yaw, float pt) {
            Minecraft.getMinecraft().getRenderItem();
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 0.2, z);
            GlStateManager.rotate(-renderManager.playerViewY, 0, 1, 0);
            GlStateManager.rotate(renderManager.playerViewX, 1, 0, 0);
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            RenderHelper.enableStandardItemLighting();
            Minecraft.getMinecraft().getRenderItem().renderItem(new net.minecraft.item.ItemStack(CandyItems2.CANDY_CANE_HOOK), net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType.GROUND);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
            EntityPlayer o = e.getOwner();
            if (o == null) return;
            double ox = o.prevPosX + (o.posX - o.prevPosX) * pt - (e.prevPosX + (e.posX - e.prevPosX) * pt);
            double oy = o.prevPosY + (o.posY - o.prevPosY) * pt + o.getEyeHeight() * 0.7 - (e.prevPosY + (e.posY - e.prevPosY) * pt);
            double oz = o.prevPosZ + (o.posZ - o.prevPosZ) * pt - (e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
            GlStateManager.disableTexture2D(); org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
            GlStateManager.disableLighting();
            GL11.glLineWidth(3F);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            int n = 16;
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n;
                boolean red = (i / 2) % 2 == 0;
                b.pos(x + ox * t, y + 0.2 + oy * t, z + oz * t).color(1F, red ? 0.15F : 1F, red ? 0.2F : 1F, 1F).endVertex();
            }
            Tessellator.getInstance().draw();
            net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
            GL11.glLineWidth(1F);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D(); org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        }
        @Override protected ResourceLocation getEntityTexture(CandyCaneHookEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
    }

    static AdvancedEntityModel<?> unused() { return null; }
}
