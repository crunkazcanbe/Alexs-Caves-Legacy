package com.pride.alexscaves.magnet;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACBlocks;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Magnetic ceiling walking (MagnetUtil.tickMagnetism attach logic): with metal boots on, a player who touches scarlet
 * neodymium overhead (node, pillar, block = the original's magnetic_attachables) sticks to it and walks upside down.
 * Sneak to let go, jump to push off. 1.12 has no per-entity gravity direction, so only the ceiling face is supported
 * (ponytail: walls need a rotated bounding box + movement frame; add when someone asks for wall walking).
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class MagneticWalking {
    private MagneticWalking() {}

    /** 0..1 flip progress per player (client: camera/model, server: eye height). */
    private static final Map<EntityPlayer, float[]> STATE = new WeakHashMap<>();
    private static final float EYE_FLIPPED = 0.22F;

    public static boolean isAttachable(Block b) {
        return b == ACBlocks.SCARLET_NEODYMIUM_NODE || b == ACBlocks.SCARLET_NEODYMIUM_PILLAR || b == ACBlocks.BLOCK_OF_SCARLET_NEODYMIUM;
    }

    public static boolean wantsToAttach(EntityPlayer p) {
        return !p.isSneaking() && !p.capabilities.isFlying && !p.isSpectator() && !p.isRiding() && !p.isInWater()
                && (MagnetUtil.isMagneticItem(p.getItemStackFromSlot(EntityEquipmentSlot.FEET)) || p.isPotionActive(com.pride.alexscaves.potion.ACEffects.MAGNETIZING));
    }

    /** Scarlet neodymium within reach above the head. */
    public static boolean ceilingAbove(EntityPlayer p, double reach) {
        BlockPos at = new BlockPos(p.posX, p.getEntityBoundingBox().maxY + reach, p.posZ);
        return isAttachable(p.world.getBlockState(at).getBlock());
    }

    /** [0] progress, [1] previous progress, [2] attached flag, [3] push-off cooldown. */
    public static float[] state(EntityPlayer p) { return STATE.computeIfAbsent(p, k -> new float[4]); }

    public static boolean isAttached(EntityPlayer p) { float[] s = STATE.get(p); return s != null && s[2] > 0; }

    public static float flip(EntityPlayer p, float pt) { float[] s = STATE.get(p); return s == null ? 0 : s[1] + (s[0] - s[1]) * pt; }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        EntityPlayer p = e.player;
        float[] s = state(p);
        if (e.phase == TickEvent.Phase.START) {
            if (s[3] > 0) s[3]--;
            boolean attached = s[3] <= 0 && wantsToAttach(p) && ceilingAbove(p, s[2] > 0 ? 0.6 : 0.35);
            s[2] = attached ? 1 : 0;
            s[1] = s[0];
            s[0] = Math.max(0F, Math.min(1F, s[0] + (attached ? 0.2F : -0.2F)));
            if (attached) {
                // hold against the magnet and walk with ground speed (travel() uses onGround for friction/speed)
                p.motionY = 0.1D;
                p.onGround = true;
                p.fallDistance = 0;
                if (p instanceof EntityPlayerMP) {
                    NetHandlerPlayServer c = ((EntityPlayerMP) p).connection;
                    if (c != null) ObfuscationReflectionHelper.setPrivateValue(NetHandlerPlayServer.class, c, 0, "field_147365_f");
                }
            }
            float eye = p.getDefaultEyeHeight() + (EYE_FLIPPED - p.getDefaultEyeHeight()) * s[0];
            if (s[0] > 0 || p.eyeHeight != p.getDefaultEyeHeight()) p.eyeHeight = eye;
        } else if (s[2] > 0 && p.motionY > 0.3D) {
            // jumped: push off the ceiling (MagnetUtil.postMagnetJump)
            p.motionY = -0.5D;
            s[2] = 0;
            s[3] = 10;
        }
    }
}
