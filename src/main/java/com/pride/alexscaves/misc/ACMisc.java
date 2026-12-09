package com.pride.alexscaves.misc;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.block.ACBuilding;
import com.pride.alexscaves.block.ACFacingBlock;
import com.pride.alexscaves.block.ACPillar;
import com.pride.alexscaves.biome.forlorn.ForlornBlocks;
import com.pride.alexscaves.registry.ACBlocks;
import com.pride.alexscaves.registry.ACEntities;
import com.pride.alexscaves.registry.ACItems;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/**
 * Remaining original blocks/items/entities (12-06 parity pass): mystery cave paintings + charcoal painting on smooth
 * limestone, stripped pewen wood + axe stripping, placeable dinosaur chops, more potted plants, ambersol light columns,
 * bioluminescent wall torch, fissure primal magma, hanging signs, chest boats, magic conch, gazing pearl, sack of sating,
 * biome treat, Alex meal, stinky fish, music discs + fragments, pottery sherds, dinosaur train, game controller.
 */
public final class ACMisc {
    private ACMisc() {}

    // ------------------------------------------------------------------ blocks
    public static final Block CAVE_PAINTING_MYSTERY_1 = ACBlocks.reg("cave_painting_mystery_1", painting());
    public static final Block CAVE_PAINTING_MYSTERY_2 = ACBlocks.reg("cave_painting_mystery_2", painting());
    public static final Block CAVE_PAINTING_MYSTERY_3 = ACBlocks.reg("cave_painting_mystery_3", painting());
    public static final Block CAVE_PAINTING_MYSTERY_4 = ACBlocks.reg("cave_painting_mystery_4", painting());
    public static final Block CAVE_PAINTING_MYSTERY_5 = ACBlocks.reg("cave_painting_mystery_5", painting());
    public static final Block CAVE_PAINTING_MYSTERY_6 = ACBlocks.reg("cave_painting_mystery_6", painting());
    public static final Block CAVE_PAINTING_MYSTERY_7 = ACBlocks.reg("cave_painting_mystery_7", painting());
    public static final Block CAVE_PAINTING_MYSTERY_8 = ACBlocks.reg("cave_painting_mystery_8", painting());
    public static final Block CAVE_PAINTING_MYSTERY_9 = ACBlocks.reg("cave_painting_mystery_9", painting());
    public static final Block[] MYSTERY = {CAVE_PAINTING_MYSTERY_1, CAVE_PAINTING_MYSTERY_2, CAVE_PAINTING_MYSTERY_3, CAVE_PAINTING_MYSTERY_4, CAVE_PAINTING_MYSTERY_5,
            CAVE_PAINTING_MYSTERY_6, CAVE_PAINTING_MYSTERY_7, CAVE_PAINTING_MYSTERY_8, CAVE_PAINTING_MYSTERY_9};
    public static final Block STRIPPED_PEWEN_WOOD = ACBlocks.reg("stripped_pewen_wood", new ACPillar(Material.WOOD, SoundType.WOOD, 2F, 2F));
    public static final Block DINOSAUR_CHOP = ACBlocks.regNoItem("dinosaur_chop", new MiscBlocks.Chop(false));
    public static final Block COOKED_DINOSAUR_CHOP = ACBlocks.regNoItem("cooked_dinosaur_chop", new MiscBlocks.Chop(true));
    public static final Block POTTED_UNDERWEED = ACBlocks.regNoItem("potted_underweed", new ACBuilding.Pot(() -> ForlornBlocks.UNDERWEED));
    public static final Block POTTED_THORNWOOD_BRANCH = ACBlocks.regNoItem("potted_thornwood_branch", new ACBuilding.Pot(() -> ForlornBlocks.THORNWOOD_BRANCH));
    public static final Block POTTED_THORNWOOD_SAPLING = ACBlocks.regNoItem("potted_thornwood_sapling", new ACBuilding.Pot(() -> ForlornBlocks.THORNWOOD_SAPLING));
    public static final Block AMBERSOL_LIGHT = ACBlocks.regNoItem("ambersol_light", new MiscBlocks.AmbersolLight());
    public static final Block BIOLUMINESCENT_WALL_TORCH = ACBlocks.regNoItem("bioluminescent_wall_torch", new MiscBlocks.BioWallTorch());
    public static final Block FISSURE_PRIMAL_MAGMA = ACBlocks.regNoItem("fissure_primal_magma", new MiscBlocks.Fissure());
    public static final Block PEWEN_HANGING_SIGN = ACBlocks.regNoItem("pewen_hanging_sign", new HangingSigns.Ceiling(() -> ACMisc.PEWEN_HANGING_SIGN_ITEM));
    public static final Block PEWEN_WALL_HANGING_SIGN = ACBlocks.regNoItem("pewen_wall_hanging_sign", new HangingSigns.Wall(() -> ACMisc.PEWEN_HANGING_SIGN_ITEM));
    public static final Block THORNWOOD_HANGING_SIGN = ACBlocks.regNoItem("thornwood_hanging_sign", new HangingSigns.Ceiling(() -> ACMisc.THORNWOOD_HANGING_SIGN_ITEM));
    public static final Block THORNWOOD_WALL_HANGING_SIGN = ACBlocks.regNoItem("thornwood_wall_hanging_sign", new HangingSigns.Wall(() -> ACMisc.THORNWOOD_HANGING_SIGN_ITEM));

