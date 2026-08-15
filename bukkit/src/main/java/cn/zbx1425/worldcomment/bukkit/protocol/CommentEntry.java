package cn.zbx1425.worldcomment.bukkit.protocol;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * A WorldComment entry, wire-compatible with the mod's CommentEntry:
 *
 * <pre>
 *   boolean deleted, boolean uplinkSent, 2 zero bytes, int like,
 *   magic "====ZBX=" (8 bytes),
 *   long id, long timestamp,
 *   BlockPos (packed long),
 *   UUID initiator (2 longs),
 *   utf initiatorName, int messageType, utf message,
 *   utf image.url, utf image.thumbUrl
 * </pre>
 */
public class CommentEntry {

    public static final int REGION_SHIFT = 2;
    public static final int MESSAGE_MAX_LENGTH = 256;

    private static final byte[] MAGIC = "====ZBX=".getBytes(StandardCharsets.UTF_8);

    public long id;
    public long timestamp;
    public Identifier level;
    public ChunkPos region;
    public BlockPos location;
    public UUID initiator;
    public String initiatorName;
    public int messageType;
    public String message;
    public String imageUrl;
    public String imageThumbUrl;

    public boolean deleted;
    public boolean uplinkSent;
    public int like;

    public CommentEntry() {
    }

    public static CommentEntry newEntry(UUID initiator, String initiatorName, Identifier level,
                                        BlockPos location, int messageType, String message) {
        CommentEntry entry = new CommentEntry();
        entry.id = Snowflake.nextId();
        entry.timestamp = System.currentTimeMillis();
        entry.initiator = initiator;
        entry.initiatorName = initiatorName;
        entry.level = level;
        entry.setLocation(location);
        entry.messageType = messageType;
        entry.message = message;
        entry.imageUrl = "";
        entry.imageThumbUrl = "";
        entry.deleted = false;
        return entry;
    }

    public void setLocation(BlockPos location) {
        this.location = location;
        this.region = new ChunkPos(location.getX() >> (4 + REGION_SHIFT), location.getZ() >> (4 + REGION_SHIFT));
    }

    public void writePacket(FriendlyByteBuf dst) {
        dst.writeBoolean(deleted);
        dst.writeBoolean(uplinkSent);
        dst.writeZero(2);
        dst.writeInt(like);
        dst.writeBytes(MAGIC);

        dst.writeLong(id);
        dst.writeLong(timestamp);
        dst.writeBlockPos(location);
        dst.writeUUID(initiator);
        dst.writeUtf(initiatorName == null ? "" : initiatorName);
        dst.writeInt(messageType);
        dst.writeUtf(message == null ? "" : message);
        dst.writeUtf(imageUrl == null ? "" : imageUrl);
        dst.writeUtf(imageThumbUrl == null ? "" : imageThumbUrl);
    }

    public static CommentEntry readPacket(Identifier level, FriendlyByteBuf src) {
        CommentEntry entry = new CommentEntry();
        entry.deleted = src.readBoolean();
        entry.uplinkSent = src.readBoolean();
        src.skipBytes(2);
        entry.like = src.readInt();
        byte[] magic = src.readBytes(8);
        if (!java.util.Arrays.equals(magic, MAGIC)) {
            throw new IllegalStateException("Bad comment entry magic");
        }
        entry.id = src.readLong();
        entry.timestamp = src.readLong();
        entry.level = level;
        entry.location = src.readBlockPos();
        entry.region = new ChunkPos(entry.location.getX() >> (4 + REGION_SHIFT), entry.location.getZ() >> (4 + REGION_SHIFT));
        entry.initiator = src.readUUID();
        entry.initiatorName = src.readUtf();
        entry.messageType = src.readInt();
        entry.message = src.readUtf();
        entry.imageUrl = src.readUtf();
        entry.imageThumbUrl = src.readUtf();
        return entry;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
