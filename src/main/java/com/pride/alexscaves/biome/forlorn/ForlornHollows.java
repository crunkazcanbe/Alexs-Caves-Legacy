package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACEntities;
import com.pride.alexscaves.world.ACCaveGen;
import com.pride.alexscaves.world.ACMath;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/** Forlorn Hollows: guanostone + coprolith canyons under a dense dark fog (ForlornCanyonStructure + ACSurfaceRules). */
public final class ForlornHollows {
    private ForlornHollows() {}

    /** Sound events this biome uses (literal names so tools/convert_assets.py copies them). */
    static final String[] SOUNDS = {"gloomoth_flap", "gloomoth_hurt", "gloomoth_death", "underzealot_idle", "underzealot_hurt", "underzealot_death", "underzealot_attack", "underzealot_dig",
            "underzealot_chant", "underzealot_transformation", "watcher_idle", "watcher_hurt", "watcher_death", "watcher_attack", "watcher_scare", "watcher_spawn", "corrodent_idle", "corrodent_hurt",
            "corrodent_death", "corrodent_attack", "corrodent_dig_loop", "corrodent_dig_stop", "corrodent_teeth", "vesper_idle", "vesper_quiet_idle", "vesper_hurt", "vesper_death", "vesper_flap", "vesper_scream",
            "forsaken_idle", "forsaken_hurt", "forsaken_death", "forsaken_step", "forsaken_leap", "forsaken_bite", "forsaken_grab", "forsaken_screech", "forsaken_aoe", "forsaken_spawn",
            "beholder_idle", "beholder_view_idle", "beholder_enter", "beholder_exit", "dark_cloud_appear", "dark_cloud_idle", "dark_cloud_disappear", "darkness_incarnate_enter", "darkness_incarnate_exit",
            "darkness_incarnate_idle", "desolate_dagger_summon", "desolate_dagger_hit", "dreadbow_release", "dreadbow_rain", "totem_of_possession_use", "moth_ball_place", "thornwood_branch_break"};

    public static void blocks() {
        ForlornBlocks.load();
        GameRegistry.registerTileEntity(BeholderTile.class, new ResourceLocation("alexscaves", "beholder"));
    }

    public static void items() { ForlornItems.load(); }

    public static void entities(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.mob(e, "gloomoth", GloomothEntity.class, 0x5E463D, 0xEBD3BE, 64);
        ACEntities.mob(e, "underzealot", UnderzealotEntity.class, 0x291C17, 0xF27C68, 64);
        ACEntities.mob(e, "watcher", WatcherEntity.class, 0x291C17, 0xEC1900, 128);
        ACEntities.mob(e, "corrodent", CorrodentEntity.class, 0x351A14, 0x593B33, 64);
        ACEntities.mob(e, "vesper", VesperEntity.class, 0x884E2A, 0xA54A6B, 80);
        ACEntities.mob(e, "forsaken", ForsakenEntity.class, 0x000000, 0x110909, 128);
        ACEntities.plain(e, "dark_arrow", ForlornProjectiles.DarkArrow.class, 64, 1);
        ACEntities.plain(e, "desolate_dagger", ForlornProjectiles.DesolateDagger.class, 64, 1);
        ACEntities.plain(e, "guano", ForlornProjectiles.Guano.class, 64, 10);
        ACEntities.plain(e, "burrowing_arrow", ForlornProjectiles.BurrowingArrow.class, 64, 20);
        ACEntities.plain(e, "dark_cloud", ForlornProjectiles.DarkCloud.class, 128, 20);
        ACEntities.plain(e, "beholder_eye", ForlornProjectiles.BeholderEye.class, 128, 1);
        ACEntities.plain(e, "falling_guano", com.pride.alexscaves.misc.ACFallingBlock.Guano.class, 160, 20);
    }

    public static void init() {
        ForlornNetwork.init();
        GameRegistry.addSmelting(ForlornBlocks.COPROLITH, new ItemStack(ForlornBlocks.SMOOTH_COPROLITH), 0.1F);
        GameRegistry.addSmelting(ForlornBlocks.COPROLITH_COAL_ORE, new ItemStack(net.minecraft.init.Items.COAL), 0.1F);
        GameRegistry.addSmelting(ForlornBlocks.GUANOSTONE_REDSTONE_ORE, new ItemStack(net.minecraft.init.Items.REDSTONE), 0.7F);
        GameRegistry.addSmelting(ForlornBlocks.THORNWOOD_LOG, new ItemStack(net.minecraft.init.Items.COAL, 1, 1), 0.15F);
        net.minecraftforge.oredict.OreDictionary.registerOre("logWood", ForlornBlocks.THORNWOOD_LOG);
        net.minecraftforge.oredict.OreDictionary.registerOre("plankWood", ForlornBlocks.THORNWOOD_PLANKS);
    }

