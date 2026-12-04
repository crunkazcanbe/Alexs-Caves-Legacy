package com.pride.alexscaves.client.gui;

import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * Filled Cave Biome Map: a 128x128 parchment map centred between you and the located biome; surface biomes are drawn
 * as plain parchment and every Alex's Caves biome cell in its own colour (the original draws a biome-coloured
 * map in hand). The target biome is outlined with a red X, you are the white marker.
 */
public class CaveMapScreen extends GuiScreen {
    private static final int N = 128;
    private final ItemStack stack;
    private DynamicTexture tex;
    private ResourceLocation texLoc;
    private int tx, tz, cx, cz, blocksPerPixel;
    private CaveBiome biome;

    public static void open(ItemStack s) { Minecraft.getMinecraft().displayGuiScreen(new CaveMapScreen(s)); }

    public CaveMapScreen(ItemStack s) { stack = s; }

    @Override public boolean doesGuiPauseGame() { return false; }

    private static int color(CaveBiome b) {
        switch (b) {
            case MAGNETIC_CAVES: return 0x3A4BC8;
            case PRIMORDIAL_CAVES: return 0x8DBF3A;
            case TOXIC_CAVES: return 0x5CE62E;
            case ABYSSAL_CHASM: return 0x1C2C6E;
            case FORLORN_HOLLOWS: return 0x4A3F5C;
            default: return 0xF07CC8;
        }
    }

    @Override public void initGui() {
        if (tex != null) return;
        biome = CaveItems.biomeOf(stack);
        tx = stack.getTagCompound().getInteger("BiomeX"); tz = stack.getTagCompound().getInteger("BiomeZ");
        int px = (int) mc.player.posX, pz = (int) mc.player.posZ;
        cx = (tx + px) / 2; cz = (tz + pz) / 2;
        int span = Math.max(Math.abs(tx - px), Math.abs(tz - pz)) + 400;
        blocksPerPixel = Math.max(4, (span * 2 + N - 1) / N);
        tex = new DynamicTexture(N, N);
        int[] px2 = tex.getTextureData();
        long seed = CaveBiomeMap.clientSeed;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            int wx = cx + (x - N / 2) * blocksPerPixel, wz = cz + (y - N / 2) * blocksPerPixel;
            CaveBiomeMap.Sample s = CaveBiomeMap.clientSeedKnown ? CaveBiomeMap.sampleColumn(seed, wx, wz) : null;
            int c;
            if (s != null) {
                c = color(s.biome);
                if (s.biome == biome) c = blend(c, 0xFFFFFF, 0.15F);
            } else {
                c = 0xD8C9A0; // the client has no world seed for surface biomes: plain parchment
            }
            // parchment grain
            float n = ((x * 73856093 ^ y * 19349663) & 15) / 15F * 0.06F;
            px2[y * N + x] = 0xFF000000 | blend(c, 0x5A4A30, n);
        }
        tex.updateDynamicTexture();
        texLoc = mc.getTextureManager().getDynamicTextureLocation("alexscaves_cave_map", tex);
    }

    private static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    @Override public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        int size = Math.min(width, height) - 40, x0 = (width - size) / 2, y0 = (height - size) / 2;
        drawRect(x0 - 6, y0 - 6, x0 + size + 6, y0 + size + 6, 0xFF5A4630);
        drawRect(x0 - 3, y0 - 3, x0 + size + 3, y0 + size + 3, 0xFFC9B48A);
        mc.getTextureManager().bindTexture(texLoc);
        GlStateManager.color(1, 1, 1, 1);
        drawModalRectWithCustomSizedTexture(x0, y0, 0, 0, size, size, size, size);
        float k = size / (float) (N * blocksPerPixel);
        int ix = x0 + (int) ((tx - cx) * k + size / 2F), iz = y0 + (int) ((tz - cz) * k + size / 2F);
        drawCenteredString(fontRenderer, "X", ix, iz - 4, 0xD02020);
        int ppx = x0 + (int) ((mc.player.posX - cx) * k + size / 2F), ppz = y0 + (int) ((mc.player.posZ - cz) * k + size / 2F);
        drawRect(ppx - 2, ppz - 2, ppx + 2, ppz + 2, 0xFFFFFFFF);
        drawRect(ppx - 1, ppz - 1, ppx + 1, ppz + 1, 0xFF202020);
        String title = stack.getDisplayName();
        drawCenteredString(fontRenderer, title, width / 2, y0 - 18, 0xF0E0C0);
        int dist = (int) Math.sqrt((tx - mc.player.posX) * (tx - mc.player.posX) + (tz - mc.player.posZ) * (tz - mc.player.posZ));
        drawCenteredString(fontRenderer, "X " + tx + "  Z " + tz + "  (" + dist + " m)", width / 2, y0 + size + 9, 0xF0E0C0);
        if (!CaveBiomeMap.clientSeedKnown) drawCenteredString(fontRenderer, I18n.format("item.alexscaves.cave_map_loading"), width / 2, height / 2, 0xFF5050);
        super.drawScreen(mx, my, pt);
    }

    @Override public void onGuiClosed() { if (texLoc != null) mc.getTextureManager().deleteTexture(texLoc); }
}
