package com.pride.alexscaves.client.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cave Compendium (CaveBookScreen) as a flat two-page spread: the original's book texts (assets/alexscaves/books),
 * {Label|entry.json} links, image / item / entity widgets in sepia, chapters locked behind Cave Codex progress
 * ("???" until unlocked, secrets hidden). The original renders a 3D book model; this draws its parchment and cover.
 */
public class CaveBookScreen extends GuiScreen {
    private static final ResourceLocation BOOK = new ResourceLocation(AlexsCaves.MODID, "textures/gui/book/cave_book_model.png");
    private static final Pattern LINK = Pattern.compile("\\{[^}|]*\\|[^}]*\\}");
    private static final int LINES = 15, PAGE_W = 128, PAGE_H = 160, TEXT_W = 112;
    private static final int TEXT_COLOR = 0x826A41, LINK_COLOR = 0x111111, LINK_HOVER = 0x0094FF, LINK_LOCKED = 0xD3C9AB;

    private final NBTTagCompound progress;
    private final Deque<String> history = new ArrayDeque<>();
    private String entryPath = "root.json";
    private JsonObject entry;
    private final List<String> lines = new ArrayList<>();
    private final List<Object[]> links = new ArrayList<>(); // {line, startChar, display, target, enabled}
    private int spread, spreads;

    public static void open(NBTTagCompound progress) { Minecraft.getMinecraft().displayGuiScreen(new CaveBookScreen(progress)); }

    public CaveBookScreen(NBTTagCompound progress) { this.progress = progress == null ? new NBTTagCompound() : progress; }

    @Override public void initGui() { load(entryPath); }
    @Override public boolean doesGuiPauseGame() { return false; }

