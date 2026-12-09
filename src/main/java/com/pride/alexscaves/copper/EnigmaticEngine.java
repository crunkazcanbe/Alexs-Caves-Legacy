package com.pride.alexscaves.copper;

import com.pride.alexscaves.biome.abyssal.AbyssalBlocks;
import com.pride.alexscaves.biome.abyssal.SubmarineEntity;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * EnigmaticEngine (swallowed by Hullbreakers): build a 3x3x3 hull of copper blocks around it with a 3x2 window of
 * depth glass on one side and it assembles into a submarine facing that window (EnigmaticEngineBlockEntity).
 * Copper = any stage of our copper / cut copper, or any mod's blockCopper.
 */
public class EnigmaticEngine extends Block {
    public EnigmaticEngine() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setHardness(6F);
        setResistance(12F);
        setHarvestLevel("pickaxe", 1);
    }

    @Override public boolean hasTileEntity(IBlockState s) { return true; }
    @Nullable @Override public TileEntity createTileEntity(World w, IBlockState s) { return new Tile(); }

    @Override
    public void neighborChanged(IBlockState s, World w, BlockPos pos, Block b, BlockPos from) {
        if (!w.isRemote) attemptAssembly(w, pos);
    }

    @Override
    public void onBlockAdded(World w, BlockPos pos, IBlockState s) {
        if (!w.isRemote) attemptAssembly(w, pos);
    }

    public static boolean attemptAssembly(World w, BlockPos pos) {
        EnumFacing dir = null;
        for (EnumFacing f : EnumFacing.HORIZONTALS) if (assembledIn(w, pos, f)) { dir = f; break; }
        if (dir == null) return false;
        for (BlockPos p : BlockPos.getAllInBoxMutable(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            IBlockState s = w.getBlockState(p);
            if (s.getBlock() == AbyssalBlocks.DEPTH_GLASS || s.getBlock() instanceof EnigmaticEngine || ACCopper.isCopperBlock(s))
                w.setBlockState(p.toImmutable(), Blocks.AIR.getDefaultState(), 2);
        }
        SubmarineEntity sub = new SubmarineEntity(w);
        sub.setLocationAndAngles(pos.getX() + 0.5, pos.getY() - 1, pos.getZ() + 0.5, dir.getHorizontalAngle(), 0);
        w.spawnEntity(sub);
        sub.playSound(ACSounds.get("submarine_place"), 1F, 1F);
        return true;
    }

    private static boolean assembledIn(World w, BlockPos pos, EnumFacing dir) {
        java.util.Set<BlockPos> window = new java.util.HashSet<>();
        for (int i = -1; i <= 1; i++) for (int j = 0; j <= 1; j++) {
            BlockPos at = pos.offset(dir).offset(dir.rotateY(), i).up(j);
            if (w.getBlockState(at).getBlock() != AbyssalBlocks.DEPTH_GLASS) return false;
            window.add(at);
        }
        for (BlockPos p : BlockPos.getAllInBox(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            if (window.contains(p) || p.equals(pos)) continue;
            if (!ACCopper.isCopperBlock(w.getBlockState(p))) return false;
        }
        return true;
    }

    /** Re-checks every 30-60 ticks like the original (covers hulls finished by pistons / other mods). */
    public static class Tile extends TileEntity implements ITickable {
        private int checkTime;
        @Override
        public void update() {
            if (world.isRemote || checkTime-- > 0) return;
            checkTime = 30 + world.rand.nextInt(30);
            attemptAssembly(world, pos);
        }
    }
}
