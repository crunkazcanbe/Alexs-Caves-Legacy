package com.pride.alexscaves.misc;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/**
 * Falling guano / frostmint with the original registry ids (falling_guano, falling_frostmint). Behaviour stays the
 * vanilla falling block's (landing logic lives in the blocks); the mod spawn packet carries the block state.
 */
public class ACFallingBlock extends EntityFallingBlock implements IEntityAdditionalSpawnData {
    public ACFallingBlock(World w) { super(w); }
    public ACFallingBlock(World w, double x, double y, double z, IBlockState s) { super(w, x, y, z, s); }

    @Override public void writeSpawnData(ByteBuf b) { b.writeInt(Block.getStateId(getBlock())); }
    @Override public void readSpawnData(ByteBuf b) {
        ObfuscationReflectionHelper.setPrivateValue(EntityFallingBlock.class, this, Block.getStateById(b.readInt()), "fallTile", "field_175132_d");
    }

    public static class Guano extends ACFallingBlock {
        public Guano(World w) { super(w); }
        public Guano(World w, double x, double y, double z, IBlockState s) { super(w, x, y, z, s); }
    }

    public static class Frostmint extends ACFallingBlock {
        public Frostmint(World w) { super(w); }
        public Frostmint(World w, double x, double y, double z, IBlockState s) { super(w, x, y, z, s); }
    }
}
