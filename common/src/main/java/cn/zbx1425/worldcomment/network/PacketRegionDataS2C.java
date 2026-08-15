package cn.zbx1425.worldcomment.network;

import cn.zbx1425.worldcomment.Main;
import cn.zbx1425.worldcomment.ServerPlatform;
import cn.zbx1425.worldcomment.data.CommentEntry;
import cn.zbx1425.worldcomment.data.client.ClientWorldData;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.network.FriendlyByteBuf;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PacketRegionDataS2C {

    public static final #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif IDENTIFIER = Main.id("region_data");

    public static void send(ServerPlayer target, #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif level, Map<ChunkPos, List<CommentEntry>> data) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.#if MC_VERSION >= "12111" writeIdentifier #else writeResourceLocation #endif(level);
        buffer.writeInt(data.size());
        for (Map.Entry<ChunkPos, List<CommentEntry>> entry : data.entrySet()) {
            buffer.writeChunkPos(entry.getKey());
            buffer.writeInt(entry.getValue().size());
            for (CommentEntry comment : entry.getValue()) {
                comment.writeBuffer(buffer, false);
            }
        }
        ServerPlatform.sendPacketToPlayer(target, IDENTIFIER, buffer);
    }

    public static class ClientLogics {

        public static void handle(FriendlyByteBuf buffer) {
            #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif level = buffer.#if MC_VERSION >= "12111" readIdentifier #else readResourceLocation #endif();
            int regionSize = buffer.readInt();
            Long2ObjectMap<List<CommentEntry>> regions = new Long2ObjectOpenHashMap<>();
            for (int i = 0; i < regionSize; i++) {
                ChunkPos region = buffer.readChunkPos();
                int commentSize = buffer.readInt();
                ArrayList<CommentEntry> comments = new ArrayList<>(commentSize);
                for (int j = 0; j < commentSize; j++) {
                    CommentEntry comment = new CommentEntry(level, buffer, false);
                    if (comment.deleted) continue;
                    comments.add(comment);
                }
                regions.put(region.toLong(), comments);
            }
            ClientWorldData.INSTANCE.acceptRegions(level, regions);
        }
    }
}
