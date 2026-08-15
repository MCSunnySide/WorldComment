package cn.zbx1425.worldcomment.bukkit.protocol;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Verifies CommentEntry wire serialization is bit-exact with the mod's format
 * (flags, "====ZBX=" magic, packed longs, etc.).
 */
class CommentEntryTest {

    private static final Identifier LEVEL = Identifier.of("minecraft", "overworld");
    private static final UUID INITIATOR = UUID.fromString("12345678-1234-5678-1234-567812345678");

    private static CommentEntry makeEntry() {
        CommentEntry entry = CommentEntry.newEntry(INITIATOR, "TestPlayer", LEVEL,
                new BlockPos(10, 64, -20), 0, "Hello world");
        entry.imageUrl = "file://worldcomment/a.jpg";
        entry.imageThumbUrl = "file://worldcomment/a.thumb.jpg";
        entry.like = 3;
        return entry;
    }

    @Test
    void wireRoundTrip() {
        CommentEntry entry = makeEntry();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        entry.writePacket(buf);

        CommentEntry read = CommentEntry.readPacket(LEVEL, buf);
        assertEquals(entry.id, read.id);
        assertEquals(entry.timestamp, read.timestamp);
        assertEquals(entry.level, read.level);
        assertEquals(entry.location, read.location);
        assertEquals(entry.region, read.region);
        assertEquals(entry.initiator, read.initiator);
        assertEquals(entry.initiatorName, read.initiatorName);
        assertEquals(entry.messageType, read.messageType);
        assertEquals(entry.message, read.message);
        assertEquals(entry.imageUrl, read.imageUrl);
        assertEquals(entry.imageThumbUrl, read.imageThumbUrl);
        assertEquals(entry.deleted, read.deleted);
        assertEquals(entry.like, read.like);
    }

    @Test
    void wireGoldenBytes() {
        CommentEntry entry = makeEntry();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        entry.writePacket(buf);

        assertFalse(buf.readBoolean());          // deleted
        assertFalse(buf.readBoolean());          // uplinkSent
        buf.skipBytes(2);                        // padding
        assertEquals(3, buf.readInt());           // like
        byte[] magic = buf.readBytes(8);
        assertEquals("====ZBX=", new String(magic, StandardCharsets.UTF_8));
        assertEquals(entry.id, buf.readLong());
        assertEquals(entry.timestamp, buf.readLong());

        // Packed BlockPos round-trip
        long packed = buf.readLong();
        BlockPos unpacked = BlockPos.of(packed);
        assertEquals(10, unpacked.getX());
        assertEquals(64, unpacked.getY());
        assertEquals(-20, unpacked.getZ());
    }

    @Test
    void regionDerivedFromLocation() {
        CommentEntry entry = CommentEntry.newEntry(INITIATOR, "P", LEVEL,
                new BlockPos(10, 64, -20), 0, "x");
        // region = chunk >> (4 + REGION_SHIFT=2) = block >> 6
        assertEquals(10 >> 6, entry.region.x);
        assertEquals(-20 >> 6, entry.region.z);
    }
}
