package com.pride.alexscaves.block;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

public class ACPillar extends BlockRotatedPillar {
    public ACPillar(Material m, SoundType s, float hardness, float resistance) {
        super(m);
        setSoundType(s);
        setHardness(hardness);
        setResistance(resistance);
    }

    public ACPillar light(int l) { setLightLevel(l / 15F); return this; }
    /** Full-bright faces (stands in for the glowing look; light emission itself stays the original's). */
    public boolean emissive;
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public int getPackedLightmapCoords(net.minecraft.block.state.IBlockState s, net.minecraft.world.IBlockAccess w, net.minecraft.util.math.BlockPos p) { return emissive ? 0xF000F0 : super.getPackedLightmapCoords(s, w, p); }

}
