package cn.zbx1425.worldcomment.bukkit.protocol;

import io.netty.buffer.ByteBuf;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Wire codec over a Netty ByteBuf, byte-compatible with the WorldComment mod's
 * FriendlyByteBuf. MC 1.21.11+ format:
 *  - varint for ints/enum ordinals/string lengths
 *  - length-prefixed UTF-8 strings
 *  - packed longs for BlockPos/ChunkPos
 *  - Identifier as a SINGLE string ("namespace:path")
 *  - UUID as two longs (MSB then LSB)
 */
public class FriendlyByteBuf {

    public static final int MAX_STRING_LENGTH = 32767;
    public static final int MAX_UTF8_CHARACTER_SIZE = 4;

    private final ByteBuf buf;

    public FriendlyByteBuf(ByteBuf buf) {
        this.buf = buf;
    }

    public ByteBuf raw() {
        return buf;
    }

    /** Copy of all written bytes (from 0 to writerIndex). */
    public byte[] toArray() {
        byte[] data = new byte[buf.writerIndex()];
        buf.getBytes(0, data);
        return data;
    }

    public int readerIndex() {
        return buf.readerIndex();
    }

    public int writerIndex() {
        return buf.writerIndex();
    }

    public int readableBytes() {
        return buf.readableBytes();
    }

    // ---- primitive delegation ----

    public byte readByte() {
        return buf.readByte();
    }

    public void writeByte(int value) {
        buf.writeByte(value);
    }

    public int readInt() {
        return buf.readInt();
    }

    public void writeInt(int value) {
        buf.writeInt(value);
    }

    public long readLong() {
        return buf.readLong();
    }

    public void writeLong(long value) {
        buf.writeLong(value);
    }

    public boolean readBoolean() {
        return buf.readBoolean();
    }

    public void writeBoolean(boolean value) {
        buf.writeBoolean(value);
    }

    public byte[] readBytes(int length) {
        byte[] data = new byte[length];
        buf.readBytes(data);
        return data;
    }

    public void writeBytes(byte[] data) {
        buf.writeBytes(data);
    }

    public void skipBytes(int length) {
        buf.skipBytes(length);
    }

    public void writeZero(int length) {
        buf.writeZero(length);
    }

    // ---- varint ----

    public void writeVarInt(int value) {
        while ((value & -128) != 0) {
            buf.writeByte(value & 127 | 128);
            value >>>= 7;
        }
        buf.writeByte(value);
    }

    public int readVarInt() {
        int result = 0;
        int shift = 0;
        byte b;
        do {
            b = buf.readByte();
            result |= (b & 127) << shift++ * 7;
            if (shift > 5) {
                throw new RuntimeException("VarInt too big");
            }
        } while ((b & 128) == 128);
        return result;
    }

    // ---- utf ----

    public void writeUtf(String string) {
        writeUtf(string, MAX_STRING_LENGTH);
    }

    public void writeUtf(String string, int maxLength) {
        if (string.length() > maxLength) {
            throw new RuntimeException("String too big (got " + string.length() + " characters, max " + maxLength + ")");
        }
        byte[] bytes = string.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxLength * MAX_UTF8_CHARACTER_SIZE) {
            throw new RuntimeException("String too big (got " + bytes.length + " bytes)");
        }
        writeVarInt(bytes.length);
        buf.writeBytes(bytes);
    }

    public String readUtf() {
        return readUtf(MAX_STRING_LENGTH);
    }

    public String readUtf(int maxLength) {
        int byteLength = readVarInt();
        if (byteLength > maxLength * MAX_UTF8_CHARACTER_SIZE) {
            throw new RuntimeException("String too big (got " + byteLength + " bytes)");
        }
        if (byteLength < 0) {
            throw new RuntimeException("String too small");
        }
        String result = buf.toString(buf.readerIndex(), byteLength, StandardCharsets.UTF_8);
        buf.readerIndex(buf.readerIndex() + byteLength);
        return result;
    }

    // ---- uuid ----

    public void writeUUID(UUID uuid) {
        buf.writeLong(uuid.getMostSignificantBits());
        buf.writeLong(uuid.getLeastSignificantBits());
    }

    public UUID readUUID() {
        return new UUID(buf.readLong(), buf.readLong());
    }

    // ---- blockpos / chunkpos ----

    public void writeBlockPos(BlockPos pos) {
        buf.writeLong(pos.asLong());
    }

    public BlockPos readBlockPos() {
        return BlockPos.of(buf.readLong());
    }

    public void writeChunkPos(ChunkPos pos) {
        buf.writeLong(pos.toLong());
    }

    public ChunkPos readChunkPos() {
        return new ChunkPos(buf.readLong());
    }

    // ---- enum ----

    public <T extends Enum<T>> void writeEnum(Enum<T> value) {
        writeVarInt(value.ordinal());
    }

    public <T extends Enum<T>> T readEnum(Class<T> enumClass) {
        return enumClass.getEnumConstants()[readVarInt()];
    }

    // ---- identifier (MC 1.21.11+: single string) ----

    public void writeIdentifier(Identifier id) {
        writeUtf(id.toString());
    }

    public Identifier readIdentifier() {
        return Identifier.parse(readUtf());
    }
}
