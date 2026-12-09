package com.pride.alexscaves.biome.abyssal;

import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.world.ACCaveGen;
import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Abyssal Chasm terrain (OceanTrenchStructurePiece, moved underground): inside the biome cell a vast flooded
 * chasm is carved and filled with water below a thick abyssmarine roof; the floor is muck with tall sea-mount
 * spires rising from it. Every other cavity in the biome is sealed with abyssmarine so the water stays put.
 */
public final class AbyssalGen {
    private AbyssalGen() {}

    private static final IBlockState WATER = Blocks.WATER.getDefaultState();

    public static void column(ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        IBlockState abyss = AbyssalBlocks.ABYSSMARINE.getDefaultState();
        IBlockState stone = Blocks.STONE.getDefaultState();
        // shape: 0 at the biome rim -> 1 in the middle, with ragged noisy walls
        float n1 = ACMath.sampleNoise2D(wx, wz, 30), n2 = ACMath.sampleNoise2D(wx + 1000, wz - 1000, 100);
        float raw = (float) ((s.edge - 0.1) / 0.45) * (0.8F + 0.2F * (1F + n1 + n2) * 0.5F);
        float shape = raw <= 0 ? 0 : ACMath.smin(raw, 1F, 0.3F);
        int waterTop = top - 4;
        int roof = waterTop - (int) ((1 - shape) * 14) - (int) ((ACMath.sampleNoise2D(wx - 300, wz + 70, 18) + 1) * 2);
        float seaFloorExtra = (1F + ACMath.sampleNoise2D(wx - 800, wz - 212, 20)) * 5F;
        int floor = (int) (waterTop - shape * (waterTop - 6) + seaFloorExtra);
        // sea mounts: noisy spires that climb from the floor almost to the roof
        float m = ACMath.sampleNoise2D(wx, wz, 50) + ACMath.sampleNoise2D(wx - 440, wz + 412, 11) * 0.2F + ACMath.sampleNoise2D(wx - 100, wz - 400, 100) * 0.3F - 0.1F;
        if (m > 0.35F) floor = Math.max(floor, floor + (int) ((m - 0.35F) / 0.45F * (roof - floor) * 1.3F));
        floor = Math.max(5, floor);
        boolean carve = shape > 0.02F && floor < roof;
        for (int y = 1; y <= top; y++) {
            IBlockState st = primer.getBlockState(x, y, z);
            if (st.getBlock() == Blocks.BEDROCK) continue;
            if (carve && y >= floor && y <= roof) { primer.setBlockState(x, y, z, WATER); continue; }
            Material mat = st.getMaterial();
            boolean hole = mat == Material.AIR || mat.isLiquid();
            if (hole || ACCaveGen.isStoneLike(st)) {
                // walls: stone near the surface layers, abyssmarine deep down (setWallBlock)
                primer.setBlockState(x, y, z, top - y <= 5 + (wx * 31 + wz * 17 & 1) ? stone : abyss);
            }
        }
        if (carve && floor < waterTop - 12 && m <= 0.35F) {
            primer.setBlockState(x, floor - 1, z, AbyssalBlocks.MUCK.getDefaultState());
            if (rand.nextBoolean() && floor > 3) primer.setBlockState(x, floor - 2, z, AbyssalBlocks.MUCK.getDefaultState());
        }
    }

    // ------------------------------------------------------------------ decoration
    static boolean inBiome(World w, BlockPos p) { return p != null && CaveBiomeMap.get(w.getSeed(), p.getX(), p.getY(), p.getZ()) == CaveBiome.ABYSSAL_CHASM; }

