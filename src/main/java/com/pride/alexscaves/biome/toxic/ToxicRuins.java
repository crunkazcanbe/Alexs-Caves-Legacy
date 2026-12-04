package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

import java.util.Map;
import java.util.Random;

/** UndergroundRuinsFeature for the 12 original toxic_ruins templates (converted by tools/convert_structures.py). */
public final class ToxicRuins {
    private ToxicRuins() {}
    private static final ResourceLocation LOOT = new ResourceLocation(AlexsCaves.MODID, "chests/toxic_ruins");

    public static void build(World w, Random r, BlockPos floor) {
        if (!(w instanceof WorldServer)) return;
        MinecraftServer server = w.getMinecraftServer();
        TemplateManager tm = ((WorldServer) w).getStructureTemplateManager();
        Template t = tm.get(server, new ResourceLocation(AlexsCaves.MODID, "toxic_ruins_" + r.nextInt(12)));
        if (t == null || t.getSize().getX() == 0) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        PlacementSettings s = new PlacementSettings().setRotation(rot).setMirror(Mirror.NONE).setRandom(r).setReplacedBlock(Blocks.STRUCTURE_VOID);
        BlockPos size = t.transformedSize(rot);
        BlockPos corner = floor.add(-size.getX() / 2, -1, -size.getZ() / 2);
        BlockPos zero = t.getZeroPositionWithTransform(corner, Mirror.NONE, rot);
        t.addBlocksToWorld(w, zero, s, 2);
        for (Map.Entry<BlockPos, String> e : t.getDataBlocks(zero, s).entrySet()) {
            w.setBlockState(e.getKey(), Blocks.AIR.getDefaultState(), 2);
            if ("loot_chest".equals(e.getValue())) {
                BlockPos c = e.getKey().down();
                w.setBlockState(c, Blocks.CHEST.getDefaultState(), 2);
                TileEntity te = w.getTileEntity(c);
                if (te instanceof TileEntityChest) ((TileEntityChest) te).setLootTable(LOOT, r.nextLong());
            }
        }
    }
}
