package com.pride.alexscaves.client.gui;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.block.SpelunkeryTable;
import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.network.CaveMessages;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import com.pride.alexscaves.world.CaveBiome;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Spelunkery Table translation minigame (SpelunkeryTableScreen): the tablet shows words in the old runes (1.12's
 * standard galactic font = the original's "alt" font), the paper shows the word to find. Click a rune word to guess;
 * wrong guesses become readable under the magnifying lens so their letters can be decoded. 5 attempts per word,
 * 3 words translate the tablet into a Cave Codex.
 */
public class SpelunkeryTableScreen extends GuiContainer {
    private static final ResourceLocation TEXTURE = new ResourceLocation(AlexsCaves.MODID, "textures/gui/spelunkery_table.png");
    private static final ResourceLocation TABLET = new ResourceLocation(AlexsCaves.MODID, "textures/gui/spelunkery_table_tablet.png");
    private static final ResourceLocation WIDGETS = new ResourceLocation(AlexsCaves.MODID, "textures/gui/spelunkery_table_widgets.png");

    private final SpelunkeryTable.TableContainer menu;
    private final List<Word> words = new ArrayList<>();
    private Word target;
    private int attempts, level, tick;
    private boolean finished, sent;
    private float passProgress;
    private float lensX, lensY, prevLensX, prevLensY;
    private boolean dragging;
    private int mouseX, mouseY;
    private ItemStack lastTablet = ItemStack.EMPTY;
    private final Random rand = new Random();

    private static final class Word { final String text; final int x, y, w; boolean revealed; Word(String t, int x, int y, int w) { text = t; this.x = x; this.y = y; this.w = w; } }

    public SpelunkeryTableScreen(SpelunkeryTable.TableContainer c) {
        super(c);
        menu = c;
        xSize = 208; ySize = 256;
    }

    @Override public void initGui() {
        super.initGui();
        lensX = prevLensX = guiLeft + 170;
        lensY = prevLensY = guiTop + 130;
    }

    private boolean hasTablet() { return menu.getSlot(0).getHasStack() && menu.getSlot(0).getStack().getItem() == ACItems.CAVE_TABLET; }
    private boolean hasPaper() { return menu.getSlot(1).getHasStack() && menu.getSlot(1).getStack().getItem() == Items.PAPER; }

    @Override public void updateScreen() {
        super.updateScreen();
        tick++;
        ItemStack tab = menu.getSlot(0).getStack();
        if (!hasTablet()) { words.clear(); target = null; level = 0; sent = false; lastTablet = ItemStack.EMPTY; }
        else if (lastTablet.isEmpty() || tab != lastTablet) { lastTablet = tab; level = 0; sent = false; generate(CaveItems.biomeOf(tab)); }
        prevLensX = lensX; prevLensY = lensY;
        float tx = dragging ? mouseX - 19 : guiLeft + 170, ty = dragging ? mouseY - 19 : guiTop + 130;
        float dx = tx - lensX, dy = ty - lensY, d = (float) Math.sqrt(dx * dx + dy * dy), max = dragging ? 15 : 20;
        if (d > max) { dx *= max / d; dy *= max / d; }
        lensX += dx; lensY += dy;
        if (finished && passProgress < 10) passProgress += 0.5F;
        if (!finished && passProgress > 0) passProgress -= 0.5F;
        if (finished && passProgress >= 10 && level < 3 && hasTablet()) { finished = false; generate(CaveItems.biomeOf(tab)); }
    }

    private void generate(CaveBiome b) {
        words.clear(); target = null; attempts = 5;
        if (b == null) return;
        List<String> all = new ArrayList<>();
        String lang = mc.getLanguageManager().getCurrentLanguage().getLanguageCode().toLowerCase();
        for (String l : new String[]{lang, "en_us"}) {
            try (InputStream in = mc.getResourceManager().getResource(new ResourceLocation(AlexsCaves.MODID, "minigame/" + l + "/" + b.id + ".txt")).getInputStream()) {
                for (String s : IOUtils.readLines(in, StandardCharsets.UTF_8)) if (!s.trim().isEmpty()) all.add(s.trim());
                break;
            } catch (Exception ignored) {}
        }
        Collections.shuffle(all, rand);
        int lineW = 0, lines = 0, letter = 6;
        while (lines < 8 && !all.isEmpty()) {
            while (!all.isEmpty()) {
                String w = all.get(0).toUpperCase();
                int ww = w.length() * letter;
                if (lineW + ww + 30 >= 160) break;
                all.remove(0);
                words.add(new Word(w, 25 + lineW, 25 + 12 * lines, ww));
                lineW += ww;
            }
            lineW = 0; lines++;
            if (!all.isEmpty() && all.get(0).length() * letter + 30 >= 160) all.remove(0);
        }
        if (!words.isEmpty()) target = words.get(rand.nextInt(words.size()));
    }

    private void play(String sound) { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(ACSounds.get(sound), 1F)); }

    private void send(boolean success) {
        if (sent) return;
        sent = true;
        ACNetwork.CHANNEL.sendToServer(new CaveMessages.TableResult(success));
    }

    @Override protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
        float lx = lensX, ly = lensY;
        if (mx >= lx && mx <= lx + 38 && my >= ly && my <= ly + 38) { dragging = true; return; }
        if (hasTablet() && hasPaper() && target != null && !finished && !sent) {
            for (Word w : words) {
                if (mx >= guiLeft + w.x && mx < guiLeft + w.x + w.w && my >= guiTop + w.y && my < guiTop + w.y + 12) {
                    if (w == target) {
                        level++;
                        play(level >= 3 ? "spelunkery_table_success_complete" : "spelunkery_table_success");
                        finished = true;
                        if (level >= 3) send(true);
                    } else if (!w.revealed) {
                        w.revealed = true;
                        if (attempts > 0) attempts--;
                        play(attempts <= 1 ? "spelunkery_table_crack" : "spelunkery_table_attempt_fail");
                        if (attempts <= 0) send(false);
                    }
                    return;
                }
            }
        }
        super.mouseClicked(mx, my, button);
    }

    @Override protected void mouseReleased(int mx, int my, int state) { dragging = false; super.mouseReleased(mx, my, state); }

    @Override public void drawScreen(int mx, int my, float pt) {
        mouseX = mx; mouseY = my;
        drawDefaultBackground();
        super.drawScreen(mx, my, pt);
        float lx = prevLensX + (lensX - prevLensX) * pt, ly = prevLensY + (lensY - prevLensY) * pt;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, 300);
        mc.getTextureManager().bindTexture(WIDGETS);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        drawModalRectWithCustomSizedTexture((int) lx, (int) ly, 0, 14, 38, 38, 256, 256);
        GlStateManager.popMatrix();
        renderHoveredToolTip(mx, my);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        mc.getTextureManager().bindTexture(WIDGETS);
        for (int b = 0; b < Math.min(level, 3); b++) drawTexturedModalRect(guiLeft + 92 + b * 15, guiTop + 143, 0, 0, 13, 14);
        if (hasPaper()) drawTexturedModalRect(guiLeft - 80, guiTop + 10, 176, 0, 80, 149);
        int tablet = hasTablet() ? attempts <= 1 ? 2 : 1 : 0;
        if (tablet > 0) {
            mc.getTextureManager().bindTexture(TABLET);
            drawTexturedModalRect(guiLeft + 20, guiTop + 19, 0, (tablet - 1) * 121, 168, 120);
        }
    }

    @Override protected void drawGuiContainerForegroundLayer(int mx, int my) {
        FontRenderer glyphs = mc.standardGalacticFontRenderer;
        float pt = mc.getRenderPartialTicks();
        float lx = prevLensX + (lensX - prevLensX) * pt - guiLeft + 19, ly = prevLensY + (lensY - prevLensY) * pt - guiTop + 19;
        if (hasTablet() && hasPaper()) {
            float fade = 1F - passProgress / 10F;
            int alpha = Math.max(8, (int) (255 * fade)) << 24;
            for (Word w : words) {
                float cx = w.x + w.w / 2F - lx, cy = w.y + 6 - ly;
                boolean lensed = w.revealed && cx * cx + cy * cy < 22 * 22;
                boolean hover = mx - guiLeft >= w.x && mx - guiLeft < w.x + w.w && my - guiTop >= w.y && my - guiTop < w.y + 12;
                int color = (w == target && finished ? 0x2EFF8A : w.revealed ? 0x9E3A26 : hover ? 0xFFFFFF : 0x4A3F2F) | alpha;
                if (lensed) fontRenderer.drawString(w.text, w.x, w.y + 2, color);
                else glyphs.drawString(w.text.toLowerCase(), w.x, w.y + 2, color);
            }
            if (target != null) {
                int i = -58;
                String find = I18n.format("alexscaves.container.spelunkery_table.find"), att = I18n.format("alexscaves.container.spelunkery_table.attempts");
                fontRenderer.drawString(find, i + 20 - fontRenderer.getStringWidth(find) / 2, 20, 0x99876C);
                fontRenderer.drawString(target.text, i + 20 - fontRenderer.getStringWidth(target.text) / 2, 35, 0xFFFFFF);
                fontRenderer.drawString(att, i + 20 - fontRenderer.getStringWidth(att) / 2, 60, 0x99876C);
                mc.getTextureManager().bindTexture(WIDGETS);
                GlStateManager.color(1, 1, 1, 1);
                int space = 0;
                for (int t = 1; t <= attempts; t++) {
                    if (t % 5 == 0) { drawTexturedModalRect(i + 10 + space - 22, 70, 3, 52, 27, 14); space += 7; }
                    else { drawTexturedModalRect(i + 10 + space, 70, 0, 52, 3, 14); space += 4; }
                }
                int left = 3 - level;
                String lv = I18n.format(left == 1 ? "alexscaves.container.spelunkery_table.level" : "alexscaves.container.spelunkery_table.levels", left, I18n.format("item.alexscaves.cave_codex.name"));
                fontRenderer.drawSplitString(lv, i - 15, 100, 75, 0x99876C);
            }
        } else if (!hasTablet()) {
            String s = I18n.format("alexscaves.container.spelunkery_table.slot_info_tablet_0", I18n.format("item.alexscaves.cave_tablet.name"));
            fontRenderer.drawSplitString(s, 30, 60, 150, 0x6B5A40);
        } else {
            String s = I18n.format("alexscaves.container.spelunkery_table.slot_info_paper", I18n.format("item.paper.name"));
            fontRenderer.drawSplitString(s, 30, 60, 150, 0x6B5A40);
        }
    }
}
