package com.pride.alexscaves.client.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.CaveBookModel;
import com.pride.alexscaves.item.CaveItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.IShapedRecipe;
import org.apache.commons.io.IOUtils;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cave Compendium - the original's animated 3D book (CaveBookModel): it swings in, opens, pages curl when hovered at
 * the edge and flip when clicked, links close and re-open the book on the new entry. Texts, links, item / image /
 * entity-box / crafting-recipe widgets come from the original book files (assets/alexscaves/books); chapters stay
 * locked ("???") until unlocked with the Cave Codex. Layout numbers are the original's (PageRenderer, widgets).
 */
public class CaveBookScreen extends GuiScreen {
    private static final CaveBookModel MODEL = new CaveBookModel();
    private static final ResourceLocation BOOK = new ResourceLocation(AlexsCaves.MODID, "textures/gui/book/cave_book_model.png");
    private static final ResourceLocation CRAFT_GRID = new ResourceLocation(AlexsCaves.MODID, "textures/gui/book/crafting_grid.png");
    private static final ResourceLocation SMELT_GRID = new ResourceLocation(AlexsCaves.MODID, "textures/gui/book/smelting_grid.png");
    private static final Pattern LINK = Pattern.compile("\\{[^}|]*\\|[^}]*\\}");
    private static final int LINES = 15;
    private static final int TEXT_COLOR = 0x826A41, LINK_COLOR = 0x111111, LINK_HOVER = 0x0094FF, LINK_LOCKED = 0xD3C9AB;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private final NBTTagCompound progress;
    private final Deque<String> history = new ArrayDeque<>();
    private final Map<String, Entity> entityCache = new HashMap<>();
    private final Set<String> reported = new HashSet<>();
    private final Map<String, Object[]> recipeCache = new HashMap<>();
    /** page number -> {a, b, c, d, tx, ty}: page coords -> GUI coords, captured while drawing (ortho GUI = affine). */
    private final Map<Integer, float[]> pageToScreen = new HashMap<>();

    private String entryPath = "root.json", pendingPath;
    private JsonObject entry;
    private final List<String> lines = new ArrayList<>();
    private final List<Object[]> links = new ArrayList<>(); // {line, startChar, display, target, enabled}
    private int spread, spreads = 1;

    private int ticks, flipping, closeForTicks, lastTurnClick = -100;
    private float flip, prevFlip, open, prevOpen, flipSpeed = 0.1F;
    private Object[] hoveredLink;
    private boolean lockedHover;

    public static void open(NBTTagCompound progress) { Minecraft.getMinecraft().displayGuiScreen(new CaveBookScreen(progress)); }

    public CaveBookScreen(NBTTagCompound progress) { this.progress = progress == null ? new NBTTagCompound() : progress; }

    @Override public void initGui() { if (entry == null) load(entryPath); }
    @Override public boolean doesGuiPauseGame() { return false; }

