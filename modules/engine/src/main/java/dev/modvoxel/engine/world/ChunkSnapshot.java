package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;

/**
 * 一个区块列的不可变、线程安全时间点快照，用于线程外消费者，例如网格构建器和渲染器工作池。
 *
 * <p>快照拥有每个部分调色板和打包索引数组的副本。它在构造后永远不会发生变化，可以安全地从任意数量的线程并发读取，并且不会因以后的世界编辑而失效。要观察更新的内容，请请求新的快照并将
 * {@link #version()} 与之前的快照或 {@link World#chunkVersion(int, int)} 进行比较。</p>
 *
 * <p>{@link #state(int, int, int)} 和 {@link #stateId(int, int, int)} 中的坐标在 {@code [0, 15]} 中使用区块局部 X/Z，在 {@code [0, height())} 中使用列局部 Y；局部 Y {@code 0} 的世界 Y 为 {@link #minY()}。{@link #stateAtWorld(int, int, int)} 接受绝对世界坐标。状态 id 是此快照的
 * {@link #palette()} 的索引（跨其部分共享），并且仅对此快照有效。</p>
 */
public final class ChunkSnapshot {

    /** 一个 16x16x16 部分的不可变快照。 */
    public static final class SectionSnapshot {

        private final int sectionIndex;
        private final int minY;
        private final BlockState[] palette;
        private final List<BlockState> paletteView;
        private final int[] paletteStateIds;
        private final int bitsPerEntry;
        private final int valuesPerWord;
        private final long mask;
        private final long[] data;

        private SectionSnapshot(
                int sectionIndex,
                int minY,
                BlockState[] palette,
                int[] paletteStateIds,
                int bitsPerEntry,
                long[] data) {
            this.sectionIndex = sectionIndex;
            this.minY = minY;
            this.palette = palette;
            this.paletteView = Collections.unmodifiableList(Arrays.asList(palette));
            this.paletteStateIds = paletteStateIds;
            this.bitsPerEntry = bitsPerEntry;
            this.valuesPerWord = Long.SIZE / bitsPerEntry;
            this.mask = (1L << bitsPerEntry) - 1L;
            this.data = data;
        }

        public int sectionIndex() {
            return sectionIndex;
        }

        /** 局部截面 Y 0 的世界 Y。 */
        public int minY() {
            return minY;
        }

        public int paletteSize() {
            return palette.length;
        }

        public BlockState palette(int index) {
            if (index < 0 || index >= palette.length) {
                throw new IndexOutOfBoundsException(
                        "Palette index " + index + " outside [0, " + palette.length + ")");
            }
            return palette[index];
        }

        public List<BlockState> palette() {
            return paletteView;
        }

        /** {@code index} 部分调色板条目的快照宽调色板 ID。 */
        public int paletteStateId(int index) {
            if (index < 0 || index >= paletteStateIds.length) {
                throw new IndexOutOfBoundsException(
                        "Palette index " + index + " outside [0, " + paletteStateIds.length + ")");
            }
            return paletteStateIds[index];
        }

        public int bitsPerEntry() {
            return bitsPerEntry;
        }

        public BlockState state(int x, int y, int z) {
            validateCoordinates(x, y, z);
            return palette[readIndex(cellIndex(x, y, z))];
        }

        public int stateId(int x, int y, int z) {
            validateCoordinates(x, y, z);
            return paletteStateIds[readIndex(cellIndex(x, y, z))];
        }

        /** 防守副本的包装部分文字。 */
        public long[] copyPackedData() {
            return data.clone();
        }

        private int readIndex(int cell) {
            int bits = bitsPerEntry;
            if (bits == 1) {
                return (int) ((data[cell >>> 6] >>> (cell & 63)) & 1L);
            }
            if (bits == 2) {
                return (int) ((data[cell >>> 5] >>> ((cell & 31) << 1)) & 3L);
            }
            if (bits == 4) {
                return (int) ((data[cell >>> 4] >>> ((cell & 15) << 2)) & 15L);
            }
            if (bits == 8) {
                return (int) ((data[cell >>> 3] >>> ((cell & 7) << 3)) & 255L);
            }
            int word = cell / valuesPerWord;
            int offset = (cell - word * valuesPerWord) * bits;
            return (int) ((data[word] >>> offset) & mask);
        }

        private static int cellIndex(int x, int y, int z) {
            return (y << 8) | (z << 4) | x;
        }

        private static void validateCoordinates(int x, int y, int z) {
            if (((x | y | z) & ~15) != 0) {
                throw new IndexOutOfBoundsException(
                        "Local section coordinates out of range: (" + x + ", " + y + ", " + z + ")");
            }
        }
    }

    private final int chunkX;
    private final int chunkZ;
    private final int minY;
    private final int height;
    private final long version;
    private final BlockState[] palette;
    private final List<BlockState> paletteView;
    private final SectionSnapshot[] sections;
    private final List<SectionSnapshot> sectionsView;

