package cn.zbx1425.worldcomment.bukkit.storage;

import cn.zbx1425.worldcomment.bukkit.protocol.BlockPos;
import cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SQLite-backed comment store.
 *
 * Schema:
 *   comments(id INTEGER PRIMARY KEY, timestamp, level, region_x, region_z,
 *            pos_x, pos_y, pos_z, initiator, initiator_name, message_type,
 *            message, image_url, image_thumb_url, deleted, uplink_sent, likes)
 *   meta(key TEXT PRIMARY KEY, value TEXT)
 */
public class SqliteCommentStore implements CommentStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("Subnoteica");

    private final Connection conn;

    public SqliteCommentStore(Path dbFile) throws SQLException {
        // The data folder is created by Bukkit before onEnable; ensure it exists anyway.
        java.io.File parent = dbFile.toFile().getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        this.conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS comments (
                        id INTEGER PRIMARY KEY,
                        timestamp INTEGER NOT NULL,
                        level TEXT NOT NULL,
                        region_x INTEGER NOT NULL,
                        region_z INTEGER NOT NULL,
                        pos_x INTEGER NOT NULL,
                        pos_y INTEGER NOT NULL,
                        pos_z INTEGER NOT NULL,
                        initiator TEXT NOT NULL,
                        initiator_name TEXT NOT NULL,
                        message_type INTEGER NOT NULL,
                        message TEXT NOT NULL,
                        image_url TEXT NOT NULL DEFAULT '',
                        image_thumb_url TEXT NOT NULL DEFAULT '',
                        deleted INTEGER NOT NULL DEFAULT 0,
                        uplink_sent INTEGER NOT NULL DEFAULT 0,
                        likes INTEGER NOT NULL DEFAULT 0
                    )""");
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_comments_level_region ON comments(level, region_x, region_z)");
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_comments_initiator ON comments(initiator)");
            stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_comments_timestamp ON comments(timestamp)");
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        }
    }

    @Override
    public List<CommentEntry> queryRegion(Identifier level, ChunkPos region) {
        List<CommentEntry> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT * FROM comments WHERE level = ? AND region_x = ? AND region_z = ? AND deleted = 0
                ORDER BY timestamp ASC""")) {
            ps.setString(1, level.toString());
            ps.setInt(2, region.x);
            ps.setInt(3, region.z);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(readEntry(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to query region", e);
        }
        return result;
    }

    @Override
    public List<CommentEntry> queryPlayer(UUID player) {
        List<CommentEntry> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT * FROM comments WHERE initiator = ? AND deleted = 0
                ORDER BY timestamp DESC""")) {
            ps.setString(1, player.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(readEntry(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to query player", e);
        }
        return result;
    }

    @Override
    public List<CommentEntry> queryLatest(int offset, int limit) {
        List<CommentEntry> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT * FROM comments WHERE deleted = 0
                ORDER BY timestamp DESC LIMIT ? OFFSET ?""")) {
            ps.setInt(1, limit);
            ps.setInt(2, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(readEntry(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to query latest", e);
        }
        return result;
    }

    @Override
    public List<CommentEntry> queryFiltered(UUID player, Long startTime, Long endTime, Identifier level,
                                            Integer minX, Integer maxX, Integer minZ, Integer maxZ,
                                            Boolean deletedOnly) {
        List<CommentEntry> result = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM comments WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (player != null) {
            sql.append(" AND initiator = ?");
            params.add(player.toString());
        }
        if (startTime != null) {
            sql.append(" AND timestamp >= ?");
            params.add(startTime);
        }
        if (endTime != null) {
            sql.append(" AND timestamp <= ?");
            params.add(endTime);
        }
        if (level != null) {
            sql.append(" AND level = ?");
            params.add(level.toString());
        }
        if (minX != null) {
            sql.append(" AND pos_x >= ?");
            params.add(minX);
        }
        if (maxX != null) {
            sql.append(" AND pos_x <= ?");
            params.add(maxX);
        }
        if (minZ != null) {
            sql.append(" AND pos_z >= ?");
            params.add(minZ);
        }
        if (maxZ != null) {
            sql.append(" AND pos_z <= ?");
            params.add(maxZ);
        }
        if (Boolean.TRUE.equals(deletedOnly)) {
            sql.append(" AND deleted = 1");
        } else if (Boolean.FALSE.equals(deletedOnly)) {
            sql.append(" AND deleted = 0");
        }
        sql.append(" ORDER BY timestamp DESC");

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                if (p instanceof Long l) {
                    ps.setLong(i + 1, l);
                } else if (p instanceof Integer in) {
                    ps.setInt(i + 1, in);
                } else {
                    ps.setString(i + 1, p.toString());
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(readEntry(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to query filtered comments", e);
        }
        return result;
    }

    @Override
    public void updateDeletedFlag(List<CommentEntry> entries, boolean deleted) {
        if (entries.isEmpty()) return;
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE comments SET deleted = ? WHERE id = ?")) {
            for (CommentEntry entry : entries) {
                ps.setInt(1, deleted ? 1 : 0);
                ps.setLong(2, entry.id);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            LOGGER.error("Failed to bulk-update deleted flags", e);
        }
    }

    @Override
    public void insert(CommentEntry entry) {
        try (PreparedStatement ps = conn.prepareStatement("""
                INSERT OR REPLACE INTO comments (id, timestamp, level, region_x, region_z, pos_x, pos_y, pos_z,
                    initiator, initiator_name, message_type, message, image_url, image_thumb_url,
                    deleted, uplink_sent, likes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
            bindEntry(ps, entry);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to insert comment", e);
        }
    }

    @Override
    public void update(CommentEntry entry) {
        try (PreparedStatement ps = conn.prepareStatement("""
                UPDATE comments SET deleted = ?, uplink_sent = ?, likes = ? WHERE id = ?""")) {
            ps.setInt(1, entry.deleted ? 1 : 0);
            ps.setInt(2, entry.uplinkSent ? 1 : 0);
            ps.setInt(3, entry.like);
            ps.setLong(4, entry.id);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to update comment", e);
        }
    }

    @Override
    public UUID getWorldId() {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT value FROM meta WHERE key = 'worldId'")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return UUID.fromString(rs.getString(1));
                }
            }
            UUID worldId = UUID.randomUUID();
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT OR REPLACE INTO meta (key, value) VALUES ('worldId', ?)")) {
                insert.setString(1, worldId.toString());
                insert.executeUpdate();
            }
            return worldId;
        } catch (SQLException e) {
            LOGGER.error("Failed to read worldId", e);
            return UUID.randomUUID();
        }
    }

    @Override
    public void close() {
        try {
            conn.close();
        } catch (SQLException e) {
            LOGGER.warn("Failed to close SQLite connection", e);
        }
    }

    private static void bindEntry(PreparedStatement ps, CommentEntry e) throws SQLException {
        ps.setLong(1, e.id);
        ps.setLong(2, e.timestamp);
        ps.setString(3, e.level.toString());
        ps.setInt(4, e.region.x);
        ps.setInt(5, e.region.z);
        ps.setInt(6, e.location.getX());
        ps.setInt(7, e.location.getY());
        ps.setInt(8, e.location.getZ());
        ps.setString(9, e.initiator.toString());
        ps.setString(10, e.initiatorName);
        ps.setInt(11, e.messageType);
        ps.setString(12, e.message);
        ps.setString(13, e.imageUrl);
        ps.setString(14, e.imageThumbUrl);
        ps.setInt(15, e.deleted ? 1 : 0);
        ps.setInt(16, e.uplinkSent ? 1 : 0);
        ps.setInt(17, e.like);
    }

    private static CommentEntry readEntry(ResultSet rs) throws SQLException {
        CommentEntry e = new CommentEntry();
        e.id = rs.getLong("id");
        e.timestamp = rs.getLong("timestamp");
        e.level = Identifier.parse(rs.getString("level"));
        e.region = new ChunkPos(rs.getInt("region_x"), rs.getInt("region_z"));
        e.location = new BlockPos(rs.getInt("pos_x"), rs.getInt("pos_y"), rs.getInt("pos_z"));
        e.initiator = UUID.fromString(rs.getString("initiator"));
        e.initiatorName = rs.getString("initiator_name");
        e.messageType = rs.getInt("message_type");
        e.message = rs.getString("message");
        e.imageUrl = rs.getString("image_url");
        e.imageThumbUrl = rs.getString("image_thumb_url");
        e.deleted = rs.getInt("deleted") != 0;
        e.uplinkSent = rs.getInt("uplink_sent") != 0;
        e.like = rs.getInt("likes");
        return e;
    }
}
