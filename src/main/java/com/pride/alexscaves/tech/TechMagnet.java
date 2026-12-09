package com.pride.alexscaves.tech;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** MagnetBlockEntity's block side: powered magnets lift ferromagnetic blocks (plus slime-stuck neighbours) out of the world as moving metal. */
public final class TechMagnet {
    private TechMagnet() {}
    private static final int MAX_BLOCKS = 27;

    public static void pullBlocks(World w, BlockPos magnet, EnumFacing dir, int range) {
        for (int i = 1; i <= range; i++) {
            BlockPos at = magnet.offset(dir, i);
            IBlockState s = w.getBlockState(at);
            if (!TechBlocks.isFerromagnetic(s) || TechBlocks.unmovable(w, at, s) && !s.getBlock().hasTileEntity(s)) continue;
            List<BlockPos> gathered = new ArrayList<>();
            gather(w, magnet, at, gathered);
            if (gathered.isEmpty()) continue;
            MovingBlocksEntity.MovingMetal e = new MovingBlocksEntity.MovingMetal(w);
            e.setPosition(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
            e.setBlocks(w, at, gathered);
            e.setPosition(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
            e.setPlacementCooldown(1);
            // top blocks first, doors last (magnet_removes_last)
            gathered.sort((a, b) -> {
                boolean da = w.getBlockState(a).getBlock() instanceof net.minecraft.block.BlockDoor, db = w.getBlockState(b).getBlock() instanceof net.minecraft.block.BlockDoor;
                return da != db ? (da ? 1 : -1) : Integer.compare(b.getY(), a.getY());
            });
            for (BlockPos p : gathered) { w.removeTileEntity(p); w.setBlockState(p, Blocks.AIR.getDefaultState(), 2 | 16); }
            for (BlockPos p : gathered) w.notifyNeighborsOfStateChange(p, Blocks.AIR, false);
            w.spawnEntity(e);
        }
    }

    private static void gather(World w, BlockPos magnet, BlockPos p, List<BlockPos> list) {
        if (list.size() >= MAX_BLOCKS || list.contains(p)) return;
        list.add(p);
        for (EnumFacing f : EnumFacing.values()) {
            BlockPos n = p.offset(f);
            if (!n.equals(magnet) && canMove(w, p, n)) gather(w, magnet, n, list);
        }
    }

    private static boolean canMove(World w, BlockPos from, BlockPos to) {
        IBlockState s = w.getBlockState(to), other = w.getBlockState(from);
        if (w.isAirBlock(to) || TechBlocks.unmovable(w, to, s)) return false;
        if (TechBlocks.isFerromagnetic(s)) return true;
        if (s.getBlock().isStickyBlock(s)) return true;
        return other.getBlock().isStickyBlock(other);
    }

    /** MagnetBlockEntity.pushEntity for MovingMetalBlockEntity: gentle 0.04 pull, azure fades with distance; keeps it from settling. */
    public static void push(MovingBlocksEntity e, Vec3d pull, Vec3d magnetCenter, boolean azure, int range) {
        double distance = e.getPositionVector().distanceTo(magnetCenter);
        float strength = 0.04F;
        if (azure) {
            float f = Math.max(range - 1F, 1F);
            strength *= Math.max((float) (f - (distance + 1)) / f, 0F);
        } else if (distance <= 1) strength = 0;
        e.setPlacementCooldown(2);
        e.motionX += strength * pull.x; e.motionY += strength * pull.y; e.motionZ += strength * pull.z;
        e.velocityChanged = true;
    }

    public static boolean onMovingMetal(Entity e) {
        return !e.world.getEntitiesWithinAABB(MovingBlocksEntity.MovingMetal.class, e.getEntityBoundingBox().grow(0.4)).isEmpty();
    }
}
