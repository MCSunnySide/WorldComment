package cn.zbx1425.worldcomment.fabric;

import cn.zbx1425.worldcomment.ServerPlatform;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

public class ServerPlatformImpl {

    public static boolean isFabric() {
        return true;
    }

    public static void registerPacket(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation) {
#if MC_VERSION >= "12100"
        MainFabric.PACKET_REGISTRY.registerPacket(resourceLocation);
#endif
    }

    public static void registerNetworkReceiver(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation, ServerPlatform.C2SPacketHandler packetCallback) {
#if MC_VERSION >= "12100"
        MainFabric.PACKET_REGISTRY.registerNetworkReceiverC2S(resourceLocation, packetCallback);
#else
        ServerPlayNetworking.registerGlobalReceiver(resourceLocation, (server, player, handler, packet, responseSender) -> packetCallback.handlePacket(server, player, packet));
#endif
    }

    public static void registerPlayerJoinEvent(Consumer<ServerPlayer> consumer) {
        ServerEntityEvents.ENTITY_LOAD.register((entity, serverWorld) -> {
            if (entity instanceof ServerPlayer) {
                consumer.accept((ServerPlayer) entity);
            }
        });
    }

    public static void registerPlayerQuitEvent(Consumer<ServerPlayer> consumer) {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> consumer.accept(handler.player));
    }

    public static void registerServerStartingEvent(Consumer<MinecraftServer> consumer) {
        ServerLifecycleEvents.SERVER_STARTING.register(consumer::accept);
    }

    public static void registerServerStoppingEvent(Consumer<MinecraftServer> consumer) {
        ServerLifecycleEvents.SERVER_STOPPING.register(consumer::accept);
    }

    public static void registerTickEvent(Consumer<MinecraftServer> consumer) {
        ServerTickEvents.START_SERVER_TICK.register(consumer::accept);
    }

    public static void sendPacketToPlayer(ServerPlayer player, #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif id, FriendlyByteBuf packet) {
#if MC_VERSION >= "12100"
        MainFabric.PACKET_REGISTRY.sendS2C(player, id, packet);
#else
        ServerPlayNetworking.send(player, id, packet);
#endif
    }
}