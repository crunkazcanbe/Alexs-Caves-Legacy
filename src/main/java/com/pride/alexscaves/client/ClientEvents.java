package com.pride.alexscaves.client;

import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.entity.SauropodBaseEntity;
import com.pride.alexscaves.entity.TremorsaurusEntity;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACPotions;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Random;

/**
 * Cave biome atmosphere (ClientEvents in Alex's Caves): fog colour and distance, ambient light, biome music,
 * looping ambience + random additions, ambient particles, screen shake near stomping giants, rider keys,
 * and the stun stars over stunned mobs.
 */
public class ClientEvents {
    private CaveBiome current;
    /** 0..1 blend into the cave biome look (smooth over ~2 s like the original's biome sampling). */
    private float blend, prevBlend;
    private CaveBiome blendBiome;
    private float[] baseBrightness;
    private ISound music;
    private int musicDelay = 200;
    private AmbienceSound ambience;
    private float shake, prevShake;
    private boolean attackWasDown, specialWasDown;
    private final Random rand = new Random();

    @SubscribeEvent
    public void unload(WorldEvent.Unload e) {
        if (e.getWorld().isRemote) { CaveBiomeMap.clientSeedKnown = false; baseBrightness = null; }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null || mc.world == null || mc.isGamePaused()) return;
        current = CaveBiomeMap.get(mc.world, new BlockPos(p.posX, p.posY + p.getEyeHeight(), p.posZ));
        prevBlend = blend;
        if (current != null) { blendBiome = current; blend = Math.min(1F, blend + 0.025F); }
        else blend = Math.max(0F, blend - 0.025F);
        applyAmbientLight(mc);
        tickSounds(mc, p);
        tickParticles(mc, p);
        tickShake(mc, p);
        tickRiderKeys(mc, p);
    }

    // ------------------------------------------------------------ light colour (LightTextureMixin.applyACLightingColors)
    private int[] lastTinted;
    private int[] lightmapColors;
    private net.minecraft.client.renderer.texture.DynamicTexture lightmapTexture;

    /** Runs after EntityRenderer.updateLightmap in the same frame: tint the fresh lightmap by the biome light colour. */
    @SubscribeEvent
    public void lightColor(net.minecraftforge.client.event.EntityViewRenderEvent.CameraSetup e) {
        if (!ACConfig.biomeAmbientLight || blendBiome == null) return;
        float b = prevBlend + (blend - prevBlend) * (float) e.getRenderPartialTicks();
        if (b <= 0F || blendBiome.lightR == 1F && blendBiome.lightG == 1F && blendBiome.lightB == 1F) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.world.provider.getDimension() != 0) return;
        try {
            if (lightmapColors == null) {
                lightmapColors = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(net.minecraft.client.renderer.EntityRenderer.class, mc.entityRenderer, "field_78504_Q");
                lightmapTexture = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(net.minecraft.client.renderer.EntityRenderer.class, mc.entityRenderer, "field_78513_d");
            }
        } catch (Exception ex) { ACConfig.biomeAmbientLight = false; return; }
        if (lastTinted != null && java.util.Arrays.equals(lightmapColors, lastTinted)) return; // not recomputed since our last tint
        float r = 1F + (blendBiome.lightR - 1F) * b, g = 1F + (blendBiome.lightG - 1F) * b, bl = 1F + (blendBiome.lightB - 1F) * b;
        for (int i = 0; i < lightmapColors.length; i++) {
            int c = lightmapColors[i];
            int cr = Math.min(255, (int) (((c >> 16) & 255) * r)), cg = Math.min(255, (int) (((c >> 8) & 255) * g)), cb = Math.min(255, (int) ((c & 255) * bl));
            lightmapColors[i] = 0xFF000000 | cr << 16 | cg << 8 | cb;
        }
        lightmapTexture.updateDynamicTexture();
        lastTinted = lightmapColors.clone();
    }

    // ------------------------------------------------------------ light
    private void applyAmbientLight(Minecraft mc) {
        float[] table = mc.world.provider.getLightBrightnessTable();
        if (baseBrightness == null || baseBrightness.length != table.length) baseBrightness = table.clone();
        float amb = ACConfig.biomeAmbientLight && blendBiome != null ? blendBiome.ambientLight * blend : 0F;
        for (int i = 0; i < table.length; i++) {
            // ambient light lifts the dark end of the curve (Primordial Caves: 0.125 -> lit like a lost world)
            table[i] = baseBrightness[i] + (1F - baseBrightness[i]) * amb * 2.4F;
        }
    }

    // ------------------------------------------------------------ fog
    @SubscribeEvent(priority = EventPriority.LOW)
    public void fogColor(EntityViewRenderEvent.FogColors e) {
        if (!ACConfig.biomeFog || blendBiome == null) return;
        float f = (float) (prevBlend + (blend - prevBlend) * e.getRenderPartialTicks());
        if (f <= 0) return;
        boolean water = e.getState().getMaterial() == net.minecraft.block.material.Material.WATER;
        int c = water ? blendBiome.waterFogColor : blendBiome.fogColor;
        float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, b = (c & 255) / 255F;
        e.setRed(e.getRed() + (r - e.getRed()) * f);
        e.setGreen(e.getGreen() + (g - e.getGreen()) * f);
        e.setBlue(e.getBlue() + (b - e.getBlue()) * f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void fog(EntityViewRenderEvent.RenderFogEvent e) {
        if (!ACConfig.biomeFog || blendBiome == null || e.getFogMode() == 0 && false) return;
        float f = (float) (prevBlend + (blend - prevBlend) * e.getRenderPartialTicks());
        if (f <= 0 || e.getState().getMaterial().isLiquid()) return;
        float far = e.getFarPlaneDistance();
        float start = far * 0.75F;
        float nearness = 1F + (blendBiome.fogNearness - 1F) * f;
        GlStateManager.setFogStart(start * nearness);
        GlStateManager.setFogEnd(far);
    }

    @SubscribeEvent
    public void camera(EntityViewRenderEvent.CameraSetup e) {
        float s = (float) (prevShake + (shake - prevShake) * e.getRenderPartialTicks());
        if (s <= 0.01F) return;
        float t = Minecraft.getMinecraft().player.ticksExisted + (float) e.getRenderPartialTicks();
        e.setPitch(e.getPitch() + MathHelper.sin(t * 1.9F) * s * 2.5F);
        e.setYaw(e.getYaw() + MathHelper.cos(t * 2.3F) * s * 2.5F);
        e.setRoll(e.getRoll() + MathHelper.sin(t * 2.7F) * s * 1.5F);
    }

    private void tickShake(Minecraft mc, EntityPlayerSP p) {
        prevShake = shake;
        float target = 0;
        for (Entity en : mc.world.getEntitiesWithinAABB(EntityLivingBase.class, p.getEntityBoundingBox().grow(40))) {
            float dist = p.getDistance(en);
            if (en instanceof SauropodBaseEntity) {
                SauropodBaseEntity s = (SauropodBaseEntity) en;
                if (s.getAnimation() == SauropodBaseEntity.ANIMATION_STOMP && s.getAnimationTick() >= 28 && s.getAnimationTick() <= 40) target = Math.max(target, 1F - dist / 40F);
                if (!s.isChild() && s.getWalkAnimSpeed(1F) > 0.3F && s.getLegSlamAmount(2F, 0.333F) < 0.1F) target = Math.max(target, 0.25F * (1F - dist / 30F));
                target = Math.max(target, Math.min(1F, s.getScreenShake(1F) * 0.25F) * (1F - dist / 48F));
            } else if (en instanceof TremorsaurusEntity && ((TremorsaurusEntity) en).getScreenShakeAmount(1F) > 0) {
                target = Math.max(target, ((TremorsaurusEntity) en).getScreenShakeAmount(1F) * 0.5F * (1F - dist / 24F));
            }
        }
        shake += (Math.max(0, target) - shake) * 0.4F;
    }

    // ------------------------------------------------------------ sound
    @SubscribeEvent
    public void playSound(PlaySoundEvent e) {
        // inside a cave biome the biome's own music replaces vanilla's
        if (ACConfig.biomeMusic && current != null && e.getSound() != null && e.getSound().getCategory() == SoundCategory.MUSIC
                && !e.getSound().getSoundLocation().getResourceDomain().equals("alexscaves")) e.setResultSound(null);
    }

    private void tickSounds(Minecraft mc, EntityPlayerSP p) {
        if (current != null && ACConfig.biomeMusic) {
            boolean playing = music != null && mc.getSoundHandler().isSoundPlaying(music);
            if (!playing && --musicDelay <= 0) {
                music = PositionedSoundRecord.getMusicRecord(ACSounds.get(current.id + "_music"));
                mc.getSoundHandler().playSound(music);
                musicDelay = 12000 + rand.nextInt(12000);
            }
        } else if (music != null && current == null && blend <= 0) {
            mc.getSoundHandler().stopSound(music);
            music = null;
            musicDelay = 200 + rand.nextInt(400);
        }
        if (current != null && (ambience == null || ambience.isDonePlaying() || ambience.biome != current)) {
            ambience = new AmbienceSound(current);
            mc.getSoundHandler().playSound(ambience);
        }
        if (current != null && rand.nextFloat() < 0.0111F) {
            mc.getSoundHandler().playSound(new PositionedSoundRecord(ACSounds.get(current.id + "_ambience_additions"), SoundCategory.AMBIENT, 0.8F, 1F,
                    (float) p.posX + rand.nextInt(16) - 8, (float) p.posY + rand.nextInt(8) - 4, (float) p.posZ + rand.nextInt(16) - 8));
        }
    }

    /** Looping biome ambience that fades in and out (the biome json ambient_sound). */
    private class AmbienceSound extends MovingSound {
        final CaveBiome biome;
        AmbienceSound(CaveBiome b) {
            super(ACSounds.get(b.id + "_ambience"), SoundCategory.AMBIENT);
            biome = b; repeat = true; repeatDelay = 0; volume = 0.01F;
        }
        public void update() {
            EntityPlayerSP p = Minecraft.getMinecraft().player;
            if (p == null) { donePlaying = true; return; }
            xPosF = (float) p.posX; yPosF = (float) p.posY; zPosF = (float) p.posZ;
            boolean in = current == biome;
            volume = MathHelper.clamp(volume + (in ? 0.02F : -0.02F), 0F, 1F);
            if (!in && volume <= 0.01F) donePlaying = true;
        }
    }

    // ------------------------------------------------------------ particles
    private void tickParticles(Minecraft mc, EntityPlayerSP p) {
        if (current == CaveBiome.MAGNETIC_CAVES) {
            // galena debris drifting up from the floor / down from the roof, and red/blue sparks off neodymium
            for (int i = 0; i < 3; i++) {
                BlockPos at = new BlockPos(p.posX + rand.nextInt(32) - 16, p.posY + rand.nextInt(16) - 8, p.posZ + rand.nextInt(32) - 16);
                if (!mc.world.isAirBlock(at)) continue;
                boolean roof = rand.nextBoolean();
                BlockPos.MutableBlockPos s = new BlockPos.MutableBlockPos(at);
                for (int k = 0; k < 12 && mc.world.isAirBlock(s); k++) s.move(roof ? EnumFacing.UP : EnumFacing.DOWN);
                if (mc.world.isAirBlock(s)) continue;
                double y = roof ? s.getY() - 0.1 : s.getY() + 1.1;
                AlexsCavesParticles.add(mc, 4, at.getX() + rand.nextDouble(), y, at.getZ() + rand.nextDouble(), roof ? 1 : 0);
            }
            for (int i = 0; i < 6; i++) {
                BlockPos at = new BlockPos(p.posX + rand.nextInt(24) - 12, p.posY + rand.nextInt(12) - 6, p.posZ + rand.nextInt(24) - 12);
                Block b = mc.world.getBlockState(at).getBlock();
                if (b == ACBlocks.SCARLET_NEODYMIUM_NODE || b == ACBlocks.AZURE_NEODYMIUM_NODE || b == ACBlocks.ENERGIZED_GALENA_SCARLET || b == ACBlocks.ENERGIZED_GALENA_AZURE || b == ACBlocks.TESLA_BULB) {
                    boolean azure = b == ACBlocks.AZURE_NEODYMIUM_NODE || b == ACBlocks.ENERGIZED_GALENA_AZURE || (b == ACBlocks.TESLA_BULB && rand.nextBoolean());
                    for (EnumFacing f : EnumFacing.values()) {
                        if (mc.world.isAirBlock(at.offset(f))) {
                            AlexsCavesParticles.add(mc, azure ? 3 : 2, at.getX() + 0.5 + f.getFrontOffsetX() * 0.6, at.getY() + 0.5 + f.getFrontOffsetY() * 0.6, at.getZ() + 0.5 + f.getFrontOffsetZ() * 0.6, 0);
                            break;
                        }
                    }
                }
            }
        } else if (current != null && current != CaveBiome.PRIMORDIAL_CAVES) {
            com.pride.alexscaves.biome.BiomeModulesClient.tick(current, mc, p);
        } else if (current == CaveBiome.PRIMORDIAL_CAVES && rand.nextInt(3) == 0) {
            // warm dust motes in the sunlit air of the lost world
            mc.world.spawnParticle(net.minecraft.util.EnumParticleTypes.SUSPENDED_DEPTH, p.posX + rand.nextGaussian() * 10, p.posY + rand.nextGaussian() * 5, p.posZ + rand.nextGaussian() * 10, 0, 0, 0);
        }
        // stun stars
        for (EntityLivingBase en : mc.world.getEntitiesWithinAABB(EntityLivingBase.class, p.getEntityBoundingBox().grow(32))) {
            if (en.isPotionActive(ACPotions.STUNNED) && en.ticksExisted % 4 == 0) {
                float a = en.ticksExisted * 0.3F;
                AlexsCavesParticles.add(mc, 5, en.posX + Math.cos(a) * en.width * 0.6, en.posY + en.height + 0.25, en.posZ + Math.sin(a) * en.width * 0.6, 0);
            }
        }
    }

    // ------------------------------------------------------------ mounts
    private void tickRiderKeys(Minecraft mc, EntityPlayerSP p) {
        Entity v = p.getRidingEntity();
        boolean atk = mc.gameSettings.keyBindAttack.isKeyDown(), sp = ClientProxy.SPECIAL.isKeyDown();
        if (v instanceof ACNetwork.IRiderKeyListener && v instanceof IAnimatedEntity) {
            if (atk && !attackWasDown) ACNetwork.CHANNEL.sendToServer(new ACNetwork.KeyMsg(v.getEntityId(), 0));
            if (sp && !specialWasDown) ACNetwork.CHANNEL.sendToServer(new ACNetwork.KeyMsg(v.getEntityId(), 1));
        }
        attackWasDown = atk; specialWasDown = sp;
    }

    /**
     * HUD guard: if any effect left the lightmap texture unit enabled (GlStateManager's cache can disagree with GL),
     * the whole HUD gets multiplied by the lightmap (amber/salmon tint). Force it off with raw GL before the HUD draws.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void hudGuard(net.minecraftforge.client.event.RenderGameOverlayEvent.Pre e) {
        if (e.getType() != net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) return;
        net.minecraft.client.renderer.OpenGlHelper.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit);
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        net.minecraft.client.renderer.OpenGlHelper.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        GlStateManager.resetColor();
    }

    @SubscribeEvent
    public void renderLiving(RenderLivingEvent.Pre<EntityLivingBase> e) {
        // nothing yet: Teletor/Magnetron glow handled by their renderers
    }
}
