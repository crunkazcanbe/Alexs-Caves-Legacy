package com.pride.alexscaves.client.render;

import com.pride.alexscaves.entity.FallingTreeEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/** Draws the toppling tree: every block rotated around the trunk base toward the fall direction. */
public class FallingTreeRenderer extends Render<FallingTreeEntity> {
    public FallingTreeRenderer(RenderManager rm) { super(rm); shadowSize = 0; }

    @Override
    public void doRender(FallingTreeEntity e, double x, double y, double z, float yaw, float pt) {
        float f = e.prevFall + (e.fall - e.prevFall) * pt;
        EnumFacing d = e.fallDir;
        BlockRendererDispatcher brd = Minecraft.getMinecraft().getBlockRendererDispatcher();
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        // pivot at the base edge on the fall side; axis = horizontal perpendicular to the fall direction
        GlStateManager.translate(d.getFrontOffsetX() * 0.5, 0, d.getFrontOffsetZ() * 0.5);
        GlStateManager.rotate(f * 90F, d.getFrontOffsetZ(), 0, -d.getFrontOffsetX());
        GlStateManager.translate(-d.getFrontOffsetX() * 0.5, 0, -d.getFrontOffsetZ() * 0.5);
        int light = e.getBrightnessForRender();
        for (int i = 0; i < e.states.size(); i++) {
            IBlockState st = e.states.get(i);
            if (st.getRenderType() != EnumBlockRenderType.MODEL) continue;
            BlockPos o = e.offsets.get(i);
            GlStateManager.pushMatrix();
            GlStateManager.translate(o.getX() - 0.5, o.getY(), o.getZ() + 0.5);
            brd.renderBlockBrightness(st, e.world.getLightBrightness(new BlockPos(e).up(o.getY())));
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    @Override
    protected ResourceLocation getEntityTexture(FallingTreeEntity e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
}
