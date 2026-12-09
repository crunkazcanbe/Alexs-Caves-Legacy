package com.pride.alexscaves.tech;

import com.mojang.authlib.GameProfile;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.fx.FX;
import com.pride.alexscaves.client.fx.LightningBolt;
import com.pride.alexscaves.client.model.BoundroidModel;
import com.pride.alexscaves.client.model.FloaterModel;
import com.pride.alexscaves.client.model.QuarryGrinderModel;
import com.pride.alexscaves.client.model.QuarrySmasherModel;
import com.pride.alexscaves.client.model.SirenLightModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Renderers / client effects of the tech content. */
public final class TechClient {
    private TechClient() {}
    private static final Random RAND = new Random();
    static ResourceLocation tex(String n) { return new ResourceLocation(AlexsCaves.MODID, "textures/entity/" + n + ".png"); }

    public static void preInit() {
        TechContent.FX = new TechContent.Fx() {
            @Override public void quarryBorder(double x, double y, double z, double tx, double ty, double tz) {
                Vec3d f = new Vec3d(x, y, z), t = new Vec3d(tx, ty, tz);
                new LightningBolt(0.015F, 0.025F, 0F, 0F, 0.71F, 0.76F, 0.95F, 0.3F, 0.7F, f, t, Math.max(1, (int) (4 * t.subtract(f).lengthVector()))).size(0.1F + RAND.nextFloat() * 0.1F).lifespan(5).spawn();
            }
            @Override public void maglev(double x, double y, double z, double tx, double ty, double tz) { LightningBolt.shield(new Vec3d(x, y, z), new Vec3d(tx, ty, tz), true).spawn(); }
        };
        ClientRegistry.bindTileEntitySpecialRenderer(TechTiles.Projector.class, new ProjectorRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(TechTiles.Siren.class, new SirenRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(TechTiles.QuarryTile.class, new QuarryRenderer());
        RenderingRegistry.registerEntityRenderingHandler(QuarrySmasherEntity.class, SmasherRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(MovingBlocksEntity.MovingMetal.class, BlocksRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(MovingBlocksEntity.Crushed.class, BlocksRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(FloaterEntity.class, FloaterRenderer::new);
        Item.getItemFromBlock(TechBlocks.SIREN_LIGHT).setTileEntityItemStackRenderer(new TileEntityItemStackRenderer() {
            final SirenLightModel model = new SirenLightModel();
            @Override public void renderByItem(ItemStack s, float pt) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(0.5F, 1.5F, 0.5F);
                GlStateManager.rotate(180, 1, 0, 0);
                model.setupAnim(null, 0, 0, 0, 0, 0);
                Minecraft.getMinecraft().getTextureManager().bindTexture(tex("siren_light"));
                GlStateManager.disableCull();
                model.renderParts(0.0625F);
                Minecraft.getMinecraft().getTextureManager().bindTexture(tex("siren_light_color"));
                GlStateManager.enableBlend();
                GlStateManager.color(0F, 1F, 0F, 1F);
                model.renderParts(0.0625F);
                GlStateManager.color(1F, 1F, 1F, 1F);
                GlStateManager.disableBlend();
                GlStateManager.enableCull();
                GlStateManager.popMatrix();
            }
        });
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    // ------------------------------------------------------------------ hologram projector
    static class ProjectorRenderer extends TileEntitySpecialRenderer<TechTiles.Projector> {
        private final Map<UUID, Entity> fakePlayers = new HashMap<>();

        @Override
        public void render(TechTiles.Projector t, double x, double y, double z, float pt, int destroy, float alpha) {
            float amount = t.switchAmount(pt);
            if (amount <= 0 || t.entityTag == null) return;
            Minecraft mc = Minecraft.getMinecraft();
            Entity holo = t.getDisplayEntity();
            float ticks = t.tickCount + pt;
            float bob1 = (float) Math.sin(ticks * 0.05F + amount) * 0.1F, bob2 = (float) Math.cos(ticks * 0.05F + amount) * 0.1F;
            float length = (1F + bob1) * amount;
            float width = ((holo == null ? 0.8F : holo.width) + bob2) * amount;
            float camYaw = mc.getRenderManager().playerViewY;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
            FX.beginAdditive(false);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            // glowing pad on the lens
            GlStateManager.pushMatrix();
            GlStateManager.translate(-0.5F, -0.235F, -0.5F);
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            float a0 = amount * 150 / 255F, s0 = 0.125F, s1 = 0.875F;
            b.pos(s0, 0, s1).color(220 / 255F, 220 / 255F, 1F, a0).endVertex(); b.pos(s1, 0, s1).color(220 / 255F, 220 / 255F, 1F, a0).endVertex();
            b.pos(s1, 0, s0).color(220 / 255F, 220 / 255F, 1F, a0).endVertex(); b.pos(s0, 0, s0).color(220 / 255F, 220 / 255F, 1F, a0).endVertex();
            Tessellator.getInstance().draw();
            GlStateManager.popMatrix();
            // light cone toward the hologram, facing the camera
            GlStateManager.pushMatrix();
            GlStateManager.translate(0F, -0.2F, 0F);
            GlStateManager.rotate(180 - camYaw, 0, 1, 0);
            float hw = 0.8660254F * width;
            b.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            b.pos(0, 0, 0).color(1F, 1F, 1F, 230 / 255F).endVertex();
            b.pos(-hw, length, 0).color(0F, 0F, 1F, 0F).endVertex();
            b.pos(hw, length, 0).color(0F, 0F, 1F, 0F).endVertex();
            Tessellator.getInstance().draw();
            GlStateManager.popMatrix();
            FX.endAdditive();
            // the hologram itself: cyan channels only, additive, flickering scan alpha (stands in for the hologram shader)
            GlStateManager.translate(0F, -0.2F + length, 0F);
            GlStateManager.scale(1F, amount, 1F);
            GlStateManager.rotate(-t.rotation(pt), 0, 1, 0);
            GlStateManager.colorMask(false, true, true, true);
            GlStateManager.enableBlend();
            float flicker = 0.55F + 0.1F * MathHelper.sin(ticks * 0.9F) + (RAND.nextInt(40) == 0 ? -0.25F : 0F);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            GlStateManager.color(1F, 1F, 1F, flicker);
            try {
                if (t.isPlayer()) renderPlayer(t, pt, flicker);
                else if (holo != null) {
                    holo.ticksExisted = t.tickCount;
                    mc.getRenderManager().renderEntity(holo, 0, 0, 0, 0F, pt, false);
                }
            } catch (Exception ignored) {
            }
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.popMatrix();
        }

        private void renderPlayer(TechTiles.Projector t, float pt, float a) {
            Minecraft mc = Minecraft.getMinecraft();
            UUID id = t.playerUUID();
            if (id == null) return;
            NetworkPlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
            String type = info == null ? DefaultPlayerSkin.getSkinType(id) : info.getSkinType();
            ResourceLocation skin = info == null ? DefaultPlayerSkin.getDefaultSkin(id) : info.getLocationSkin();
            RenderPlayer r = mc.getRenderManager().getSkinMap().get(type);
            if (r == null) return;
            ModelBiped m = r.getMainModel();
            Entity pose = fakePlayers.computeIfAbsent(id, u -> new net.minecraft.client.entity.EntityOtherPlayerMP(mc.world, new GameProfile(u, t.playerName())));
            m.isChild = false; m.isSneak = false; m.swingProgress = 0;
            m.rightArmPose = ModelBiped.ArmPose.EMPTY; m.leftArmPose = ModelBiped.ArmPose.EMPTY;
            bindTexture(skin);
            GlStateManager.pushMatrix();
            GlStateManager.scale(-1F, -1F, 1F);
            GlStateManager.translate(0F, -1.501F, 0F);
            GlStateManager.disableCull();
            GlStateManager.color(1F, 1F, 1F, a);
            m.render(pose, 0, 0, t.tickCount + pt, 0, 0, 0.0625F);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }

        @Override public boolean isGlobalRenderer(TechTiles.Projector t) { return true; }
    }

    // ------------------------------------------------------------------ siren light
    static class SirenRenderer extends TileEntitySpecialRenderer<TechTiles.Siren> {
        private final SirenLightModel model = new SirenLightModel();

        @Override
        public void render(TechTiles.Siren t, double x, double y, double z, float pt, int destroy, float alpha) {
            IBlockState s = t.getWorld().getBlockState(t.getPos());
            if (!(s.getBlock() instanceof TechBlocks.SirenLight)) return;
            EnumFacing dir = s.getValue(TechBlocks.SirenLight.FACING);
            boolean powered = s.getValue(TechBlocks.SirenLight.POWERED);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
            switch (dir) {
                case DOWN: GlStateManager.rotate(180, 1, 0, 0); break;
                case NORTH: GlStateManager.rotate(-90, 1, 0, 0); break;
                case SOUTH: GlStateManager.rotate(90, 1, 0, 0); break;
                case WEST: GlStateManager.rotate(90, 0, 0, 1); break;
                case EAST: GlStateManager.rotate(-90, 0, 0, 1); break;
                default: break;
            }
            GlStateManager.translate(0, 1.0, 0);
            GlStateManager.rotate(180, 0, 0, 1);
            int c = t.getColor();
            float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, b = (c & 255) / 255F;
            float rot = t.sirenRotation(pt);
            model.setupAnim(null, rot, 0, 0, 0, 0);
            bindTexture(tex("siren_light"));
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            // coloured glass (lit when powered)
            bindTexture(tex("siren_light_color"));
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            int prevX = (int) OpenGlHelper.lastBrightnessX, prevY = (int) OpenGlHelper.lastBrightnessY;
            if (powered) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            GlStateManager.color(r, g, b, 1F);
            model.renderParts(0.0625F);
            GlStateManager.color(1F, 1F, 1F, 1F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
            GlStateManager.disableBlend();
            // two rotating light beams (model space y-down: lamp at y = -1.125 from the model origin)
            float f = t.onProgress(pt);
            if (f > 0) {
                float length = f * 1.25F, width = f * f * 0.5F, hw = 0.8660254F * width;
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, 1.125F, 0);
                GlStateManager.rotate(rot + 90, 0, 1, 0);
                FX.beginAdditive(false);
                BufferBuilder bb = Tessellator.getInstance().getBuffer();
                for (int side = 0; side < 2; side++) {
                    GlStateManager.pushMatrix();
                    GlStateManager.rotate(side == 0 ? -90 : 90, 0, 0, 1);
                    bb.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
                    bb.pos(0, 0, 0).color(r, g, b, 1F).endVertex();
                    bb.pos(-hw, length, 0).color(r, g, b, 0F).endVertex();
                    bb.pos(hw, length, 0).color(r, g, b, 0F).endVertex();
                    Tessellator.getInstance().draw();
                    GlStateManager.popMatrix();
                }
                FX.endAdditive();
                GlStateManager.popMatrix();
            }
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
        @Override public boolean isGlobalRenderer(TechTiles.Siren t) { return true; }
    }

    // ------------------------------------------------------------------ quarry grinder
    static class QuarryRenderer extends TileEntitySpecialRenderer<TechTiles.QuarryTile> {
        private final QuarryGrinderModel model = new QuarryGrinderModel();
        @Override
        public void render(TechTiles.QuarryTile t, double x, double y, double z, float pt, int destroy, float alpha) {
            IBlockState s = t.getWorld().getBlockState(t.getPos());
            if (!(s.getBlock() instanceof TechBlocks.Quarry)) return;
            EnumFacing dir = s.getValue(TechBlocks.Quarry.FACING);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
            // Direction.getRotation of the opposite face: the grinder sticks out of the front face
            GlStateManager.rotate(-dir.getHorizontalAngle(), 0, 1, 0);
            GlStateManager.rotate(90, 1, 0, 0);
            GlStateManager.translate(0, 1.0, 0);
            GlStateManager.rotate(180, 0, 0, 1);
            model.setupAnim(null, t.grindRotation(pt), 0, 0, 0, 0);
            bindTexture(tex("quarry_grinder"));
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
    }

    // ------------------------------------------------------------------ quarry smasher
    static class SmasherRenderer extends Render<QuarrySmasherEntity> {
        private final QuarrySmasherModel model = new QuarrySmasherModel();
        private final BoundroidModel head = new BoundroidModel();
        SmasherRenderer(RenderManager rm) { super(rm); shadowSize = 0.5F; }

        @Override
        public void doRender(QuarrySmasherEntity e, double x, double y, double z, float yaw, float pt) {
            float age = e.ticksExisted + pt;
            float inactive = e.getInactiveProgress(pt), still = e.getHeadGroundProgress(pt);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.5, z);
            GlStateManager.rotate(180, 1, 0, 0);
            model.setupAnim(e, 0, 0, age, 0, 0);
            bindTexture(tex("quarry_smasher"));
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            if (inactive < 1F) {
                bindTexture(tex("quarry_smasher_glow"));
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.disableLighting();
                int px = (int) OpenGlHelper.lastBrightnessX, py = (int) OpenGlHelper.lastBrightnessY;
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
                GlStateManager.color(1F, 1F, 1F, 1F - inactive);
                model.renderParts(0.0625F);
                GlStateManager.color(1F, 1F, 1F, 1F);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, px, py);
                GlStateManager.enableLighting();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
            }
            GlStateManager.enableCull();
            GlStateManager.popMatrix();

            Vec3d me = new Vec3d(e.prevPosX + (e.posX - e.prevPosX) * pt, e.prevPosY + (e.posY - e.prevPosY) * pt, e.prevPosZ + (e.posZ - e.prevPosZ) * pt);
            Vec3d h = e.prevHead.add(e.head.subtract(e.prevHead).scale(pt));
            if (!e.isInactive() && e.lastMiningArea != null && !Minecraft.getMinecraft().isGamePaused() && RAND.nextInt(2) == 0) {
                net.minecraft.util.math.AxisAlignedBB a = e.lastMiningArea;
                double[][] c = {{a.minX + 0.5, a.minZ + 0.5, -0.7, -0.7}, {a.maxX + 0.5, a.minZ + 0.5, 0.7, -0.7}, {a.minX + 0.5, a.maxZ + 0.5, -0.7, 0.7}, {a.maxX + 0.5, a.maxZ + 0.5, 0.7, 0.7}};
                for (double[] k : c) {
                    Vec3d from = new Vec3d(k[0], a.minY + 0.5, k[1]), to = me.addVector(k[2], 0.8, k[3]);
                    int seg = MathHelper.clamp((int) Math.ceil(0.3 * Math.sqrt(from.x * from.x + from.z * from.z) % 30), 3, 30);
                    new LightningBolt(0F, 0.01F, 0.3F, 0.6F, 0.71F, 0.76F, 0.95F, 0.3F, 0F, from, to, seg).size(0.3F).lifespan(1).spawn();
                }
            }
            if (e.ticksExisted > 0) {
                Vec3d off = h.subtract(me);
                GlStateManager.pushMatrix();
                GlStateManager.translate(x + off.x, y + off.y + 1.5, z + off.z);
                GlStateManager.rotate(180, 1, 0, 0);
                head.animateForQuarry(age, Math.max(still, inactive));
                bindTexture(tex("boundroid_quarry"));
                GlStateManager.disableCull();
                head.renderParts(0.0625F);
                GlStateManager.enableCull();
                GlStateManager.popMatrix();
                // chain from the frame down to the head
                double cx = off.x, cy = off.y - 0.25 + 0.75, cz = off.z;
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y - 0.75 + 0.75, z);
                GlStateManager.disableTexture2D(); GL11.glDisable(GL11.GL_TEXTURE_2D);
                GlStateManager.disableLighting();
                BufferBuilder b = Tessellator.getInstance().getBuffer();
                double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
                int links = Math.max(1, (int) (len / 0.25));
                GL11.glLineWidth(4F);
                b.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
                for (int i = 0; i < links; i++) {
                    double f0 = i / (double) links, f1 = (i + 0.7) / links;
                    float col = i % 2 == 0 ? 0.35F : 0.5F;
                    b.pos(cx * f0, cy * f0, cz * f0).color(col, col, col + 0.05F, 1F).endVertex();
                    b.pos(cx * f1, cy * f1, cz * f1).color(col, col, col + 0.05F, 1F).endVertex();
                }
                Tessellator.getInstance().draw();
                GlStateManager.resetColor();
                GL11.glLineWidth(1F);
                GlStateManager.enableLighting();
                GlStateManager.enableTexture2D(); GL11.glEnable(GL11.GL_TEXTURE_2D);
                GlStateManager.popMatrix();
            }
            super.doRender(e, x, y, z, yaw, pt);
        }
        @Override protected ResourceLocation getEntityTexture(QuarrySmasherEntity e) { return tex("quarry_smasher"); }
        @Override public boolean shouldRender(QuarrySmasherEntity e, net.minecraft.client.renderer.culling.ICamera cam, double x, double y, double z) { return true; }
    }

    // ------------------------------------------------------------------ moving / crushed blocks
    static class BlocksRenderer extends Render<MovingBlocksEntity> {
        BlocksRenderer(RenderManager rm) { super(rm); shadowSize = 0; }
        @Override
        public void doRender(MovingBlocksEntity e, double x, double y, double z, float yaw, float pt) {
            BlockRendererDispatcher brd = Minecraft.getMinecraft().getBlockRendererDispatcher();
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y - 0.5, z);
            if (e instanceof MovingBlocksEntity.Crushed) {
                MovingBlocksEntity.Crushed c = (MovingBlocksEntity.Crushed) e;
                float crush = c.prevCrush + (c.crush - c.prevCrush) * pt;
                GlStateManager.scale(1F + crush * 0.2F, Math.max(0.05F, 1F - crush), 1F + crush * 0.2F);
            }
            for (int i = 0; i < e.states.size(); i++) {
                IBlockState st = e.states.get(i);
                if (st.getRenderType() != EnumBlockRenderType.MODEL) continue;
                BlockPos o = e.offsets.get(i);
                GlStateManager.pushMatrix();
                GlStateManager.translate(o.getX() - 0.5, o.getY(), o.getZ() + 0.5);
                brd.renderBlockBrightness(st, e.world.getLightBrightness(new BlockPos(e).add(o)));
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
            super.doRender(e, x, y, z, yaw, pt);
        }
        @Override protected ResourceLocation getEntityTexture(MovingBlocksEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
    }

    // ------------------------------------------------------------------ floater
    static class FloaterRenderer extends Render<FloaterEntity> {
        private final FloaterModel model = new FloaterModel();
        FloaterRenderer(RenderManager rm) { super(rm); shadowSize = 0.4F; }
        @Override
        public void doRender(FloaterEntity e, double x, double y, double z, float yaw, float pt) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.5, z);
            GlStateManager.rotate(180, 1, 0, 0);
            model.setupAnim(e, 0, 0, e.ticksExisted + pt, 0, 0);
            bindTexture(tex("floater"));
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableCull();
            model.renderParts(0.0625F);
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            super.doRender(e, x, y, z, yaw, pt);
        }
        @Override protected ResourceLocation getEntityTexture(FloaterEntity e) { return tex("floater"); }
    }

    // ------------------------------------------------------------------ polarity armor trim layer
    static class TrimLayer implements LayerRenderer<EntityLivingBase> {
        private static final ResourceLocation PAT = new ResourceLocation(AlexsCaves.MODID, "textures/trims/models/armor/polarity.png");
        private static final ResourceLocation PAT_LEGS = new ResourceLocation(AlexsCaves.MODID, "textures/trims/models/armor/polarity_leggings.png");
        private final RenderLivingBase<?> renderer;
        private final ModelBiped outer = new ModelBiped(1.0F), inner = new ModelBiped(0.5F);
        TrimLayer(RenderLivingBase<?> r) { renderer = r; }

        @Override
        public void doRenderLayer(EntityLivingBase e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float scale) {
            for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.FEET, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.HEAD}) {
                ItemStack s = e.getItemStackFromSlot(slot);
                if (s.isEmpty() || !s.hasTagCompound() || !s.getTagCompound().hasKey("Trim")) continue;
                ModelBiped m = slot == EntityEquipmentSlot.LEGS ? inner : outer;
                m.setModelAttributes(renderer.getMainModel());
                m.setLivingAnimations(e, limbSwing, limbSwingAmount, pt);
                m.setVisible(false);
                switch (slot) {
                    case HEAD: m.bipedHead.showModel = true; m.bipedHeadwear.showModel = true; break;
                    case CHEST: m.bipedBody.showModel = true; m.bipedRightArm.showModel = true; m.bipedLeftArm.showModel = true; break;
                    case LEGS: m.bipedBody.showModel = true; m.bipedRightLeg.showModel = true; m.bipedLeftLeg.showModel = true; break;
                    default: m.bipedRightLeg.showModel = true; m.bipedLeftLeg.showModel = true; break;
                }
                int c = TrimRecipe.color(s.getTagCompound().getCompoundTag("Trim").getString("material"));
                Minecraft.getMinecraft().getTextureManager().bindTexture(slot == EntityEquipmentSlot.LEGS ? PAT_LEGS : PAT);
                GlStateManager.enablePolygonOffset();
                GlStateManager.doPolygonOffset(-1F, -10F);
                GlStateManager.color((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, 1F);
                m.render(e, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
                GlStateManager.color(1F, 1F, 1F, 1F);
                GlStateManager.doPolygonOffset(0F, 0F);
                GlStateManager.disablePolygonOffset();
            }
        }
        @Override public boolean shouldCombineTextures() { return false; }
    }

    // ------------------------------------------------------------------ events
    public static class Events {
        private final Set<RenderLivingBase<?>> layered = new HashSet<>();

        @SubscribeEvent
        public void renderLiving(RenderLivingEvent.Pre<?> e) {
            RenderLivingBase<?> r = e.getRenderer();
            if (layered.add(r) && r.getMainModel() instanceof ModelBiped) r.addLayer(new TrimLayer(r));
        }

        @SubscribeEvent
        public void clientTick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayerSP p = mc.player;
            if (p == null || mc.world == null || mc.isGamePaused()) return;
            // scaffolding: jump climbs, sneak descends, otherwise slow fall (1.14 scaffolding feel)
            BlockPos feet = new BlockPos(p.posX, p.posY + 0.01, p.posZ);
            if (mc.world.getBlockState(feet).getBlock() instanceof TechBlocks.Scaffolding && !p.capabilities.isFlying) {
                if (mc.gameSettings.keyBindJump.isKeyDown()) p.motionY = 0.2;
                else if (p.isSneaking()) p.motionY = -0.15;
                else if (p.motionY < -0.15) p.motionY = -0.15;
                p.fallDistance = 0;
            }
            // maglev sparks between the rail and hovering carts
            if (mc.world.getTotalWorldTime() % 2 == 0) {
                for (EntityMinecart c : mc.world.getEntitiesWithinAABB(EntityMinecart.class, p.getEntityBoundingBox().grow(32))) {
                    BlockPos rail = TechContent.Maglev.railBelow(mc.world, c);
                    if (rail == null || RAND.nextFloat() >= 0.4F) continue;
                    TechContent.FX.maglev(rail.getX() + 0.5 + RAND.nextFloat() - 0.5, rail.getY() + 0.1, rail.getZ() + 0.5 + RAND.nextFloat() - 0.5,
                            c.posX + c.motionX + RAND.nextFloat() - 0.5, c.posY + 0.2, c.posZ + c.motionZ + RAND.nextFloat() - 0.5);
                }
            }
        }
    }
}
