package com.pride.alexscaves.biome.abyssal.client;

import com.pride.alexscaves.biome.abyssal.*;
import com.pride.alexscaves.client.model.*;
import com.pride.alexscaves.client.render.ACMobRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

/** Abyssal Chasm renderers with the original's glow/ghostly/light-cone passes approximated in fixed-function GL. */
public final class AbyssalRenderers {
    private AbyssalRenderers() {}

    static ResourceLocation tex(String n) { return ACMobRenderer.tex(n); }

    interface Pass<T extends EntityLiving> { void render(Mob<T> r, T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale); }

    /** ACMobRenderer plus extra render passes after the base model. */
    public static class Mob<T extends EntityLiving> extends ACMobRenderer<T> {
        Mob(RenderManager rm, net.minecraft.client.model.ModelBase m, float shadow, String texture) { super(rm, m, shadow, e -> texture); }
        Mob<T> pass(Pass<T> p) {
            addLayer(new LayerRenderer<T>() {
                public void doRenderLayer(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) { p.render(Mob.this, e, ls, lsa, pt, age, yaw, pitch, scale); }
                public boolean shouldCombineTextures() { return false; }
            });
            return this;
        }
        /** ItemInHandLayer: draws the main-hand item in the model's hand. */
        Mob<T> held() {
            addLayer(new LayerRenderer<T>() {
                public void doRenderLayer(T e, float ls, float lsa, float pt, float age, float yaw, float pitch, float scale) {
                    net.minecraft.item.ItemStack s = e.getHeldItemMainhand();
                    if (s.isEmpty() || !(getMainModel() instanceof com.pride.alexscaves.citadel.HandModel)) return;
                    boolean right = e.getPrimaryHand() == net.minecraft.util.EnumHandSide.RIGHT;
                    net.minecraft.client.renderer.GlStateManager.pushMatrix();
                    ((com.pride.alexscaves.citadel.HandModel) getMainModel()).translateToHand(right, scale);
                    net.minecraft.client.renderer.GlStateManager.rotate(-90F, 1F, 0F, 0F);
                    net.minecraft.client.renderer.GlStateManager.rotate(180F, 0F, 1F, 0F);
                    net.minecraft.client.renderer.GlStateManager.translate((right ? 1 : -1) / 16F, 0.125F, -0.625F);
                    net.minecraft.client.Minecraft.getMinecraft().getItemRenderer().renderItemSide(e, s,
                            right ? net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND : net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND, !right);
                    net.minecraft.client.renderer.GlStateManager.popMatrix();
                }
                public boolean shouldCombineTextures() { return false; }
            });
            return this;
        }
        Mob<T> eyes(String glow) { ResourceLocation t = tex(glow); return pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> AbyssalFx.pass(r.getMainModel(), t, e, ls, lsa, age, yaw, pitch, s, true, false, 1F)); }
        Mob<T> ghostly(String glow, float alpha) { ResourceLocation t = tex(glow); return pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> AbyssalFx.pass(r.getMainModel(), t, e, ls, lsa, age, yaw, pitch, s, false, false, alpha)); }
    }

    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(LanternfishEntity.class, rm -> new Mob<LanternfishEntity>(rm, new LanternfishModel(), 0.25F, "lanternfish").eyes("lanternfish_glow"));
        RenderingRegistry.registerEntityRenderingHandler(TripodfishEntity.class, rm -> new Mob<TripodfishEntity>(rm, new TripodfishModel(), 0.45F, "tripodfish"));
        // sea pig: innards drawn solid, the jelly skin as a translucent shell over them (LayerOutside)
        RenderingRegistry.registerEntityRenderingHandler(SeaPigEntity.class, rm -> new Mob<SeaPigEntity>(rm, new SeaPigModel(), 0.4F, "sea_pig_innards")
                .pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> AbyssalFx.pass(r.getMainModel(), tex("sea_pig"), e, ls, lsa, age, yaw, pitch, s, false, true, 1F)));
        RenderingRegistry.registerEntityRenderingHandler(GossamerWormEntity.class, Gossamer::new);
        RenderingRegistry.registerEntityRenderingHandler(DeepOneEntity.class, rm -> new Mob<DeepOneEntity>(rm, new DeepOneModel(), 0.45F, "deep_one/deep_one").ghostly("deep_one/deep_one_glow", 1F).held());
        RenderingRegistry.registerEntityRenderingHandler(DeepOneKnightEntity.class, rm -> new Mob<DeepOneKnightEntity>(rm, new DeepOneKnightModel(), 0.45F, "deep_one/deep_one_knight").eyes("deep_one/deep_one_knight_glow").held());
        // mage: the glow texture with a swirling energy pass (tesla_bulb / energy swirl shader) + ghostly body
        RenderingRegistry.registerEntityRenderingHandler(DeepOneMageEntity.class, rm -> new Mob<DeepOneMageEntity>(rm, new DeepOneMageModel(), 0.45F, "deep_one/deep_one_mage")
                .pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> {
                    GlStateManager.matrixMode(GL11.GL_TEXTURE);
                    GlStateManager.loadIdentity();
                    float f = age * 0.01F;
                    GlStateManager.translate(f, f * 0.5F, 0);
                    GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                    AbyssalFx.pass(r.getMainModel(), tex("deep_one/deep_one_mage_glow"), e, ls, lsa, age, yaw, pitch, s, true, false, 0.6F + 0.4F * MathHelper.sin(age * 0.15F));
                    GlStateManager.matrixMode(GL11.GL_TEXTURE);
                    GlStateManager.loadIdentity();
                    GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                    AbyssalFx.pass(r.getMainModel(), tex("deep_one/deep_one_mage_glow"), e, ls, lsa, age, yaw, pitch, s, true, false, 0.8F);
                }).held());
        RenderingRegistry.registerEntityRenderingHandler(HullbreakerEntity.class, Hullbreaker::new);
        RenderingRegistry.registerEntityRenderingHandler(MineGuardianEntity.class, MineGuardian::new);
        RenderingRegistry.registerEntityRenderingHandler(MineGuardianAnchorEntity.class, Anchor::new);
        RenderingRegistry.registerEntityRenderingHandler(SubmarineEntity.class, Submarine::new);
        RenderingRegistry.registerEntityRenderingHandler(WaterBoltEntity.class, Bolt::new);
        RenderingRegistry.registerEntityRenderingHandler(InkBombEntity.class, rm -> new RenderSnowball<InkBombEntity>(rm, AbyssalItems.INK_BOMB, Minecraft.getMinecraft().getRenderItem()) {
            @Override public ItemStack getStackToRender(InkBombEntity e) { return e.stack(); }
        });
        RenderingRegistry.registerEntityRenderingHandler(DepthChargeEntity.class, rm -> new RenderSnowball<>(rm, AbyssalItems.DEPTH_CHARGE, Minecraft.getMinecraft().getRenderItem()));
        ClientRegistry.bindTileEntitySpecialRenderer(AltarTile.class, new Altar());
    }

    /** Ghostly: the whole worm drawn translucent and self-lit (ACRenderTypes.getGhostly), plus a soft glow halo. */
    static class Gossamer extends Mob<GossamerWormEntity> {
        Gossamer(RenderManager rm) { super(rm, new GossamerWormModel(), 0.9F, "gossamer_worm"); }
        @Override
        protected void renderModel(GossamerWormEntity e, float ls, float lsa, float age, float yaw, float pitch, float scale) {
            bindEntityTexture(e);
            AbyssalFx.pass(getMainModel(), tex("gossamer_worm"), e, ls, lsa, age, yaw, pitch, scale, false, false, 0.85F);
        }
    }

    static class Hullbreaker extends Mob<HullbreakerEntity> {
        Hullbreaker(RenderManager rm) {
            super(rm, new HullbreakerModel(), 2.25F, "hullbreaker");
            // lure + eyes pulse with interest (getEyesAlphaEnabled, alpha = (sin(pulse)+1)/2)
            pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> AbyssalFx.pass(r.getMainModel(), tex("hullbreaker_glow"), e, ls, lsa, age, yaw, pitch, s, true, false,
                    (float) ((Math.sin(e.getPulseAmount(pt)) + 1F) * 0.5F) * 0.85F + 0.15F));
        }
        @Override public boolean shouldRender(HullbreakerEntity e, ICamera cam, double x, double y, double z) { return true; }
        @Override protected float getDeathMaxRotation(HullbreakerEntity e) { return 0F; }
    }

    static class MineGuardian extends Mob<MineGuardianEntity> {
        MineGuardian(RenderManager rm) {
            super(rm, new MineGuardianModel(), 0.8F, "mine_guardian");
            scale(1.5F);
            pass((r, e, ls, lsa, pt, age, yaw, pitch, s) -> {
                if (!e.isEyeClosed()) AbyssalFx.pass(r.getMainModel(), tex("mine_guardian_eye"), e, ls, lsa, age, yaw, pitch, s, true, false, 1F);
                AbyssalFx.pass(r.getMainModel(), tex("mine_guardian_explode"), e, ls, lsa, age, yaw, pitch, s, true, false, e.getExplodeProgress(pt));
            });
        }
        @Override protected ResourceLocation getEntityTexture(MineGuardianEntity e) { return tex(e.isEyeClosed() ? "mine_guardian_sleeping" : "mine_guardian"); }
        @Override
        public void doRender(MineGuardianEntity e, double x, double y, double z, float yaw, float pt) {
            super.doRender(e, x, y, z, yaw, pt);
            float scan = e.getScanProgress(pt);
            if (scan <= 0F || !e.isEntityAlive() || e.isExploding()) return;
            // searchlight from the eye (getSubmarineLights cone)
            float ticks = e.ticksExisted + pt;
            float body = e.prevRenderYawOffset + (e.renderYawOffset - e.prevRenderYawOffset) * pt;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + e.height * 0.5 + 0.3, z);
            GlStateManager.rotate(-body + (float) (Math.sin(ticks * 0.1F) * 32 * scan), 0, 1, 0);
            GlStateManager.translate(0, 0, 0.9);
            AbyssalFx.cone((float) (scan * (4 + Math.sin(ticks * 0.2F + 2)) * 1.6F), scan * scan * 1.1F, 0.55F);
            GlStateManager.popMatrix();
        }
    }

    /** Anchor block + iron chain up to its mine (MineGuardianAnchorRenderer). */
    static class Anchor extends Render<MineGuardianAnchorEntity> {
        private final MineGuardianAnchorModel model = new MineGuardianAnchorModel();
        Anchor(RenderManager rm) { super(rm); shadowSize = 0.3F; }
        @Override protected ResourceLocation getEntityTexture(MineGuardianAnchorEntity e) { return tex("mine_guardian_anchor"); }
        @Override public boolean shouldRender(MineGuardianAnchorEntity e, ICamera cam, double x, double y, double z) { return true; }
        @Override
        public void doRender(MineGuardianAnchorEntity e, double x, double y, double z, float yaw, float pt) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.35, z);
            GlStateManager.rotate(180F, 1, 0, 0);
            bindEntityTexture(e);
            model.setupAnim(e, 0, 0, 0, 0, 0);
            model.render(e, 0, 0, 0, 0, 0, 0.0625F);
            GlStateManager.popMatrix();
            MineGuardianEntity g = e.findGuardian();
            if (g == null) return;
            Vec3d from = model.getChainPosition(new Vec3d(0, 0.1, 0));
            double gx = g.prevPosX + (g.posX - g.prevPosX) * pt - (e.prevPosX + (e.posX - e.prevPosX) * pt);
            double gy = g.prevPosY + (g.posY - g.prevPosY) * pt - (e.prevPosY + (e.posY - e.prevPosY) * pt) + 0.1;
            double gz = g.prevPosZ + (g.posZ - g.prevPosZ) * pt - (e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
            chain(x + from.x, y + from.y, z + from.z, gx - from.x, gy - from.y, gz - from.z, e);
        }
    }

    /** Two crossed strips of iron-bar texture along a vector: reads as a chain from any angle. */
    static void chain(double x, double y, double z, double dx, double dy, double dz, Entity lightOf) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation("minecraft", "textures/blocks/iron_bars.png"));
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.01) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        float yaw = (float) Math.toDegrees(Math.atan2(dx, dz)), pitch = (float) Math.toDegrees(Math.asin(dy / len));
        GlStateManager.rotate(yaw, 0, 1, 0);
        GlStateManager.rotate(-pitch, 1, 0, 0);
        GlStateManager.disableCull();
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        float w = 0.09F;
        double v = len * 2;
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(-w, 0, 0).tex(0.375, 0).endVertex(); b.pos(w, 0, 0).tex(0.625, 0).endVertex(); b.pos(w, 0, len).tex(0.625, v).endVertex(); b.pos(-w, 0, len).tex(0.375, v).endVertex();
        b.pos(0, -w, 0).tex(0.375, 0).endVertex(); b.pos(0, w, 0).tex(0.625, 0).endVertex(); b.pos(0, w, len).tex(0.625, v).endVertex(); b.pos(0, -w, len).tex(0.375, v).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }

    /** Submarine: copper patina by oxidization, dents by damage, glowing buttons, floodlight glow + light cones. */
    static class Submarine extends Render<SubmarineEntity> {
        private final SubmarineModel model = new SubmarineModel();
        private static final String[] OX = {"submarine/submarine", "submarine/submarine_exposed", "submarine/submarine_weathered", "submarine/submarine_oxidized"};
        private static final String[] DMG = {"submarine/submarine_new", "submarine/submarine_low", "submarine/submarine_medium", "submarine/submarine_high", "submarine/submarine_critical"};
        Submarine(RenderManager rm) { super(rm); shadowSize = 1F; }
        @Override protected ResourceLocation getEntityTexture(SubmarineEntity e) { return tex(OX[Math.min(3, e.getOxidizationLevel())]); }
        @Override public boolean shouldRender(SubmarineEntity e, ICamera cam, double x, double y, double z) { return true; }
        @Override
        public void doRender(SubmarineEntity e, double x, double y, double z, float entityYaw, float pt) {
            float age = e.ticksExisted + pt;
            float yaw = e.getViewYRot(pt), pitch = e.getViewXRot(pt);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.5, z);
            GlStateManager.rotate(180F - yaw, 0, 1, 0);
            GlStateManager.scale(-1F, -1F, 1F);
            GlStateManager.rotate(-pitch, 1, 0, 0);
            if (e.getWaterHeight() > 0 && e.getWaterHeight() < 1.6F) {
                GlStateManager.rotate((float) (Math.sin(age * 0.1F) * 0.5F), 0, 0, 1);
                GlStateManager.rotate((float) (Math.sin(age * 0.1F + 1.3F) * 0.5F), 1, 0, 0);
            }
            model.setupAnim(e, 0, 0, age, 0, 0);
            bindEntityTexture(e);
            GlStateManager.enableRescaleNormal();
            model.renderParts(0.0625F);
            // damage / newness overlay (entityTranslucent)
            bindTexture(tex(DMG[Math.min(4, e.getDamageLevel())]));
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            model.renderParts(0.0625F);
            if (e.getDamageLevel() <= 3) {
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.disableLighting();
                AbyssalFx.fullbright(true, e);
                GlStateManager.depthMask(false);
                bindTexture(tex("submarine/submarine_buttons"));
                GlStateManager.color(1F, 1F, 1F, e.getSonarFlashAmount(pt));
                model.renderParts(0.0625F);
                if (e.areLightsOn() && e.isBeingRidden()) {
                    bindTexture(tex("submarine/submarine_glow"));
                    GlStateManager.color(1F, 1F, 1F, 1F);
                    model.renderParts(0.0625F);
                }
                GlStateManager.color(1F, 1F, 1F, 1F);
                GlStateManager.depthMask(true);
                AbyssalFx.fullbright(false, e);
                GlStateManager.enableLighting();
            }
            GlStateManager.disableBlend();
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
            Entity cam = Minecraft.getMinecraft().getRenderViewEntity();
            boolean firstPersonInside = cam != null && cam.getRidingEntity() == e && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
            if (e.areLightsOn() && e.isBeingRidden() && e.getDamageLevel() <= 3) {
                Entity first = e.getFirstPassenger();
                float lookYaw = yaw, lookPitch = pitch;
                if (first != null) {
                    float head = first.prevRotationYaw + (first.rotationYaw - first.prevRotationYaw) * pt;
                    float diff = MathHelper.clamp(MathHelper.wrapDegrees(head - yaw), -60F, 60F);
                    lookYaw = yaw + diff;
                    lookPitch = MathHelper.clamp(first.prevRotationPitch + (first.rotationPitch - first.prevRotationPitch) * pt + pitch, -60, 60);
                }
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y + 1.5, z);
                GlStateManager.rotate(-yaw, 0, 1, 0);
                GlStateManager.rotate(pitch, 1, 0, 0);
                GlStateManager.translate(0, -0.75, 2.4);
                GlStateManager.rotate(-(lookYaw - yaw), 0, 1, 0);
                GlStateManager.rotate(lookPitch - pitch, 1, 0, 0);
                for (int side = -1; side <= 1; side += 2) {
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(side * 1.1, 0, 0);
                    if (!firstPersonInside) AbyssalFx.cone(13.5F, 2.4F, 0.33F);
                    GlStateManager.popMatrix();
                }
                // lamp halos (bloom)
                AbyssalFx.beginHalos();
                GlStateManager.popMatrix();
                GlStateManager.pushMatrix();
                Vec3d lamp = new Vec3d(0, 0.75, 2.4).rotatePitch((float) Math.toRadians(-pitch)).rotateYaw((float) Math.toRadians(-yaw));
                Vec3d right = new Vec3d(1.1, 0, 0).rotateYaw((float) Math.toRadians(-yaw));
                if (!firstPersonInside) for (int side = -1; side <= 1; side += 2)
                    AbyssalFx.halo(x + lamp.x + right.x * side, y + lamp.y, z + lamp.z + right.z * side, 1.4F, 0.78F, 0.92F, 1F, 0.55F);
                AbyssalFx.endHalos();
                GlStateManager.popMatrix();
            }
            super.doRender(e, x, y, z, entityYaw, pt);
        }
    }

    /** Water bolt: a wobbling bubble with a bright core (getBubbledNoCull). */
    static class Bolt extends Render<WaterBoltEntity> {
        Bolt(RenderManager rm) { super(rm); }
        @Override protected ResourceLocation getEntityTexture(WaterBoltEntity e) { return tex("deep_one/bubble"); }
        @Override
        public void doRender(WaterBoltEntity e, double x, double y, double z, float yaw, float pt) {
            AbyssalFx.beginHalos();
            float age = e.ticksExisted + pt;
            AbyssalFx.halo(x, y + 0.3, z, 0.7F + 0.05F * MathHelper.sin(age * 0.6F), 0.45F, 0.75F, 1F, 0.8F);
            bindTexture(tex("deep_one/bubble"));
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            AbyssalFx.halo(x, y + 0.3, z, 0.4F, 1F, 1F, 1F, 0.9F);
            AbyssalFx.endHalos();
        }
    }

    /** Altar: the offered item lying on top, slid in from the side the giver stood (AbyssalAltarBlockEntityRenderer). */
    static class Altar extends TileEntitySpecialRenderer<AltarTile> {
        @Override
        public void render(AltarTile t, double x, double y, double z, float pt, int destroy, float alpha) {
            ItemStack s = t.item;
            if (s.isEmpty()) return;
            float slide = (t.prevSlide + (t.slide - t.prevSlide) * pt) * 0.2F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 1.02, z + 0.5);
            GlStateManager.rotate(-t.itemAngle, 0, 1, 0);
            GlStateManager.translate(0, 0, slide * 0.6);
            GlStateManager.rotate(90F, 1, 0, 0);
            GlStateManager.scale(0.75F, 0.75F, 0.75F);
            RenderItem ri = Minecraft.getMinecraft().getRenderItem();
            ri.renderItem(s, ItemCameraTransforms.TransformType.FIXED);
            GlStateManager.popMatrix();
        }
    }

}
