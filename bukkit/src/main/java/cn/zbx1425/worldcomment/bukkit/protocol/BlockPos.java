package cn.zbx1425.worldcomment.bukkit.protocol;

import java.util.Objects;

/**
 * Wire-format BlockPos — packed long layout matches vanilla across versions:
 * X in bits 38..63 (26 bits), Y in bits 0..11 (12 bits), Z in bits 12..37 (26 bits).
 */
public final class BlockPos {

    private final int x;
    private final int y;
    private final int z;

    public BlockPos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public long asLong() {
        return ((long) this.x & 0x3FFFFFFL) << 38
                | ((long) this.y & 0xFFFL)
                | ((long) this.z & 0x3FFFFFFL) << 12;
    }

    public static BlockPos of(long packed) {
        return new BlockPos(
                (int) (packed >> 38),
                (int) (packed << 52 >> 52),
                (int) (packed << 26 >> 38));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof BlockPos that)) return false;
        return x == that.x && y == that.y && z == that.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }

    @Override
    public String toString() {
        return "BlockPos(" + x + ", " + y + ", " + z + ")";
    }
}
