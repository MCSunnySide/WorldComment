package cn.zbx1425.worldcomment.bukkit.protocol;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies the wire codec matches the vanilla/Minecraft format used by
 * WorldComment mod clients on MC 1.21.11+.
 */
class FriendlyByteBufTest {

    @Test
    void varintRoundTrip() {
        int[] values = {0, 1, 127, 128, 300, 2097151, 268435455, Integer.MAX_VALUE, -1};
        for (int value : values) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeVarInt(value);
            assertEquals(value, buf.readVarInt(), "varint round-trip for " + value);
        }
    }

    @Test
    void varintGoldenBytes() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(300);
        assertEquals(2, buf.writerIndex());
        assertEquals((byte) 0xAC, buf.raw().getByte(0));
        assertEquals((byte) 0x02, buf.raw().getByte(1));
    }

    @Test
    void utfRoundTrip() {
        String[] values = {"", "hello", "测试中文", "a".repeat(1000), "emoji 🚀"};
        for (String value : values) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeUtf(value);
            assertEquals(value, buf.readUtf(), "utf round-trip for " + value);
        }
    }

    @Test
    void uuidRoundTrip() {
        UUID uuid = UUID.fromString("12345678-1234-5678-1234-567812345678");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUUID(uuid);
        assertEquals(uuid, buf.readUUID());
    }

    @Test
    void blockPosRoundTrip() {
        BlockPos[] positions = {
                new BlockPos(0, 0, 0),
                new BlockPos(1, 2, 3),
                new BlockPos(-100, 64, 200),
                new BlockPos(30000000, 255, -30000000),
        };
        for (BlockPos pos : positions) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeBlockPos(pos);
            assertEquals(pos, buf.readBlockPos(), "blockpos round-trip for " + pos);
        }
    }

    @Test
    void blockPosGoldenBytes() {
        // Vanilla layout for BlockPos(1, 2, 3): X=1<<38 | Y=2 (bits 0..11) | Z=3<<12
        long packed = (1L << 38) | 2L | (3L << 12);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBlockPos(new BlockPos(1, 2, 3));
        assertEquals(packed, buf.readLong());
    }

    @Test
    void chunkPosRoundTrip() {
        ChunkPos[] positions = {
                new ChunkPos(0, 0),
                new ChunkPos(10, -5),
                new ChunkPos(-100, 200),
                new ChunkPos(1875000, -1875000),
        };
        for (ChunkPos pos : positions) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeChunkPos(pos);
            assertEquals(pos, buf.readChunkPos(), "chunkpos round-trip for " + pos);
        }
    }

    @Test
    void identifierGoldenBytes() {
        // 1.21.11+: Identifier = SINGLE length-prefixed UTF-8 string
        // varint(len "minecraft:overworld"=19) then the 19 bytes.
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeIdentifier(Identifier.of("minecraft", "overworld"));
        assertEquals((byte) 19, buf.raw().getByte(0));
        assertEquals((byte) 'm', buf.raw().getByte(1));
        assertEquals((byte) ':', buf.raw().getByte(10));
        assertEquals((byte) 'd', buf.raw().getByte(buf.writerIndex() - 1));
    }

    @Test
    void enumRoundTrip() {
        enum Color { RED, GREEN, BLUE }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeEnum(Color.GREEN);
        assertEquals(Color.GREEN, buf.readEnum(Color.class));
    }

    @Test
    void utfTooLongThrows() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        assertThrows(RuntimeException.class, () -> buf.writeUtf("x".repeat(40000)));
    }
}
