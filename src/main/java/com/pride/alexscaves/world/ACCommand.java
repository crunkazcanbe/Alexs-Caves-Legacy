package com.pride.alexscaves.world;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

/** /alexscaves locate <biome> [tp] | /alexscaves biome : find and visit cave biomes. */
public class ACCommand extends CommandBase {
    @Override public String getName() { return "alexscaves"; }
    @Override public String getUsage(ICommandSender s) { return "/alexscaves locate <magnetic_caves|primordial_caves|toxic_caves|abyssal_chasm|forlorn_hollows|candy_cavity> [tp] | /alexscaves biome"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length >= 1 && args[0].equals("fps")) { sender.sendMessage(new TextComponentString(com.pride.alexscaves.AlexsCaves.PROXY.fpsInfo())); return; }
        if (args.length >= 1 && args[0].equals("dump")) {
            try { sender.sendMessage(new TextComponentString("Wrote " + ACDump.write(server.getDataDirectory()).getAbsolutePath())); }
            catch (Exception ex) { throw new CommandException(ex.toString()); }
            return;
        }
        if (args.length >= 1 && args[0].equals("biome")) {
            CaveBiome b = CaveBiomeMap.get(sender.getEntityWorld(), sender.getPosition());
            sender.sendMessage(new TextComponentString("Cave biome here: " + (b == null ? "none" : b.id) + " edge=" + String.format("%.2f", CaveBiomeMap.edgeAt(sender.getEntityWorld().getSeed(), sender.getPosition().getX(), sender.getPosition().getZ()))));
            return;
        }
        if (args.length < 2 || !args[0].equals("locate")) throw new WrongUsageException(getUsage(sender));
        CaveBiome target = null;
        for (CaveBiome b : CaveBiome.values()) if (b.id.equals(args[1])) target = b;
        if (target == null) throw new WrongUsageException(getUsage(sender));
        BlockPos from = sender.getPosition();
        BlockPos found = CaveBiomeMap.locate(sender.getEntityWorld().getSeed(), from.getX(), from.getZ(), target, 12000);
        if (found == null) { sender.sendMessage(new TextComponentString("No " + target.id + " within 12000 blocks")); return; }
        sender.sendMessage(new TextComponentString(target.id + " near " + found.getX() + " ~ " + found.getZ() + " (" + (int) Math.sqrt(found.distanceSq(from.getX(), found.getY(), from.getZ())) + " blocks)"));
        if (args.length > 2 && args[2].equals("tp") && sender instanceof EntityPlayerMP) {
            EntityPlayerMP p = (EntityPlayerMP) sender;
            net.minecraft.world.World w = p.world;
            // the biome centre can be solid rock (pillars between caverns): spiral out until an open floor spot is found
            BlockPos spot = null;
            for (int r = 0; r <= 64 && spot == null; r += 8) {
                for (int dx = -r; dx <= r && spot == null; dx += 8) {
                    for (int dz = -r; dz <= r && spot == null; dz += 8) {
                        if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                        int x = found.getX() + dx, z = found.getZ() + dz;
                        if (CaveBiomeMap.get(w.getSeed(), x, 30, z) != target) continue;
                        for (int yy = 50; yy > 5; yy--) {
                            BlockPos q = new BlockPos(x, yy, z);
                            if (open(w, q) && open(w, q.up()) && open(w, q.up(2)) && w.getBlockState(q.down()).getMaterial().isSolid()) { spot = q; break; }
                        }
                    }
                }
            }
            if (spot == null) spot = new BlockPos(found.getX(), 6, found.getZ());
            p.connection.setPlayerLocation(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, p.rotationYaw, p.rotationPitch);
        }
    }

    /** Air, or water (the Abyssal Chasm is flooded). */
    private static boolean open(net.minecraft.world.World w, BlockPos p) { return w.isAirBlock(p) || w.getBlockState(p).getBlock() == net.minecraft.init.Blocks.WATER; }
}
