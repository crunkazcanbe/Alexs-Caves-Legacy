package com.pride.alexscaves.network;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.block.SpelunkeryTable;
import com.pride.alexscaves.item.CaveItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;

/** Cave book / spelunkery table packets (ids 70-71) and the GUI handler. */
public final class CaveMessages {
    private CaveMessages() {}
    /** One GUI handler per mod in 1.12: other GUIs (nuclear furnace) are chained here. */
    private static final IGuiHandler FURNACE = new com.pride.alexscaves.biome.toxic.NuclearFurnace.Gui();

    public static void register() {
        ACNetwork.CHANNEL.registerMessage(OpenBook.Handler.class, OpenBook.class, 70, Side.CLIENT);
        ACNetwork.CHANNEL.registerMessage(TableResult.Handler.class, TableResult.class, 71, Side.SERVER);
        NetworkRegistry.INSTANCE.registerGuiHandler(AlexsCaves.INSTANCE, new IGuiHandler() {
            @Override public Object getServerGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
                return id == SpelunkeryTable.GUI_ID ? new SpelunkeryTable.TableContainer(p.inventory, new BlockPos(x, y, z)) : FURNACE.getServerGuiElement(id, p, w, x, y, z);
            }
            @Override public Object getClientGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
                return id == SpelunkeryTable.GUI_ID ? new com.pride.alexscaves.client.gui.SpelunkeryTableScreen(new SpelunkeryTable.TableContainer(p.inventory, new BlockPos(x, y, z))) : FURNACE.getClientGuiElement(id, p, w, x, y, z);
            }
        });
    }

    /** Server: send the player's book progress and open the Cave Compendium on their client. */
    public static void sendBook(EntityPlayerMP p) { ACNetwork.CHANNEL.sendTo(new OpenBook(CaveItems.progress(p)), p); }

    public static class OpenBook implements IMessage {
        NBTTagCompound progress;
        public OpenBook() {}
        OpenBook(NBTTagCompound t) { progress = t; }
        public void fromBytes(ByteBuf b) { progress = ByteBufUtils.readTag(b); }
        public void toBytes(ByteBuf b) { ByteBufUtils.writeTag(b, progress); }
        public static class Handler implements IMessageHandler<OpenBook, IMessage> {
            public IMessage onMessage(OpenBook m, MessageContext ctx) {
                net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(() -> com.pride.alexscaves.client.gui.CaveBookScreen.open(m.progress));
                return null;
            }
        }
    }

    public static class TableResult implements IMessage {
        boolean success;
        public TableResult() {}
        public TableResult(boolean s) { success = s; }
        public void fromBytes(ByteBuf b) { success = b.readBoolean(); }
        public void toBytes(ByteBuf b) { b.writeBoolean(success); }
        public static class Handler implements IMessageHandler<TableResult, IMessage> {
            public IMessage onMessage(TableResult m, MessageContext ctx) {
                EntityPlayerMP p = ctx.getServerHandler().player;
                p.getServerWorld().addScheduledTask(() -> {
                    if (p.openContainer instanceof SpelunkeryTable.TableContainer) {
                        ((SpelunkeryTable.TableContainer) p.openContainer).finish(m.success);
                        p.world.playSound(null, p.getPosition(), com.pride.alexscaves.registry.ACSounds.get(m.success ? "spelunkery_table_success_complete" : "spelunkery_table_fail"), net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F);
                    }
                });
                return null;
            }
        }
    }
}