    // ------------------------------------------------------------------ data
    private static String read(String path) {
        String lang = Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode().toLowerCase();
        for (String p : new String[]{lang + "/" + path, "en_us/" + path, path}) {
            try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation(AlexsCaves.MODID, "books/" + p)).getInputStream()) {
                return IOUtils.toString(in, StandardCharsets.UTF_8);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static JsonObject json(String path) {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation(AlexsCaves.MODID, "books/" + path)).getInputStream()) {
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) { return null; }
    }

    /** 0 visible, 1 locked (???), 2 hidden (secrets) - BookEntry.getVisibility. */
    private int visibility(String path) {
        if (mc.player != null && mc.player.capabilities.isCreativeMode) return 0;
        JsonObject j = json(path);
        if (j == null || !j.has("required_progression")) return 0;
        String req = j.get("required_progression").getAsString().replace("alexscaves:", "");
        int us = req.lastIndexOf('_');
        String biome = req.substring(0, us), sub = req.substring(us + 1);
        int need = 0;
        for (int i = 0; i < CaveItems.SUBCATEGORIES.length; i++) if (CaveItems.SUBCATEGORIES[i].equals(sub)) need = i;
        if (progress.getInteger(biome) >= need) return 0;
        return need == 5 ? 2 : 1;
    }

    private void load(String path) {
        JsonObject j = json(path);
        if (j == null) return;
        entryPath = path; entry = j; spread = 0;
        lines.clear(); links.clear();
        String text = read(j.get("text").getAsString());
        if (text == null) text = "";
        for (String raw : text.replace("\r", "").split("\n", -1)) {
            String s = raw.replace("\t", "    ");
            Matcher m = LINK.matcher(s);
            boolean skip = false;
            List<Object[]> lineLinks = new ArrayList<>();
            StringBuilder out = new StringBuilder();
            int last = 0;
            while (m.find()) {
                String[] parts = m.group().substring(1, m.group().length() - 1).split("\\|");
                int vis = visibility(parts[1]);
                if (vis == 2) { skip = true; break; }
                out.append(s, last, m.start());
                String disp = vis == 0 ? parts[0] : "???";
                lineLinks.add(new Object[]{0, out.length(), disp, parts[1], vis == 0});
                out.append(disp);
                last = m.end();
            }
            if (skip) continue;
            out.append(s.substring(Math.min(last, s.length())));
            String line = out.toString();
            if (!lineLinks.isEmpty()) { // links stay on one line (noOverflow)
                for (Object[] l : lineLinks) { l[0] = lines.size(); links.add(l); }
                lines.add(line);
                continue;
            }
            if (line.isEmpty()) { lines.add(""); continue; }
            for (String wrapped : fontRenderer.listFormattedStringToWidth(line, TEXT_W)) lines.add(wrapped);
        }
        spreads = Math.max(1, (int) Math.ceil(lines.size() / (float) (LINES * 2)));
    }

    // ------------------------------------------------------------------ drawing
    private int left() { return (width - PAGE_W * 2) / 2; }
    private int top() { return (height - PAGE_H) / 2; }

    @Override public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        int x0 = left(), y0 = top();
        mc.getTextureManager().bindTexture(BOOK);
        GlStateManager.color(1, 1, 1, 1);
        // leather cover behind the pages, then two parchment pages (texture regions of the 3D book's atlas)
        drawScaledCustomSizeModalRect(x0 - 10, y0 - 10, 64, 129, 50, 62, PAGE_W * 2 + 20, PAGE_H + 20, 512, 512);
        drawScaledCustomSizeModalRect(x0, y0, 52, 2, 50, 60, PAGE_W, PAGE_H, 512, 512);
        drawScaledCustomSizeModalRect(x0 + PAGE_W, y0, 52, 2, 50, 60, PAGE_W, PAGE_H, 512, 512);
        if (entry != null && spread == 0 && entry.has("title")) {
            String t = I18n.format(entry.get("title").getAsString());
            if (t.equals(entry.get("title").getAsString())) t = I18n.format(entry.get("title").getAsString() + ".name");
            fontRenderer.drawString(t, x0 + PAGE_W / 2 - fontRenderer.getStringWidth(t) / 2, y0 - 22, 0xF0E0C0, true);
        }
        int first = spread * LINES * 2;
        for (int i = first; i < Math.min(lines.size(), first + LINES * 2); i++) {
            int page = (i - first) / LINES, row = (i - first) % LINES;
            fontRenderer.drawString(lines.get(i), x0 + page * PAGE_W + 8, y0 + 6 + row * 10, TEXT_COLOR);
        }
        for (Object[] l : links) {
            int line = (int) l[0];
            if (line < first || line >= first + LINES * 2) continue;
            int page = (line - first) / LINES, row = (line - first) % LINES;
            int lx = x0 + page * PAGE_W + 8 + fontRenderer.getStringWidth(lines.get(line).substring(0, (int) l[1]));
            int ly = y0 + 6 + row * 10, lw = fontRenderer.getStringWidth((String) l[2]);
            boolean hover = (boolean) l[4] && mx >= lx && mx < lx + lw && my >= ly && my < ly + 9;
            fontRenderer.drawString((String) l[2], lx, ly, !(boolean) l[4] ? LINK_LOCKED : hover ? LINK_HOVER : LINK_COLOR);
            drawHorizontalLine(lx, lx + lw - 1, ly + 8, (!(boolean) l[4] ? LINK_LOCKED : hover ? LINK_HOVER : LINK_COLOR) | 0xFF000000);
        }
        drawWidgets(x0, y0);
        String pg = (spread + 1) + "/" + spreads;
        fontRenderer.drawString(pg, x0 + PAGE_W - fontRenderer.getStringWidth(pg) / 2, y0 + PAGE_H + 4, 0xF0E0C0);
        if (spread > 0) fontRenderer.drawString("<", x0 + 4, y0 + PAGE_H + 4, 0xF0E0C0);
        if (spread < spreads - 1) fontRenderer.drawString(">", x0 + PAGE_W * 2 - 10, y0 + PAGE_H + 4, 0xF0E0C0);
        if (!history.isEmpty()) fontRenderer.drawString(I18n.format("gui.back"), x0, y0 - 22, 0xF0E0C0);
        super.drawScreen(mx, my, pt);
    }

    private void drawWidgets(int x0, int y0) {
        if (entry == null || !entry.has("widgets")) return;
        JsonArray ws = entry.getAsJsonArray("widgets");
        for (JsonElement el : ws) {
            JsonObject w = el.getAsJsonObject();
            int dp = w.has("display_page") ? w.get("display_page").getAsInt() : 0;
            if (dp / 2 != spread) continue;
            int px = x0 + (dp % 2) * PAGE_W + (w.has("x") ? w.get("x").getAsInt() : 0);
            int py = y0 + (w.has("y") ? w.get("y").getAsInt() : 0);
            float scale = w.has("scale") ? w.get("scale").getAsFloat() : 1F;
            String type = w.get("type").getAsString();
            try {
                if (type.equals("image")) {
                    mc.getTextureManager().bindTexture(new ResourceLocation(w.get("image").getAsString()));
                    int u0 = w.get("u0").getAsInt(), v0 = w.get("v0").getAsInt(), u1 = w.get("u1").getAsInt(), v1 = w.get("v1").getAsInt();
                    int tw = w.get("width").getAsInt(), th = w.get("height").getAsInt();
                    float hw = (u1 - u0) / 2F * scale, hh = (v1 - v0) / 2F * scale;
                    GlStateManager.color(0.95F, 0.85F, 0.65F, 1F); // sepia
                    GlStateManager.enableBlend();
                    drawScaledCustomSizeModalRect((int) (px - hw), (int) (py - hh), u0, v0, u1 - u0, v1 - v0, (int) (hw * 2), (int) (hh * 2), tw, th);
                    GlStateManager.color(1, 1, 1, 1);
                } else if (type.equals("item")) {
                    Item it = Item.getByNameOrId(w.get("item").getAsString());
                    if (it == null) continue;
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(px, py, 0);
                    GlStateManager.scale(scale, scale, 1);
                    RenderHelper.enableGUIStandardItemLighting();
                    itemRender.renderItemAndEffectIntoGUI(new ItemStack(it), -8, -8);
                    RenderHelper.disableStandardItemLighting();
                    GlStateManager.popMatrix();
                } else if (type.startsWith("entity")) {
                    Entity e = EntityList.createEntityByIDFromName(new ResourceLocation(w.get("entity_id").getAsString()), mc.world);
                    if (!(e instanceof EntityLivingBase)) continue;
                    if (type.equals("entity_box") && w.has("box_image")) {
                        mc.getTextureManager().bindTexture(new ResourceLocation(w.get("box_image").getAsString()));
                        float bs = w.has("box_scale") ? w.get("box_scale").getAsFloat() : 1F;
                        int bw = (int) (w.get("box_width").getAsInt() * bs), bh = (int) (w.get("box_height").getAsInt() * bs);
                        GlStateManager.color(1, 1, 1, 1);
                        drawModalRectWithCustomSizedTexture(px - bw / 2, py - bh / 2, 0, 0, bw, bh, bw, bh);
                    }
                    float rot = w.has("rot_y") ? w.get("rot_y").getAsFloat() : 0;
                    e.rotationYaw = rot; ((EntityLivingBase) e).renderYawOffset = rot; ((EntityLivingBase) e).rotationYawHead = rot;
                    int size = (int) (24 * scale / Math.max(0.6F, Math.max(e.height, e.width) / 1.2F));
                    GuiInventory.drawEntityOnScreen(px, py + (int) (e.height * size / 2), size, 0, 0, (EntityLivingBase) e);
                }
            } catch (Exception ignored) {}
        }
    }

    // ------------------------------------------------------------------ input
    @Override protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
        int x0 = left(), y0 = top();
        int first = spread * LINES * 2;
        for (Object[] l : links) {
            int line = (int) l[0];
            if (!(boolean) l[4] || line < first || line >= first + LINES * 2) continue;
            int page = (line - first) / LINES, row = (line - first) % LINES;
            int lx = x0 + page * PAGE_W + 8 + fontRenderer.getStringWidth(lines.get(line).substring(0, (int) l[1]));
            int ly = y0 + 6 + row * 10, lw = fontRenderer.getStringWidth((String) l[2]);
            if (mx >= lx && mx < lx + lw && my >= ly && my < ly + 9) {
                history.push(entryPath);
                load((String) l[3]);
                turn();
                return;
            }
        }
        if (my > y0 + PAGE_H && my < y0 + PAGE_H + 14) {
            if (mx < x0 + 20 && spread > 0) { spread--; turn(); }
            else if (mx > x0 + PAGE_W * 2 - 20 && spread < spreads - 1) { spread++; turn(); }
        } else if (my < y0 - 10 && my > y0 - 26 && mx < x0 + 40 && !history.isEmpty()) {
            load(history.pop()); turn();
        }
        super.mouseClicked(mx, my, button);
    }

    @Override protected void keyTyped(char c, int key) throws java.io.IOException {
        if (key == 205 && spread < spreads - 1) { spread++; turn(); }
        else if (key == 203 && spread > 0) { spread--; turn(); }
        else if (key == 14 && !history.isEmpty()) { load(history.pop()); turn(); }
        else super.keyTyped(c, key);
    }

    @Override public void onGuiClosed() { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(ACSounds.get("cave_book_close"), 1F)); }

    private void turn() { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(ACSounds.get("cave_book_turn"), 1F)); }
}
