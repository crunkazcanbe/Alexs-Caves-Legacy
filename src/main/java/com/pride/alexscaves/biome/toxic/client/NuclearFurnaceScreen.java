package com.pride.alexscaves.biome.toxic.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.biome.toxic.NuclearFurnace;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/** NuclearFurnaceScreen: waste gauge, barreling, fission and cook progress, on the original GUI texture. */
public class NuclearFurnaceScreen extends GuiContainer {
    private static final ResourceLocation TEXTURE = new ResourceLocation(AlexsCaves.MODID, "textures/gui/nuclear_furnace.png");
    private final NuclearFurnace.Tile tile;

    public NuclearFurnaceScreen(NuclearFurnace.Menu menu) {
        super(menu);
        this.tile = (NuclearFurnace.Tile) menu.getSlot(0).inventory;
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        super.drawScreen(mx, my, pt);
        renderHoveredToolTip(mx, my);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mx, int my) {
        String title = I18n.format("tile.alexscaves.nuclear_furnace.name");
        fontRenderer.drawString(title, ySize / 2 + 5 - fontRenderer.getStringWidth(title) / 2, 5, 4210752);
        fontRenderer.drawString(I18n.format("container.inventory"), 8, ySize - 94, 4210752);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);
        int i = guiLeft, j = guiTop;
        drawTexturedModalRect(i, j, 0, 0, xSize, ySize);
        if (!inventorySlots.getSlot(1).getHasStack()) drawTexturedModalRect(i + 67, j + 53, 176, 84, 16, 16);
        if (!inventorySlots.getSlot(2).getHasStack()) drawTexturedModalRect(i + 37, j + 53, 192, 84, 16, 16);
        float waste = tile.currentWaste / (float) NuclearFurnace.MAX_WASTE;
        if (waste > 0) { int px = (int) Math.ceil(52 * Math.min(1F, waste)); drawTexturedModalRect(i + 13, j + 17 + (52 - px), 176, 32 + (52 - px), 16, px); }
        float barrel = tile.barrelTime / (float) NuclearFurnace.MAX_BARRELING_TIME;
        if (barrel > 0) { int px = (int) Math.ceil(14 * barrel); drawTexturedModalRect(i + 38, j + 36 + (14 - px), 192, 14 - px, 15, px); }
        float fission = tile.fissionTime / (float) NuclearFurnace.MAX_FISSION_TIME;
        if (fission > 0) { int px = (int) Math.ceil(14 * fission); drawTexturedModalRect(i + 68, j + 36 + (14 - px), 176, 14 - px, 14, px); }
        float cook = tile.maxCookTime <= 0 ? 0 : tile.cookTime / (float) tile.maxCookTime;
        if (cook > 0) { int px = (int) Math.ceil(24 * cook); drawTexturedModalRect(i + 90, j + 35, 176, 14, px, 17); }
    }
}