    /** Water block resting on a solid seafloor block, scanning down from the roof. */
    @Nullable
    static BlockPos seafloor(World w, Random r, int bx, int bz) {
        int x = bx + r.nextInt(16), z = bz + r.nextInt(16);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, ACConfig.caveBiomeTopY, z);
        boolean seenWater = false;
        for (; p.getY() > 3; p.move(EnumFacing.DOWN)) {
            IBlockState s = w.getBlockState(p);
            if (s.getBlock() == Blocks.WATER) seenWater = true;
            else if (seenWater) return s.getMaterial().isSolid() ? p.up().toImmutable() : null;
        }
        return null;
    }

    /** Shifts a structure's min corner so its rx x rz footprint stays in the 2x2 chunks being populated (no cascading). */
    static BlockPos inWindow(BlockPos p, BlockPos o, int rx, int rz) {
        int wx = (((p.getX() - 8) >> 4) << 4), wz = (((p.getZ() - 8) >> 4) << 4); // populating chunk's min corner
        int x = Math.max(wx, Math.min(o.getX(), wx + 32 - rx)), z = Math.max(wz, Math.min(o.getZ(), wz + 32 - rz));
        return new BlockPos(x, o.getY(), z);
    }

    static boolean water(World w, BlockPos p) { return w.getBlockState(p).getBlock() == Blocks.WATER; }

    public static void decorate(World w, Random r, int bx, int bz) {
        // flora (abyssal_chasm features: tube_worm, mussel, ping_pong_sponge, 3 anemones)
        for (int i = 0; i < 14; i++) {
            BlockPos p = seafloor(w, r, bx, bz);
            if (!inBiome(w, p) || !water(w, p)) continue;
            int roll = r.nextInt(12);
            if (roll < 3) tubeWorms(w, r, p);
            else if (roll < 5) sponge(w, r, p);
            else if (roll < 9) w.setBlockState(p, (roll == 5 ? AbyssalBlocks.DUSK_ANEMONE : roll == 6 ? AbyssalBlocks.TWILIGHT_ANEMONE : AbyssalBlocks.MIDNIGHT_ANEMONE).getDefaultState(), 2);
            else mussels(w, r, p);
        }
        if (r.nextInt(3) == 0) { BlockPos p = seafloor(w, r, bx, bz); if (inBiome(w, p)) boulder(w, r, p); }
        if (r.nextInt(5) == 0) { BlockPos p = seafloor(w, r, bx, bz); if (inBiome(w, p)) blackVent(w, r, p); }
        if (r.nextInt(14) == 0) { BlockPos p = seafloor(w, r, bx, bz); if (inBiome(w, p) && w.getBlockState(p.down()).getBlock() == AbyssalBlocks.MUCK) whalefall(w, r, p); }
        if (r.nextInt(22) == 0) { BlockPos p = seafloor(w, r, bx, bz); if (inBiome(w, p)) deepOneRuins(w, r, p); }
        if (r.nextInt(25) == 0) { BlockPos p = seafloor(w, r, bx, bz); if (inBiome(w, p)) abyssalLab(w, r, p); } // structure_set abyssal_ruins: spacing 5
    }

    static void tubeWorms(World w, Random r, BlockPos c) {
        for (int i = 0; i < 4 + r.nextInt(6); i++) {
            BlockPos p = c.add(r.nextInt(5) - 2, 0, r.nextInt(5) - 2);
            while (water(w, p.down()) && p.getY() > c.getY() - 3) p = p.down();
            if (!water(w, p) || !w.getBlockState(p.down()).isSideSolid(w, p.down(), EnumFacing.UP)) continue;
            int h = 1 + r.nextInt(5);
            for (int y = 0; y < h && water(w, p.up(y)) && water(w, p.up(y + 1)); y++) w.setBlockState(p.up(y), AbyssalBlocks.TUBE_WORM.getDefaultState(), 2);
        }
    }

    static void sponge(World w, Random r, BlockPos p) {
        int h = 1 + r.nextInt(3);
        for (int y = 0; y < h && water(w, p.up(y)) && water(w, p.up(y + 1)); y++) w.setBlockState(p.up(y), AbyssalBlocks.PING_PONG_SPONGE.getDefaultState(), 2);
    }

    static void mussels(World w, Random r, BlockPos c) {
        for (int i = 0; i < 6; i++) {
            BlockPos p = c.add(r.nextInt(5) - 2, r.nextInt(3), r.nextInt(5) - 2);
            if (!water(w, p)) continue;
            for (EnumFacing f : EnumFacing.values()) {
                BlockPos on = p.offset(f.getOpposite());
                if (w.getBlockState(on).isFullCube() && w.getBlockState(on).getMaterial() == Material.ROCK) {
                    w.setBlockState(p, AbyssalBlocks.MUSSEL.getDefaultState().withProperty(AbyssalBlocks.Mussel.MUSSELS, 1 + r.nextInt(4)), 2);
                    break;
                }
            }
        }
    }

    /** AbyssalBoulderFeature: lumpy abyssmarine blob half-buried in the floor. */
    static void boulder(World w, Random r, BlockPos c) {
        float rad = 1.5F + r.nextFloat() * 2F;
        int ri = (int) Math.ceil(rad);
        for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-ri, -ri, -ri), c.add(ri, ri, ri))) {
            double d = p.distanceSq(c) / (rad * rad) + ACMath.sampleNoise3D(p.getX(), p.getY(), p.getZ(), 3) * 0.3;
            if (d < 1 && water(w, p)) w.setBlockState(p.toImmutable(), (r.nextInt(8) == 0 ? Blocks.STONE : AbyssalBlocks.ABYSSMARINE).getDefaultState(), 2);
        }
    }

    /** BlackVentFeature: a crusty chimney topped with magma; clouds of black smoke and bubbles rise from it (client). */
    static void blackVent(World w, Random r, BlockPos c) {
        int h = 3 + r.nextInt(7);
        for (int y = 0; y < h; y++) {
            BlockPos p = c.up(y);
            if (!water(w, p.up())) break;
            int ring = y < h / 2 ? 1 : 0;
            for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > ring || r.nextInt(5) == 0 && (dx != 0 || dz != 0)) continue;
                w.setBlockState(p.add(dx, 0, dz), (dx == 0 && dz == 0 && y == h - 1 ? Blocks.MAGMA : r.nextInt(4) == 0 ? Blocks.STONE : AbyssalBlocks.ABYSSMARINE).getDefaultState(), 2);
            }
        }
    }

    static void whalefall(World w, Random r, BlockPos bottom) {
        Rotation rot = Rotation.values()[r.nextInt(4)];
        EnumFacing dir = rot.rotate(EnumFacing.SOUTH);
        EnumFacing bend = r.nextBoolean() ? dir.rotateY() : dir.rotateYCCW();
        BlockPos start = bottom.offset(dir.getOpposite(), 5);
        int i = piece(w, r, "whalefall_skull_" + r.nextInt(3), start, rot, false);
        int bendDist = r.nextInt(2);
        int j = piece(w, r, "whalefall_body_" + r.nextInt(4), start.offset(dir, i).offset(bend, bendDist), rot, true) + 1;
        piece(w, r, "whalefall_tail_" + r.nextInt(4), start.offset(dir, i + j).offset(bend, bendDist + r.nextInt(2)), rot, true);
    }

    private static int piece(World w, Random r, String name, BlockPos at, Rotation rot, boolean gravity) {
        NbtStructure s = NbtStructure.get(name);
        if (s == null) return 0;
        boolean sideways = rot == Rotation.CLOCKWISE_90 || rot == Rotation.COUNTERCLOCKWISE_90;
        int rx = sideways ? s.sz : s.sx, rz = sideways ? s.sx : s.sz;
        BlockPos o = at.add(-rx / 2, 0, -rz / 2);
        if (gravity) { // WhalefallProcessor: settle onto the seafloor
            while (o.getY() > 4 && water(w, o.down()) && water(w, o.add(rx / 2, -1, rz / 2))) o = o.down();
        }
        o = o.down(1);
        s.place(w, o, rot, true);
        // bone worms + mussels on the bones (decorateWhalefallPos)
        for (BlockPos p : BlockPos.getAllInBoxMutable(o.add(-1, -1, -1), o.add(rx, s.sy, rz))) {
            if (r.nextInt(5) != 0 || !water(w, p)) continue;
            EnumFacing d = EnumFacing.random(r);
            IBlockState on = w.getBlockState(p.offset(d));
            if (!on.getBlock().getRegistryName().getResourcePath().contains("bone")) continue;
            if (r.nextBoolean()) w.setBlockState(p.toImmutable(), AbyssalBlocks.BONE_WORMS.getDefaultState().withProperty(AbyssalBlocks.AttachedWater.FACING, d.getOpposite()), 2);
            else w.setBlockState(p.toImmutable(), AbyssalBlocks.MUSSEL.getDefaultState().withProperty(AbyssalBlocks.Mussel.MUSSELS, 1 + r.nextInt(4)), 2);
        }
        return s.sz;
    }

    /**
     * AbyssalRuinsStructure: the copper research labs (abyssal_ruins_0..3) on the trench floor, dry inside, settled to
     * the lowest floor under their footprint; data markers fill the barrels with loot and park (wrecked) submarines.
     */
    static void abyssalLab(World w, Random r, BlockPos p) {
        NbtStructure s = NbtStructure.get("abyssal_ruins_" + r.nextInt(4));
        if (s == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        boolean sideways = rot == Rotation.CLOCKWISE_90 || rot == Rotation.COUNTERCLOCKWISE_90;
        int rx = sideways ? s.sz : s.sx, rz = sideways ? s.sx : s.sz;
        BlockPos o = inWindow(p, p.add(-rx / 2, 0, -rz / 2), rx, rz);
        int floor = o.getY();
        for (int dx = 0; dx < rx; dx += Math.max(1, rx - 1)) for (int dz = 0; dz < rz; dz += Math.max(1, rz - 1)) {
            BlockPos c = new BlockPos(o.getX() + dx, o.getY() + 8, o.getZ() + dz);
            while (c.getY() > 4 && (water(w, c) || w.isAirBlock(c))) c = c.down();
            floor = Math.min(floor, c.getY() + 1);
        }
        if (floor > w.getSeaLevel() - 20) return; // the original keeps labs deep (sea level - 40 in a taller world)
        o = new BlockPos(o.getX(), floor, o.getZ());
        s.place(w, o, rot, false);
        for (Object[] m : s.markers(o, rot)) {
            BlockPos at = (BlockPos) m[0];
            String data = (String) m[1];
            w.setBlockState(at, (water(w, at.up()) ? Blocks.WATER : Blocks.AIR).getDefaultState(), 2);
            if (data.equals("loot_chest")) {
                if (!(w.getTileEntity(at.down()) instanceof net.minecraft.tileentity.TileEntityLockableLoot))
                    w.setBlockState(at.down(), Blocks.CHEST.getDefaultState().withProperty(net.minecraft.block.BlockChest.FACING, rot.rotate(EnumFacing.SOUTH)), 2);
                net.minecraft.tileentity.TileEntity te = w.getTileEntity(at.down());
                if (te instanceof net.minecraft.tileentity.TileEntityLockableLoot)
                    ((net.minecraft.tileentity.TileEntityLockableLoot) te).setLootTable(new net.minecraft.util.ResourceLocation("alexscaves", "chests/abyssal_ruins"), r.nextLong());
            } else if (data.equals("submarine") || data.equals("submarine_damaged") && r.nextBoolean()) {
                boolean totaled = data.equals("submarine_damaged");
                while (!water(w, at) && !w.isAirBlock(at) && at.getY() < 250) at = at.up();
                SubmarineEntity sub = new SubmarineEntity(w);
                sub.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360F, 0);
                while (!w.getCollisionBoxes(sub, sub.getEntityBoundingBox()).isEmpty() && sub.posY < 250) sub.setPosition(sub.posX, sub.posY + 1, sub.posZ);
                sub.setDamageLevel(totaled ? 4 : 0);
                sub.setOxidizationLevel(totaled ? 3 : 2);
                w.spawnEntity(sub);
            }
        }
    }

    /** DeepOnesRuinsFeature: abyssmarine temple ruins, sunk into the floor, sometimes with an altar and a mine guardian. */
    static void deepOneRuins(World w, Random r, BlockPos p) {
        NbtStructure s = NbtStructure.get("deep_one_ruins_" + r.nextInt(4));
        if (s == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        boolean side = rot == Rotation.CLOCKWISE_90 || rot == Rotation.COUNTERCLOCKWISE_90;
        BlockPos o = inWindow(p, p.add(-(side ? s.sz : s.sx) / 2, -1 - r.nextInt(3), -(side ? s.sx : s.sz) / 2), side ? s.sz : s.sx, side ? s.sx : s.sz);
        s.place(w, o, rot, true);
        if (r.nextInt(3) == 0) {
            BlockPos a = p.add(r.nextInt(5) - 2, 0, r.nextInt(5) - 2);
            while (water(w, a.down()) && a.getY() > 4) a = a.down();
            if (water(w, a)) w.setBlockState(a, AbyssalBlocks.ABYSSAL_ALTAR.getDefaultState(), 2);
        }
        if (r.nextInt(2) == 0) {
            MineGuardianEntity g = new MineGuardianEntity(w);
            g.setLocationAndAngles(p.getX() + 0.5, p.getY() + 4 + r.nextInt(4), p.getZ() + 0.5, r.nextFloat() * 360F, 0);
            g.enablePersistence();
            if (water(w, new BlockPos(g))) w.spawnEntity(g);
        }
    }
}
