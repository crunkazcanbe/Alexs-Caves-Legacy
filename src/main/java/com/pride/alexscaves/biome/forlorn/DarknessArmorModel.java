package com.pride.alexscaves.biome.forlorn;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/** DarknessArmorModel: hood with two swaying horn-tails, chest gem and a two-part cape (128x128 darkness_armor.png). */
public class DarknessArmorModel extends ModelBiped {
    private final ModelRenderer rTail1, rTail2, lTail1, lTail2, cape, capeTail, gem;

    public DarknessArmorModel() {
        super(0F, 0F, 128, 128);
        bipedHead = new ModelRenderer(this, 0, 0);
        bipedHead.setRotationPoint(0, 0, 0);
        ModelRenderer hood = new ModelRenderer(this, 68, 112);
        hood.addBox(-6F, -2F, -5.5F, 12, 4, 12, 0F);
        bipedHead.addChild(hood);
        ModelRenderer hood2 = new ModelRenderer(this, 32, 0);
        hood2.addBox(-4F, -8F, -4F, 8, 8, 8, 1.5F);
        bipedHead.addChild(hood2);
        rTail1 = new ModelRenderer(this, 104, 105);
        rTail1.setRotationPoint(4.5F, -8.25F, 2F);
        rTail1.addBox(-2.5F, -2.75F, -1F, 5, 5, 7, 0F);
        bipedHead.addChild(rTail1);
        rTail2 = new ModelRenderer(this, 104, 108);
        rTail2.setRotationPoint(0F, 0.25F, 5.5F);
        rTail2.addBox(0F, -2F, -1.5F, 0, 4, 10, 0F);
        rTail1.addChild(rTail2);
        lTail1 = new ModelRenderer(this, 104, 105);
        lTail1.mirror = true;
        lTail1.setRotationPoint(-4.5F, -8.25F, 2F);
        lTail1.addBox(-2.5F, -2.75F, -1F, 5, 5, 7, 0F);
        bipedHead.addChild(lTail1);
        lTail2 = new ModelRenderer(this, 104, 108);
        lTail2.mirror = true;
        lTail2.setRotationPoint(0F, 0.25F, 5.5F);
        lTail2.addBox(0F, -2F, -1.5F, 0, 4, 10, 0F);
        lTail1.addChild(lTail2);
        bipedHeadwear = new ModelRenderer(this, 0, 0);
        bipedHeadwear.showModel = false;
        bipedBody = new ModelRenderer(this, 0, 0);
        bipedBody.setRotationPoint(0, 0, 0);
        gem = new ModelRenderer(this, 57, 123);
        gem.addBox(-1.5F, 1F, -3.5F, 3, 3, 2, 0F);
        bipedBody.addChild(gem);
        cape = new ModelRenderer(this, 30, 111);
        cape.setRotationPoint(0F, -1F, 3F);
        cape.addBox(-7F, 0.5F, 1F, 14, 0, 11, 0F);
        cape.setTextureOffset(5, 111).addBox(-5F, 0F, 0F, 10, 1, 16, 0F);
        bipedBody.addChild(cape);
        capeTail = new ModelRenderer(this, -17, 94);
        capeTail.setRotationPoint(0F, 0.5F, 14.5F);
        capeTail.addBox(-7F, 0F, -1.5F, 14, 0, 17, 0F);
        cape.addChild(capeTail);
        bipedRightArm = new ModelRenderer(this, 0, 0); bipedRightArm.showModel = false;
        bipedLeftArm = new ModelRenderer(this, 0, 0); bipedLeftArm.showModel = false;
        bipedRightLeg = new ModelRenderer(this, 0, 0); bipedRightLeg.showModel = false;
        bipedLeftLeg = new ModelRenderer(this, 0, 0); bipedLeftLeg.showModel = false;
    }

    @Override
    public void setRotationAngles(float ls, float lsa, float age, float yaw, float pitch, float scale, Entity e) {
        super.setRotationAngles(ls, lsa, age, yaw, pitch, scale, e);
        float limb = Math.min(1F, lsa);
        float still = 1F - limb;
        float capeIdle = (float) Math.toRadians(Math.sin(age * 0.05F) * 10F + 5F) * still;
        float tailIdle = (float) Math.toRadians(Math.sin(age * 0.05F - 1F) * 10F) * still;
        float capeWalk = (float) Math.toRadians(Math.sin(age * 0.5F) * 15F) * limb;
        float tailWalk = (float) Math.toRadians(Math.sin(age * 0.5F - 1.5F) * 10F) * limb;
        float hornsStill = (float) Math.toRadians(Math.sin(age * 0.1F + 1F) * 5F + 2.5F) * still;
        float hornsWalk = (float) Math.toRadians(Math.cos(age * 0.6F + 2F) * 8F) * limb;
        float h1 = (float) Math.toRadians(Math.cos(age * 0.1F + 2F) * 10F), h2 = (float) Math.toRadians(Math.cos(age * 0.1F + 3F) * 20F - 10F);
        cape.rotateAngleX = -(float) (still * Math.toRadians(70)) + capeIdle + capeWalk;
        capeTail.rotateAngleX = -(float) (still * Math.toRadians(-25)) + tailIdle + tailWalk;
        rTail1.rotateAngleX = lTail1.rotateAngleX = hornsStill + hornsWalk;
        lTail1.rotateAngleY = h1 + (float) Math.toRadians(-30) * still;
        rTail1.rotateAngleY = -h1 + (float) Math.toRadians(30) * still;
        lTail2.rotateAngleY = h2;
        rTail2.rotateAngleY = -h2;
    }

    @Override
    public void render(Entity e, float ls, float lsa, float age, float yaw, float pitch, float scale) {
        GlStateManager.disableCull();
        super.render(e, ls, lsa, age, yaw, pitch, scale);
        // darkness_armor_glow: emissive eyes / gem (CustomArmorPostRender eyes pass)
        net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(new net.minecraft.util.ResourceLocation("alexscaves", "textures/armor/darkness_armor_glow.png"));
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        super.render(e, ls, lsa, age, yaw, pitch, scale);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        if (e instanceof EntityLivingBase) { int b = ((EntityLivingBase) e).getBrightnessForRender(); OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, b % 65536, b / 65536F); }
        GlStateManager.enableCull();
    }
}
