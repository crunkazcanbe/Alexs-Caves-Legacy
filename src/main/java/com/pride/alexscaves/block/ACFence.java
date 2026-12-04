package com.pride.alexscaves.block;

import net.minecraft.block.BlockFence;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;

public class ACFence extends BlockFence {
    public ACFence() {
        super(Material.WOOD, MapColor.WOOD);
        setSoundType(SoundType.WOOD);
        setHardness(2F);
        setResistance(3F);
    }
}
