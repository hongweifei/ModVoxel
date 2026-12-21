package dev.modvoxel.engine.world;

/**
 * 水平区块坐标。
 */
public record ChunkPos(int x, int z) implements Comparable<ChunkPos> {

    @Override
    public int compareTo(ChunkPos other) {
        int compared = Integer.compare(x, other.x);
        return compared != 0 ? compared : Integer.compare(z, other.z);
    }
}