    // ------------------------------------------------------------------ items
    public static Item PEWEN_HANGING_SIGN_ITEM, THORNWOOD_HANGING_SIGN_ITEM, PEWEN_CHEST_BOAT, THORNWOOD_CHEST_BOAT, GAZING_PEARL, MAGIC_CONCH,
            ALEX_MEAL, BIOME_TREAT, SACK_OF_SATING, STINKY_FISH, DINOSAUR_TRAIN, GAME_CONTROLLER, MUSIC_DISC_FUSION, MUSIC_DISC_TASTY,
            DISC_FRAGMENT_FUSION, DISC_FRAGMENT_TASTY, DINOSAUR_POTTERY_SHERD, FOOTPRINT_POTTERY_SHERD, GUARDIAN_POTTERY_SHERD, HERO_POTTERY_SHERD;

    private static Block painting() { return new ACFacingBlock(Material.ROCK, SoundType.STONE, 1.2F, 6F, true, false, 16); }

    public static void blocks() { /* class init registers the blocks above */ }

    public static void items() {
        PEWEN_HANGING_SIGN_ITEM = ACItems.reg("pewen_hanging_sign", new HangingSigns.SignItem(PEWEN_HANGING_SIGN, PEWEN_WALL_HANGING_SIGN));
        THORNWOOD_HANGING_SIGN_ITEM = ACItems.reg("thornwood_hanging_sign", new HangingSigns.SignItem(THORNWOOD_HANGING_SIGN, THORNWOOD_WALL_HANGING_SIGN));
        PEWEN_CHEST_BOAT = ACItems.reg("pewen_chest_boat", new com.pride.alexscaves.item.ACBuildingItems.Boat(false, true));
        THORNWOOD_CHEST_BOAT = ACItems.reg("thornwood_chest_boat", new com.pride.alexscaves.item.ACBuildingItems.Boat(true, true));
        GAZING_PEARL = ACItems.reg("gazing_pearl", new MiscItems.GazingPearl());
        MAGIC_CONCH = ACItems.reg("magic_conch", new MiscItems.MagicConch());
        ALEX_MEAL = ACItems.reg("alex_meal", new MiscItems.AlexMeal());
        BIOME_TREAT = ACItems.reg("biome_treat", new MiscItems.BiomeTreat());
        SACK_OF_SATING = ACItems.reg("sack_of_sating", new MiscItems.SackOfSating());
        STINKY_FISH = ACItems.reg("stinky_fish", new MiscItems.StinkyFish());
        DINOSAUR_TRAIN = ACItems.reg("dinosaur_train", new MiscItems.Rare(net.minecraft.item.EnumRarity.UNCOMMON).setMaxStackSize(1));
        GAME_CONTROLLER = ACItems.reg("game_controller", new MiscItems.Rare(net.minecraft.item.EnumRarity.RARE));
        MUSIC_DISC_FUSION = ACItems.reg("music_disc_fusion", new MiscItems.Disc("fusion", "fusion_music_disc", net.minecraft.util.text.TextFormatting.GREEN));
        MUSIC_DISC_TASTY = ACItems.reg("music_disc_tasty", new MiscItems.Disc("tasty", "tasty_music_disc", net.minecraft.util.text.TextFormatting.LIGHT_PURPLE));
        DISC_FRAGMENT_FUSION = ACItems.reg("disc_fragment_fusion", new MiscItems.Fragment("music_disc_fusion"));
        DISC_FRAGMENT_TASTY = ACItems.reg("disc_fragment_tasty", new MiscItems.Fragment("music_disc_tasty"));
        DINOSAUR_POTTERY_SHERD = ACItems.reg("dinosaur_pottery_sherd", new MiscItems.Sherd());
        FOOTPRINT_POTTERY_SHERD = ACItems.reg("footprint_pottery_sherd", new MiscItems.Sherd());
        GUARDIAN_POTTERY_SHERD = ACItems.reg("guardian_pottery_sherd", new MiscItems.Sherd());
        HERO_POTTERY_SHERD = ACItems.reg("hero_pottery_sherd", new MiscItems.Sherd());
    }

