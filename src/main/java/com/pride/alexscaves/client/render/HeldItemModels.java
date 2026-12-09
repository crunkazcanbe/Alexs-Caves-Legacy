package com.pride.alexscaves.client.render;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.citadel.AdvancedEntityModel;
import com.pride.alexscaves.client.model.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The original ACItemstackRenderer split for weapons: in the GUI / on the ground / in frames the item shows its flat
 * "*_inventory" sprite, held in a hand it is the 3D Citadel model (club, spears, ortholance, sea staff, sugar staff,
 * dreadbow, galena gauntlet, shot gum). 1.12 version: the item's inventory model is wrapped so handlePerspective hands
 * back a builtin/entity model (the original item json with its display transforms) for hand transforms only; the
 * TileEntityItemStackRenderer then draws the model with the original translations.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class HeldItemModels {
    /** item id -> (texture, render) ; the "held" json is models/item/<id>_held.json (parent builtin/entity, original display). */
    private static final String[] IDS = {"primitive_club", "limestone_spear", "extinction_spear", "ortholance", "sea_staff", "sugar_staff", "frostmint_spear", "dreadbow", "galena_gauntlet", "shot_gum"};
    static ItemCameraTransforms.TransformType lastType = ItemCameraTransforms.TransformType.NONE;

    private HeldItemModels() {}

    @SubscribeEvent
    public static void models(ModelRegistryEvent e) {
        Renderer r = new Renderer();
        for (String id : IDS) {
            Item i = Item.REGISTRY.getObject(new ResourceLocation(AlexsCaves.MODID, id));
            if (i == null) continue;
            i.setTileEntityItemStackRenderer(r);
            // "throwing" (spears) / "charging" (ortholance) predicates of the original held jsons: drawn back while in use
            net.minecraft.item.IItemPropertyGetter using = (st, w, ent) -> ent != null && ent.isHandActive() && ent.getActiveItemStack() == st ? 1F : 0F;
            i.addPropertyOverride(new ResourceLocation("throwing"), using);
            i.addPropertyOverride(new ResourceLocation("charging"), using);
            ModelLoader.registerItemVariants(i, new ResourceLocation(AlexsCaves.MODID, id + "_held"));
        }
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent e) {
        for (String id : IDS) {
            ModelResourceLocation inv = new ModelResourceLocation(AlexsCaves.MODID + ":" + id, "inventory");
            IBakedModel flat = e.getModelRegistry().getObject(inv);
            IBakedModel held = e.getModelRegistry().getObject(new ModelResourceLocation(AlexsCaves.MODID + ":" + id + "_held", "inventory"));
            if (flat == null || held == null) continue;
            e.getModelRegistry().putObject(inv, new Split(flat, held, id.equals("galena_gauntlet") || id.equals("shot_gum")));
        }
    }

    static boolean hand(ItemCameraTransforms.TransformType t) {
        return t == ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND || t == ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                || t == ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND || t == ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND;
    }

    /** Flat sprite everywhere except in hands. */
    private static final class Split implements IBakedModel {
        private final IBakedModel flat, held;
        private final boolean always;
        Split(IBakedModel flat, IBakedModel held, boolean always) { this.flat = flat; this.held = held; this.always = always; }
        @Override public List<BakedQuad> getQuads(@Nullable IBlockState s, @Nullable EnumFacing f, long r) { return flat.getQuads(s, f, r); }
        @Override public boolean isAmbientOcclusion() { return flat.isAmbientOcclusion(); }
        @Override public boolean isGui3d() { return flat.isGui3d(); }
        @Override public boolean isBuiltInRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleTexture() { return flat.getParticleTexture(); }
        @SuppressWarnings("deprecation") @Override public ItemCameraTransforms getItemCameraTransforms() { return flat.getItemCameraTransforms(); }
        /** Resolve both sides' overrides (flat: dreadbow pulling sprites, held: throwing / charging poses). */
        @Override public ItemOverrideList getOverrides() {
            return new ItemOverrideList(java.util.Collections.emptyList()) {
                @Override public IBakedModel handleItemState(IBakedModel orig, ItemStack st, @Nullable net.minecraft.world.World w, @Nullable net.minecraft.entity.EntityLivingBase e) {
                    IBakedModel f = flat.getOverrides().handleItemState(flat, st, w, e), h = held.getOverrides().handleItemState(held, st, w, e);
                    return f == flat && h == held ? orig : new Split(f, h, always);
                }
            };
        }
        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType t) {
            lastType = t;
            return hand(t) || always ? held.handlePerspective(t) : flat.handlePerspective(t);
        }
    }

    /** ACItemstackRenderer's held branches, PoseStack -> GL. Called with the builtin model's display transform applied and -0.5 offset. */
    static final class Renderer extends TileEntityItemStackRenderer {
        private final Map<String, AdvancedEntityModel> models = new HashMap<>();
        private final GalenaGauntletModel gauntletLeft = new GalenaGauntletModel(true), gauntletRight = new GalenaGauntletModel(false);

        Renderer() {
            models.put("primitive_club", new PrimitiveClubModel());
            models.put("limestone_spear", new LimestoneSpearModel());
            models.put("extinction_spear", new ExtinctionSpearModel());
            models.put("ortholance", new OrtholanceModel());
            models.put("sea_staff", new SeaStaffModel());
            models.put("sugar_staff", new SugarStaffModel());
            models.put("frostmint_spear", new FrostmintSpearModel());
            models.put("dreadbow", new DreadbowModel());
            models.put("shot_gum", new ShotGumModel());
        }

        private static ResourceLocation tex(String n) { return new ResourceLocation(AlexsCaves.MODID, "textures/entity/" + (n.equals("ortholance") || n.equals("sea_staff") ? "deep_one/" : "") + n + ".png"); }

        @Override
        public void renderByItem(ItemStack s, float pt) {
            Minecraft mc = Minecraft.getMinecraft();
            String id = s.getItem().getRegistryName().getResourcePath();
            ItemCameraTransforms.TransformType t = lastType;
            boolean first = t == ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND || t == ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND;
            boolean left = t == ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND || t == ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND;
            EntityPlayerSP p = mc.player;
            float age = p == null ? 0F : p.ticksExisted + pt;
            int use = p != null && p.isHandActive() && p.getActiveItemStack() == s ? s.getMaxItemUseDuration() - p.getItemInUseCount() : 0;
            GlStateManager.pushMatrix();
            GlStateManager.enableRescaleNormal();
            GlStateManager.disableCull();
            switch (id) {
                case "galena_gauntlet": {
                    GlStateManager.translate(0.5F, 0.5F, 0.5F); // builtin offset (-0.5) undone, PoseStack origin
                    GlStateManager.rotate(-90, 1, 0, 0);
                    GlStateManager.rotate(-180, 0, 1, 0);
                    float open = Math.min(5F, use + (use > 0 ? pt : 0)) / 5F, close = 1F - open;
                    GalenaGauntletModel m = left ? gauntletLeft : gauntletRight;
                    m.setupAnim(null, open, 0, age, 0, 0);
                    draw(m, tex("galena_gauntlet"));
                    glow(m, tex("galena_gauntlet_blue"), open);
                    glow(m, tex("galena_gauntlet_red"), close);
                    break;
                }
                case "shot_gum": {
                    int ammo = s.hasTagCompound() ? s.getTagCompound().getInteger("Gumballs") : 0;
                    float shoot = s.hasTagCompound() ? s.getTagCompound().getInteger("ShootTime") / 5F : 0F;
                    float crank = s.hasTagCompound() ? s.getTagCompound().getFloat("CrankAngle") : 0F;
                    GlStateManager.translate(0.5F, 1.5F, 0.5F);
                    GlStateManager.rotate(-180, 1, 0, 0);
                    GlStateManager.rotate(180, 0, 1, 0);
                    GlStateManager.scale(0.8F, 0.8F, 0.8F);
                    ShotGumModel m = (ShotGumModel) models.get(id);
                    m.setupAnim(null, shoot, ammo, crank, 0, 0);
                    draw(m, tex("shot_gum"));
                    GlStateManager.enableBlend();
                    GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                    draw(m, tex("shot_gum_glass"));
                    GlStateManager.disableBlend();
                    break;
                }
                default: {
                    AdvancedEntityModel m = models.get(id);
                    if (m == null) break;
                    GlStateManager.translate(0.5F, 0.5F, 0.5F);
                    if (id.equals("dreadbow")) {
                        float pull = Math.min(use / 20F, 1F);
                        if (first) { GlStateManager.translate(left ? -0.1F : 0.1F, 0.1F, -0.1F); GlStateManager.scale(0.5F, 0.5F, 0.5F); GlStateManager.rotate(15, 1, 0, 0); }
                        else { GlStateManager.translate(left ? 0.1F : -0.1F, -0.45F, 0.35F - pull * 0.3F); GlStateManager.rotate(left ? 7 : -7, 0, 1, 0); }
                        ((DreadbowModel) m).setupAnim(null, pull, age, 0, 0, 0);
                        draw(m, tex("dreadbow"));
                        glow(m, tex("dreadbow_eye"), 1F);
                        break;
                    }
                    GlStateManager.rotate(-180, 1, 0, 0);
                    switch (id) {
                        case "primitive_club": GlStateManager.translate(0, -1.15F, -0.1F); if (first) { GlStateManager.translate(0, 0.1F, 0); GlStateManager.scale(0.8F, 0.8F, 0.8F); } break;
                        case "limestone_spear": case "extinction_spear": case "frostmint_spear":
                            GlStateManager.translate(0, -0.85F, -0.1F); if (first) { GlStateManager.translate(0, 0.5F, 0); GlStateManager.scale(0.75F, 0.75F, 0.75F); } break;
                        case "sea_staff": GlStateManager.translate(0, -0.5F, 0); if (first) GlStateManager.scale(0.6F, 0.6F, 0.6F); break;
                        case "ortholance": GlStateManager.translate(0, -1.1F, 0); if (first) GlStateManager.scale(0.6F, 1F, 0.6F); break;
                        case "sugar_staff": GlStateManager.translate(0, -1.0F, 0); if (first) { GlStateManager.translate(0, 0.4F, 0); GlStateManager.scale(0.6F, 0.6F, 0.6F); } ((SugarStaffModel) m).setupAnim(null, 0, 0, age, 0, 0); break;
                    }
                    if (!id.equals("sugar_staff")) m.resetToDefaultPose();
                    if (id.equals("extinction_spear")) { // full bright + unlit translucent pass in the original
                        float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
                        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
                        GlStateManager.enableBlend();
                        draw(m, tex("extinction_spear"));
                        GlStateManager.disableBlend();
                        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
                    } else draw(m, tex(id));
                }
            }
            if (s.hasEffect()) glint(id.equals("galena_gauntlet") ? (left ? gauntletLeft : gauntletRight) : models.get(id));
            GlStateManager.enableCull();
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }

        private static void draw(AdvancedEntityModel m, ResourceLocation tex) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
            GlStateManager.color(1F, 1F, 1F, 1F);
            m.renderParts(0.0625F);
        }

        /** eyes / getEyesAlphaEnabled layer: additive, full bright, alpha-faded. */
        private static void glow(AdvancedEntityModel m, ResourceLocation tex, float alpha) {
            if (alpha <= 0.01F) return;
            float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
            GlStateManager.color(1F, 1F, 1F, alpha);
            m.renderParts(0.0625F);
            GlStateManager.color(1F, 1F, 1F, 1F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
        }

        /** Enchantment glint over the model (getArmorFoilBuffer / getVertexConsumerFoil). */
        private static void glint(@Nullable AdvancedEntityModel m) {
            if (m == null) return;
            Minecraft mc = Minecraft.getMinecraft();
            mc.getTextureManager().bindTexture(new ResourceLocation("textures/misc/enchanted_item_glint.png"));
            GlStateManager.enableBlend();
            GlStateManager.depthFunc(514);
            GlStateManager.depthMask(false);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_COLOR, GlStateManager.DestFactor.ONE);
            GlStateManager.color(0.5F, 0.25F, 0.8F, 1F);
            GlStateManager.disableLighting();
            for (int i = 0; i < 2; i++) {
                GlStateManager.matrixMode(5890);
                GlStateManager.loadIdentity();
                GlStateManager.scale(0.33F, 0.33F, 0.33F);
                GlStateManager.rotate(30F - i * 60F, 0, 0, 1);
                GlStateManager.translate(0F, (Minecraft.getSystemTime() % 3000L) / 3000F * (0.001F * 8000F) * (i == 0 ? 1 : -1) * 0.1F, 0F);
                GlStateManager.matrixMode(5888);
                m.renderParts(0.0625F);
            }
            GlStateManager.matrixMode(5890);
            GlStateManager.loadIdentity();
            GlStateManager.matrixMode(5888);
            GlStateManager.enableLighting();
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.depthMask(true);
            GlStateManager.depthFunc(515);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
        }
    }
}
