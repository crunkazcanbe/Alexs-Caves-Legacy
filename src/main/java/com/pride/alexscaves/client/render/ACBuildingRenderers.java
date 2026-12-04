package com.pride.alexscaves.client.render;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.entity.PewenBoatEntity;
import com.pride.alexscaves.client.model.PewenBoatModel;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderBoat;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntitySignRenderer;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;

/** Pewen boat / sign renderers: vanilla geometry with the original pewen textures (same UV layouts). */
public final class ACBuildingRenderers {
    private ACBuildingRenderers() {}
    private static final ResourceLocation BOAT = new ResourceLocation(AlexsCaves.MODID, "textures/entity/boat/pewen_boat.png");
    private static final ResourceLocation SIGN = new ResourceLocation(AlexsCaves.MODID, "textures/entity/signs/pewen.png");
    private static final ResourceLocation VANILLA_SIGN = new ResourceLocation("textures/entity/sign.png");

    /** Original PewenBoatModel (tall prow, seats) with paddles; water mask written to depth only like vanilla boats. */
    public static class Boat extends RenderBoat {
        private final PewenBoatModel model = new PewenBoatModel();
        public Boat(RenderManager rm) { super(rm); }
        @Override protected ResourceLocation getEntityTexture(EntityBoat e) { return BOAT; }

        @Override
        public void doRender(EntityBoat e, double x, double y, double z, float yaw, float pt) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y + 1.5, z);
            setupRotation(e, yaw, pt);
            bindEntityTexture(e);
            model.setupAnim(e, 0, 0, pt, 0, 0);
            model.renderParts(0.0625F);
            if (!e.isInsideOfMaterial(net.minecraft.block.material.Material.WATER)) {
                GlStateManager.colorMask(false, false, false, false);
                model.water_mask.render(0.0625F);
                GlStateManager.colorMask(true, true, true, true);
            }
            GlStateManager.popMatrix();
            if (!renderOutlines) renderName(e, x, y, z);
        }

        @Override
        public void setupRotation(EntityBoat e, float yaw, float pt) {
            GlStateManager.rotate(180F - yaw, 0F, 1F, 0F);
            float hurt = e.getTimeSinceHit() - pt, dmg = Math.max(0F, e.getDamageTaken() - pt);
            if (hurt > 0F) GlStateManager.rotate(net.minecraft.util.math.MathHelper.sin(hurt) * hurt * dmg / 10F * e.getForwardDirection(), 1F, 0F, 0F);
            GlStateManager.scale(-1F, -1F, 1F);
        }

        @Override public boolean isMultipass() { return false; }
    }

    public static class Sign extends TileEntitySignRenderer {
        @Override protected void bindTexture(ResourceLocation rl) { super.bindTexture(VANILLA_SIGN.equals(rl) ? SIGN : rl); }
    }
}
