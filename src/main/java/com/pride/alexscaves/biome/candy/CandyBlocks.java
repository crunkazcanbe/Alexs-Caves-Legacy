package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.block.ACBlock;
import com.pride.alexscaves.block.ACPillar;
import com.pride.alexscaves.block.ACSlab;
import com.pride.alexscaves.block.ACStairs;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Every Candy Cavity block of Alex's Caves (ACBlockRegistry candy section), 1.12 versions. */
public final class CandyBlocks {
    private CandyBlocks() {}

    /** Edible block items: {block, nutrition, saturation, sugarRushChance}. */
    static final List<Object[]> EDIBLE = new ArrayList<>();

    public static final SoundType SOFT_CANDY = snd("soft_candy"), DENSE_CANDY = snd("dense_candy"), HARD_CANDY = snd("hard_candy"), SQUISHY_CANDY = snd("squishy_candy");

    // sounds used (for tools/convert_assets.py): "soft_candy_break" "soft_candy_step" "soft_candy_place" "soft_candy_breaking" "dense_candy_break" "dense_candy_step" "dense_candy_place" "dense_candy_breaking" "hard_candy_break" "hard_candy_step" "hard_candy_place" "hard_candy_breaking" "squishy_candy_break" "squishy_candy_step" "squishy_candy_place" "squishy_candy_breaking"
    static SoundType snd(String n) {
        return new SoundType(1F, 1F, ACSounds.get(n + "_break"), ACSounds.get(n + "_step"), ACSounds.get(n + "_place"), ACSounds.get(n + "_breaking"), ACSounds.get(n + "_step"));
    }

    static <T extends Block> T e(T b, int food, float sat, float rush) { EDIBLE.add(new Object[]{b, food, sat, rush}); return b; }

    public static final PropertyDirection FACING6 = PropertyDirection.create("facing");
    public static final PropertyDirection FACING4 = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyInteger AMOUNT = PropertyInteger.create("amount", 1, 4);
    public static final PropertyInteger ICE_TYPE = PropertyInteger.create("type", 0, 2);
    public static final PropertyInteger ROTATION8 = PropertyInteger.create("rotation", 0, 7);
    public static final PropertyBool FLOATING = PropertyBool.create("floating");
    public static final PropertyBool END = PropertyBool.create("end");
    public static final PropertyBool OPEN = PropertyBool.create("open");
    public static final PropertyInteger COOKSTATE = PropertyInteger.create("cookstate", 0, 2);
    public enum SlabKind implements IStringSerializable { BOTTOM, DOUBLE, TOP; public String getName() { return name().toLowerCase(); } }
    public static final PropertyEnum<SlabKind> FROST_TYPE = PropertyEnum.create("type", SlabKind.class);

