package com.pride.alexscaves.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.magnet.MagneticWalking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Upside-down view while walking on a magnetic ceiling (the original rolls the camera to the attachment face):
 * camera rolls 180 degrees, mouse and strafe are mirrored so controls stay screen-relative, and players hang
 * flipped around their facing axis.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class MagneticWalkingClient {
    private MagneticWalkingClient() {}

    private static float yaw0, pitch0;
    private static boolean frameStart;

    @SubscribeEvent
    public static void renderTick(TickEvent.RenderTickEvent e) {
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (e.phase != TickEvent.Phase.START || p == null) return;
        yaw0 = p.rotationYaw; pitch0 = p.rotationPitch; frameStart = true;
    }

    @SubscribeEvent
    public static void camera(EntityViewRenderEvent.CameraSetup e) {
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (p == null || e.getEntity() != p) return;
        float f = MagneticWalking.flip(p, (float) e.getRenderPartialTicks());
        if (f <= 0) return;
        if (frameStart && f > 0.5F) {
            // mirror this frame's mouse turn: on a rolled screen "right" is world-left
            float dy = p.rotationYaw - yaw0, dp = p.rotationPitch - pitch0;
            float np = MathHelper.clamp(pitch0 - dp, -90F, 90F);
            p.rotationYaw -= 2 * dy; p.prevRotationYaw -= 2 * dy;
            p.prevRotationPitch += np - p.rotationPitch; p.rotationPitch = np;
            e.setYaw(e.getYaw() - 2 * dy);
            e.setPitch(e.getPitch() - 2 * dp);
        }
        frameStart = false;
        e.setRoll(e.getRoll() + 180F * smooth(f));
    }

    @SubscribeEvent
    public static void input(InputUpdateEvent e) {
        if (MagneticWalking.flip(e.getEntityPlayer(), 1F) > 0.5F) e.getMovementInput().moveStrafe = -e.getMovementInput().moveStrafe;
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public static void renderPre(RenderPlayerEvent.Pre e) {
        EntityPlayer p = e.getEntityPlayer();
        float f = MagneticWalking.flip(p, e.getPartialRenderTick());
        GlStateManager.pushMatrix();
        if (f <= 0) return;
        float yaw = p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * e.getPartialRenderTick();
        double cy = e.getY() + p.height * 0.5;
        GlStateManager.translate(e.getX(), cy, e.getZ());
        float rad = yaw * 0.017453292F;
        GlStateManager.rotate(180F * smooth(f), -MathHelper.sin(rad), 0, MathHelper.cos(rad));
        GlStateManager.translate(-e.getX(), -cy, -e.getZ());
    }

    @SubscribeEvent
    public static void renderPost(RenderPlayerEvent.Post e) { GlStateManager.popMatrix(); }

    private static float smooth(float f) { return f * f * (3 - 2 * f); }
}
