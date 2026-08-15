package cn.zbx1425.worldcomment.bukkit.storage;

import cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;

import java.util.List;
import java.util.UUID;

/**
 * Storage abstraction for comment entries. The wire protocol is unchanged no
 * matter which store is used.
 */
public interface CommentStore extends AutoCloseable {

    /** Region queries use region coordinates = chunk >> 6 (see CommentEntry.REGION_SHIFT). */
    List<CommentEntry> queryRegion(Identifier level, ChunkPos region);

    List<CommentEntry> queryPlayer(UUID player);

    List<CommentEntry> queryLatest(int offset, int limit);

    /**
     * Filtered query for the audit / rollback tooling. Any parameter may be
     * null to mean "no filter".
     *
     * @param player      restrict to a single initiator, or null for all
     * @param startTime   inclusive lower bound (epoch ms), or null
     * @param endTime     inclusive upper bound (epoch ms), or null
     * @param level       restrict to one dimension, or null for all
     * @param minX/maxX/minZ/maxZ  coordinate bounding box, or null for unbounded
     * @param deletedOnly if true only entries with deleted=1 are returned;
     *                    if false only non-deleted entries; if null both
     */
    List<CommentEntry> queryFiltered(UUID player, Long startTime, Long endTime, Identifier level,
                                     Integer minX, Integer maxX, Integer minZ, Integer maxZ,
                                     Boolean deletedOnly);

    void insert(CommentEntry entry);

    /** Patch only deleted/uplinkSent/like fields. */
    void update(CommentEntry entry);

    /** Bulk-patch the deleted flag on the given entries. */
    void updateDeletedFlag(List<CommentEntry> entries, boolean deleted);

    /** Persistent server/world identifier sent to clients in client_config. */
    UUID getWorldId();

    @Override
    void close();
}
