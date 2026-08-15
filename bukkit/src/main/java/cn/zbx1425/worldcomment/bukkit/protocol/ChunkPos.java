package cn.zbx1425.worldcomment.bukkit.protocol;

import java.util.Objects;

/**
 * Wire-format ChunkPos — single packed long: X in low 32 bits, Z in high 32 bits.
 */
public final class ChunkPos {

    public final int x;
    public final int z;

    public ChunkPos(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public ChunkPos(long packed) {
        this((int) packed, (int) (packed >> 32));
    }

    public int getX() {
        return x;
    }

    public int getZ() {
        return z;
    }

    public long toLong() {
        return (long) this.x & 0xFFFFFFFFL | ((long) this.z & 0xFFFFFFFFL) << 32;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ChunkPos that)) return false;
        return x == that.x && z == that.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, z);
    }

    @Override
    public String toString() {
        return "ChunkPos(" + x + ", " + z + ")";
    }
}