    public static void entities(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.plain(e, "falling_tree_block", com.pride.alexscaves.entity.FallingTreeEntity.TreeBlock.class, 128, 1);
        ACEntities.plain(e, "wave", com.pride.alexscaves.entity.WaveEntity.class, 64, 1);
        ACEntities.plain(e, "ac_boat", MiscBoats.Boat.class, 80, 3);
        ACEntities.plain(e, "ac_chest_boat", MiscBoats.ChestBoat.class, 80, 3);
    }

    public static void init() {
        GameRegistry.registerTileEntity(MiscBlocks.ChopTile.class, new ResourceLocation(AlexsCaves.MODID, "dinosaur_chop"));
        GameRegistry.registerTileEntity(HangingSigns.Tile.class, new ResourceLocation(AlexsCaves.MODID, "hanging_sign"));
    }

    // ------------------------------------------------------------------ events (nested so subscribing does not class-load the registry fields early)
    @Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void rightClickBlock(PlayerInteractEvent.RightClickBlock e) {
            World w = e.getWorld();
            BlockPos pos = e.getPos();
            EntityPlayer p = e.getEntityPlayer();
            ItemStack held = e.getItemStack();
            IBlockState st = w.getBlockState(pos);
            if (held.getItem() == Items.COAL && held.getMetadata() == 1 && st.getBlock() == ACBlocks.SMOOTH_LIMESTONE && e.getFace() != null) {
                // charcoal on smooth limestone -> cave painting; 30% a 3x3 "mystery" painting if the wall is 3x3 smooth limestone
                if (!p.capabilities.isCreativeMode) held.shrink(1);
                if (!w.isRemote) {
                    if (!(w.rand.nextFloat() < 0.3F && mystery(w, pos, e.getFace(), true) && mystery(w, pos, e.getFace(), false))) {
                        Block b = ACBlocks.CAVE_PAINTINGS[w.rand.nextInt(ACBlocks.CAVE_PAINTINGS.length)];
                        w.setBlockState(pos, b.getDefaultState().withProperty(ACFacingBlock.FACING, e.getFace()));
                    }
                    w.playSound(null, pos, SoundEvents.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 1F, 1.2F);
                }
                done(e);
                return;
            }
            if ((held.getItem() == ACItems.DINOSAUR_CHOP || held.getItem() == ACItems.COOKED_DINOSAUR_CHOP) && e.getFace() != null) {
                BlockPos at = st.getBlock().isReplaceable(w, pos) ? pos : pos.offset(e.getFace());
                Block chop = held.getItem() == ACItems.DINOSAUR_CHOP ? DINOSAUR_CHOP : COOKED_DINOSAUR_CHOP;
                if (p.canPlayerEdit(at, e.getFace(), held) && w.mayPlace(chop, at, false, e.getFace(), p)) {
                    if (!w.isRemote) {
                        EnumFacing f = EnumFacing.getDirectionFromEntityLiving(at, p);
                        w.setBlockState(at, chop.getDefaultState().withProperty(MiscBlocks.Chop.FACING, f), 3);
                        w.playSound(null, at, SoundEvents.BLOCK_SLIME_PLACE, SoundCategory.BLOCKS, 1F, 0.8F);
                        if (!p.capabilities.isCreativeMode) held.shrink(1);
                    }
                    done(e);
                }
                return;
            }
            if (held.getItem() instanceof ItemAxe) {
                Block to = st.getBlock() == ACBlocks.PEWEN_WOOD ? STRIPPED_PEWEN_WOOD : st.getBlock() == ACBlocks.PEWEN_LOG ? ACBlocks.STRIPPED_PEWEN_LOG
                        : st.getBlock() == ForlornBlocks.THORNWOOD_LOG ? ForlornBlocks.STRIPPED_THORNWOOD_LOG : st.getBlock() == ForlornBlocks.THORNWOOD_WOOD ? ForlornBlocks.STRIPPED_THORNWOOD_WOOD : null;
                if (to != null) {
                    w.playSound(p, pos, SoundEvents.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 1F, 0.8F);
                    if (!w.isRemote) {
                        w.setBlockState(pos, to.getStateFromMeta(st.getBlock().getMetaFromState(st)), 11);
                        held.damageItem(1, p);
                    }
                    done(e);
                }
            }
        }

