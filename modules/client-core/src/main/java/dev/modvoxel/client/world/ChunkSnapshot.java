package dev.modvoxel.client.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 不可变的 3x3 引擎 - 快照围绕区块的邻域，为网格划分提供边界方块。使用引擎的线程安全 {@link World#loadChunkSnapshot(int, int)} API：快照是独立的时间点副本，因此以后的实时编辑无法与工作人员读取竞争。
 */
public final class ChunkSnapshot implements VoxelMesher.BlockSource, ChunkMesher.RangeSource {

    private final int chunkX;
    private final int chunkZ;
    private final int minY;
    private final int height;
    private final dev.modvoxel.engine.world.ChunkSnapshot[] chunks;

    private ChunkSnapshot(
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            dev.modvoxel.engine.world.ChunkSnapshot[] chunks) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.minY = minY;
        this.height = height;
        this.chunks = chunks;
    }

    /** 捕获区块周围 3x3 区块邻域的时间点快照。 */
    public static ChunkSnapshot capture(World world, int chunkX, int chunkZ) {
        Objects.requireNonNull(world, "world");
        dev.modvoxel.engine.world.ChunkSnapshot[] chunks = new dev.modvoxel.engine.world.ChunkSnapshot[9];
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                chunks[(dz + 1) * 3 + (dx + 1)] = world.loadChunkSnapshot(chunkX + dx, chunkZ + dz);
            }
        }
        return new ChunkSnapshot(chunkX, chunkZ, world.minY(), world.height(), chunks);
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    public int minY() {
        return minY;
    }

    public int height() {
        return height;
    }

    @Override
    public int minNonEmptyY(ChunkVisualTable table) {
        return computeMinNonEmptyY(chunks[4], minY, table);
    }

    @Override
    public int maxNonEmptyYExclusive(ChunkVisualTable table) {
        return computeMaxNonEmptyY(chunks[4], minY, table);
    }

    private static int computeMinNonEmptyY(
            dev.modvoxel.engine.world.ChunkSnapshot center, int minY, ChunkVisualTable table) {
        for (int sectionIndex = 0; sectionIndex < center.sectionCount(); sectionIndex++) {
            if (sectionNonEmpty(center.section(sectionIndex), table)) {
                return minY + sectionIndex * 16;
            }
        }
        return minY;
    }

    private static int computeMaxNonEmptyY(
            dev.modvoxel.engine.world.ChunkSnapshot center, int minY, ChunkVisualTable table) {
        for (int sectionIndex = center.sectionCount() - 1; sectionIndex >= 0; sectionIndex--) {
            if (sectionNonEmpty(center.section(sectionIndex), table)) {
                return minY + (sectionIndex + 1) * 16;
            }
        }
        return minY;
    }

    private static boolean sectionNonEmpty(
            dev.modvoxel.engine.world.ChunkSnapshot.SectionSnapshot section, ChunkVisualTable table) {
        int paletteSize = section.paletteSize();
        for (int index = 0; index < paletteSize; index++) {
            if (!table.entry(table.idOf(section.palette(index))).empty) {
                return true;
            }
        }
        return false;
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        int ly = y - minY;
        if (ly < 0 || ly >= height) {
            return null;
        }
        int dx = Math.floorDiv(x, 16) - chunkX;
        int dz = Math.floorDiv(z, 16) - chunkZ;
        if (dx < -1 || dx > 1 || dz < -1 || dz > 1) {
            return null;
        }
        dev.modvoxel.engine.world.ChunkSnapshot chunk = chunks[(dz + 1) * 3 + (dx + 1)];
        return chunk.state(Math.floorMod(x, 16), ly, Math.floorMod(z, 16));
    }

    /** 异步区块管线使用的可重用的每工作人员邻居包装器。 */
    public static final class Workspace implements VoxelMesher.BlockSource, ChunkMesher.RangeSource {
        private static final int SNAPSHOT_CACHE_SIZE = 32;
        private final int minY;
        private final int height;
        private final dev.modvoxel.engine.world.ChunkSnapshot[] chunks =
                new dev.modvoxel.engine.world.ChunkSnapshot[9];
        private final long[] cacheKeys = new long[SNAPSHOT_CACHE_SIZE];
        private final long[] cacheVersions = new long[SNAPSHOT_CACHE_SIZE];
        private final dev.modvoxel.engine.world.ChunkSnapshot[] cacheSnapshots =
                new dev.modvoxel.engine.world.ChunkSnapshot[SNAPSHOT_CACHE_SIZE];
        private final boolean[] cachePresent = new boolean[SNAPSHOT_CACHE_SIZE];
        private int cacheCursor;
        private int chunkX;
        private int chunkZ;

        public Workspace(World world) {
            Objects.requireNonNull(world, "world");
            this.minY = world.minY();
            this.height = world.height();
        }

        public void capture(World world, int chunkX, int chunkZ) {
            if (world.height() != height || world.minY() != minY) {
                throw new IllegalArgumentException("World dimensions changed after chunk workspace creation");
            }
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = chunkX + dx;
                    int nz = chunkZ + dz;
                    chunks[(dz + 1) * 3 + (dx + 1)] = snapshotFor(world, nx, nz);
                }
            }
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        private dev.modvoxel.engine.world.ChunkSnapshot snapshotFor(World world, int cx, int cz) {
            long key = ChunkBuildScheduler.key(cx, cz);
            long version = world.chunkVersion(cx, cz);
            if (version >= 0L) {
                for (int index = 0; index < SNAPSHOT_CACHE_SIZE; index++) {
                    if (cachePresent[index] && cacheKeys[index] == key && cacheVersions[index] == version) {
                        return cacheSnapshots[index];
                    }
                }
            }
            dev.modvoxel.engine.world.ChunkSnapshot snapshot = world.loadChunkSnapshot(cx, cz);
            int slot = -1;
            for (int index = 0; index < SNAPSHOT_CACHE_SIZE; index++) {
                if (!cachePresent[index]) {
                    slot = index;
                    break;
                }
            }
            if (slot < 0) {
                slot = cacheCursor++;
                if (cacheCursor >= SNAPSHOT_CACHE_SIZE) {
                    cacheCursor = 0;
                }
            }
            cachePresent[slot] = true;
            cacheKeys[slot] = key;
            cacheVersions[slot] = snapshot.version();
            cacheSnapshots[slot] = snapshot;
            return snapshot;
        }

        @Override
        public int minNonEmptyY(ChunkVisualTable table) {
            dev.modvoxel.engine.world.ChunkSnapshot center = chunks[4];
            for (int sectionIndex = 0; sectionIndex < center.sectionCount(); sectionIndex++) {
                if (sectionNonEmpty(center.section(sectionIndex), table)) {
                    return minY + sectionIndex * 16;
                }
            }
            return minY;
        }

        @Override
        public int maxNonEmptyYExclusive(ChunkVisualTable table) {
            dev.modvoxel.engine.world.ChunkSnapshot center = chunks[4];
            for (int sectionIndex = center.sectionCount() - 1; sectionIndex >= 0; sectionIndex--) {
                if (sectionNonEmpty(center.section(sectionIndex), table)) {
                    return minY + (sectionIndex + 1) * 16;
                }
            }
            return minY;
        }

        @Override
        public BlockState blockAt(int x, int y, int z) {
            int ly = y - minY;
            if (ly < 0 || ly >= height) {
                return null;
            }
            int dx = Math.floorDiv(x, 16) - chunkX;
            int dz = Math.floorDiv(z, 16) - chunkZ;
            if (dx < -1 || dx > 1 || dz < -1 || dz > 1) {
                return null;
            }
            dev.modvoxel.engine.world.ChunkSnapshot chunk = chunks[(dz + 1) * 3 + (dx + 1)];
            return chunk.state(Math.floorMod(x, 16), ly, Math.floorMod(z, 16));
        }
    }
}
