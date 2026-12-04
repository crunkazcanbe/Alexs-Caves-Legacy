package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.network.ACNetwork;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;

/** Forlorn Hollows packets (ids 40-49 on the shared channel). */
public final class ForlornNetwork {
    private ForlornNetwork() {}

    static void init() {
        ACNetwork.CHANNEL.registerMessage(ViewMsg.Handler.class, ViewMsg.class, 40, Side.CLIENT);
        ACNetwork.CHANNEL.registerMessage(KeyMsg.Handler.class, KeyMsg.class, 41, Side.SERVER);
    }

    static void sendBeholderView(EntityPlayerMP p, int eyeId) { ACNetwork.CHANNEL.sendTo(new ViewMsg(eyeId), p); }

    /** 0 = struggle against a watcher (id = watcher), 1 = leave beholder view (id = eye), 2 = cloak of darkness. */
    public static void sendKey(int type, int id) { ACNetwork.CHANNEL.sendToServer(new KeyMsg(type, id)); }

    public static class ViewMsg implements IMessage {
        int id;
        public ViewMsg() {}
        ViewMsg(int id) { this.id = id; }
        public void fromBytes(ByteBuf b) { id = b.readInt(); }
        public void toBytes(ByteBuf b) { b.writeInt(id); }
        public static class Handler implements IMessageHandler<ViewMsg, IMessage> {
            public IMessage onMessage(ViewMsg m, MessageContext ctx) { ForlornClient.beholderView(m.id); return null; }
        }
    }

    public static class KeyMsg implements IMessage {
        int type, id;
        public KeyMsg() {}
        KeyMsg(int type, int id) { this.type = type; this.id = id; }
        public void fromBytes(ByteBuf b) { type = b.readByte(); id = b.readInt(); }
        public void toBytes(ByteBuf b) { b.writeByte(type); b.writeInt(id); }
        public static class Handler implements IMessageHandler<KeyMsg, IMessage> {
            public IMessage onMessage(KeyMsg m, MessageContext ctx) {
                EntityPlayerMP p = ctx.getServerHandler().player;
                p.getServerWorld().addScheduledTask(() -> {
                    Entity e = p.world.getEntityByID(m.id);
                    if (m.type == 0 && e instanceof WatcherEntity && ((WatcherEntity) e).getPossessedEntity() == p) ((WatcherEntity) e).struggle();
                    else if (m.type == 1 && e instanceof ForlornProjectiles.BeholderEye && ((ForlornProjectiles.BeholderEye) e).user() == p) e.setDead();
                    else if (m.type == 2) DarknessIncarnate.tryActivate(p);
                });
                return null;
            }
        }
    }
}
