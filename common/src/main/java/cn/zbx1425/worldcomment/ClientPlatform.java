package cn.zbx1425.worldcomment;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif

import java.util.function.Consumer;

public class ClientPlatform {

    @ExpectPlatform
    public static void registerKeyBinding(KeyMapping keyMapping) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void registerNetworkReceiver(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif resourceLocation, Consumer<FriendlyByteBuf> consumer) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void registerPlayerJoinEvent(Consumer<LocalPlayer> consumer) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void registerPlayerLeaveEvent(Runnable runnable) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void registerTickEvent(Consumer<Minecraft> consumer) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void sendPacketToServer(#if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif id, FriendlyByteBuf packet) {
        throw new AssertionError();
    }
}
