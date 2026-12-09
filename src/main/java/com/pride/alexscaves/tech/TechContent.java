package com.pride.alexscaves.tech;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.registry.ACEntities;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.ArrayList;

/** Registration + common events of the tech content (called through BiomeModules). */
public final class TechContent {
    private TechContent() {}

    /** Client particle sink (no-op on a dedicated server). */
    public interface Fx {
        void quarryBorder(double x, double y, double z, double tx, double ty, double tz);
        void maglev(double x, double y, double z, double tx, double ty, double tz);
    }
    public static Fx FX = new Fx() {
        @Override public void quarryBorder(double x, double y, double z, double tx, double ty, double tz) {}
        @Override public void maglev(double x, double y, double z, double tx, double ty, double tz) {}
    };

    public static void blocks() { TechBlocks.load(); }
    public static void items() { TechItems.load(); }

    public static void entities(RegistryEvent.Register<EntityEntry> e) {
        ACEntities.plain(e, "quarry_smasher", QuarrySmasherEntity.class, 80, 1);
        ACEntities.plain(e, "moving_metal_block", MovingBlocksEntity.MovingMetal.class, 80, 1);
        ACEntities.plain(e, "crushed_block", MovingBlocksEntity.Crushed.class, 80, 1);
        ACEntities.plain(e, "floater", FloaterEntity.class, 64, 1);
    }

    public static void init() {
        GameRegistry.registerTileEntity(TechTiles.Projector.class, new ResourceLocation(AlexsCaves.MODID, "hologram_projector"));
        GameRegistry.registerTileEntity(TechTiles.QuarryTile.class, new ResourceLocation(AlexsCaves.MODID, "quarry"));
        GameRegistry.registerTileEntity(TechTiles.Siren.class, new ResourceLocation(AlexsCaves.MODID, "siren_light"));
        MinecraftForge.EVENT_BUS.register(new TechContent.Events());
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = AlexsCaves.MODID)
    public static final class Recipes {
        private Recipes() {}
        @SubscribeEvent
        public static void recipes(RegistryEvent.Register<net.minecraft.item.crafting.IRecipe> e) { e.getRegistry().register(new TrimRecipe().setRegistryName(new ResourceLocation(AlexsCaves.MODID, "polarity_trim"))); }
    }

    public static class Events {
        @SubscribeEvent
        public void interact(PlayerInteractEvent.EntityInteract e) {
            if (TechItems.bindHolocoder(e.getEntityPlayer(), e.getHand(), e.getTarget())) { e.setCanceled(true); e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS); }
        }

        @SubscribeEvent
        public void living(net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent e) {
            net.minecraft.entity.EntityLivingBase l = e.getEntityLiving();
            if (l.fallDistance > 0 && l.world.getBlockState(new BlockPos(l.posX, l.posY + 0.01, l.posZ)).getBlock() instanceof TechBlocks.Scaffolding) l.fallDistance = 0;
        }

        @SubscribeEvent
        public void worldTick(TickEvent.WorldTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.world.isRemote) return;
            for (net.minecraft.entity.Entity en : new ArrayList<>(e.world.loadedEntityList)) if (en instanceof EntityMinecart) Maglev.tick((EntityMinecart) en);
        }
    }

    /**
     * AbstractMinecartMixin maglev, without a mixin: after the vanilla cart tick, a cart with a maglev rail up to 3 blocks
     * below hovers 1.5 above it (sine bob), is held on the rail line and pushed along it (+1 accel, rail max speed + 0.3).
     */
    public static final class Maglev {
        private Maglev() {}
        static final String TAG = "ACMaglev";

        static BlockPos railBelow(World w, EntityMinecart c) {
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(MathHelper.floor(c.posX), MathHelper.floor(c.posY), MathHelper.floor(c.posZ));
            for (int i = 0; i < 3; i++) {
                if (w.getBlockState(m).getBlock() == TechBlocks.MAGNETIC_LEVITATION_RAIL) return m.toImmutable();
                m.move(net.minecraft.util.EnumFacing.DOWN);
            }
            return null;
        }

        public static void tick(EntityMinecart c) {
            World w = c.world;
            BlockPos rail = railBelow(w, c);
            if (rail == null) {
                if (c.getEntityData().getBoolean(TAG)) {
                    c.getEntityData().removeTag(TAG); c.getEntityData().removeTag(TAG + "Y");
                    c.setMaxSpeedAirLateral(EntityMinecart.defaultMaxSpeedAirLateral);
                    c.setDragAir(EntityMinecart.defaultDragAir);
                    c.motionX *= 1.5; c.motionZ *= 1.5; c.motionY += 0.1;
                }
                return;
            }
            c.getEntityData().setBoolean(TAG, true);
            IBlockState s = w.getBlockState(rail);
            BlockRailBase.EnumRailDirection shape = s.getValue(TechBlocks.MaglevRail.SHAPE);
            float max = ((TechBlocks.MaglevRail) s.getBlock()).getRailMaxSpeed(w, c, rail);
            c.setMaxSpeedAirLateral(max);
            c.setDragAir(1.0);
            c.fallDistance = 0;
            boolean alongX = shape == BlockRailBase.EnumRailDirection.EAST_WEST || shape == BlockRailBase.EnumRailDirection.ASCENDING_EAST || shape == BlockRailBase.EnumRailDirection.ASCENDING_WEST;
            // hold on the rail line
            if (alongX) { c.motionZ = (rail.getZ() + 0.5 - c.posZ) * 0.5; }
            else { c.motionX = (rail.getX() + 0.5 - c.posX) * 0.5; }
            double v = alongX ? c.motionX : c.motionZ;
            // a rider walking pushes a stopped cart; otherwise powered acceleration along the travel direction
            net.minecraft.entity.Entity rider = c.getPassengers().isEmpty() ? null : c.getPassengers().get(0);
            if (Math.abs(v) < 0.01 && rider instanceof net.minecraft.entity.EntityLivingBase && ((net.minecraft.entity.EntityLivingBase) rider).moveForward > 0) {
                double yaw = Math.toRadians(rider.rotationYaw);
                v = (alongX ? -Math.sin(yaw) : Math.cos(yaw)) * 0.1;
            } else if (Math.abs(v) > 0.01) {
                v += Math.signum(v) * 0.05;
            } else {
                // kick off from a solid block at either end (powered rail behaviour)
                BlockPos a = alongX ? rail.west() : rail.north(), b = alongX ? rail.east() : rail.south();
                if (w.getBlockState(a).isNormalCube()) v = 0.02; else if (w.getBlockState(b).isNormalCube()) v = -0.02;
            }
            v = MathHelper.clamp(v, -max, max);
            if (alongX) c.motionX = v; else c.motionZ = v;
            // hover 1.5 above the rail, bobbing
            double ideal = rail.getY() + 1.5 + Math.sin(c.ticksExisted * 0.2) * 0.5;
            boolean ascending = shape.isAscending();
            if (ascending) ideal += 0.5;
            // vanilla rail physics snaps the cart onto the rail each tick (it extends BlockRailBase); keep our own hover height
            net.minecraft.nbt.NBTTagCompound d = c.getEntityData();
            double hover = d.hasKey(TAG + "Y") ? d.getDouble(TAG + "Y") : c.posY;
            hover += (ideal - hover) * 0.2;
            d.setDouble(TAG + "Y", hover);
            c.motionY = 0;
            c.setPosition(c.posX, hover, c.posZ);
            c.velocityChanged = true;
        }
    }
}
