package cn.zbx1425.worldcomment.bukkit;

import cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.FriendlyByteBuf;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;
import cn.zbx1425.worldcomment.bukkit.storage.CommentStore;
import io.netty.buffer.Unpooled;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

/**
 * Core server-side logic: querying, inserting/updating comments and
 * broadcasting entry_update packets to all online players (bit-compatible with
 * the mod's ServerWorldData behavior).
 */
public class CommentManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("Subnoteica");

    public static final String CH_ENTRY_UPDATE = "worldcomment:entry_update";

    private final WorldCommentPlugin plugin;
    private final CommentStore store;
    private final UUID worldId;

    public CommentManager(WorldCommentPlugin plugin, CommentStore store) {
        this.plugin = plugin;
        this.store = store;
        this.worldId = store.getWorldId();
    }

    public UUID getWorldId() {
        return worldId;
    }

    public List<CommentEntry> queryRegion(Identifier level, ChunkPos region) {
        return store.queryRegion(level, region);
    }

    public List<CommentEntry> queryPlayer(UUID player) {
        return store.queryPlayer(player);
    }

    public List<CommentEntry> queryLatest(int offset, int limit) {
        return store.queryLatest(offset, limit);
    }

    /** Filtered query for the audit/rollback tooling. */
    public List<CommentEntry> queryFiltered(UUID player, Long startTime, Long endTime, Identifier level,
                                            Integer minX, Integer maxX, Integer minZ, Integer maxZ,
                                            Boolean deletedOnly) {
        return store.queryFiltered(player, startTime, endTime, level, minX, maxX, minZ, maxZ, deletedOnly);
    }

    /**
     * Restore (rollback) deleted comments: clear the deleted flag and notify all
     * clients. Returns the number of restored entries.
     *
     * Note: the broadcast uses INSERT semantics (isUpdate=false). The mod client's
     * acceptUpdate() only patches entries that already exist in its region cache;
     * deleted comments were already removed from the cache, so an update broadcast
     * would be a no-op and the restored comment would not appear until the client
     * re-requests the region. Insert semantics re-adds it immediately.
     */
    public int rollbackDeleted(List<CommentEntry> entries) {
        List<CommentEntry> toRestore = entries.stream().filter(e -> e.deleted).toList();
        if (toRestore.isEmpty()) return 0;
        store.updateDeletedFlag(toRestore, false);
        for (CommentEntry entry : toRestore) {
            entry.deleted = false;
            broadcastEntryUpdate(entry, false);
        }
        LOGGER.info("Rollback restored {} deleted comments", toRestore.size());
        return toRestore.size();
    }

    /**
     * Redo (rollback-of-rollback) comments: re-mark the given comments as
     * deleted and notify all clients. Returns the number of re-deleted entries.
     */
    public int redoDeleted(List<CommentEntry> entries) {
        List<CommentEntry> toDelete = entries.stream().filter(e -> !e.deleted).toList();
        if (toDelete.isEmpty()) return 0;
        store.updateDeletedFlag(toDelete, true);
        for (CommentEntry entry : toDelete) {
            entry.deleted = true;
            broadcastEntryUpdate(entry, true);
        }
        LOGGER.info("Redo re-deleted {} comments", toDelete.size());
        return toDelete.size();
    }

    /** Insert a new comment and broadcast entry_update to every online player. */
    public void insert(CommentEntry entry) {
        store.insert(entry);
        broadcastEntryUpdate(entry, false);
        LOGGER.info("New comment #{} from {}: {}", entry.id, entry.initiatorName, entry.message);
    }

    /** Apply a like/delete patch and broadcast entry_update. */
    public void update(CommentEntry entry) {
        store.update(entry);
        broadcastEntryUpdate(entry, true);
    }

    /** Send an entry_update packet to all online players. */
    public void broadcastEntryUpdate(CommentEntry entry, boolean isUpdate) {
        byte[] data = buildPacket(buf -> {
            buf.writeBoolean(isUpdate);
            buf.writeIdentifier(entry.level);
            entry.writePacket(buf);
        });
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPluginMessage(plugin, CH_ENTRY_UPDATE, data);
        }
    }

    /** Serialize a packet payload via a writer callback. */
    public byte[] buildPacket(java.util.function.Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(buf);
        return buf.toArray();
    }
}
