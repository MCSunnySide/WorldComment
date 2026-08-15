package cn.zbx1425.worldcomment.network;

import cn.zbx1425.worldcomment.Main;
import cn.zbx1425.worldcomment.ServerPlatform;
import cn.zbx1425.worldcomment.data.CommentEntry;
import cn.zbx1425.worldcomment.data.client.ClientWorldData;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.level.ServerPlayer;

public class PacketEntryUpdateS2C {

    public static final #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif IDENTIFIER = Main.id("entry_update");

    public static void send(ServerPlayer target, CommentEntry comment, boolean update) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBoolean(update);
        buffer.#if MC_VERSION >= "12111" writeIdentifier #else writeResourceLocation #endif(comment.level);
        comment.writeBuffer(buffer, false);
        ServerPlatform.sendPacketToPlayer(target, IDENTIFIER, buffer);
    }

    public static class ClientLogics {

        public static void handle(FriendlyByteBuf buffer) {
            boolean update = buffer.readBoolean();
            #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif level = buffer.#if MC_VERSION >= "12111" readIdentifier #else readResourceLocation #endif();
            CommentEntry comment = new CommentEntry(level, buffer, false);
            ClientWorldData.INSTANCE.acceptUpdate(comment, update);
        }
    }
}
