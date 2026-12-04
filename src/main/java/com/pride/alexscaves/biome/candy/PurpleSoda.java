package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

import java.util.Random;

/** Purple soda: fizzy lakes/rivers of the Candy Cavity (bubbles rise, splashy swim sounds, no fall damage). */
public class PurpleSoda extends BlockFluidClassic {
    public static final Fluid FLUID = register();

    private static Fluid register() {
        Fluid f = new Fluid("alexscaves.purple_soda", new ResourceLocation(AlexsCaves.MODID, "block/purple_soda_still"), new ResourceLocation(AlexsCaves.MODID, "block/purple_soda_flowing"))
                .setDensity(1100).setViscosity(1200).setUnlocalizedName("alexscaves.purple_soda");
        if (!FluidRegistry.registerFluid(f)) f = FluidRegistry.getFluid(f.getName());
        return f;
    }

    public PurpleSoda() {
        super(FLUID, Material.WATER);
        setQuantaPerBlock(6);
        setHardness(100F);
        setLightOpacity(1);
    }

    @Override
    public void onEntityCollidedWithBlock(World w, BlockPos pos, IBlockState s, Entity e) {
        e.fallDistance = 0;
        if (e instanceof EntityLivingBase && !(e instanceof SweetishFishEntity) && w.rand.nextInt(20) == 0 && (Math.abs(e.motionX) + Math.abs(e.motionZ)) > 0.05)
            w.playSound(null, e.posX, e.posY, e.posZ, ACSounds.get("purple_soda_swim"), SoundCategory.NEUTRAL, 0.4F, 1F + (w.rand.nextFloat() - w.rand.nextFloat()) * 0.4F);
    }

    @Override
    public void randomDisplayTick(IBlockState s, World w, BlockPos pos, Random r) {
        super.randomDisplayTick(s, w, pos, r);
        if (r.nextInt(3) == 0) CandyClientHooks.fx(w, CandyClientHooks.SODA_BUBBLE, pos.getX() + r.nextDouble(), pos.getY() + r.nextDouble(), pos.getZ() + r.nextDouble(), 0, 0.03, 0);
        if (isSourceBlock(w, pos) && w.isAirBlock(pos.up()) && r.nextInt(40) == 0) {
            CandyClientHooks.fx(w, CandyClientHooks.SODA_FIZZ, pos.getX() + r.nextDouble(), pos.getY() + 0.95, pos.getZ() + r.nextDouble(), 0, 0, 0);
            if (r.nextInt(8) == 0) w.playSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, ACSounds.get("purple_soda_idle"), SoundCategory.BLOCKS, 0.5F, 0.9F + r.nextFloat() * 0.2F, false);
        }
    }
}
