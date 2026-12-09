package com.pride.alexscaves.potion;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

/** Client side of Deepsight (fog pushed back in water/acid/lava, 1 s fade-in) and Bubbled (bubble around the body + first person). */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class ACEffectsClient {
    private static final ResourceLocation BUBBLE = new ResourceLocation(AlexsCaves.MODID, "textures/entity/deep_one/bubble.png");
    private static int deepsightTicks, prevDeepsightTicks;

    private ACEffectsClient() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        prevDeepsightTicks = deepsightTicks;
        PotionEffect d = mc.player == null ? null : mc.player.getActivePotionEffect(ACEffects.DEEPSIGHT);
        deepsightTicks = d == null ? 0 : Math.min(20, Math.min(deepsightTicks + 1, d.getDuration()));
    }

    /** Upstream DeepsightEffect.getIntensity: 0..1 over the first second. */
    public static float deepsight(float pt) { return (prevDeepsightTicks + (deepsightTicks - prevDeepsightTicks) * pt) * 0.05F; }

    /** Runs after the biome/acid fog handlers (they are LOW / LOWEST-registered earlier) and scales their density. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void fog(EntityViewRenderEvent.FogDensity e) {
        float f = deepsight((float) e.getRenderPartialTicks());
        if (f <= 0) return;
        Material m = e.getState().getMaterial();
        boolean fluid = m.isLiquid() || e.getState().getBlock().getRegistryName() != null && e.getState().getBlock().getRegistryName().getResourcePath().contains("magma");
        if (!fluid) return;
        if (!e.isCanceled()) { GlStateManager.setFog(GlStateManager.FogMode.EXP); e.setDensity(m == Material.LAVA ? 2F : 0.1F); e.setCanceled(true); }
        e.setDensity(e.getDensity() / (1F + 1.5F * f));
    }

    @SubscribeEvent
    public static void renderLiving(RenderLivingEvent.Post<EntityLivingBase> e) {
        EntityLivingBase l = e.getEntity();
        if (!l.isPotionActive(ACEffects.BUBBLED) || !l.isEntityAlive()) return;
        float size = (float) Math.ceil(Math.max(l.height, l.width)) * 1.1F;
        double y = e.getY() + 0.1 + size * 0.5 / 1.1;
        Minecraft.getMinecraft().getTextureManager().bindTexture(BUBBLE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(e.getX(), y, e.getZ());
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.color(1F, 1F, 1F, 1F);
        cube(size);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static void cube(float s) {
        float h = s / 2;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        float[][] faces = {
                {-h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h}, {-h, -h, h, -h, h, h, h, h, h, h, -h, h},
                {-h, -h, -h, -h, h, -h, -h, h, h, -h, -h, h}, {h, -h, -h, h, -h, h, h, h, h, h, h, -h},
                {-h, h, -h, h, h, -h, h, h, h, -h, h, h}, {-h, -h, -h, -h, -h, h, h, -h, h, h, -h, -h}};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (float[] f : faces) for (int i = 0; i < 4; i++) b.pos(f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).tex(uv[i][0], uv[i][1]).endVertex();
        Tessellator.getInstance().draw();
    }

    /** Jelly beans are tinted with their potion colour (upstream JellyBeanItem.getBeanColor, incl. the "Rainbow" tag). */
    @SubscribeEvent
    public static void colors(net.minecraftforge.client.event.ColorHandlerEvent.Item e) {
        net.minecraft.item.Item bean = net.minecraft.item.Item.REGISTRY.getObject(new ResourceLocation(AlexsCaves.MODID, "jelly_bean"));
        if (bean == null) return;
        e.getItemColors().registerItemColorHandler((stack, tint) -> {
            if (tint != 0) return -1;
            if (stack.hasTagCompound() && stack.getTagCompound().getBoolean("Rainbow")) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000F, 1F, 0.8F);
            return net.minecraft.potion.PotionUtils.getColor(stack);
        }, bean);
    }

    /** First person: you look out through the bubble (upstream renderBubbledFirstPerson). */
    @SubscribeEvent
    public static void overlay(RenderGameOverlayEvent.Pre e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL || mc.player == null || mc.gameSettings.thirdPersonView != 0 || !mc.player.isPotionActive(ACEffects.BUBBLED)) return;
        ScaledResolution r = e.getResolution();
        mc.getTextureManager().bindTexture(BUBBLE);
        GlStateManager.enableBlend();
        GlStateManager.color(1F, 1F, 1F, 0.6F);
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, r.getScaledWidth(), r.getScaledHeight(), r.getScaledWidth(), r.getScaledHeight());
        GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