    // ---------------------------------------------------------------- worldgen: canyons
    /** ForlornCanyonStructure: random_spread spacing 6 chunks; height 90 / radius 100 in the 1.20 world, scaled to 1.12. */
    private static final int SPACING = 96, HEIGHT = 56, CENTER_Y = 30;
    private static final float RADIUS = 64F;

    static IBlockState floorState() { return Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT); }

    public static void column(World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        IBlockState guanostone = ForlornBlocks.GUANOSTONE.getDefaultState(), coprolith = ForlornBlocks.COPROLITH.getDefaultState();
        for (int y = 1; y <= top; y++) {
            if (!ACCaveGen.isStoneLike(primer.getBlockState(x, y, z))) continue;
            // simplexCondition(-0.2, 0.4, 40, 6, 3): stretched coprolith bands through the guanostone
            float n = ACMath.sampleNoise3D(wx + 3000, (int) (y * 6F), wz - 3000, 40F);
            primer.setBlockState(x, y, z, n > -0.2F && n < 0.4F ? coprolith : guanostone);
        }
        float edgeFade = ACMath.smin((float) s.edge * 4F, 1F, 0.3F);
        if (edgeFade <= 0.05F) return;
        long seed = w.getSeed();
        int cellX = Math.floorDiv(wx, SPACING), cellZ = Math.floorDiv(wz, SPACING);
        int half = HEIGHT / 2;
        boolean carvedAny = false;
        int lowest = -1;
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) {
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
                Random r = new Random(seed + cx * 341873128712L + cz * 132897987541L + 6);
                int ox = cx * SPACING + 16 + r.nextInt(SPACING - 32), oz = cz * SPACING + 16 + r.nextInt(SPACING - 32);
                double dist = (wx - ox) * (double) (wx - ox) + (wz - oz) * (double) (wz - oz);
                float radius = RADIUS * edgeFade;
                if (dist > radius * radius) continue;
                float vNoise = (ACMath.sampleNoise2D(wx, wz, 50F) + 1F) * 0.2F - (ACMath.smin(ACMath.sampleNoise2D(wx, wz, 20F), -0.5F, 0.1F) + 0.5F) * 0.7F;
                for (int y = Math.min(top - 3, CENTER_Y + half); y >= Math.max(3, CENTER_Y - half); y--) {
                    float pillar = (ACMath.sampleNoise3D(wx, (int) (y * 0.4F), wz, 30F) + 1F) * 0.5F;
                    float f = 1F - ((CENTER_Y + half - y) / (float) (HEIGHT * 2));
                    float f1 = (float) Math.pow(canyonStep(f, 10), 2.5F);
                    float raw = Math.abs(CENTER_Y - y) / (HEIGHT * 0.5F);
                    double yDist = ACMath.smin((float) Math.pow(1F - raw, 0.3F), 1F, 0.1F);
                    double target = yDist * (radius * pillar * f1) * radius;
                    if (dist < target && raw < 1 - vNoise) {
                        IBlockState st = primer.getBlockState(x, y, z);
                        if (st.getBlock() == Blocks.BEDROCK || st.getMaterial().isLiquid()) continue;
                        primer.setBlockState(x, y, z, Blocks.AIR.getDefaultState());
                        carvedAny = true;
                        if (lowest < 0 || y < lowest) lowest = y;
                    }
                }
            }
        }
        if (!carvedAny) return;
        // decorateFloor: packed mud floor 1-3 thick (coarse dirt in 1.12) under every opening
        for (int y = top - 1; y > 2; y--) {
            if (primer.getBlockState(x, y, z).getMaterial() == Material.AIR && primer.getBlockState(x, y - 1, z).getMaterial().isSolid()) {
                float floorNoise = (ACMath.sampleNoise2D(wx, wz, 50F) + 1F) * 0.5F;
                primer.setBlockState(x, y - 1, z, floorState());
                for (int i = 0; i < Math.ceil(floorNoise * 3) && y - 2 - i > 1; i++) {
                    if (primer.getBlockState(x, y - 2 - i, z).getMaterial().isSolid()) primer.setBlockState(x, y - 2 - i, z, floorState());
                }
            }
        }
        ACCaveGen.sealLiquids(primer, x, z, top, guanostone);
    }

    static float canyonStep(float heightScale, int scaleTo) {
        int c = (int) (heightScale * scaleTo * scaleTo);
        return Math.max(0F, Math.min(1F, Math.round(c / (float) scaleTo) / (float) scaleTo));
    }

    public static void decorate(World w, Random r, int bx, int bz) { ForlornFeatures.decorate(w, r, bx, bz); }

    /** forlorn_hollows.json spawners (ambient gloomoth 20; monsters underzealot 100, corrodent 90, vesper 60). */
    private static final Object[][] SPAWNS = {{"gloomoth", 20, 4, 4}, {"underzealot", 100, 1, 1}, {"corrodent", 90, 3, 4}, {"vesper", 60, 2, 3}};

    public static Object[][] spawns(boolean water) { return water ? null : SPAWNS; }
}
