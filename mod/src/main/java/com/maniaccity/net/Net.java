package com.maniaccity.net;

import com.maniaccity.ManiacCity;
import com.maniaccity.client.ClientHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * One typed packet in each direction: (type, NBT). Types, server to client: phone, game, shop, hud.
 * Client to server: action (phone app click), finish (mini-game result), buy (shop).
 */
public final class Net {
    private Net() {}

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ManiacCity.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record Packet(String type, CompoundTag data) {
        static void encode(Packet p, FriendlyByteBuf buf) {
            buf.writeUtf(p.type);
            buf.writeNbt(p.data);
        }

        static Packet decode(FriendlyByteBuf buf) {
            String type = buf.readUtf(64);
            CompoundTag tag = buf.readNbt();
            return new Packet(type, tag == null ? new CompoundTag() : tag);
        }
    }

    public static void init() {
        CHANNEL.registerMessage(0, Packet.class, Packet::encode, Packet::decode, Net::toClient);
        CHANNEL.registerMessage(1, C2S.class, (m, b) -> Packet.encode(m.p, b), b -> new C2S(Packet.decode(b)), Net::toServer);
    }

    /** Wrapper so both directions can use the Packet record with different handlers. */
    public record C2S(Packet p) {}

    private static void toClient(Packet p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.handle(p.type(), p.data())));
        ctx.get().setPacketHandled(true);
    }

    private static void toServer(C2S m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (sender != null) ServerHooks.handle(sender, m.p().type(), m.p().data());
        });
        ctx.get().setPacketHandled(true);
    }

    public static void send(ServerPlayer p, String type, CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packet(type, data));
    }

    public static void sendToServer(String type, CompoundTag data) {
        CHANNEL.sendToServer(new C2S(new Packet(type, data)));
    }
}