    // ------------------------------------------------------------------ data
    private static InputStream stream(String path) throws java.io.IOException {
        return Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation(AlexsCaves.MODID, "books/" + path)).getInputStream();
    }

    private static String read(String path) {
        String lang = Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode().toLowerCase();
        for (String p : new String[]{lang + "/" + path, "en_us/" + path, path}) {
            try (InputStream in = stream(p)) { return IOUtils.toString(in, StandardCharsets.UTF_8); } catch (Exception ignored) {}
        }
        return null;
    }

    private static JsonObject json(String path) {
        try (InputStream in = stream(path)) {
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) { return null; }
    }

    /** 0 visible, 1 locked (???), 2 hidden (secrets) - BookEntry.getVisibility. */
    private int visibility(String path) {
        JsonObject j = json(path);
        if (j == null || !j.has("required_progression")) return 0;
        String req = j.get("required_progression").getAsString().replace("alexscaves:", "");
        int us = req.lastIndexOf('_');
        String biome = req.substring(0, us), sub = req.substring(us + 1);
        int need = 0;
        for (int i = 0; i < CaveItems.SUBCATEGORIES.length; i++) if (CaveItems.SUBCATEGORIES[i].equals(sub)) need = i;
        if (progress.getInteger(biome) >= need) return 0;
        int vis = need == 5 ? 2 : 1;
        return vis != 2 && mc.player != null && mc.player.capabilities.isCreativeMode ? 0 : vis;
    }

    private void load(String path) {
        JsonObject j = json(path);
        if (j == null) return;
        entryPath = path; entry = j; spread = 0;
        lines.clear(); links.clear(); pageToScreen.clear();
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
            if (!lineLinks.isEmpty()) { // links stay on one line (original noOverflow)
                for (Object[] l : lineLinks) { l[0] = lines.size(); links.add(l); }
                lines.add(line);
                continue;
            }
            if (line.isEmpty()) { lines.add(""); continue; }
            // original wrap: cut at the first space past 92 px
            while (fontRenderer.getStringWidth(line) > 30) {
                int cut = -1;
                for (int i = 0; i < line.length(); i++) {
                    if (line.charAt(i) == ' ' && fontRenderer.getStringWidth(line.substring(0, i)) > 92) { cut = i; break; }
                }
                if (cut == -1) break;
                lines.add(line.substring(0, cut));
                line = line.substring(cut).replaceFirst("^ ", "");
            }
            if (!line.isEmpty()) lines.add(line);
        }
        spreads = Math.max(1, (int) Math.ceil(lines.size() / (float) (LINES * 2)));
    }

    private String parentPath() {
        if (!history.isEmpty()) return history.peek();
        if (entry != null && entry.has("parent") && !entry.get("parent").getAsString().isEmpty()) return entry.get("parent").getAsString();
        return null;
    }

    // ------------------------------------------------------------------ state
    private boolean opened() { return ticks >= 12 && entry != null && closeForTicks <= 0; }
    private boolean canGoLeft() { return opened() && (spread > 0 || parentPath() != null); }
    private boolean canGoRight() { return opened() && spread + 1 < spreads; }

    @Override
    public void updateScreen() {
        prevFlip = flip;
        prevOpen = open;
        ticks++;
        if (flipping != 0 && open >= 1F && flip < 1F) {
            flip = Math.min(1F, flip + flipSpeed);
        } else {
            if (flipping != 0) { spread += flipping; flipping = 0; pageToScreen.clear(); }
            prevFlip = flip = 0;
        }
        if (opened()) {
            if (open == 0F) sound("cave_book_open");
            open = Math.min(1F, open + 0.1F);
        } else {
            open = Math.max(0F, open - 0.15F);
            if (closeForTicks > 0) closeForTicks--;
            if (closeForTicks == 0 && pendingPath != null) { load(pendingPath); pendingPath = null; }
        }
    }

    private void goTo(String path, boolean forward) {
        if (pendingPath != null || closeForTicks > 0) return;
        if (forward) history.push(entryPath);
        pendingPath = path;
        closeForTicks = 10;
        sound("cave_book_close");
    }

    private void goBack() {
        String p = parentPath();
        if (p == null) return;
        if (!history.isEmpty()) history.pop();
        goTo(p, false);
    }

    private void turn(int dir) {
        flipSpeed = ticks - lastTurnClick < 8 ? 0.3F : 0.1F;
        lastTurnClick = ticks;
        if (flipping != 0) return;
        if (dir < 0 && spread == 0 && canGoLeft()) { goBack(); return; }
        if (dir < 0 ? canGoLeft() : canGoRight()) { flipping = dir; sound("cave_book_turn"); }
    }

    private void sound(String s) { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(ACSounds.get(s), 1F)); }

    // ------------------------------------------------------------------ drawing
    private float bookScale(float invOpenGui) {
        float fit = Math.min(1F, Math.min(width / 420F, height / 270F)); // keep the 221-scale book on small GUI sizes
        return (221 - invOpenGui * 180F) * fit;
    }

    @Override
    public void drawScreen(int mx, int my, float unused) {
        drawDefaultBackground();
        float pt = mc.getRenderPartialTicks();
        float age = ticks + pt;
        float openGui = Math.min(age, 5F) / 5F, inv = 1F - openGui;
        float openBook = prevOpen + (open - prevOpen) * pt;
        float bs = bookScale(inv);
        float fl = prevFlip + (flip - prevFlip) * pt;
        float pageAngle = (float) Math.PI * (flipping > 0 ? 1F - fl : fl);
        float bump = (float) Math.sin(fl * Math.PI);
        int cx = width / 2, cy = height / 2;
        float leanX = (mx - cx) / bs;
        boolean hoverLeft = leanX < -CaveBookModel.MOUSE_LEAN_THRESHOLD && canGoLeft() && spread > 0;
        boolean hoverRight = leanX > CaveBookModel.MOUSE_LEAN_THRESHOLD && canGoRight();
        updateHover(mx, my, openBook >= 1F && flipping == 0);

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx + inv * cx * 0.5F, cy + 6 + 15 * bump, 100.0F);
        GlStateManager.rotate(90F, 1, 0, 0);
        GlStateManager.rotate(180F, 0, 0, -1);
        GlStateManager.rotate(50F * inv, 0, -1, 0);
        GlStateManager.scale(bs, bs, bs);
        MODEL.setupAnim(null, openBook, pageAngle, flipping > 0 ? 1F - fl : 0F, -20F * openBook - 10F * bump, 0);
        MODEL.mouseOver(leanX, age, fl, canGoLeft() && spread > 0, canGoRight());

        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.color(1F, 1F, 1F, 1F);
        mc.getTextureManager().bindTexture(BOOK);
        MODEL.renderParts(0.0625F);

        if (entry != null && openBook > 0F) {
            boolean left = hoverLeft || flipping < 0, right = hoverRight || flipping > 0;
            int lp = 1 + spread * 2, rp = 2 + spread * 2;
            if (left) page(lp, 2, mx, my); else if (fl < 0.9F) page(lp, 0, mx, my);
            if (right) page(rp, 3, mx, my); else if (fl < 0.9F) page(rp, 1, mx, my);
            if (flipping > 0) { page(rp + 1, 2, mx, my); if (fl > 0.1F) page(rp + 2, 1, mx, my); }
            if (flipping < 0) { page(lp - 1, 3, mx, my); if (fl > 0.1F) page(lp - 2, 0, mx, my); }
        }
        GlStateManager.popMatrix();
        GlStateManager.enableCull();
        GlStateManager.disableDepth();
        GlStateManager.color(1F, 1F, 1F, 1F);
        RenderHelper.disableStandardItemLighting();

        if (lockedHover) drawHoveringText(Arrays.asList("§7" + I18n.format("book.alexscaves.page_locked_0"), "§7" + I18n.format("book.alexscaves.page_locked_1")), mx - 5, my - 5);
        super.drawScreen(mx, my, unused);
    }

    /** kind: 0 left page, 1 right page, 2 front of the flipping page, 3 back of the flipping page (original renderForPageType). */
    private void page(int pg, int kind, int mx, int my) {
        if (pg < 1 || pg > spreads * 2) return;
        GlStateManager.pushMatrix();
        MODEL.translateToPage(Math.min(kind, 2));
        switch (kind) {
            case 0: GlStateManager.translate(-0.1F, -0.1885F, -0.005F); break;
            case 1: GlStateManager.translate(-0.725F, -0.1885F, -0.005F); break;
            case 2: GlStateManager.translate(-0.0375F, -0.015F, -0.01F); break;
            default: GlStateManager.translate(-0.7125F, 0.0054F, -0.005F); break;
        }
        GlStateManager.translate(0.75F, 0, 0.4F);
        GlStateManager.scale(0.005F, 0.005F, 0.005F);
        GlStateManager.rotate(90F, 1, 0, 0);
        GlStateManager.rotate(180F, 0, 0, 1);
        if (kind == 3) GlStateManager.rotate(180F, 0, 1, 0);
        GlStateManager.scale(1F, 1F, 0.01F);
        if (flipping == 0 && kind != 3) {
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
            pageToScreen.put(pg, new float[]{MATRIX.get(0), MATRIX.get(1), MATRIX.get(4), MATRIX.get(5), MATRIX.get(12), MATRIX.get(13)});
        }
        drawPage(pg);
        GlStateManager.popMatrix();
    }

    private void drawPage(int pg) {
        if (pg == 1 && entry.has("title")) {
            String key = entry.get("title").getAsString();
            String t = I18n.format(key);
            if (t.equals(key)) t = I18n.format(key + ".name");
            int len = Math.max(fontRenderer.getStringWidth(t), 1);
            float ts = Math.min(135F / len, 2.5F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(65, 7 - 5 * ts, 0);
            GlStateManager.scale(ts, ts, 1F);
            GlStateManager.translate(-len / 2F, 0, 0);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (dx != 0 || dy != 0) fontRenderer.drawString(t, dx, dy, 0xAA977F);
            GlStateManager.translate(0, 0, 0.5F);
            fontRenderer.drawString(t, 0, 0, 0xFFE7BF);
            GlStateManager.popMatrix();
        }
        int start = (pg - 1) * LINES;
        for (int i = start; i < Math.min(lines.size(), start + LINES); i++) fontRenderer.drawString(lines.get(i), 0, (i - start) * 10, TEXT_COLOR);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, 0.5F);
        for (Object[] l : links) {
            int line = (int) l[0];
            if (line < start || line >= start + LINES) continue;
            int lx = fontRenderer.getStringWidth(lines.get(line).substring(0, (int) l[1]));
            int c = !(boolean) l[4] ? LINK_LOCKED : l == hoveredLink ? LINK_HOVER : LINK_COLOR;
            fontRenderer.drawString("§n" + l[2], lx, (line - start) * 10, c);
        }
        GlStateManager.popMatrix();
        String num = String.valueOf(pg);
        GlStateManager.pushMatrix();
        GlStateManager.scale(0.75F, 0.75F, 0.75F);
        fontRenderer.drawString(num, (int) (86 - fontRenderer.getStringWidth(num) * 0.5F), 210, TEXT_COLOR);
        GlStateManager.popMatrix();
        drawWidgets(pg);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private void updateHover(int mx, int my, boolean active) {
        hoveredLink = null;
        lockedHover = false;
        if (!active) return;
        for (Object[] l : links) {
            int line = (int) l[0], pg = line / LINES + 1;
            float[] m = pageToScreen.get(pg);
            if (m == null || (pg - 1) / 2 != spread) continue;
            float det = m[0] * m[3] - m[2] * m[1];
            if (Math.abs(det) < 1e-6F) continue;
            float dx = mx - m[4], dy = my - m[5];
            float px = (m[3] * dx - m[2] * dy) / det, py = (-m[1] * dx + m[0] * dy) / det;
            int lx = fontRenderer.getStringWidth(lines.get(line).substring(0, (int) l[1]));
            int ly = (line % LINES) * 10, lw = fontRenderer.getStringWidth((String) l[2]);
            if (px >= lx && px < lx + lw && py >= ly - 1 && py < ly + 9) {
                if ((boolean) l[4]) { hoveredLink = l; return; }
                lockedHover = true;
            }
        }
    }

    // ------------------------------------------------------------------ widgets
    private static float f(JsonObject w, String k, float d) { return w.has(k) ? w.get(k).getAsFloat() : d; }

    private void drawWidgets(int pg) {
        if (!entry.has("widgets")) return;
        for (JsonElement el : entry.getAsJsonArray("widgets")) {
            JsonObject w = el.getAsJsonObject();
            if ((int) f(w, "display_page", 0) != pg) continue;
            float x = f(w, "x", 0), y = f(w, "y", 0), scale = f(w, "scale", 1F);
            String type = w.get("type").getAsString();
            try {
                switch (type) {
                    case "image": image(w, x, y, scale); break;
                    case "item": {
                        Item it = Item.getByNameOrId(w.get("item").getAsString());
                        if (it != null) item(new ItemStack(it), x, y, 16F * scale, 50);
                        break;
                    }
                    case "entity": entity(w, x, y, scale); break;
                    case "entity_box":
                        entity(w, x + f(w, "entity_x_offset", 0) * scale, y + f(w, "entity_y_offset", 0) * scale, scale);
                        border(w, x, y);
                        break;
                    case "crafting_recipe": recipe(w.get("recipe_id").getAsString().replace(AlexsCaves.MODID + ":", ""), x, y, scale); break;
                    default: break;
                }
            } catch (Exception ex) { if (reported.add(type + pg)) AlexsCaves.LOGGER.warn("Cave book widget {} on {} p{} failed", type, entryPath, pg, ex); }
        }
    }

    private static void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(x0, y1, 0).tex(u0, v1).endVertex();
        b.pos(x1, y1, 0).tex(u1, v1).endVertex();
        b.pos(x1, y0, 0).tex(u1, v0).endVertex();
        b.pos(x0, y0, 0).tex(u0, v0).endVertex();
        Tessellator.getInstance().draw();
    }

    private void flatState() {
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private void image(JsonObject w, float x, float y, float scale) {
        mc.getTextureManager().bindTexture(new ResourceLocation(w.get("image").getAsString()));
        float u0 = f(w, "u0", 0), v0 = f(w, "v0", 0), u1 = f(w, "u1", 16), v1 = f(w, "v1", 16), tw = f(w, "width", 16), th = f(w, "height", 16);
        float hw = (u1 - u0) / 2F, hh = (v1 - v0) / 2F;
        flatState();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, -15);
        GlStateManager.scale(scale, scale, scale);
        quad(-hw, -hh, hw, hh, u0 / tw, v0 / th, u1 / tw, v1 / th);
        GlStateManager.popMatrix();
    }

    /** Original EntityBoxWidget: 9-slice border (10 px corners, 4 px lines on a 64 px texture). */
    private void border(JsonObject w, float x, float y) {
        if (!w.has("box_image")) return;
        mc.getTextureManager().bindTexture(new ResourceLocation(w.get("box_image").getAsString()));
        float bw = f(w, "box_width", 50), bh = f(w, "box_height", 35), bsc = f(w, "box_scale", 1F);
        float c = 10, ln = 4, t = 64F, h = c / 2F, e = c + ln, e1 = e + c;
        flatState();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x - bw * 0.5F * bsc, y - bh * 0.5F * bsc, -13);
        GlStateManager.scale(bsc, bsc, 1F);
        quad(-h, -h, h, h, 0, 0, c / t, c / t);
        quad(bw - h, -h, bw + h, h, e / t, 0, e1 / t, c / t);
        quad(-h, bh - h, h, bh + h, 0, e / t, c / t, e1 / t);
        quad(bw - h, bh - h, bw + h, bh + h, e / t, e / t, e1 / t, e1 / t);
        quad(h, -h, bw - h, h, c / t, 0, e / t, c / t);            // top
        quad(h, bh - h, bw - h, bh + h, c / t, e / t, e / t, e1 / t); // bottom
        quad(-h, h, h, bh - h, 0, c / t, c / t, e / t);            // left
        quad(bw - h, h, bw + h, bh - h, e / t, c / t, e1 / t, e / t); // right
        GlStateManager.popMatrix();
    }

    /** An item centred on (x, y), size px wide (original ItemWidget.renderItem). */
    private void item(ItemStack stack, float x, float y, float size, float z) {
        if (stack.isEmpty()) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.scale(size / 16F, size / 16F, 1F);
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, -8, -8);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        GlStateManager.enableDepth();
    }

    private void entity(JsonObject w, float x, float y, float scale) {
        String id = w.get("entity_id").getAsString();
        Entity e = entityCache.computeIfAbsent(id + w.toString().hashCode(), k -> {
            Entity n = EntityList.createEntityByIDFromName(new ResourceLocation(id), mc.world);
            if (n instanceof EntityLivingBase && w.has("nbt") && !w.get("nbt").getAsString().isEmpty()) {
                try { n.readFromNBT(JsonToNBT.getTagFromJson(w.get("nbt").getAsString())); } catch (Exception ignored) {}
            }
            return n;
        });
        if (!(e instanceof EntityLivingBase)) return;
        EntityLivingBase le = (EntityLivingBase) e;
        le.rotationYaw = le.prevRotationYaw = le.renderYawOffset = le.prevRenderYawOffset = le.rotationYawHead = le.prevRotationYawHead = 0;
        le.rotationPitch = le.prevRotationPitch = 0;
        le.ticksExisted = ticks;
        float es = 100F * scale, bb = Math.max(e.width, e.height);
        if (bb > 1F) es /= bb * 1.5F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 120);
        GlStateManager.scale(es, es, es);
        GlStateManager.rotate(f(w, "rot_x", 0), 1, 0, 0);
        GlStateManager.rotate(f(w, "rot_y", 0), 0, 1, 0);
        GlStateManager.rotate(f(w, "rot_z", 0), 0, 0, 1);
        GlStateManager.rotate(180F, 0, 1, 0);
        GlStateManager.rotate(180F, 0, 0, 1);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1F, 1F, 1F, 1F);
        RenderManager rm = mc.getRenderManager();
        rm.setPlayerViewY(180F);
        rm.setRenderShadow(false);
        rm.renderEntity(e, 0, -1.501D, 0, 0F, 1F, false); // model origin on the anchor, body hangs below it (original book layout)
        rm.setRenderShadow(true);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        GlStateManager.enableDepth();
    }

    /** {stacks-per-slot List<ItemStack[]>, width, result ItemStack, smelting Boolean} or null. */
    private Object[] findRecipe(String id) {
        return recipeCache.computeIfAbsent(id, k -> {
            IRecipe r = CraftingManager.getRecipe(new ResourceLocation(AlexsCaves.MODID, id));
            String out = id.replace("furnace/", "").replace("_smelting", "").replace("_blasting", "");
            String from = null;
            int fi = out.indexOf("_from_");
            if (fi > 0) { from = out.substring(fi + 6); out = out.substring(0, fi); }
            boolean furnace = id.startsWith("furnace/") || id.contains("smelting");
            if (r == null && !furnace) {
                for (IRecipe c : CraftingManager.REGISTRY) {
                    ItemStack o = c.getRecipeOutput();
                    if (!o.isEmpty() && o.getItem().getRegistryName() != null && o.getItem().getRegistryName().getResourcePath().equals(out)) { r = c; break; }
                }
            }
            if (r != null) {
                List<ItemStack[]> slots = new ArrayList<>();
                for (Ingredient ing : r.getIngredients()) slots.add(ing.getMatchingStacks());
                int wdt = r instanceof IShapedRecipe ? ((IShapedRecipe) r).getRecipeWidth() : 3;
                return new Object[]{slots, wdt, r.getRecipeOutput(), false};
            }
            for (Map.Entry<ItemStack, ItemStack> en : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
                ResourceLocation o = en.getValue().getItem().getRegistryName(), in = en.getKey().getItem().getRegistryName();
                if (o == null || in == null || !o.getResourcePath().equals(out)) continue;
                if (from != null && !in.getResourcePath().equals(from)) continue;
                if (from == null && !"alexscaves".equals(in.getResourceDomain()) && !"alexscaves".equals(o.getResourceDomain())) continue;
                return new Object[]{Collections.singletonList(new ItemStack[]{en.getKey()}), 1, en.getValue(), true};
            }
            return null;
        });
    }

    private static ItemStack cycle(ItemStack[] options, int ticks) {
        if (options == null || options.length == 0) return ItemStack.EMPTY;
        ItemStack s = options[(ticks / 20) % options.length].copy();
        if (s.getMetadata() == 32767) s.setItemDamage(0);
        return s;
    }

    /** Original CraftingRecipeWidget layout: grid texture, ingredients cycling every second, enlarged result. */
    @SuppressWarnings("unchecked")
    private void recipe(String id, float x, float y, float scale) {
        Object[] r = findRecipe(id);
        if (r == null) return;
        boolean smelt = (boolean) r[3];
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(scale, scale, 1);
        mc.getTextureManager().bindTexture(smelt ? SMELT_GRID : CRAFT_GRID);
        flatState();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, -15);
        GlStateManager.scale(1.5F, 1.5F, 1);
        quad(-27.5F, -18.5F, 27.5F, 18.5F, 0, 0, 55 / 64F, 37 / 64F);
        GlStateManager.popMatrix();
        List<ItemStack[]> slots = (List<ItemStack[]>) r[0];
        if (smelt) {
            item((ItemStack) r[2], 43, -15, 16F * 1.25F * 1.35F, 50);
            item(cycle(slots.get(0), ticks), -27.5F, -12.5F, 16F, 50);
        } else {
            item((ItemStack) r[2], 57, 2, 16F * 1.25F * 1.35F, 50);
            int wdt = Math.max(1, (int) r[1]);
            for (int i = 0; i < slots.size(); i++) {
                item(cycle(slots.get(i), ticks), -33 + (i % wdt) * 18.75F, -18.5F + (i / wdt) * 19.5F, 16F, 50);
            }
        }
        GlStateManager.popMatrix();
    }

    // ------------------------------------------------------------------ input
    @Override
    protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
        super.mouseClicked(mx, my, button);
        if (button != 0 || !opened()) return;
        updateHover(mx, my, open >= 1F && flipping == 0);
        if (hoveredLink != null) { goTo((String) hoveredLink[3], true); return; }
        float lean = (mx - width / 2F) / bookScale(0);
        if (lean < -CaveBookModel.MOUSE_LEAN_THRESHOLD) turn(-1);
        else if (lean > CaveBookModel.MOUSE_LEAN_THRESHOLD) turn(1);
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) turn(d < 0 ? 1 : -1);
    }

    @Override
    protected void keyTyped(char c, int key) throws java.io.IOException {
        if (key == 205) turn(1);
        else if (key == 203) turn(-1);
        else if (key == 14) goBack();
        else super.keyTyped(c, key);
    }

    @Override public void onGuiClosed() { sound("cave_book_close"); }
}