        /** Dinosaur chops are placed, not eaten from the hand (the original's chop item is a block item). */
        @SubscribeEvent
        public static void rightClickItem(PlayerInteractEvent.RightClickItem e) {
            Item i = e.getItemStack().getItem();
            if (i == ACItems.DINOSAUR_CHOP || i == ACItems.COOKED_DINOSAUR_CHOP) { e.setCanceled(true); e.setCancellationResult(EnumActionResult.PASS); }
        }

        private static void done(PlayerInteractEvent.RightClickBlock e) {
            e.setCanceled(true);
            e.setCancellationResult(EnumActionResult.SUCCESS);
            e.getEntityPlayer().swingArm(e.getHand());
        }

        /** SmoothLimestoneBlock.attemptPlaceMysteryCavePainting: 3x3 smooth limestone around the clicked block. */
        private static boolean mystery(World w, BlockPos pos, EnumFacing facing, boolean checkOnly) {
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                BlockPos q;
                if (facing == EnumFacing.DOWN) q = pos.offset(EnumFacing.SOUTH, i).offset(EnumFacing.WEST, j);
                else if (facing == EnumFacing.UP) q = pos.offset(EnumFacing.NORTH, i).offset(EnumFacing.WEST, j);
                else q = pos.up(i).offset(facing.rotateY(), j);
                if (w.getBlockState(q).getBlock() != ACBlocks.SMOOTH_LIMESTONE) return false;
                if (!checkOnly) w.setBlockState(q, MYSTERY[8 - ((i + 1) * 3 + (j + 1))].getDefaultState().withProperty(ACFacingBlock.FACING, facing));
            }
            return true;
        }

        /** Disc fragments: gumbeeper killed by a caniac, nucleeper killed by a tremorzilla (beam). */
        @SubscribeEvent
        public static void drops(LivingDropsEvent e) {
            EntityLivingBase dead = e.getEntityLiving();
            if (dead.world.isRemote || e.getSource().getTrueSource() == null) return;
            String killer = e.getSource().getTrueSource().getClass().getSimpleName();
            Item frag = null;
            if (dead instanceof com.pride.alexscaves.biome.candy.GumbeeperEntity && killer.equals("CaniacEntity")) frag = DISC_FRAGMENT_TASTY;
            if (dead instanceof com.pride.alexscaves.biome.toxic.entity.NucleeperEntity && killer.equals("TremorzillaEntity")) frag = DISC_FRAGMENT_FUSION;
            if (frag != null) e.getDrops().add(new net.minecraft.entity.item.EntityItem(dead.world, dead.posX, dead.posY, dead.posZ, new ItemStack(frag)));
        }

        /** The original's in-joke: one particular player drops a stinky fish on death. */
        @SubscribeEvent
        public static void death(LivingDeathEvent e) {
            if (e.getEntityLiving() instanceof EntityPlayer && !e.getEntityLiving().world.isRemote
                    && "4a463319-625c-4b86-a4e7-8b700f023a60".equals(e.getEntityLiving().getUniqueID().toString()))
                e.getEntityLiving().entityDropItem(new ItemStack(STINKY_FISH), 0.5F);
        }
    }

    static void sound(World w, BlockPos p, String name, float vol) {
        w.playSound(null, p, ACSounds.get(name), SoundCategory.BLOCKS, vol, 0.9F + new Random().nextFloat() * 0.2F);
    }
}