    // ---- chocolate & frosting
    public static final Block BLOCK_OF_CHOCOLATE = ACBlocks.regNoItem("block_of_chocolate", e(new ACPillar(Material.ROCK, DENSE_CANDY, 1F, 2F) {
        // frosting on top of an upright chocolate block frosts it (ChocolateBlock.updateShape)
        @Override public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
            if (s.getValue(AXIS) == EnumFacing.Axis.Y && w.getBlockState(pos.up()).getBlock() == CandyBlocks.BLOCK_OF_FROSTING) w.setBlockState(pos, BLOCK_OF_FROSTED_CHOCOLATE.getDefaultState());
        }
    }, 2, 0.1F, 0.01F));
    public static final Block BLOCK_OF_POLISHED_CHOCOLATE = ACBlocks.regNoItem("block_of_polished_chocolate", e(new ACBlock(Material.ROCK, DENSE_CANDY, 1F, 2F), 2, 0.1F, 0.01F));
    public static final Block BLOCK_OF_CHISELED_CHOCOLATE = ACBlocks.regNoItem("block_of_chiseled_chocolate", e(new ACBlock(Material.ROCK, DENSE_CANDY, 1F, 2F), 2, 0.1F, 0.01F));
    public static final Block BLOCK_OF_FROSTED_CHOCOLATE = ACBlocks.regNoItem("block_of_frosted_chocolate", e(new ACBlock(Material.ROCK, DENSE_CANDY, 1F, 2F) {
        { setTickRandomly(true); layer(BlockRenderLayer.CUTOUT); }
        @Override public boolean isOpaqueCube(IBlockState s) { return true; }
        // frosting melts off when covered (FrostedChocolateBlock.randomTick)
        @Override public void updateTick(World w, BlockPos pos, IBlockState s, Random r) {
            IBlockState up = w.getBlockState(pos.up());
            if (up.isOpaqueCube() && up.getBlock() != BLOCK_OF_FROSTING) w.setBlockState(pos, BLOCK_OF_CHOCOLATE.getDefaultState());
        }
    }, 2, 0.1F, 0.01F));
    public static final Block BLOCK_OF_FROSTING = ACBlocks.regNoItem("block_of_frosting", e(new ACBlock(Material.CLAY, SQUISHY_CANDY, 1F, 1F), 1, 0.1F, 0.02F));
    public static final Block BLOCK_OF_VANILLA_FROSTING = ACBlocks.regNoItem("block_of_vanilla_frosting", e(new ACBlock(Material.CLAY, SQUISHY_CANDY, 1F, 1F), 1, 0.1F, 0.02F));
    public static final Block BLOCK_OF_CHOCOLATE_FROSTING = ACBlocks.regNoItem("block_of_chocolate_frosting", e(new ACBlock(Material.CLAY, SQUISHY_CANDY, 1F, 1F), 1, 0.1F, 0.02F));
    public static final Block SWEET_PUFF = ACBlocks.regNoItem("sweet_puff", e(new CandyPlant(SoundType.PLANT, 0), 1, 0.1F, 0.02F));
    public static final Block CAKE_LAYER = ACBlocks.regNoItem("cake_layer", e(new ACPillar(Material.CAKE, SOFT_CANDY, 1.5F, 1F), 1, 0.1F, 0.02F));
    public static final Block DOUGH_BLOCK = ACBlocks.regNoItem("dough_block", e(new ACBlock(Material.CLAY, SoundType.CLOTH, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block COOKIE_BLOCK = ACBlocks.regNoItem("cookie_block", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1.5F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block WAFER_COOKIE_BLOCK = ACBlocks.regNoItem("wafer_cookie_block", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1.5F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block WAFER_COOKIE_STAIRS = ACBlocks.regNoItem("wafer_cookie_stairs", e(stairs(WAFER_COOKIE_BLOCK), 1, 0.05F, 0.01F));
    public static final Block WAFER_COOKIE_SLAB = ACBlocks.regNoItem("wafer_cookie_slab", e(new ACSlab(Material.WOOD, DENSE_CANDY, 1.5F, 1.5F), 1, 0.05F, 0.01F));
    public static final Block WAFER_COOKIE_WALL = ACBlocks.regNoItem("wafer_cookie_wall", e(new CandyWall(Material.WOOD, DENSE_CANDY, 1.5F, 1.5F), 1, 0.05F, 0.01F));
    // ---- licorice
    public static final Block LICOROOT = ACBlocks.regNoItem("licoroot", e(new ACPillar(Material.WOOD, SoundType.WOOD, 1F, 1.5F), 3, 0.1F, 0));
    public static final Block LICOROOT_VINE = ACBlocks.regNoItem("licoroot_vine", e(new CandyBlock(Material.VINE, SoundType.WOOD, 0F, 0F, FACING6, END)
            .shape(s -> s.getValue(FACING6).getAxis() == EnumFacing.Axis.Y ? CandyBlock.px(1, 0, 1, 15, 16, 15) : CandyBlock.px(0, 1, 0, 16, 15, 16), false).layer(BlockRenderLayer.CUTOUT), 1, 0.1F, 0));
    public static final Block LICOROOT_SPROUT = ACBlocks.regNoItem("licoroot_sprout", e(new CandyPlant(SoundType.PLANT, 0).sapling(), 1, 0.1F, 0));
    // ---- peppermint / ice cream / sprinkles / berries
    public static final Block SMALL_PEPPERMINT = ACBlocks.regNoItem("small_peppermint", e(new CandyBlock(Material.ROCK, HARD_CANDY, 2F, 2F, FACING6).shape(s -> CandyBlock.facingBox(s.getValue(FACING6), 2, 6), true).layer(BlockRenderLayer.CUTOUT), 3, 0.15F, 0.01F));
    public static final Block LARGE_PEPPERMINT = ACBlocks.regNoItem("large_peppermint", e(new CandyBlock(Material.ROCK, HARD_CANDY, 2F, 2F, FACING6).shape(s -> CandyBlock.facingBox(s.getValue(FACING6), 0, 8), true).layer(BlockRenderLayer.CUTOUT), 5, 0.15F, 0.01F));
    public static final Block VANILLA_ICE_CREAM = ACBlocks.regNoItem("vanilla_ice_cream", e(new IceCream(), 4, 0.2F, 0.03F));
    public static final Block CHOCOLATE_ICE_CREAM = ACBlocks.regNoItem("chocolate_ice_cream", e(new IceCream(), 4, 0.2F, 0.03F));
    public static final Block SWEETBERRY_ICE_CREAM = ACBlocks.regNoItem("sweetberry_ice_cream", e(new IceCream(), 4, 0.2F, 0.03F));
    public static final Block SPRINKLES = ACBlocks.regNoItem("sprinkles", e(new CandyBlock(Material.CIRCUITS, HARD_CANDY, 0F, 0F, AMOUNT) {
        @Override public boolean canPlaceBlockAt(World w, BlockPos p) { return w.getBlockState(p.down()).isSideSolid(w, p.down(), EnumFacing.UP); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos f) { if (!canPlaceBlockAt(w, p)) { dropBlockAsItem(w, p, s, 0); w.setBlockToAir(p); } }
        @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return false; }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return s.getValue(AMOUNT); }
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, net.minecraft.util.EnumHand h, EnumFacing f, float x, float y, float z) {
            if (pl.getHeldItem(h).getItem() == net.minecraft.item.Item.getItemFromBlock(this) && s.getValue(AMOUNT) < 4) {
                w.setBlockState(p, s.withProperty(AMOUNT, s.getValue(AMOUNT) + 1));
                if (!pl.capabilities.isCreativeMode) pl.getHeldItem(h).shrink(1);
                return true;
            }
            return false;
        }
    }.shape(s -> CandyBlock.px(0, 0, 0, 16, 1, 16), false).layer(BlockRenderLayer.CUTOUT), 1, 0.1F, 0.01F));
    public static final Block GIANT_SWEETBERRY = ACBlocks.regNoItem("giant_sweetberry", e(new CandyBlock(Material.GOURD, SoundType.PLANT, 1F, 1F, ROTATION8).shape(s -> CandyBlock.px(5, 0, 5, 11, 15, 11), true).layer(BlockRenderLayer.CUTOUT), 5, 0.2F, 0));
    // ---- candy canes
    public static final Block CANDY_CANE = ACBlocks.regNoItem("candy_cane", e(new CandyBlock(Material.CIRCUITS, HARD_CANDY, 0F, 0F, FACING4, AMOUNT) {
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, net.minecraft.util.EnumHand h, EnumFacing f, float x, float y, float z) {
            if (pl.getHeldItem(h).getItem() == net.minecraft.item.Item.getItemFromBlock(this) && s.getValue(AMOUNT) < 4) {
                w.setBlockState(p, s.withProperty(AMOUNT, s.getValue(AMOUNT) + 1));
                if (!pl.capabilities.isCreativeMode) pl.getHeldItem(h).shrink(1);
                return true;
            }
            return false;
        }
        @Override public int quantityDropped(IBlockState s, int fortune, Random r) { return s.getValue(AMOUNT); }
    }.shape(s -> CandyBlock.px(3, 0, 3, 13, 14, 13), false).horizontalFacingFromPlayer().layer(BlockRenderLayer.CUTOUT), 2, 0.1F, 0.01F));
    public static final Block CANDY_CANE_BLOCK = ACBlocks.regNoItem("candy_cane_block", e(new ACPillar(Material.ROCK, HARD_CANDY, 2F, 3F), 2, 0.1F, 0.01F));
    public static final Block CHISELED_CANDY_CANE_BLOCK = ACBlocks.regNoItem("chiseled_candy_cane_block", e(new ACPillar(Material.ROCK, HARD_CANDY, 2F, 3F), 2, 0.1F, 0.01F));
    public static final Block STRIPPED_CANDY_CANE_BLOCK = ACBlocks.regNoItem("stripped_candy_cane_block", e(new ACPillar(Material.ROCK, HARD_CANDY, 2F, 3F), 2, 0.1F, 0.01F));
    public static final Block CANDY_CANE_POLE = ACBlocks.regNoItem("candy_cane_pole", e(new CandyPole(), 1, 0.1F, 0.01F));
    public static final Block STRIPPED_CANDY_CANE_POLE = ACBlocks.regNoItem("stripped_candy_cane_pole", e(new CandyPole(), 1, 0.1F, 0.01F));
    public static final Block LOLLIPOP_BUNCH = ACBlocks.regNoItem("lollipop_bunch", e(new CandyPlant(HARD_CANDY, 0), 1, 0.1F, 0.01F));
    public static final Block FROSTMINT = ACBlocks.regNoItem("frostmint", e(new Frostmint(), 3, 0.1F, 0.01F));
    public static final Block SUGAR_GLASS = ACBlocks.regNoItem("sugar_glass", e(new ACBlock(Material.GLASS, SoundType.GLASS, 0.3F, 0F) {
        // shatters when anything (but candy mobs) lands on it
        @Override public void onFallenUpon(World w, BlockPos p, Entity e, float d) {
            if (!w.isRemote && !(e instanceof ICandyMob) && !e.isInWater()) w.destroyBlock(p, true);
            super.onFallenUpon(w, p, e, d);
        }
    }.layer(BlockRenderLayer.TRANSLUCENT), 1, 0.1F, 0.01F));
    public static final Block PURPLE_SODA = ACBlocks.regNoItem("purple_soda", new PurpleSoda());
    public static final Block SUNDROP = ACBlocks.regNoItem("sundrop", e(new CandyBlock(Material.CLAY, SQUISHY_CANDY, 2F, 5F, FACING6) {
        // bouncy like slime, glows like the sun, throws rainbows to nearby sundrops (client)
        @Override public void onFallenUpon(World w, BlockPos p, Entity e, float d) { if (e.isSneaking()) super.onFallenUpon(w, p, e, d); else e.fall(d, 0F); }
        @Override public void onLanded(World w, Entity e) {
            if (e.isSneaking()) super.onLanded(w, e);
            else if (e.motionY < 0) { e.motionY = -e.motionY * 0.8; }
        }
        @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            if (r.nextInt(3) == 0) CandyClientHooks.fx(w, CandyClientHooks.SUNDROP_GLOW, p.getX() + 0.5, p.getY() + 0.45, p.getZ() + 0.5, 0, 0, 0);
            CandyClientHooks.sundropRainbow(w, p, r);
        }
    }.shape(s -> CandyBlock.facingBox(s.getValue(FACING6), 0, 12), true).light(15).layer(BlockRenderLayer.TRANSLUCENT), 5, 0.2F, 0.05F));
    public static final Block GUMMY_RING_RED = gummyRing("gummy_ring_red");
    public static final Block GUMMY_RING_GREEN = gummyRing("gummy_ring_green");
    public static final Block GUMMY_RING_YELLOW = gummyRing("gummy_ring_yellow");
    public static final Block GUMMY_RING_BLUE = gummyRing("gummy_ring_blue");
    public static final Block GUMMY_RING_PINK = gummyRing("gummy_ring_pink");
    public static final Block GOBTHUMPER = ACBlocks.reg("gobthumper", new CandyBlock(Material.CLAY, SQUISHY_CANDY, 1F, 12F) {
        // the original thumps out gumballs when hit; here: bouncy, thump sound
        @Override public void onBlockClicked(World w, BlockPos p, EntityPlayer pl) { w.playSound(null, p, ACSounds.get("gobthumper_thump"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); }
    }.shape(s -> CandyBlock.px(6, 0, 6, 10, 11, 10), true).layer(BlockRenderLayer.CUTOUT));
    public static final Block CONVERSION_CRUCIBLE = ACBlocks.reg("conversion_crucible", new CandyBlock(Material.IRON, SoundType.METAL, 3F, 6F).shape(s -> CandyBlock.px(1, 0, 1, 15, 14, 15), true).layer(BlockRenderLayer.CUTOUT));
    // ---- rock candy
    public static final Block WHITE_ROCK_CANDY = rockCandy("white"), ORANGE_ROCK_CANDY = rockCandy("orange"), MAGENTA_ROCK_CANDY = rockCandy("magenta"),
            LIGHT_BLUE_ROCK_CANDY = rockCandy("light_blue"), YELLOW_ROCK_CANDY = rockCandy("yellow"), LIME_ROCK_CANDY = rockCandy("lime"), PINK_ROCK_CANDY = rockCandy("pink"),
            GRAY_ROCK_CANDY = rockCandy("gray"), LIGHT_GRAY_ROCK_CANDY = rockCandy("light_gray"), CYAN_ROCK_CANDY = rockCandy("cyan"), PURPLE_ROCK_CANDY = rockCandy("purple"),
            BLUE_ROCK_CANDY = rockCandy("blue"), BROWN_ROCK_CANDY = rockCandy("brown"), GREEN_ROCK_CANDY = rockCandy("green"), RED_ROCK_CANDY = rockCandy("red"), BLACK_ROCK_CANDY = rockCandy("black");
    // ---- gingerbread
    public static final Block GINGERBREAD_BLOCK = ACBlocks.regNoItem("gingerbread_block", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 4, 0.1F, 0.01F));
    public static final Block GINGERBREAD_STAIRS = ACBlocks.regNoItem("gingerbread_stairs", e(stairs(GINGERBREAD_BLOCK), 2, 0.1F, 0.01F));
    public static final Block GINGERBREAD_SLAB = ACBlocks.regNoItem("gingerbread_slab", e(new ACSlab(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block GINGERBREAD_WALL = ACBlocks.regNoItem("gingerbread_wall", e(new CandyWall(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block GINGERBREAD_DOOR = ACBlocks.reg("gingerbread_door", new CandyDoor());
    public static final Block GINGERBARREL = ACBlocks.reg("gingerbarrel", new Gingerbarrel());
    public static final Block FROSTED_GINGERBREAD_BLOCK = ACBlocks.regNoItem("frosted_gingerbread_block", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 4, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_STAIRS = ACBlocks.regNoItem("frosted_gingerbread_stairs", e(stairs(FROSTED_GINGERBREAD_BLOCK), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_SLAB = ACBlocks.regNoItem("frosted_gingerbread_slab", e(new ACSlab(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_WALL = ACBlocks.regNoItem("frosted_gingerbread_wall", e(new CandyWall(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_DOOR = ACBlocks.reg("frosted_gingerbread_door", new CandyDoor());
    public static final Block GINGERBREAD_BRICKS = ACBlocks.regNoItem("gingerbread_bricks", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 4, 0.1F, 0.01F));
    public static final Block GINGERBREAD_BRICK_STAIRS = ACBlocks.regNoItem("gingerbread_brick_stairs", e(stairs(GINGERBREAD_BRICKS), 2, 0.1F, 0.01F));
    public static final Block GINGERBREAD_BRICK_SLAB = ACBlocks.regNoItem("gingerbread_brick_slab", e(new ACSlab(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block GINGERBREAD_BRICK_WALL = ACBlocks.regNoItem("gingerbread_brick_wall", e(new CandyWall(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_BRICKS = ACBlocks.regNoItem("frosted_gingerbread_bricks", e(new ACBlock(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 4, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_BRICK_STAIRS = ACBlocks.regNoItem("frosted_gingerbread_brick_stairs", e(stairs(FROSTED_GINGERBREAD_BRICKS), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_BRICK_SLAB = ACBlocks.regNoItem("frosted_gingerbread_brick_slab", e(new ACSlab(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block FROSTED_GINGERBREAD_BRICK_WALL = ACBlocks.regNoItem("frosted_gingerbread_brick_wall", e(new CandyWall(Material.WOOD, DENSE_CANDY, 1F, 1.5F), 2, 0.1F, 0.01F));
    public static final Block CONFECTION_OVEN = ACBlocks.reg("confection_oven", new CandyBlock(Material.ROCK, DENSE_CANDY, 3F, 6F, FACING4, COOKSTATE).horizontalFacingFromPlayer());


    public static final Block[] ROCK_CANDIES = {WHITE_ROCK_CANDY, ORANGE_ROCK_CANDY, MAGENTA_ROCK_CANDY, LIGHT_BLUE_ROCK_CANDY, YELLOW_ROCK_CANDY, LIME_ROCK_CANDY, PINK_ROCK_CANDY,
            GRAY_ROCK_CANDY, LIGHT_GRAY_ROCK_CANDY, CYAN_ROCK_CANDY, PURPLE_ROCK_CANDY, BLUE_ROCK_CANDY, BROWN_ROCK_CANDY, GREEN_ROCK_CANDY, RED_ROCK_CANDY, BLACK_ROCK_CANDY};
    public static final Block[] GUMMY_RINGS = {GUMMY_RING_RED, GUMMY_RING_GREEN, GUMMY_RING_YELLOW, GUMMY_RING_BLUE, GUMMY_RING_PINK};

    static void load() {}

    private static Block stairs(Block base) { return new ACStairs(base.getDefaultState()); }

    // ponytail: names built from a prefix, so tools/convert_assets.py finds them via the listed literal names below.
    private static Block rockCandy(String color) { return ACBlocks.regNoItem("rock_candy_" + color, e(new ACBlock(Material.ROCK, SoundType.STONE, 1F, 1.5F), 2, 0.1F, 0.01F)); }
    /* asset names: ACBlocks.reg("rock_candy_white" ACBlocks.reg("rock_candy_orange" ACBlocks.reg("rock_candy_magenta" ACBlocks.reg("rock_candy_light_blue"
       ACBlocks.reg("rock_candy_yellow" ACBlocks.reg("rock_candy_lime" ACBlocks.reg("rock_candy_pink" ACBlocks.reg("rock_candy_gray" ACBlocks.reg("rock_candy_light_gray"
       ACBlocks.reg("rock_candy_cyan" ACBlocks.reg("rock_candy_purple" ACBlocks.reg("rock_candy_blue" ACBlocks.reg("rock_candy_brown" ACBlocks.reg("rock_candy_green"
       ACBlocks.reg("rock_candy_red" ACBlocks.reg("rock_candy_black" ACBlocks.reg("gummy_ring_red" ACBlocks.reg("gummy_ring_green" ACBlocks.reg("gummy_ring_yellow"
       ACBlocks.reg("gummy_ring_blue" ACBlocks.reg("gummy_ring_pink" */

    private static Block gummyRing(String name) {
        return ACBlocks.regNoItem(name, e(new CandyBlock(Material.CLAY, SQUISHY_CANDY, 2F, 2F, FACING6, FLOATING) {
            @Override public void onFallenUpon(World w, BlockPos p, Entity e, float d) { e.fall(d, 0.2F); }
        }.shape(s -> s.getValue(FLOATING) ? CandyBlock.px(0, 0, 0, 16, 4, 16) : CandyBlock.facingBox(s.getValue(FACING6), 0, 8), true).layer(BlockRenderLayer.CUTOUT), 3, 0.15F, 0.01F));
    }

    /** Ice cream: type 0 stacked, 1 resting on a solid face, 2 dripping over air (IceCreamBlock.getType). */
    public static class IceCream extends CandyBlock {
        public IceCream() { super(Material.CLAY, SQUISHY_CANDY, 3F, 3F, ICE_TYPE); layer(BlockRenderLayer.CUTOUT); }
        int typeAt(IBlockAccess w, BlockPos p) {
            IBlockState b = w.getBlockState(p.down());
            return b.getBlock() == this ? 0 : b.isSideSolid(w, p.down(), EnumFacing.UP) ? 1 : 2;
        }
        @Override public IBlockState getStateForPlacement(World w, BlockPos p, EnumFacing f, float x, float y, float z, int m, net.minecraft.entity.EntityLivingBase pl, net.minecraft.util.EnumHand h) { return getDefaultState().withProperty(ICE_TYPE, typeAt(w, p)); }
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos from) { int t = typeAt(w, p); if (t != s.getValue(ICE_TYPE)) w.setBlockState(p, s.withProperty(ICE_TYPE, t), 2); }
        @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
            if (s.getValue(ICE_TYPE) == 2 && r.nextInt(6) == 0) CandyClientHooks.fx(w, CandyClientHooks.ICE_CREAM_DRIP, p.getX() + r.nextDouble(), p.getY() + 0.1, p.getZ() + r.nextDouble(),
                    this == VANILLA_ICE_CREAM ? 0xFFF6DE : this == CHOCOLATE_ICE_CREAM ? 0x7B4A2D : 0xFF7FA0, 0, 0);
        }
    }

    /** Frostmint crystals: drop when knocked loose; a frostmint landing in purple soda explodes like mentos in cola. */
    public static class Frostmint extends BlockFalling {
        public Frostmint() { super(Material.ROCK); setSoundType(SoundType.STONE); setHardness(1F); setResistance(1.5F); setDefaultState(blockState.getBaseState().withProperty(FROST_TYPE, SlabKind.DOUBLE)); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FROST_TYPE); }
        @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FROST_TYPE, SlabKind.values()[m % 3]); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(FROST_TYPE).ordinal(); }
        @Override public boolean isOpaqueCube(IBlockState s) { return s.getValue(FROST_TYPE) == SlabKind.DOUBLE; }
        @Override public boolean isFullCube(IBlockState s) { return s.getValue(FROST_TYPE) == SlabKind.DOUBLE; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
            SlabKind k = s.getValue(FROST_TYPE);
            return k == SlabKind.DOUBLE ? FULL_BLOCK_AABB : k == SlabKind.TOP ? CandyBlock.px(0, 8, 0, 16, 16, 16) : CandyBlock.px(0, 0, 0, 16, 8, 16);
        }
        @Override public void onBlockAdded(World w, BlockPos p, IBlockState s) {}
        @Override public void neighborChanged(IBlockState s, World w, BlockPos p, Block b, BlockPos f) { w.scheduleUpdate(p, this, 2); }
        @Override public void updateTick(World w, BlockPos p, IBlockState s, Random r) {
            if (w.isRemote) return;
            boolean attached = !canFallThrough(w.getBlockState(p.up()));
            if (canFallThrough(w.getBlockState(p.down())) && !attached && p.getY() > 0) {
                w.setBlockToAir(p);
                EntityFallingBlock e = new com.pride.alexscaves.misc.ACFallingBlock.Frostmint(w, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, s);
                w.spawnEntity(e);
            }
        }
        @Override public void onEndFalling(World w, BlockPos p, IBlockState fallen, IBlockState hit) {
            if (!w.isRemote && hit.getBlock() instanceof PurpleSoda) w.newExplosion(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4F, false, true);
        }
        /** Called when hit by a projectile (CandyCavity events): the whole crystal breaks off the ceiling. */
        public void knockLoose(World w, BlockPos p) {
            while (w.getBlockState(p.down()).getBlock() == this) p = p.down();
            while (w.getBlockState(p).getBlock() == this && p.getY() > 0) {
                IBlockState s = w.getBlockState(p);
                w.setBlockToAir(p);
                w.spawnEntity(new com.pride.alexscaves.misc.ACFallingBlock.Frostmint(w, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, s));
                p = p.up();
            }
        }
    }

    /** Gingerbarrel: a 27-slot barrel (the town's storage); opens/closes like the vanilla 1.14 barrel. */
    public static class Gingerbarrel extends CandyBlock implements net.minecraft.block.ITileEntityProvider {
        public Gingerbarrel() { super(Material.WOOD, DENSE_CANDY, 2F, 2.5F, FACING6, OPEN); }
        @Override public IBlockState getStateForPlacement(World w, BlockPos p, EnumFacing f, float x, float y, float z, int m, net.minecraft.entity.EntityLivingBase pl, net.minecraft.util.EnumHand h) {
            return getDefaultState().withProperty(FACING6, EnumFacing.getDirectionFromEntityLiving(p, pl));
        }
        @Override public net.minecraft.tileentity.TileEntity createNewTileEntity(World w, int meta) { return new GingerbarrelTile(); }
        @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer pl, net.minecraft.util.EnumHand h, EnumFacing f, float x, float y, float z) {
            if (!w.isRemote) {
                net.minecraft.tileentity.TileEntity te = w.getTileEntity(p);
                if (te instanceof GingerbarrelTile) pl.displayGUIChest((GingerbarrelTile) te);
            }
            return true;
        }
        @Override public void breakBlock(World w, BlockPos p, IBlockState s) {
            net.minecraft.tileentity.TileEntity te = w.getTileEntity(p);
            if (te instanceof GingerbarrelTile) net.minecraft.inventory.InventoryHelper.dropInventoryItems(w, p, (GingerbarrelTile) te);
            super.breakBlock(w, p, s);
        }
    }

    public static class GingerbarrelTile extends net.minecraft.tileentity.TileEntityLockableLoot {
        private net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> items = net.minecraft.util.NonNullList.withSize(27, net.minecraft.item.ItemStack.EMPTY);
        @Override public int getSizeInventory() { return 27; }
        @Override public boolean isEmpty() { for (net.minecraft.item.ItemStack s : items) if (!s.isEmpty()) return false; return true; }
        @Override public int getInventoryStackLimit() { return 64; }
        @Override protected net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> getItems() { return items; }
        @Override public String getName() { return hasCustomName() ? customName : "tile.alexscaves.gingerbarrel.name"; }
        @Override public String getGuiID() { return "minecraft:chest"; }
        @Override public net.minecraft.inventory.Container createContainer(net.minecraft.entity.player.InventoryPlayer inv, EntityPlayer p) { fillWithLoot(p); return new net.minecraft.inventory.ContainerChest(inv, this, p); }
        @Override public void openInventory(EntityPlayer p) { setOpen(true); world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_CHEST_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.5F, 1.1F); }
        @Override public void closeInventory(EntityPlayer p) { setOpen(false); world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_CHEST_CLOSE, net.minecraft.util.SoundCategory.BLOCKS, 0.5F, 1.1F); }
        private void setOpen(boolean o) { IBlockState s = world.getBlockState(pos); if (s.getBlock() == GINGERBARREL) world.setBlockState(pos, s.withProperty(OPEN, o), 3); }
        @Override public boolean shouldRefresh(World w, BlockPos p, IBlockState a, IBlockState b) { return a.getBlock() != b.getBlock(); }
        @Override public void readFromNBT(net.minecraft.nbt.NBTTagCompound t) { super.readFromNBT(t); items = net.minecraft.util.NonNullList.withSize(27, net.minecraft.item.ItemStack.EMPTY); if (!checkLootAndRead(t)) net.minecraft.inventory.ItemStackHelper.loadAllItems(t, items); if (t.hasKey("CustomName", 8)) customName = t.getString("CustomName"); }
        @Override public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound t) { super.writeToNBT(t); if (!checkLootAndWrite(t)) net.minecraft.inventory.ItemStackHelper.saveAllItems(t, items); if (hasCustomName()) t.setString("CustomName", customName); return t; }
    }
}
