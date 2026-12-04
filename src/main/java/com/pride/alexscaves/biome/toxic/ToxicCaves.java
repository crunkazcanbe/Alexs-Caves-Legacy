package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.ACConfig;
import com.pride.alexscaves.biome.toxic.entity.*;
import com.pride.alexscaves.registry.ACEntities;
import com.pride.alexscaves.world.ACCaveGen;
import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiome;
import com.pride.alexscaves.world.CaveBiomeMap;
import com.pride.alexscaves.world.feature.ACDecorator;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/** Toxic Caves: radrock acid pits, uranium, sulfur, geothermal vents, sirens, ruins; Tremorzilla and friends; the nuke. */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ToxicCaves {
    private ToxicCaves() {}

    public static final DamageSource ACID_DAMAGE = new DamageSource("acid_0");
    public static final DamageSource RADIATION_DAMAGE = new DamageSource("radiation_0").setDamageBypassesArmor();
    public static final DamageSource NUKE_DAMAGE = new DamageSource("nuke_1").setDamageBypassesArmor().setExplosion();
    public static final DamageSource RAYGUN_DAMAGE = new DamageSource("raygun_0");
    public static final Potion IRRADIATED = new IrradiatedPotion();

    /** Client particle sink, set by ToxicClient (no-op on a dedicated server). */
    public interface Fx { void spawn(int kind, double x, double y, double z, double a, double b, double c); }
    public static Fx FX = (k, x, y, z, a, b, c) -> {};
    public static void fx(int kind, double x, double y, double z, double a, double b, double c) { FX.spawn(kind, x, y, z, a, b, c); }

    public static void blocks() { ToxicBlocks.load(); }
    public static void items() { ToxicItems.load(); }

    public static void entities(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.mob(e, "nucleeper", NucleeperEntity.class, 0x95A1A5, 0x00FF00, 80);
        ACEntities.mob(e, "radgill", RadgillEntity.class, 0x43302C, 0xE8E400, 64);
        ACEntities.mob(e, "brainiac", BrainiacEntity.class, 0x3E5136, 0xE97B9A, 80);
        ACEntities.mob(e, "gammaroach", GammaroachEntity.class, 0x56682A, 0x1B1F18, 64);
        ACEntities.mob(e, "raycat", RaycatEntity.class, 0x67FF00, 0x030A00, 64);
        ACEntities.mob(e, "tremorzilla", TremorzillaEntity.class, 0x3A3A2F, 0xA5F200, 256);
        ACEntities.plain(e, "nuclear_bomb", NuclearBombEntity.class, 128, 1);
        ACEntities.plain(e, "nuclear_explosion", NuclearExplosionEntity.class, 512, 20);
        ACEntities.plain(e, "thrown_waste_drum", ThrownWasteDrumEntity.class, 64, 1);
        ACEntities.plain(e, "cinder_brick", CinderBrickEntity.class, 64, 2);
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.register(new ToxicEvents());
        GameRegistry.registerTileEntity(ToxicBlockTypes.VentTile.class, new ResourceLocation(AlexsCaves.MODID, "geothermal_vent"));
        GameRegistry.registerTileEntity(ToxicBlockTypes.SirenTile.class, new ResourceLocation(AlexsCaves.MODID, "nuclear_siren"));
        GameRegistry.registerTileEntity(NuclearFurnace.Tile.class, new ResourceLocation(AlexsCaves.MODID, "nuclear_furnace"));
        GameRegistry.addSmelting(ToxicItems.RADGILL, new ItemStack(ToxicItems.COOKED_RADGILL), 0.35F);
        GameRegistry.addSmelting(ToxicBlocks.RADROCK_URANIUM_ORE, new ItemStack(ToxicItems.URANIUM), 1F);
        GameRegistry.addSmelting(ToxicItems.SULFUR_DUST, new ItemStack(Items.GUNPOWDER), 0.1F);
    }

    @SubscribeEvent
    public static void potions(RegistryEvent.Register<Potion> e) { e.getRegistry().register(IRRADIATED); }

    public static boolean resistsRadiation(Entity e) {
        return e instanceof RaycatEntity || e instanceof TremorzillaEntity || e instanceof NucleeperEntity || e instanceof GammaroachEntity
                || e instanceof RadgillEntity || e instanceof BrainiacEntity;
    }

    public static boolean resistsAcid(Entity e) { return e instanceof RadgillEntity || e instanceof TremorzillaEntity || e instanceof GammaroachEntity; }

    /** Pieces of hazmat suit worn (0-4); each cuts radiation by 25 %. */
    public static int hazmatWorn(EntityLivingBase e) {
        int n = 0;
        for (EntityEquipmentSlot s : EntityEquipmentSlot.values()) {
            if (s.getSlotType() == EntityEquipmentSlot.Type.ARMOR && e.getItemStackFromSlot(s).getItem() instanceof HazmatArmorItem) n++;
        }
        return n;
    }

    // ================================================================== worldgen
    /** Acid pits: AcidPitStructure random_spread spacing 6 chunks, bowl radius ~90 / height 50, scaled to the 1.12 depth. */
    private static final int PIT_SPACING = 96;

    public static void column(World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        IBlockState radrock = ToxicBlocks.RADROCK.getDefaultState();
        for (int y = 1; y <= top; y++) {
            if (ACCaveGen.isStoneLike(primer.getBlockState(x, y, z))) primer.setBlockState(x, y, z, radrock);
        }
        float edgeFade = ACMath.smin((float) s.edge * 4F, 1F, 0.3F);
        if (edgeFade <= 0.05F) return;
        IBlockState acid = ToxicBlocks.ACID.getDefaultState();
        IBlockState air = Blocks.AIR.getDefaultState();
        long seed = w.getSeed();
        int cellX = Math.floorDiv(wx, PIT_SPACING), cellZ = Math.floorDiv(wz, PIT_SPACING);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) {
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
                Random r = new Random(seed + cx * 341873128712L + cz * 132897987541L + 7);
                int ox = cx * PIT_SPACING + 16 + r.nextInt(PIT_SPACING - 32);
                int oz = cz * PIT_SPACING + 16 + r.nextInt(PIT_SPACING - 32);
                int oy = 26 + r.nextInt(8);
                float radius = (40 + r.nextInt(14)) * edgeFade;
                int height = 23;
                int acidTop = oy - 6;
                double dh = (wx - ox) * (double) (wx - ox) + (wz - oz) * (double) (wz - oz);
                if (dh > radius * radius * 2.2) continue;
                for (int y = Math.min(top - 3, oy + height); y >= Math.max(3, oy - height); y--) {
                    float widthNoise = Math.min(ACMath.sampleNoise3D(wx, y, wz, radius) - 0.5F, 1.0F) * 0.94F;
                    float heightNoise = ACMath.sampleNoise3D(wx + 440, 0, wz - 440, 20) * 0.5F + 0.5F;
                    double yDist = ACMath.smin(1F - Math.abs(oy - y) / (float) (height * Math.max(0.35F, heightNoise)), 0.7F, 0.3F);
                    double target = yDist * (radius + widthNoise * radius) * radius;
                    if (dh > target) continue;
                    IBlockState cur = primer.getBlockState(x, y, z);
                    if (cur.getBlock() == Blocks.BEDROCK) continue;
                    if (pillar(wx, y, wz, yDist)) {
                        if (cur.getMaterial().isLiquid()) primer.setBlockState(x, y, z, radrock);
                        continue;
                    }
                    if (y <= acidTop) {
                        primer.setBlockState(x, y, z, acid);
                    } else if (!cur.getMaterial().isLiquid() || cur.getBlock() == ToxicBlocks.ACID) {
                        primer.setBlockState(x, y, z, air);
                    } else {
                        primer.setBlockState(x, y, z, MUD);
                    }
                }
            }
        }
        // acid pools get a muddy shore (surroundCornerLiquid)
        for (int y = 2; y < top; y++) {
            if (primer.getBlockState(x, y, z).getBlock() != ToxicBlocks.ACID) continue;
            IBlockState below = primer.getBlockState(x, y - 1, z);
            if (below.getMaterial() == Material.AIR) primer.setBlockState(x, y - 1, z, MUD);
            for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                int nx = x + d[0], nz = z + d[1];
                if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                IBlockState n = primer.getBlockState(nx, y, nz);
                if (n.getMaterial() == Material.AIR || (n.getMaterial().isLiquid() && n.getBlock() != ToxicBlocks.ACID)) primer.setBlockState(nx, y, nz, MUD);
            }
        }
        seal(primer, x, z, top, radrock);
    }

    /** ACCaveGen.sealLiquids, but our own acid is left alone (it is Material.WATER too). */
    private static void seal(ChunkPrimer primer, int x, int z, int top, IBlockState with) {
        for (int y = 2; y <= top; y++) {
            if (primer.getBlockState(x, y, z).getMaterial() != Material.AIR) continue;
            if (foreignLiquid(primer.getBlockState(x, y + 1, z))) primer.setBlockState(x, y + 1, z, with);
            for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                int nx = x + d[0], nz = z + d[1];
                if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                if (foreignLiquid(primer.getBlockState(nx, y, nz))) primer.setBlockState(nx, y, nz, with);
            }
        }
    }

    private static boolean foreignLiquid(IBlockState s) { return s.getMaterial().isLiquid() && s.getBlock() != ToxicBlocks.ACID; }

    /** "Mud" (1.12 has none): coarse dirt rims around acid, like the original's mud. */
    public static final IBlockState MUD = Blocks.DIRT.getStateFromMeta(1);

    private static boolean pillar(int x, int y, int z, double yDist) {
        float sample = ACMath.sampleNoise3D(x, 0, z, 40) + ACMath.sampleNoise3D(x - 440, 0, z + 412, 15) * 0.2F + ACMath.sampleNoise3D(x - 100, y, z - 400, 100) * 0.9F + 0.6F;
        float f = (float) (ACMath.smin((float) yDist / 0.67F, 1, 0.2F) + 1F);
        return sample >= 0.35F * f && sample <= ACMath.smin(1, (float) yDist / 0.67F + 0.35F, 0.2F) * f;
    }

    private static final WorldGenMinable URANIUM = new WorldGenMinable(ToxicBlocks.RADROCK_URANIUM_ORE.getDefaultState(), 9, BlockMatcher.forBlock(ToxicBlocks.RADROCK));
    private static final WorldGenMinable WASTE = new WorldGenMinable(ToxicBlocks.UNREFINED_WASTE.getDefaultState(), 24, BlockMatcher.forBlock(Blocks.DIRT));

    public static void decorate(World w, Random r, int bx, int bz) {
        CaveBiome b = CaveBiome.TOXIC_CAVES;
        int top = ACConfig.caveBiomeTopY;
        for (int i = 0; i < 26; i++) { // radrock_uranium_ore
            BlockPos p = new BlockPos(bx + r.nextInt(16), 2 + r.nextInt(top), bz + r.nextInt(16));
            if (ACDecorator.inBiome(w, p, b)) URANIUM.generate(w, r, p);
        }
        for (int i = 0; i < 5; i++) { // unrefined_waste_replace_mud
            BlockPos p = new BlockPos(bx + r.nextInt(16), 2 + r.nextInt(top), bz + r.nextInt(16));
            if (ACDecorator.inBiome(w, p, b)) WASTE.generate(w, r, p);
        }
        for (int i = 0; i < 2 + r.nextInt(8); i++) spring(w, r, bx, bz, b); // spring_acid
        for (int i = 0; i < 10; i++) { // acid_vent (they sit on the mud rims of the acid)
            BlockPos p = ACDecorator.floor(w, r, bx, bz);
            if (ACDecorator.inBiome(w, p, b) && w.getBlockState(p.down()) == MUD) {
                vent(w, r, p);
                for (int k = 0; k < 1 + r.nextInt(2); k++) {
                    BlockPos q = p.add(r.nextInt(8) - 4, 0, r.nextInt(8) - 4);
                    if (w.getBlockState(q.down()) == MUD) vent(w, r, q);
                }
            }
        }
        for (int i = 0; i < 1 + r.nextInt(4); i++) { // sulfur_stack
            BlockPos p = ACDecorator.floor(w, r, bx, bz);
            if (ACDecorator.inBiome(w, p, b)) sulfurStack(w, r, p);
        }
        for (int i = 0; i < 8; i++) { // underweed patches
            BlockPos p = ACDecorator.floor(w, r, bx, bz);
            if (!ACDecorator.inBiome(w, p, b)) continue;
            for (int k = 0; k < 20; k++) {
                BlockPos q = p.add(r.nextInt(11) - 5, r.nextInt(7) - 3, r.nextInt(11) - 5);
                IBlockState below = w.getBlockState(q.down());
                if (w.isAirBlock(q) && (below.getBlock() == ToxicBlocks.RADROCK || below == MUD || below.getBlock() == Blocks.DIRT)) w.setBlockState(q, ToxicBlocks.UNDERWEED.getDefaultState(), 2);
            }
        }
        if (r.nextInt(10) == 0) { // nuclear_siren: on a cinder pillar standing in the acid
            BlockPos p = surfaceOrAcid(w, r, bx, bz);
            if (ACDecorator.inBiome(w, p, b)) siren(w, r, p);
        }
        if (r.nextInt(10) == 0) { // toxic_ruins
            BlockPos p = ACDecorator.floor(w, r, bx, bz);
            if (ACDecorator.inBiome(w, p, b)) ToxicRuins.build(w, r, p);
        }
        for (int i = 0; i < 3; i++) { // glow lichen stand-in: acidic radrock dripping from the roof
            BlockPos p = ACDecorator.ceiling(w, r, bx, bz);
            if (ACDecorator.inBiome(w, p, b) && w.getBlockState(p.up()).getBlock() == ToxicBlocks.RADROCK) w.setBlockState(p.up(), ToxicBlocks.ACIDIC_RADROCK.getDefaultState(), 2);
        }
    }

    private static BlockPos surfaceOrAcid(World w, Random r, int bx, int bz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(bx + r.nextInt(16), 8 + r.nextInt(ACConfig.caveBiomeTopY - 8), bz + r.nextInt(16));
        boolean seenAir = false;
        for (; p.getY() > 3; p.move(EnumFacing.DOWN)) {
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial() == Material.AIR) seenAir = true;
            else if (seenAir) return p.toImmutable();
        }
        return null;
    }

    private static void siren(World w, Random r, BlockPos at) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(at);
        if (w.getBlockState(p).getBlock() != ToxicBlocks.ACID) p.move(EnumFacing.UP);
        else while (p.getY() > 3 && w.getBlockState(p.down()).getBlock() == ToxicBlocks.ACID) p.move(EnumFacing.DOWN);
        int concrete = 0;
        while (concrete < 1 || w.getBlockState(p).getMaterial().isLiquid()) {
            concrete++;
            w.setBlockState(p, ToxicBlocks.CINDER_BLOCK.getDefaultState(), 2);
            p.move(EnumFacing.UP);
            if (concrete > 30) return;
        }
        w.setBlockState(p, Blocks.COBBLESTONE_WALL.getDefaultState(), 2);
        p.move(EnumFacing.UP);
        for (int i = 0; i < 1 + r.nextInt(2); i++) { w.setBlockState(p, Blocks.DARK_OAK_FENCE.getDefaultState(), 2); p.move(EnumFacing.UP); }
        w.setBlockState(p, ToxicBlocks.NUCLEAR_SIREN.getDefaultState(), 2);
    }

    private static void spring(World w, Random r, int bx, int bz, CaveBiome b) {
        BlockPos p = new BlockPos(bx + r.nextInt(16), 6 + r.nextInt(ACConfig.caveBiomeTopY - 6), bz + r.nextInt(16));
        if (!ACDecorator.inBiome(w, p, b) || w.getBlockState(p).getBlock() != ToxicBlocks.RADROCK) return;
        if (w.getBlockState(p.up()).getBlock() != ToxicBlocks.RADROCK || w.getBlockState(p.down()).getBlock() != ToxicBlocks.RADROCK) return;
        int rock = 0, hole = 0;
        for (EnumFacing f : EnumFacing.HORIZONTALS) {
            Block n = w.getBlockState(p.offset(f)).getBlock();
            if (n == ToxicBlocks.RADROCK) rock++;
            else if (w.isAirBlock(p.offset(f))) hole++;
        }
        if (rock == 3 && hole == 1) {
            w.setBlockState(p, ToxicBlocks.ACID.getDefaultState(), 2);
            w.immediateBlockTick(p, ToxicBlocks.ACID.getDefaultState(), r);
        }
    }

    /** AcidVentFeature.drawVent: a tuff mound (radrock here) with an acid pool and a 2-5 tall stack of vents. */
    private static void vent(World w, Random r, BlockPos bottom) {
        int height = r.nextInt(4) + 2;
        for (int i = 1; i <= height + 1; i++) if (!w.isAirBlock(bottom.up(i))) return;
        BlockPos base = bottom.down();
        IBlockState rock = ToxicBlocks.RADROCK.getDefaultState();
        int ry = 2 + r.nextInt(3);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -ry; dy <= 0; dy++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos f = base.add(dx, dy, dz);
            if (dx * dx + dz * dz + dy * dy / (double) (ry * ry) <= 1.4 + r.nextFloat() && !w.isAirBlock(f)) w.setBlockState(f, rock, 2);
        }
        for (EnumFacing f : EnumFacing.HORIZONTALS) w.setBlockState(base.offset(f), rock, 2);
        w.setBlockState(base.down(), rock, 2);
        w.setBlockState(base, ToxicBlocks.ACID.getDefaultState(), 2);
        int midStart = Math.max(1, height / 3), midTop = midStart * 2;
        for (int i = 1; i <= height; i++) {
            Block v = i <= midStart ? ToxicBlocks.GEOTHERMAL_VENT : i > midTop ? ToxicBlocks.GEOTHERMAL_VENT_THIN : ToxicBlocks.GEOTHERMAL_VENT_MEDIUM;
            w.setBlockState(base.up(i), v.getDefaultState(), 2);
        }
    }

    /** SulfurStackFeature. */
    private static void sulfurStack(World w, Random r, BlockPos below) {
        if (w.getBlockState(below.down()).getBlock() != ToxicBlocks.RADROCK) return;
        int center = 3 + r.nextInt(3);
        sulfurPillar(w, below, r, center);
        for (int i = 0; i < 2 + r.nextInt(2); i++) {
            BlockPos o = below.add(r.nextInt(4) - 2, -r.nextInt(2), r.nextInt(4) - 2);
            int dist = Math.abs(o.getX() - below.getX()) + Math.abs(o.getY() - below.getY()) + Math.abs(o.getZ() - below.getZ());
            sulfurPillar(w, o, r, center - dist + r.nextInt(2));
        }
        for (int i = 0; i < 4 + r.nextInt(6); i++) {
            BlockPos o = below.add(r.nextInt(6) - 3, 4, r.nextInt(6) - 3);
            while (w.isAirBlock(o) && o.getY() > 2) o = o.down();
            if (w.getBlockState(o).isSideSolid(w, o, EnumFacing.UP) && w.isAirBlock(o.up())) crystal(w, o.up(), r);
        }
    }

    private static boolean replaceable(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.getMaterial() == Material.AIR || s.getBlock().isReplaceable(w, p); }

    private static void sulfurPillar(World w, BlockPos pos, Random r, int height) {
        for (int y = -2; y <= height; y++) if (replaceable(w, pos.up(y)) || y <= 0) {
            if (w.getBlockState(pos.up(y)).getBlock() == Blocks.BEDROCK) continue;
            if (y <= 0 && !replaceable(w, pos.up(y))) continue;
            w.setBlockState(pos.up(y), ToxicBlocks.SULFUR.getDefaultState(), 2);
        }
        if (replaceable(w, pos.up(height + 1))) crystal(w, pos.up(height + 1), r);
    }

    private static void crystal(World w, BlockPos at, Random r) {
        Block[] buds = {ToxicBlocks.SULFUR_BUD_SMALL, ToxicBlocks.SULFUR_BUD_MEDIUM, ToxicBlocks.SULFUR_BUD_LARGE, ToxicBlocks.SULFUR_CLUSTER};
        w.setBlockState(at, buds[r.nextInt(4)].getDefaultState(), 2);
        BlockPos drip = at.up();
        while (w.isAirBlock(drip) && drip.getY() < 200) drip = drip.up();
        if (w.getBlockState(drip).getBlock() == ToxicBlocks.RADROCK) w.setBlockState(drip, ToxicBlocks.ACIDIC_RADROCK.getDefaultState(), 2);
    }

    // ================================================================== spawns (toxic_caves.json)
    private static final Object[][] LAND = {{"brainiac", 160, 1, 2}, {"gammaroach", 55, 2, 4}, {"nucleeper", 45, 1, 1}, {"raycat", 10, 1, 1}};
    private static final Object[][] WATER = {{"radgill", 10, 1, 3}};

    public static Object[][] spawns(boolean water) { return water ? WATER : LAND; }
}
