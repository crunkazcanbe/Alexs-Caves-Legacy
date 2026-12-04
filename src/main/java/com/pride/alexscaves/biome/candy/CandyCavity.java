package com.pride.alexscaves.biome.candy;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.world.CaveBiomeMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/** Common hooks for the Candy Cavity (called from BiomeModules). */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class CandyCavity {
    private CandyCavity() {}

    /** Sugar Rush (SugarRushEffect): +70% speed; the world around you slows down (nearby mobs crawl). */
    public static final Potion SUGAR_RUSH = new Potion(false, 0xFFA4EB) {
        @Override public boolean isReady(int duration, int amplifier) { return duration % 5 == 0; }
        @Override public void performEffect(EntityLivingBase e, int amp) {
            if (e.world.isRemote || !(e instanceof EntityPlayer)) return;
            for (EntityLivingBase o : e.world.getEntitiesWithinAABB(EntityLivingBase.class, e.getEntityBoundingBox().grow(10))) {
                if (o == e || o instanceof EntityPlayer) continue;
                o.addPotionEffect(new PotionEffect(net.minecraft.init.MobEffects.SLOWNESS, 7, 3, false, false));
                o.motionX *= 0.5; o.motionZ *= 0.5; if (o.motionY > 0) o.motionY *= 0.5;
            }
        }
        @Override public boolean hasStatusIcon() { return false; }
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        @Override public void renderInventoryEffect(int x, int y, PotionEffect effect, net.minecraft.client.Minecraft mc) { icon(mc, x + 6, y + 7, 1F); }
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        @Override public void renderHUDEffect(int x, int y, PotionEffect effect, net.minecraft.client.Minecraft mc, float alpha) { icon(mc, x + 3, y + 3, alpha); }
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        private void icon(net.minecraft.client.Minecraft mc, int x, int y, float a) {
            mc.getTextureManager().bindTexture(new ResourceLocation(AlexsCaves.MODID, "textures/mob_effect/sugar_rush.png"));
            net.minecraft.client.renderer.GlStateManager.color(1F, 1F, 1F, a);
            net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, 18, 18, 18, 18);
        }
    }.setPotionName("effect.alexscaves.sugar_rush")
            .registerPotionAttributeModifier(SharedMonsterAttributes.MOVEMENT_SPEED, "91AEAA56-376B-4498-935B-2F7F68020638", 0.7D, 2)
            .setRegistryName(new ResourceLocation(AlexsCaves.MODID, "sugar_rush"));

    @SubscribeEvent
    public static void potions(RegistryEvent.Register<Potion> e) { e.getRegistry().register(SUGAR_RUSH); }

    /** Rainbounce boots: falls become bounces (sneak to land normally). */
    @SubscribeEvent
    public static void fall(net.minecraftforge.event.entity.living.LivingFallEvent e) {
        EntityLivingBase l = e.getEntityLiving();
        if (l.isSneaking() || e.getDistance() < 2F || l.getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET).getItem() != CandyItems.RAINBOUNCE_BOOTS) return;
        e.setDamageMultiplier(0F);
        if (l.world.isRemote || l instanceof EntityPlayer) {
            l.motionY = Math.min(1.6, 0.42 + Math.sqrt(e.getDistance()) * 0.25);
            l.isAirBorne = true; l.onGround = false;
        }
        l.playSound(com.pride.alexscaves.registry.ACSounds.get("rainbounce_boots_bounce"), 1F, 1F);
        l.getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET).damageItem(1, l);
    }

    /** Any projectile hitting a frostmint crystal knocks it loose (FrostmintBlock.onProjectileHit). */
    @SubscribeEvent
    public static void projectile(net.minecraftforge.event.entity.ProjectileImpactEvent e) {
        net.minecraft.util.math.RayTraceResult r = e.getRayTraceResult();
        if (e.getEntity().world.isRemote || r == null || r.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) return;
        net.minecraft.block.Block b = e.getEntity().world.getBlockState(r.getBlockPos()).getBlock();
        if (b instanceof CandyBlocks.Frostmint) ((CandyBlocks.Frostmint) b).knockLoose(e.getEntity().world, r.getBlockPos());
    }

    public static void blocks() {
        CandyBlocks.load();
        GameRegistry.registerTileEntity(CandyBlocks.GingerbarrelTile.class, new ResourceLocation(AlexsCaves.MODID, "gingerbarrel"));
    }

    public static void items() { CandyItems.load(); }
    public static void entities(RegistryEvent.Register<EntityEntry> e) { CandyEntities.register(e); }
    public static void init() { CandyItems.init(); }

    public static void column(World w, ChunkPrimer primer, int x, int z, int wx, int wz, int top, CaveBiomeMap.Sample s, Random rand) {
        CandyGen.column(w, primer, x, z, wx, wz, top, s, rand);
    }

    public static void decorate(World w, Random r, int bx, int bz) { CandyFeatures.decorate(w, r, bx, bz); }

    private static final Object[][] LAND = {{"caniac", 100, 1, 1}, {"gumbeeper", 100, 1, 2}, {"gum_worm", 80, 1, 1}, {"caramel_cube", 40, 2, 3}, {"candicorn", 100, 4, 6}, {"gummy_bear", 100, 1, 3}};
    private static final Object[][] WATER = {{"sweetish_fish", 10, 1, 3}};

    public static Object[][] spawns(boolean water) { return CandyEntities.filter(water ? WATER : LAND); }
}
