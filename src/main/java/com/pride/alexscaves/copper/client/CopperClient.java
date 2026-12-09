package com.pride.alexscaves.copper.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.model.CopperValveModel;
import com.pride.alexscaves.copper.ACCopper;
import com.pride.alexscaves.copper.CopperValve;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;

/** Copper block models ignore the wax flag; the valve wheel is a TESR with the original model. */
public final class CopperClient {
    private CopperClient() {}

    public static void preInit() { ClientRegistry.bindTileEntitySpecialRenderer(CopperValve.Tile.class, new ValveRenderer()); }

    public static void models() {
        for (Block[] row : new Block[][]{ACCopper.FULL, ACCopper.CUT, ACCopper.CUT_STAIRS, ACCopper.CUT_SLAB})
            for (Block b : row) ModelLoader.setCustomStateMapper(b, new StateMap.Builder().ignore(ACCopper.WAXED).build());
        ModelLoader.setCustomStateMapper(ACCopper.COPPER_VALVE, new StateMap.Builder().ignore(CopperValve.FACING, CopperValve.TURNED).build());
    }

    /** CopperValveBlockRenderer: model points out of the face it is mounted on, wheel winds down 4 px with a full turn. */
    static class ValveRenderer extends TileEntitySpecialRenderer<CopperValve.Tile> {
        private static final ResourceLocation TEX = new ResourceLocation(AlexsCaves.MODID, "textures/entity/copper_valve.png");
        private final CopperValveModel model = new CopperValveModel();

        @Override
        public void render(CopperValve.Tile t, double x, double y, double z, float pt, int destroy, float alpha) {
            if (!(t.getWorld().getBlockState(t.getPos()).getBlock() instanceof CopperValve)) return;
            EnumFacing f = t.getWorld().getBlockState(t.getPos()).getValue(CopperValve.FACING);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
            // rotate "up" onto the facing (Direction.getRotation of the 1.20 renderer)
            switch (f) {
                case DOWN: GlStateManager.rotate(180, 1, 0, 0); break;
                case NORTH: GlStateManager.rotate(-90, 1, 0, 0); break;
                case SOUTH: GlStateManager.rotate(90, 1, 0, 0); break;
                case WEST: GlStateManager.rotate(90, 0, 0, 1); break;
                case EAST: GlStateManager.rotate(-90, 0, 0, 1); break;
                default: break;
            }
            // entity model space: y down, origin 1.5 blocks above the feet
            GlStateManager.translate(0, 1.0, 0);
            GlStateManager.rotate(180, 0, 0, 1);
            model.setupAnim(null, 0, 0, t.getDownAmount(pt), 0, 0);
            bindTexture(TEX);
            GlStateManager.disableCull();
            GlStateManager.enableRescaleNormal();
            model.renderParts(0.0625F);
            GlStateManager.disableRescaleNormal();
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
    }
}