    private ChunkSnapshot(
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            long version,
            BlockState[] palette,
            SectionSnapshot[] sections) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.minY = minY;
        this.height = height;
        this.version = version;
        this.palette = palette;
        this.paletteView = Collections.unmodifiableList(Arrays.asList(palette));
        this.sections = sections;
        this.sectionsView = Collections.unmodifiableList(Arrays.asList(sections));
    }

    static ChunkSnapshot capture(int chunkX, int chunkZ, int minY, ChunkColumn column, long version) {
        Objects.requireNonNull(column, "column");
        IdentityHashMap<BlockState, Integer> paletteIds = new IdentityHashMap<>();
        BlockState[] chunkPalette = new BlockState[16];
        int chunkPaletteSize = 0;
        SectionSnapshot[] sections = new SectionSnapshot[column.sectionCount()];
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            ChunkSection section = column.section(sectionIndex);
            BlockState[] sectionPalette = section.copyPaletteArray();
            int[] stateIds = new int[sectionPalette.length];
            for (int index = 0; index < sectionPalette.length; index++) {
                BlockState state = sectionPalette[index];
                Integer existing = paletteIds.get(state);
                if (existing == null) {
                    if (chunkPaletteSize == chunkPalette.length) {
                        chunkPalette = Arrays.copyOf(chunkPalette, chunkPalette.length * 2);
                    }
                    existing = chunkPaletteSize;
                    chunkPalette[chunkPaletteSize++] = state;
                    paletteIds.put(state, existing);
                }
                stateIds[index] = existing;
            }
            sections[sectionIndex] = new SectionSnapshot(
                    sectionIndex,
                    minY + sectionIndex * ChunkSection.SIZE,
                    sectionPalette,
                    stateIds,
                    section.bitsPerEntry(),
                    section.copyPackedData());
        }
        return new ChunkSnapshot(
                chunkX,
                chunkZ,
                minY,
                column.height(),
                version,
                Arrays.copyOf(chunkPalette, chunkPaletteSize),
                sections);
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    /** 这个快照代表的最小世界 Y。 */
    public int minY() {
        return minY;
    }

    /** 列高以方块 （{@code sectionCount() * 16}）为单位。 */
    public int height() {
        return height;
    }

    public int sectionCount() {
        return sections.length;
    }

    /** 在快照创建时捕获的区块突变版本。 */
    public long version() {
        return version;
    }

    public SectionSnapshot section(int sectionIndex) {
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            throw new IndexOutOfBoundsException(
                    "Section index " + sectionIndex + " outside [0, " + sections.length + ")");
        }
        return sections[sectionIndex];
    }

    public List<SectionSnapshot> sections() {
        return sectionsView;
    }

    /** 区块快照中不同方块状态的快照宽调色板。 */
    public List<BlockState> palette() {
        return paletteView;
    }

    public int paletteSize() {
        return palette.length;
    }

    public BlockState stateById(int stateId) {
        if (stateId < 0 || stateId >= palette.length) {
            throw new IndexOutOfBoundsException(
                    "Snapshot state id " + stateId + " outside [0, " + palette.length + ")");
        }
        return palette[stateId];
    }

    /** 返回区块局部 X/Z 和列局部 Y 处的状态。 */
    public BlockState state(int localX, int localY, int localZ) {
        validateLocal(localX, localY, localZ);
        return sections[localY >> 4].state(localX, localY & 15, localZ);
    }

    /** 返回区块-本地 X/Z 和列本地 Y 处的快照-本地调色板 ID。 */
    public int stateId(int localX, int localY, int localZ) {
        validateLocal(localX, localY, localZ);
        return sections[localY >> 4].stateId(localX, localY & 15, localZ);
    }

    /** 返回此快照的区块内绝对世界坐标处的状态。 */
    public BlockState stateAtWorld(int worldX, int worldY, int worldZ) {
        int localX = localX(worldX);
        int localZ = localZ(worldZ);
        int localY = localY(worldY);
        return sections[localY >> 4].state(localX, localY & 15, localZ);
    }

    /** 返回此区块内绝对世界坐标处的快照本地调色板 ID。 */
    public int stateIdAtWorld(int worldX, int worldY, int worldZ) {
        int localX = localX(worldX);
        int localZ = localZ(worldZ);
        int localY = localY(worldY);
        return sections[localY >> 4].stateId(localX, localY & 15, localZ);
    }

    private void validateLocal(int localX, int localY, int localZ) {
        if (((localX | localZ) & ~15) != 0) {
            throw new IndexOutOfBoundsException(
                    "Chunk-local X/Z out of range: (" + localX + ", " + localZ + ")");
        }
        if (localY < 0 || localY >= height) {
            throw new IndexOutOfBoundsException(
                    "Column-local Y " + localY + " outside [0, " + height + ")");
        }
    }

    private int localX(int worldX) {
        int localX = worldX - (chunkX << 4);
        if (localX < 0 || localX > 15) {
            throw new IllegalArgumentException(
                    "World X " + worldX + " is not inside chunk " + chunkX);
        }
        return localX;
    }

    private int localZ(int worldZ) {
        int localZ = worldZ - (chunkZ << 4);
        if (localZ < 0 || localZ > 15) {
            throw new IllegalArgumentException(
                    "World Z " + worldZ + " is not inside chunk " + chunkZ);
        }
        return localZ;
    }

    private int localY(int worldY) {
        int localY = worldY - minY;
        if (localY < 0 || localY >= height) {
            throw new IllegalArgumentException(
                    "World Y " + worldY + " outside [" + minY + ", " + (minY + height) + ")");
        }
        return localY;
    }
}
