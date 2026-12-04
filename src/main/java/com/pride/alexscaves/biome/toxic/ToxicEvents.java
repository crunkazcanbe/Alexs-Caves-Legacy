package com.pride.alexscaves.biome.toxic;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Server-side Toxic Caves events: scooping acid with an empty bucket. */
public class ToxicEvents {
    @SubscribeEvent
    public void fillBucket(FillBucketEvent e) {
        RayTraceResult t = e.getTarget();
        if (t == null || t.typeOfHit != RayTraceResult.Type.BLOCK || e.getEmptyBucket().getItem() != Items.BUCKET) return;
        BlockPos p = t.getBlockPos();
        if (e.getWorld().getBlockState(p).getBlock() != ToxicBlocks.ACID || ((ToxicBlockTypes.AcidBlock) ToxicBlocks.ACID).isSourceBlock(e.getWorld(), p) == false) return;
        e.getWorld().setBlockToAir(p);
        e.setFilledBucket(new ItemStack(ToxicItems.ACID_BUCKET));
        e.setResult(Event.Result.ALLOW);
    }
}
