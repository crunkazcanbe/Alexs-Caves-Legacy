package com.pride.alexscaves.network;

import com.pride.alexscaves.AlexsCaves;
import com.pride.alexscaves.citadel.IAnimatedEntity;
import com.pride.alexscaves.world.CaveBiomeMap;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public final class ACNetwork {
    public static SimpleNetworkWrapper CHANNEL;

    public static void init() {
        CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(AlexsCaves.MODID);
        CHANNEL.registerMessage(AnimMsg.Handler.class, AnimMsg.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(SeedMsg.Handler.class, SeedMsg.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(KeyMsg.Handler.class, KeyMsg.class, 2, Side.SERVER);
        CaveMessages.register();
    }

    public static void sendAnimation(Entity e, int index) {
        CHANNEL.sendToAllTracking(new AnimMsg(e.getEntityId(), index), e);
    }

    public static void sendSeed(EntityPlayerMP p, long seed) {
        CHANNEL.sendTo(new SeedMsg(seed), p);
    }

    public static class AnimMsg implements IMessage {
        int id, index;
        public AnimMsg() {}
        AnimMsg(int id, int index) { this.id = id; this.index = index; }
        public void fromBytes(ByteBuf b) { id = b.readInt(); index = b.readInt(); }
        public void toBytes(ByteBuf b) { b.writeInt(id); b.writeInt(index); }

        public static class Handler implements IMessageHandler<AnimMsg, IMessage> {
            public IMessage onMessage(AnimMsg m, MessageContext ctx) {
                Minecraft.getMinecraft().addScheduledTask(() -> {
                    if (Minecraft.getMinecraft().world == null) return;
                    Entity e = Minecraft.getMinecraft().world.getEntityByID(m.id);
                    if (e instanceof IAnimatedEntity) {
                        IAnimatedEntity a = (IAnimatedEntity) e;
                        a.setAnimation(m.index < 0 || m.index >= a.getAnimations().length ? IAnimatedEntity.NO_ANIMATION : a.getAnimations()[m.index]);
                        a.setAnimationTick(0);
                    }
                });
                return null;
            }
        }
    }

    public static class SeedMsg implements IMessage {
        long seed;
        public SeedMsg() {}
        SeedMsg(long seed) { this.seed = seed; }
        public void fromBytes(ByteBuf b) { seed = b.readLong(); }
        public void toBytes(ByteBuf b) { b.writeLong(seed); }

        public static class Handler implements IMessageHandler<SeedMsg, IMessage> {
            public IMessage onMessage(SeedMsg m, MessageContext ctx) {
                CaveBiomeMap.clientSeed = m.seed;
                CaveBiomeMap.clientSeedKnown = true;
                return null;
            }
        }
    }

    /** Rider input for mounts (0 = ability/attack key). */
    public static class KeyMsg implements IMessage {
        public int entityId, key;
        public KeyMsg() {}
        public KeyMsg(int entityId, int key) { this.entityId = entityId; this.key = key; }
        public void fromBytes(ByteBuf b) { entityId = b.readInt(); key = b.readInt(); }
        public void toBytes(ByteBuf b) { b.writeInt(entityId); b.writeInt(key); }

        public static class Handler implements IMessageHandler<KeyMsg, IMessage> {
            public IMessage onMessage(KeyMsg m, MessageContext ctx) {
                EntityPlayerMP p = ctx.getServerHandler().player;
                p.getServerWorld().addScheduledTask(() -> {
                    Entity e = p.world.getEntityByID(m.entityId);
                    if (e instanceof IRiderKeyListener && e.isPassenger(p)) ((IRiderKeyListener) e).onRiderKey(p, m.key);
                });
                return null;
            }
        }
    }

    public interface IRiderKeyListener {
        void onRiderKey(EntityPlayerMP rider, int key);
    }
}
