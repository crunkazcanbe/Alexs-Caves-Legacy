package com.pride.alexscaves.client;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.client.particle.SpriteFx;
import com.pride.alexscaves.client.particle.TrailParticle;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * The original blocks' animateTick particles for blocks whose 1.12 classes have no randomDisplayTick of their own.
 * Samples random positions around the player exactly like WorldClient.doVoidFogParticles (667 in a 16-block and
 * 667 in a 32-block cube per tick) so the density matches the original animateTick rate.
 */
@Mod.EventBusSubscriber(modid = AlexsCaves.MODID, value = Side.CLIENT)
public final class ACAmbientFx {
    private interface Tick { void run(World w, IBlockState s, BlockPos p, Random r); }
    private static final Map<Block, Tick> TICKS = new HashMap<>();
    private static final Random RAND = new Random();
    private static boolean built;

    private ACAmbientFx() {}

    private static void put(String id, Tick t) {
        Block b = Block.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(AlexsCaves.MODID, id));
        if (b != null && b != net.minecraft.init.Blocks.AIR) TICKS.put(b, t);
    }

    private static void build() {
        built = true;
        for (boolean azure : new boolean[]{false, true}) {
            String c = azure ? "azure" : "scarlet";
            put(c + "_neodymium_node", (w, s, p, r) -> orbit(w, p, azure));                         // NeodymiumNodeBlock: every tick
            put(c + "_neodymium_pillar", (w, s, p, r) -> { if (r.nextInt(5) == 0) orbit(w, p, azure); });
            put("block_of_" + c + "_neodymium", (w, s, p, r) -> { if (r.nextInt(3) == 0) orbit(w, p, azure); });
        }
        put("flytrap", (w, s, p, r) -> {                                                             // FlytrapBlock: open trap
            if (r.nextInt(3) != 0) return;
            for (net.minecraft.block.properties.IProperty<?> pr : s.getPropertyKeys()) if (pr.getName().equals("open") && !(Boolean) s.getValue(pr)) return;
            SpriteFx.spawn(w, SpriteFx.FLY, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
        });
        put("primal_magma", (w, s, p, r) -> {                                                        // PrimalMagmaBlock: active magma pops
            boolean active = false;
            for (net.minecraft.block.properties.IProperty<?> pr : s.getPropertyKeys()) if (pr.getName().equals("active")) active = (Boolean) s.getValue(pr);
            if (!active || r.nextInt(5) != 0 || !w.isAirBlock(p.up())) return;
            double x = p.getX() + 0.5 + r.nextFloat() - 0.5, y = p.getY() + 1, z = p.getZ() + 0.5 + r.nextFloat() - 0.5;
            double dx = r.nextFloat() - 0.5, dy = r.nextFloat() - 0.5, dz = r.nextFloat() - 0.5;
            if (r.nextFloat() < 0.4F) {
                w.spawnParticle(EnumParticleTypes.LAVA, x, y, z, dx, 0.4F + dy, dz);
                w.playSound(x, y, z, SoundEvents.BLOCK_LAVA_POP, SoundCategory.BLOCKS, 0.2F + r.nextFloat() * 0.2F, 0.75F + r.nextFloat() * 0.25F, false);
            } else w.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, y, z, dx * 0.1F, 0.35F, dz * 0.1F);
        });
        put("tube_worm", (w, s, p, r) -> {                                                           // TubeWormBlock: worms poke out (not on turn pieces)
            for (net.minecraft.block.properties.IProperty<?> pr : s.getPropertyKeys()) if (pr.getName().equals("type") && String.valueOf(s.getValue(pr)).equalsIgnoreCase("turn")) return;
            if (r.nextInt(3) == 0 && com.pride.alexscaves.client.particle.TubeWormFx.canSupport(w, p)) com.pride.alexscaves.client.particle.TubeWormFx.spawnAt(w, p);
        });
        put("bioluminescent_wall_torch", (w, s, p, r) -> {
            net.minecraft.util.EnumFacing f = net.minecraft.util.EnumFacing.UP;
            for (net.minecraft.block.properties.IProperty<?> pr : s.getPropertyKeys()) if (pr.getName().equals("facing")) f = (net.minecraft.util.EnumFacing) s.getValue(pr);
            net.minecraft.util.EnumFacing o = f.getOpposite();
            SpriteFx.spawn(w, SpriteFx.BIO_POP, p.getX() + 0.5 + 0.27 * o.getFrontOffsetX(), p.getY() + 0.92, p.getZ() + 0.5 + 0.27 * o.getFrontOffsetZ(), 0, 0, 0);
        });
    }

    public static void orbit(World w, BlockPos p, boolean azure) {
        double x = p.getX() + 0.5, y = p.getY() + 0.5, z = p.getZ() + 0.5;
        Minecraft.getMinecraft().effectRenderer.addEffect(new TrailParticle(w, TrailParticle.ORBIT, azure, x, y, z, x, y, z));
    }

    public static void flow(World w, boolean azure, double x, double y, double z, double tx, double ty, double tz) {
        Minecraft.getMinecraft().effectRenderer.addEffect(new TrailParticle(w, TrailParticle.FLOW, azure, x, y, z, tx, ty, tz));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END || mc.world == null || mc.player == null || mc.isGamePaused() || mc.effectRenderer == null) return;
        if (!built) build();
        if (TICKS.isEmpty() || mc.gameSettings.particleSetting == 2) return;
        int px = (int) Math.floor(mc.player.posX), py = (int) Math.floor(mc.player.posY), pz = (int) Math.floor(mc.player.posZ);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 667; i++) {
            sample(mc.world, m, px, py, pz, 16);
            sample(mc.world, m, px, py, pz, 32);
        }
    }

    private static void sample(World w, BlockPos.MutableBlockPos m, int px, int py, int pz, int range) {
        m.setPos(px + RAND.nextInt(range) - RAND.nextInt(range), py + RAND.nextInt(range) - RAND.nextInt(range), pz + RAND.nextInt(range) - RAND.nextInt(range));
        IBlockState s = w.getBlockState(m);
        Tick t = TICKS.get(s.getBlock());
        if (t != null) t.run(w, s.getActualState(w, m), m.toImmutable(), RAND);
    }
}
