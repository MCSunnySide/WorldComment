package cn.zbx1425.worldcomment.network;

import cn.zbx1425.worldcomment.Main;
import cn.zbx1425.worldcomment.ServerPlatform;
import cn.zbx1425.worldcomment.data.CommentEntry;
import cn.zbx1425.worldcomment.data.network.ImageDump;
import cn.zbx1425.worldcomment.gui.CommentListScreen;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public class PacketCollectionDataS2C {

    public static final #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif IDENTIFIER = Main.id("collection_data");

    public static void send(ServerPlayer target, List<CommentEntry> data, long nonce) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeLong(nonce);
        buffer.writeInt(data.size());
        for (CommentEntry comment : data) {
            buffer.#if MC_VERSION >= "12111" writeIdentifier #else writeResourceLocation #endif(comment.level);
            comment.writeBuffer(buffer, false);
        }
        ServerPlatform.sendPacketToPlayer(target, IDENTIFIER, buffer);
    }

    public static class ClientLogics {

        public static void handle(FriendlyByteBuf buffer) {
            long nonce = buffer.readLong();
            int commentSize = buffer.readInt();
            ArrayList<CommentEntry> comments = new ArrayList<>(commentSize);
            for (int j = 0; j < commentSize; j++) {
                #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif level = buffer.#if MC_VERSION >= "12111" readIdentifier #else readResourceLocation #endif();
                CommentEntry comment = new CommentEntry(level, buffer, false);
                if (comment.deleted) continue;
                comments.add(comment);
            }

            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof CommentListScreen) {
                ((CommentListScreen)minecraft.screen).handleCommentDataUI(comments, nonce);
            }

            ImageDump.handleDumpResponse(comments, nonce);
        }
    }
}
