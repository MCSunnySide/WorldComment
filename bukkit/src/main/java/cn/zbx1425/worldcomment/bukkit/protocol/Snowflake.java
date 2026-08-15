package cn.zbx1425.worldcomment.bukkit.protocol;

/**
 * Snowflake distributed ID generator (bit-compatible with the mod's).
 * IDs only need to be unique per server; the wire format just carries a long.
 */
public final class Snowflake {

    private static final int EPOCH_BITS = 41;
    private static final int NODE_ID_BITS = 10;
    private static final int SEQUENCE_BITS = 12;

    private static final long maxNodeId = (1L << NODE_ID_BITS) - 1;
    private static final long maxSequence = (1L << SEQUENCE_BITS) - 1;

    // Custom Epoch (January 1, 2015 Midnight UTC)
    private static final long DEFAULT_CUSTOM_EPOCH = 1420070400000L;

    private static final long nodeId = (long) (Math.random() * (maxNodeId + 1));

    private long lastTimestamp = -1L;
    private long sequence = 0L;

    private static final Snowflake INSTANCE = new Snowflake();

    /** Generate a new unique id. */
    public static long nextId() {
        return INSTANCE.next();
    }

    private synchronized long next() {
        long timestamp = System.currentTimeMillis();
        if (timestamp < lastTimestamp) {
            timestamp = lastTimestamp;
        }
        if (lastTimestamp == timestamp) {
            sequence = (sequence + 1) & maxSequence;
            if (sequence == 0) {
                timestamp = waitNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0L;
        }
        lastTimestamp = timestamp;
        return ((timestamp - DEFAULT_CUSTOM_EPOCH) << (NODE_ID_BITS + SEQUENCE_BITS))
                | (nodeId << SEQUENCE_BITS)
                | sequence;
    }

    private long waitNextMillis(long lastTimestamp) {
        long timestamp = System.currentTimeMillis();
        while (timestamp <= lastTimestamp) {
            timestamp = System.currentTimeMillis();
        }
        return timestamp;
    }
}
