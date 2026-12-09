package com.pride.alexscaves.client.particle;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.TubeWormModel;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

/** TubeWormParticle: worms poke out of tube worm blocks under water and tuck back in when a mob comes within 5 blocks. */
public class TubeWormFx extends Particle {
    private static final ResourceLocation TEX = new ResourceLocation(AlexsCaves.MODID, "textures/particle/tube_worm.png");
    private static TubeWormModel MODEL;
    private static final Set<BlockPos> ACTIVE = new HashSet<>();
    private final BlockPos pos;
    private int scareCooldown;
    private float tuck = 1, prevTuck = 1, yRot, offset;
    private boolean scared;

    public static void spawnAt(World w, BlockPos p) {
        if (ACTIVE.contains(p)) return;
        ACTIVE.add(p.toImmutable());
        Minecraft.getMinecraft().effectRenderer.addEffect(new TubeWormFx(w, p.toImmutable()));
    }

    /** Water above and not a solid block on top (TubeWormBlock.canSupportWormAt). */
    public static boolean canSupport(World w, BlockPos p) {
        return w.getBlockState(p.up()).getMaterial() == Material.WATER;
    }

    private TubeWormFx(World w, BlockPos p) {
        super(w, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 0, 0);
        pos = p;
        particleGravity = 0;
        motionX = motionY = motionZ = 0;
        particleMaxAge = 90 + rand.nextInt(50);
        offset = (float) (((p.getX() * 31 + p.getY() * 17 + p.getZ() * 13) & 255) / 255.0);
        scareCooldown = 5 + rand.nextInt(10);
        yRot = (2 + rand.nextInt(3)) * 90F;
    }

    @Override public int getFXLayer() { return 3; }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        prevTuck = tuck;
        if (scareCooldown-- <= 0) {
            scareCooldown = 10 + rand.nextInt(10);
            scared = !world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(pos).grow(5, 1.5, 5).offset(0, 0.75, 0)).isEmpty();
        }
        float target = scared || particleAge >= particleMaxAge - 10 || !canSupport(world, pos) ? 1F : 0F;
        if (tuck < target) tuck = Math.min(target, tuck + 0.1F);
        if (tuck > target) tuck = Math.max(target, tuck - 0.1F);
        if (!canSupport(world, pos) || world.getBlockState(pos).getBlock().getRegistryName() == null
                || !world.getBlockState(pos).getBlock().getRegistryName().getResourcePath().equals("tube_worm")) setExpired();
    }

    @Override
    public void setExpired() { super.setExpired(); ACTIVE.remove(pos); }

    @Override
    public void renderParticle(BufferBuilder unused, Entity cam, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (MODEL == null) MODEL = new TubeWormModel();
        float t = prevTuck + (tuck - prevTuck) * pt;
        if (t >= 0.999F) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(posX - interpPosX, posY - interpPosY + 1, posZ - interpPosZ);
        GlStateManager.scale(-1F, -1F, 1F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        int light = world.getCombinedLight(pos.up(), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16);
        GlStateManager.color(1F, 1F, 1F, 1F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEX);
        MODEL.animateParticle(particleAge, t, offset, yRot, pt);
        MODEL.renderParts(0.0625F);
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        GlStateManager.enableBlend();
        Minecraft.getMinecraft().getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
    }
}
