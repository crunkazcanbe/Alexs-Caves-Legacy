package com.pride.alexscaves.potion;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.entity.IMagneticMob;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.init.PotionTypes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.PotionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Upstream ACEffectRegistry effects that were missing (Magnetizing, Rage, Bubbled, Deepsight) and the 12 Alex's Caves
 * potion types + their brewing recipes. Client visuals (deepsight fog/light, bubble overlay) live in ACEffectsClient.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
public final class ACEffects {
    private ACEffects() {}

    /** Effect with an 18x18 icon from textures/mob_effect/<id>.png (like our other AC effects). */
    static class ACEffect extends Potion {
        private final String id;
        ACEffect(String id, boolean bad, int color) {
            super(bad, color);
            this.id = id;
            setPotionName("effect.alexscaves." + id);
            setRegistryName(new ResourceLocation(AlexsCaves.MODID, id));
        }
        @Override public boolean hasStatusIcon() { return false; }
        @SideOnly(Side.CLIENT) @Override public void renderInventoryEffect(int x, int y, PotionEffect e, Minecraft mc) { icon(mc, x + 6, y + 7, 1F); }
        @SideOnly(Side.CLIENT) @Override public void renderHUDEffect(int x, int y, PotionEffect e, Minecraft mc, float a) { icon(mc, x + 3, y + 3, a); }
        @SideOnly(Side.CLIENT)
        private void icon(Minecraft mc, int x, int y, float a) {
            mc.getTextureManager().bindTexture(new ResourceLocation(AlexsCaves.MODID, "textures/mob_effect/" + id + ".png"));
            net.minecraft.client.renderer.GlStateManager.color(1F, 1F, 1F, a);
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, 18, 18, 18, 18);
        }
    }

    /** Magnetizing: you count as magnetic (magnets pull you, you can walk on scarlet neodymium ceilings). Neutral. */
    public static final Potion MAGNETIZING = new ACEffect("magnetizing", false, 0x53556C);

    private static final UUID RAGE_UUID = UUID.fromString("1eaf83ff-7207-4596-b37a-d7a07b3ec4ff");
    /** Rage (seething stew): more damage the lower your health; raging mobs pick random targets. */
    public static final Potion RAGE = new ACEffect("rage", false, 0xBA2E2E) {
        @Override public boolean isReady(int duration, int amp) { return duration > 0; }
        @Override public void performEffect(EntityLivingBase e, int level) {
            IAttributeInstance a = e.getAttributeMap().getAttributeInstance(SharedMonsterAttributes.ATTACK_DAMAGE);
            if (a != null) {
                float f = (1F - e.getHealth() / e.getMaxHealth()) * (1 + level) * 2.5F;
                if (a.getModifier(RAGE_UUID) != null) a.removeModifier(RAGE_UUID);
                a.applyModifier(new AttributeModifier(RAGE_UUID, "Rage attack boost", f, 0).setSaved(false));
            }
            if (!e.world.isRemote && e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() == null && e.ticksExisted % 10 == 0 && e.getRNG().nextInt(2) == 0) {
                EntityLiving mob = (EntityLiving) e;
                EntityLivingBase pick = null;
                for (EntityLivingBase l : e.world.getEntitiesWithinAABB(EntityLivingBase.class, e.getEntityBoundingBox().grow(80), x -> x != null && x.isEntityAlive())) {
                    if (l == mob || mob.isOnSameTeam(l) || (l instanceof EntityPlayer && (((EntityPlayer) l).isCreative() || ((EntityPlayer) l).isSpectator()))) continue;
                    if (pick == null || pick.getDistance(mob) > l.getDistance(mob) && mob.getRNG().nextInt(2) == 0) pick = l;
                }
                if (pick != null) {
                    mob.setRevengeTarget(pick);
                    mob.setAttackTarget(pick);
                    for (int i = 0; i < 3 + mob.getRNG().nextInt(3); i++)
                        ((WorldServer) e.world).spawnParticle(EnumParticleTypes.VILLAGER_ANGRY, mob.posX + (mob.getRNG().nextFloat() - 0.5) * mob.width, mob.posY + mob.getEyeHeight() + mob.getRNG().nextFloat() * 0.2, mob.posZ + (mob.getRNG().nextFloat() - 0.5) * mob.width, 1, 0D, 0D, 0D, 0D);
                }
            }
        }
        @Override public void removeAttributesModifiersFromEntity(EntityLivingBase e, net.minecraft.entity.ai.attributes.AbstractAttributeMap m, int amp) {
            super.removeAttributesModifiersFromEntity(e, m, amp);
            IAttributeInstance a = m.getAttributeInstance(SharedMonsterAttributes.ATTACK_DAMAGE);
            if (a != null && a.getModifier(RAGE_UUID) != null) a.removeModifier(RAGE_UUID);
        }
    };

    /**
     * Bubbled (sea staff Enveloping Bubble, deep one mages on land): a water bubble around the head. Land creatures slow
     * down and drown; water creatures can breathe and swim in it but sink. Milk does not cure it; entering water does.
     */
    public static final Potion BUBBLED = new ACEffect("bubbled", true, 0x21B5FF) {
        @Override public boolean isReady(int d, int a) { return true; }
        @Override public List<ItemStack> getCurativeItems() { return Collections.emptyList(); }
        @Override public void performEffect(EntityLivingBase e, int amp) {
            if (waterMob(e)) {
                e.setAir(300);
                if (!e.onGround) e.motionY -= 0.08;
            } else if (!e.isPotionActive(MobEffects.WATER_BREATHING) && !(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage)) {
                e.motionX *= 0.8; e.motionZ *= 0.8;
                e.setAir(Math.max(e.getAir() - 2, -20));
                if (e.getAir() <= -20) {
                    e.setAir(0);
                    for (int i = 0; i < 8; i++)
                        e.world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, e.posX + e.getRNG().nextDouble() - e.getRNG().nextDouble(), e.posY + e.getRNG().nextDouble() - e.getRNG().nextDouble(), e.posZ + e.getRNG().nextDouble() - e.getRNG().nextDouble(), e.motionX, e.motionY, e.motionZ);
                    e.attackEntityFrom(DamageSource.DROWN, 2F);
                }
            }
        }
    };

    /** Deepsight: see much further under water / in acid / soda / magma, and underwater gets brighter (client side). */
    public static final Potion DEEPSIGHT = new ACEffect("deepsight", false, 0x002972);

    public static boolean waterMob(EntityLivingBase e) {
        return e.canBreatheUnderwater() || e instanceof net.minecraft.entity.monster.EntityGuardian || e instanceof net.minecraft.entity.passive.EntityWaterMob
                || e instanceof com.pride.alexscaves.biome.abyssal.DeepOneBaseEntity || e instanceof com.pride.alexscaves.biome.abyssal.SwimmingMob;
    }

    // ---------------------------------------------------------------- potion types (upstream durations)
    public static final PotionType MAGNETIZING_POTION = type("magnetizing", "magnetizing", new PotionEffect(MAGNETIZING, 3600));
    public static final PotionType LONG_MAGNETIZING_POTION = type("long_magnetizing", "magnetizing", new PotionEffect(MAGNETIZING, 9600));
    public static final PotionType DEEPSIGHT_POTION = type("deepsight", "deepsight", new PotionEffect(DEEPSIGHT, 3600));
    public static final PotionType LONG_DEEPSIGHT_POTION = type("long_deepsight", "deepsight", new PotionEffect(DEEPSIGHT, 9600));
    public static final PotionType GLOWING_POTION = type("glowing", "glowing", new PotionEffect(MobEffects.GLOWING, 3600));
    public static final PotionType LONG_GLOWING_POTION = type("long_glowing", "glowing", new PotionEffect(MobEffects.GLOWING, 9600));
    public static final PotionType HASTE_POTION = type("haste", "haste", new PotionEffect(MobEffects.HASTE, 3600));
    public static final PotionType LONG_HASTE_POTION = type("long_haste", "haste", new PotionEffect(MobEffects.HASTE, 9600));
    public static final PotionType STRONG_HASTE_POTION = type("strong_haste", "haste", new PotionEffect(MobEffects.HASTE, 1800, 1));
    public static final PotionType STRONG_HUNGER_POTION = type("strong_hunger", "strong_hunger", new PotionEffect(MobEffects.HUNGER, 1800, 4));
    public static PotionType SUGAR_RUSH_POTION, LONG_SUGAR_RUSH_POTION; // need CandyCavity.SUGAR_RUSH, built at registration

    /** PotionType base name drives the item name: item.potion / splash / lingering / tipped arrow ".effect.<base>". */
    private static PotionType type(String id, String base, PotionEffect e) {
        PotionType t = new PotionType("alexscaves." + base, e);
        t.setRegistryName(new ResourceLocation(AlexsCaves.MODID, id));
        return t;
    }

    @SubscribeEvent
    public static void effects(RegistryEvent.Register<Potion> e) { e.getRegistry().registerAll(MAGNETIZING, RAGE, BUBBLED, DEEPSIGHT); }

    @SubscribeEvent
    public static void types(RegistryEvent.Register<PotionType> e) {
        Potion sugar = com.pride.alexscaves.biome.candy.CandyCavity.SUGAR_RUSH;
        SUGAR_RUSH_POTION = type("sugar_rush", "sugar_rush", new PotionEffect(sugar, 1800));
        LONG_SUGAR_RUSH_POTION = type("long_sugar_rush", "sugar_rush", new PotionEffect(sugar, 3600));
        e.getRegistry().registerAll(MAGNETIZING_POTION, LONG_MAGNETIZING_POTION, DEEPSIGHT_POTION, LONG_DEEPSIGHT_POTION, GLOWING_POTION, LONG_GLOWING_POTION,
                HASTE_POTION, LONG_HASTE_POTION, STRONG_HASTE_POTION, STRONG_HUNGER_POTION, SUGAR_RUSH_POTION, LONG_SUGAR_RUSH_POTION);
    }

    /** Upstream ACEffectRegistry.setup brewing (ProperBrewingRecipe: plain potions, exact potion type). Call in init. */
    public static void brewing() {
        mix(PotionTypes.AWKWARD, "alexscaves:ferrouslime_ball", MAGNETIZING_POTION);
        mix(MAGNETIZING_POTION, "minecraft:redstone", LONG_MAGNETIZING_POTION);
        mix(PotionTypes.AWKWARD, "alexscaves:lanternfish", DEEPSIGHT_POTION);
        mix(DEEPSIGHT_POTION, "minecraft:redstone", LONG_DEEPSIGHT_POTION);
        mix(PotionTypes.AWKWARD, "alexscaves:bioluminesscence", GLOWING_POTION);
        mix(GLOWING_POTION, "minecraft:redstone", LONG_GLOWING_POTION);
        mix(PotionTypes.AWKWARD, "alexscaves:corrodent_teeth", HASTE_POTION);
        mix(HASTE_POTION, "minecraft:redstone", LONG_HASTE_POTION);
        mix(HASTE_POTION, "minecraft:glowstone_dust", STRONG_HASTE_POTION);
        mix(PotionTypes.STRONG_SWIFTNESS, "alexscaves:sweet_tooth", SUGAR_RUSH_POTION);
        mix(SUGAR_RUSH_POTION, "minecraft:redstone", LONG_SUGAR_RUSH_POTION);
    }

    private static void mix(PotionType in, String reagent, PotionType out) {
        Item r = Item.REGISTRY.getObject(new ResourceLocation(reagent));
        if (r == null) { AlexsCaves.LOGGER.warn("brewing reagent {} missing", reagent); return; }
        BrewingRecipeRegistry.addRecipe(new IBrewingRecipe() {
            @Override public boolean isInput(ItemStack s) { return s.getItem() == Items.POTIONITEM && PotionUtils.getPotionFromItem(s) == in; }
            @Override public boolean isIngredient(ItemStack s) { return s.getItem() == r; }
            @Override public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
                return isInput(input) && isIngredient(ingredient) ? PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), out) : ItemStack.EMPTY;
            }
        });
    }

    public static ItemStack potion(PotionType t) { return PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), t); }

    // ---------------------------------------------------------------- behaviour hooks
    /** Magnetic mobs (teletor, magnetron, boundroid + winch, ferrouslime, notor) can't be magnetized. */
    @SubscribeEvent
    public static void applicable(PotionEvent.PotionApplicableEvent e) {
        if (e.getPotionEffect().getPotion() == MAGNETIZING && e.getEntityLiving() instanceof IMagneticMob) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingUpdateEvent e) {
        EntityLivingBase l = e.getEntityLiving();
        if (!l.world.isRemote && l.isInWater() && l.isPotionActive(BUBBLED)) l.removePotionEffect(BUBBLED); // upstream CommonEvents: fluid pops the bubble
    }

    /** Bubbled water mobs breathe/swim as if in water (upstream EntityMixin isInWater; 1.12: keep their air full). */
    public static boolean bubbledWaterMob(EntityLivingBase e) { return e.isPotionActive(BUBBLED) && waterMob(e); }
}
