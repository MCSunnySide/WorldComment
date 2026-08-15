package cn.zbx1425.worldcomment.fabric;

#if MC_VERSION >= "12100"
import cn.zbx1425.worldcomment.ServerPlatform;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public class CompatPacketRegistry {

    public HashMap<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, CompatPacket> packets = new HashMap<>();
    public HashMap<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, Consumer<FriendlyByteBuf>> packetsS2C = new HashMap<>();
    public HashMap<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, ServerPlatform.C2SPacketHandler> packetsC2S = new HashMap<>();

    public void registerPacket(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation) {
        packets.computeIfAbsent(resourceLocation, CompatPacket::new);
    }

    public void registerNetworkReceiverS2C(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation, Consumer<FriendlyByteBuf> consumer) {
        packets.computeIfAbsent(resourceLocation, CompatPacket::new);
        packetsS2C.put(resourceLocation, consumer);
    }

    public void registerNetworkReceiverC2S(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation, ServerPlatform.C2SPacketHandler consumer) {
        packets.computeIfAbsent(resourceLocation, CompatPacket::new);
        packetsC2S.put(resourceLocation, consumer);
    }

    public void commitCommon() {
        for (Map.Entry<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, CompatPacket> packetEntry : packets.entrySet()) {
            CompatPacket packet = packetEntry.getValue();
            PayloadTypeRegistry.playC2S().register(packet.TYPE, packet.STREAM_CODEC);
            PayloadTypeRegistry.playS2C().register(packet.TYPE, packet.STREAM_CODEC);
        }
        for (Map.Entry<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, ServerPlatform.C2SPacketHandler> packetC2S : packetsC2S.entrySet()) {
            ServerPlatform.C2SPacketHandler handlerC2S = packetC2S.getValue();
            CompatPacket packet = packets.get(packetC2S.getKey());
            ServerPlayNetworking.registerGlobalReceiver(packet.TYPE, (payload, context) -> {
                handlerC2S.handlePacket(context.server(), context.player(), payload.buffer);
            });
        }
    }

    public void commitClient() {
        for (Map.Entry<#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif, Consumer<FriendlyByteBuf>> packetS2C : packetsS2C.entrySet()) {
            Consumer<FriendlyByteBuf> handlerS2C = packetS2C.getValue();
            CompatPacket packet = packets.get(packetS2C.getKey());
            ClientPlayNetworking.registerGlobalReceiver(packet.TYPE, (payload, context) -> {
                handlerS2C.accept(payload.buffer);
            });
        }
    }

    public void sendS2C(ServerPlayer player, #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif id, FriendlyByteBuf payload) {
        CompatPacket packet = packets.get(id);
        ServerPlayNetworking.send(player, packet.new Payload(payload));
    }

    public void sendC2S(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif id, FriendlyByteBuf payload) {
        CompatPacket packet = packets.get(id);
        ClientPlayNetworking.send(packet.new Payload(payload));
    }
}

#else
public class CompatPacketRegistry {

}

#endif