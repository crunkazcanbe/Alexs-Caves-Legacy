package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Darkness Incarnate (DarknessIncarnateEffect + Cloak/Hood of Darkness): charge the cloak by standing in the dark wearing
 * both pieces, press the ability key and fly as living shadow for 10 s.
 */
@Mod.EventBusSubscriber(modid = "alexscaves")
public final class DarknessIncarnate {
    private DarknessIncarnate() {}

    static final int CHARGE_TIME = 1000, FLIGHT_TIME = 200;

    public static final Potion POTION = new Potion(false, 0x510E0E) {
        @Override public boolean isReady(int duration, int amp) { return true; }
        @Override public void performEffect(EntityLivingBase e, int amp) {
            toggleFlight(e, true);
            if (e.onGround) e.motionY += 0.1;
            if ((e.ticksExisted + e.getEntityId() * 5) % 50 == 0 && e.getRNG().nextInt(2) == 0) e.playSound(ACSounds.get("darkness_incarnate_idle"), 1F, 1F);
            if (e.world.isRemote) for (int i = 0; i < 2; i++) e.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, e.posX + (e.getRNG().nextFloat() - 0.5) * e.width, e.posY + e.getRNG().nextFloat() * e.height, e.posZ + (e.getRNG().nextFloat() - 0.5) * e.width, 0, 0, 0);
        }
        @Override public void removeAttributesModifiersFromEntity(EntityLivingBase e, AbstractAttributeMap map, int amp) {
            super.removeAttributesModifiersFromEntity(e, map, amp);
            toggleFlight(e, false);
            e.playSound(ACSounds.get("darkness_incarnate_exit"), 1F, 1F);
        }
    }.setPotionName("effect.alexscaves.darkness_incarnate").setRegistryName(new ResourceLocation("alexscaves", "darkness_incarnate"));

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Potion> e) { e.getRegistry().register(POTION); }

    static void toggleFlight(EntityLivingBase e, boolean on) {
        e.fallDistance = 0;
        if (e.world.isRemote || !(e instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e;
        boolean creative = p.capabilities.isCreativeMode || p.isSpectator();
        boolean was = p.capabilities.isFlying;
        p.capabilities.allowFlying = creative || on;
        p.capabilities.setFlySpeed(on ? 0.2F : 0.05F);
        if (on) p.capabilities.isFlying = true;
        else if (!creative) p.capabilities.isFlying = false;
        if (was != p.capabilities.isFlying || !on) p.sendPlayerAbilities();
    }

    static boolean inLight(EntityLivingBase e, int threshold) {
        BlockPos p = new BlockPos(e.getLowestRidingEntity());
        int light = e.world.getLightFor(EnumSkyBlock.BLOCK, p);
        if (e.world.canSeeSky(p) && e.world.isDaytime()) light = 15;
        return light >= threshold;
    }

    static float charge(ItemStack cloak) { return cloak.hasTagCompound() ? cloak.getTagCompound().getInteger("CloakCharge") / (float) CHARGE_TIME : 0F; }

    static void tickCloak(World w, EntityPlayer p, ItemStack cloak) {
        if (w.isRemote) return;
        NBTTagCompound t = cloak.hasTagCompound() ? cloak.getTagCompound() : new NBTTagCompound();
        cloak.setTagCompound(t);
        if (t.getLong("LastEquipMessageTime") <= 0) { t.setLong("LastEquipMessageTime", w.getTotalWorldTime()); p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.cloak_of_darkness.equip"), true); }
        boolean hood = p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == ForlornItems.HOOD_OF_DARKNESS;
        if (hood && !p.isPotionActive(POTION) && (!inLight(p, 11) || p.capabilities.isCreativeMode) && t.getInteger("CloakCharge") < CHARGE_TIME) t.setInteger("CloakCharge", t.getInteger("CloakCharge") + 1);
    }

    /** Ability key (R) pressed: cash in a full cloak charge. */
    static void tryActivate(EntityPlayerMP p) {
        ItemStack cloak = p.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (cloak.getItem() != ForlornItems.CLOAK_OF_DARKNESS || p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() != ForlornItems.HOOD_OF_DARKNESS) return;
        if (charge(cloak) < 1F || p.isPotionActive(POTION) || (inLight(p, 11) && !p.capabilities.isCreativeMode)) return;
        cloak.getTagCompound().setInteger("CloakCharge", 0);
        p.addPotionEffect(new PotionEffect(POTION, FLIGHT_TIME, 0, false, false));
        p.world.playSound(null, p.posX, p.posY, p.posZ, ACSounds.get("darkness_incarnate_enter"), SoundCategory.PLAYERS, 1F, 1F);
    }
}
