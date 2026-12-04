package com.pride.alexscaves.world;

import com.pride.alexscaves.network.ACNetwork;
import com.pride.alexscaves.world.feature.ACDecorator;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public class ACWorldEvents {

    /** TERRAIN_GEN_BUS: wrap the cave carver. */
    public static class Terrain {
        @SubscribeEvent(priority = EventPriority.LOW)
        public void initMapGen(InitMapGenEvent e) {
            if (e.getType() == InitMapGenEvent.EventType.CAVE) e.setNewGen(new ACCaveGen(e.getNewGen()));
            // vanilla mineshafts don't belong in the cave biomes (their planks/cobwebs cut through candy, the chasm etc.)
            if (e.getType() == InitMapGenEvent.EventType.MINESHAFT && e.getNewGen().getClass() == net.minecraft.world.gen.structure.MapGenMineshaft.class) {
                e.setNewGen(new net.minecraft.world.gen.structure.MapGenMineshaft() {
                    @Override protected boolean canSpawnStructureAtCoords(int cx, int cz) {
                        if (world != null && CaveBiomeMap.dimensionAllowed(world.provider.getDimension()) && CaveBiomeMap.sampleColumn(world.getSeed(), (cx << 4) + 8, (cz << 4) + 8) != null) return false;
                        return super.canSpawnStructureAtCoords(cx, cz);
                    }
                });
            }
        }
    }

    /** Primordial Caves have no monster spawn list in the original: keep vanilla hostiles out of the lost world. */
    @SubscribeEvent
    public void checkSpawn(net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn e) {
        if (e.isSpawner() || !(e.getEntityLiving() instanceof net.minecraft.entity.monster.IMob) || e.getWorld().isRemote) return;
        net.minecraft.util.ResourceLocation id = net.minecraft.entity.EntityList.getKey(e.getEntityLiving());
        if (id != null && "alexscaves".equals(id.getResourceDomain())) return;
        if (CaveBiomeMap.get(e.getWorld(), new net.minecraft.util.math.BlockPos(e.getX(), e.getY(), e.getZ())) == CaveBiome.PRIMORDIAL_CAVES) e.setResult(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
    }

    @SubscribeEvent
    public void populate(PopulateChunkEvent.Post e) {
        ACDecorator.decorate(e.getWorld(), e.getRand(), e.getChunkX(), e.getChunkZ());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.player instanceof EntityPlayerMP) ACNetwork.sendSeed((EntityPlayerMP) e.player, e.player.world.getSeed());
    }

    @SubscribeEvent
    public void changeDim(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.player instanceof EntityPlayerMP) ACNetwork.sendSeed((EntityPlayerMP) e.player, e.player.world.getSeed());
    }

    @SubscribeEvent
    public void worldTick(TickEvent.WorldTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.world instanceof WorldServer) CaveSpawner.tick((WorldServer) e.world);
    }
}
