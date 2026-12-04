package com.pride.alexscaves.biome.toxic;

import com.pride.alexscaves.AlexsCaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.List;

/** IrradiatedEffect: hunger + radiation damage, each hazmat piece cuts it by a quarter; no milk cure. */
public class IrradiatedPotion extends Potion {
    private static final ResourceLocation ICON = new ResourceLocation(AlexsCaves.MODID, "textures/mob_effect/irradiated.png");

    IrradiatedPotion() {
        super(true, 0x77D60E);
        setPotionName("effect.alexscaves.irradiated");
        setRegistryName(new ResourceLocation(AlexsCaves.MODID, "irradiated"));
    }

    @Override
    public void performEffect(EntityLivingBase e, int amp) {
        int hazmat = ToxicCaves.hazmatWorn(e);
        float scale = 1F - hazmat * 0.25F;
        if (e instanceof EntityPlayer && hazmat == 0) ((EntityPlayer) e).addExhaustion(0.4F);
        if (!ToxicCaves.resistsRadiation(e) && e.world.rand.nextFloat() < scale + 0.1F) e.attackEntityFrom(ToxicCaves.RADIATION_DAMAGE, scale);
    }

    @Override
    public boolean isReady(int duration, int amp) {
        int level = amp + 1;
        int j = 200 / level;
        return j <= 1 || duration % j == j / 2;
    }

    @Override public List<ItemStack> getCurativeItems() { return Collections.emptyList(); }
    @Override public boolean hasStatusIcon() { return false; }

    @SideOnly(Side.CLIENT)
    @Override
    public void renderInventoryEffect(int x, int y, PotionEffect effect, Minecraft mc) {
        mc.getTextureManager().bindTexture(ICON);
        Gui.drawModalRectWithCustomSizedTexture(x + 6, y + 7, 0, 0, 18, 18, 18, 18);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void renderHUDEffect(int x, int y, PotionEffect effect, Minecraft mc, float alpha) {
        mc.getTextureManager().bindTexture(ICON);
        net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, alpha);
        Gui.drawModalRectWithCustomSizedTexture(x + 3, y + 3, 0, 0, 18, 18, 18, 18);
    }
}
