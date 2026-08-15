package cn.zbx1425.worldcomment.network;

import cn.zbx1425.worldcomment.ClientPlatform;
import cn.zbx1425.worldcomment.Main;
import cn.zbx1425.worldcomment.data.CommentEntry;
import io.netty.buffer.Unpooled;
#if MC_VERSION >= "12111"
import net.minecraft.util.Util;
#else
import net.minecraft.Util;
#endif
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
#if MC_VERSION >= "12111" import net.minecraft.server.permissions.Permissions; #endif

import java.io.IOException;

public class PacketEntryActionC2S {

    public static final #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif IDENTIFIER = Main.id("entry_action");

    public static final int ACTION_DELETE = -1;
    public static final int ACTION_LIKE = 1;

    public static class ClientLogics {

        public static void send(CommentEntry comment, int action) {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            buffer.#if MC_VERSION >= "12111" writeIdentifier #else writeResourceLocation #endif(comment.level);
            switch (action) {
                case ACTION_DELETE -> {
                    comment.deleted = true;
                }
                case ACTION_LIKE -> {
                    comment.like++;
                }
            }
            comment.writeBuffer(buffer, false);
            ClientPlatform.sendPacketToServer(IDENTIFIER, buffer);
        }
    }

    public static void handle(MinecraftServer server, ServerPlayer initiator, FriendlyByteBuf buffer) {
        #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif level = buffer.#if MC_VERSION >= "12111" readIdentifier #else readResourceLocation #endif();
        CommentEntry comment = new CommentEntry(level, buffer, false);
        if (!#if MC_VERSION >= "12111" initiator.permissions().hasPermission(Permissions.COMMANDS_ADMIN) #else initiator.hasPermissions(3) #endif
                && !comment.initiator.equals(initiator #if MC_VERSION >= "12111" .nameAndId().id() #else .getGameProfile().getId() #endif)) {
            return;
        }
        try {
            Main.DATABASE.update(comment, false);
        } catch (IOException e) {
            Main.LOGGER.error("Failed to create comment", e);
        }
    }
}
