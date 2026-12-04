package com.pride.alexscaves.client.particle;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Luxtructosaurus / volcanic particles with the original animated sprites: tephra smoke (TephraParticle),
 * tephra flame for the fire breath (additive, full bright), and death ash that drifts off the body.
 * Types 60.. so they never collide with ACParticle ids.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public class DinoParticle extends Particle {
    public static final int TEPHRA = 60, FLAME = 61, ASH = 62, EMBER = 63, FLASH = 64;
    private static final TextureAtlasSprite[] TEPHRA_S = new TextureAtlasSprite[8], FLAME_S = new TextureAtlasSprite[11];
    private final int kind;
    private float spin;

    @SubscribeEvent
    public static void stitch(TextureStitchEvent.Pre e) {
        for (int i = 0; i < 8; i++) TEPHRA_S[i] = e.getMap().registerSprite(new ResourceLocation(AlexsCaves.MODID, "particle/tephra_" + i));
        for (int i = 0; i < 11; i++) FLAME_S[i] = e.getMap().registerSprite(new ResourceLocation(AlexsCaves.MODID, "particle/tephra_flame_" + i));
    }

    private static net.minecraft.client.audio.ISound bossMusic;

    public static void spawn(World w, int kind, double x, double y, double z, double vx, double vy, double vz) {
        Minecraft mc = Minecraft.getMinecraft();
        if (kind == 69) { // not a particle: Luxtructosaurus boss music on (vx = 1) / off
            boolean playing = bossMusic != null && mc.getSoundHandler().isSoundPlaying(bossMusic);
            if (vx > 0 && !playing) {
                mc.getSoundHandler().stop("", net.minecraft.util.SoundCategory.MUSIC);
                bossMusic = net.minecraft.client.audio.PositionedSoundRecord.getMusicRecord(com.pride.alexscaves.registry.ACSounds.get("luxtructosaurus_boss_music"));
                mc.getSoundHandler().playSound(bossMusic);
            } else if (vx <= 0 && playing) { mc.getSoundHandler().stopSound(bossMusic); bossMusic = null; }
            return;
        }
        if (mc.effectRenderer == null || mc.gameSettings.particleSetting == 2 && kind != FLAME) return;
        mc.effectRenderer.addEffect(new DinoParticle(w, kind, x, y, z, vx, vy, vz));
    }

    public DinoParticle(World w, int kind, double x, double y, double z, double vx, double vy, double vz) {
        super(w, x, y, z, 0, 0, 0);
        this.kind = kind;
        motionX = vx; motionY = vy; motionZ = vz;
        canCollide = kind == ASH || kind == FLAME;
        switch (kind) {
            case TEPHRA:
                particleMaxAge = 10 + rand.nextInt(20);
                particleScale = (1F + rand.nextFloat() * 0.5F) * 4F;
                spin = (rand.nextBoolean() ? -1 : 1) * rand.nextFloat() * 0.4F;
                break;
            case FLAME:
                particleMaxAge = 18 + rand.nextInt(8);
                particleScale = (1.5F + rand.nextFloat()) * 4F;
                break;
            case ASH:
                particleMaxAge = 200 + rand.nextInt(100);
                particleScale = (3F + rand.nextFloat() * 5F) * 1.2F;
                particleGravity = -0.005F - rand.nextFloat() * 0.04F;
                setRBGColorF(1F, 0.55F + rand.nextFloat() * 0.2F, 0.15F);
                setParticleTexture(TEPHRA_S[6]);
                break;
            case FLASH: // death / explosion flash: one huge additive glow that fades fast
                particleMaxAge = 12;
                particleScale = vx > 0 ? (float) vx : 60F;
                motionX = motionY = motionZ = 0;
                setRBGColorF(1F, 0.75F, 0.4F);
                setParticleTexture(TEPHRA_S[0]);
                break;
            default: // ember: small glowing spark that floats up
                particleMaxAge = 20 + rand.nextInt(20);
                particleScale = 1F;
                setRBGColorF(1F, 0.5F + rand.nextFloat() * 0.3F, 0.1F);
                setParticleTexture(TEPHRA_S[0]);
        }
        frame();
    }

    private void frame() {
        float a = particleAge / (float) Math.max(1, particleMaxAge);
        if (kind == TEPHRA) setParticleTexture(TEPHRA_S[Math.min(7, (int) (a * 8))]);
        else if (kind == FLAME) setParticleTexture(FLAME_S[Math.min(10, (int) (a * 11))]);
    }

    /** Flame / ember / flash use layer 3 so they can draw themselves additively with a soft halo (bloom stand-in). */
    @Override public int getFXLayer() { return kind == FLAME || kind == EMBER || kind == FLASH ? 3 : 1; }
    @Override public int getBrightnessForRender(float pt) { return kind == ASH ? super.getBrightnessForRender(pt) | 0x700070 : 0xF000F0; }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        prevParticleAngle = particleAngle;
        if (particleAge++ >= particleMaxAge) { setExpired(); return; }
        frame();
        float a = particleAge / (float) particleMaxAge;
        switch (kind) {
            case TEPHRA:
                if (a > 0.5F) particleAlpha = 1F - (a - 0.5F) * 2F;
                particleAngle += (1F - a) * spin;
                move(motionX, motionY, motionZ);
                motionX *= 0.99; motionY *= 0.99; motionZ *= 0.99;
                break;
            case FLAME:
                move(motionX, motionY, motionZ);
                if (onGround) { motionX *= 0.7; motionZ *= 0.7; }
                motionX *= 0.96; motionY = motionY * 0.96 + 0.004; motionZ *= 0.96;
                break;
            case ASH:
                particleAlpha = 1F - a;
                particleRed += (0.2F - particleRed) * 0.025F;
                particleGreen += (0.2F - particleGreen) * 0.025F;
                particleBlue += (0.2F - particleBlue) * 0.025F;
                motionX = motionX * 1.01 + 0.004 * Math.cos(particleAge * 0.02); motionZ = motionZ * 1.01 + 0.004;
                motionY -= particleGravity * 0.2;
                move(motionX, motionY, motionZ);
                motionX *= 0.96; motionY *= 0.96; motionZ *= 0.96;
                break;
            case FLASH:
                particleScale *= 1.04F;
                break;
            default:
                particleAlpha = 1F - a;
                move(motionX, motionY, motionZ);
                motionY += 0.003;
        }
    }

    @Override
    public void renderParticle(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        if (getFXLayer() == 3) { renderAdditive(buf, e, pt, rx, rz, ryz, rxy, rxz); return; }
        float s = particleScale;
        if (kind == ASH) particleScale *= Math.max(0, 1F - (particleAge + pt) / particleMaxAge);
        super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
        particleScale = s;
    }

    private void renderAdditive(BufferBuilder buf, Entity e, float pt, float rx, float rz, float ryz, float rxy, float rxz) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        float a0 = particleAlpha, s0 = particleScale, life = (particleAge + pt) / particleMaxAge;
        if (kind == FLASH) particleAlpha = Math.max(0, 1F - life) * 0.9F;
        else if (kind == FLAME) particleAlpha = Math.min(1F, (1F - life) * 1.6F);
        buf.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
        // halo: same sprite, 2.5x bigger, faint - reads as bloom around the fire
        float a1 = particleAlpha;
        particleScale = s0 * 2.5F; particleAlpha = a1 * 0.22F;
        super.renderParticle(buf, e, pt, rx, rz, ryz, rxy, rxz);
        net.minecraft.client.renderer.Tessellator.getInstance().draw();
        net.minecraft.client.renderer.GlStateManager.resetColor(); // vertex colours leave glColor undefined
        particleScale = s0; particleAlpha = a0;
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }
}
