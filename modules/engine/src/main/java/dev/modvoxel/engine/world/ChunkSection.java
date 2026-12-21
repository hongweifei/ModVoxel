package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 使用本地调色板和位压缩索引的 16x16x16 方块-状态存储。
 *
 * <p>每个调色板索引都存储在 {@code long} 内的 {@code bitsPerEntry} 位中。值永远不会跨越长边界：64 位字包含 {@code 64 / bitsPerEntry} 索引，其余高位未使用。这会浪费每个字的一些位，但使 get/set 没有分支并保持重新打包简单。</p>
 *
 * <p>调色板从 1 位开始，并随着不同状态的添加而增长到 2、3、……直至 12 位。十二位寻址所有 4096 个单元，因此调色板永远不会溢出。如果调色板已满 12 位，则压缩未使用的条目；在所有
 * 4096 个单元格都保持不同状态的极端情况下，替换单元格会重复使用离开的状态的调色板槽位。</p>
 *
 * <p>实例是可变的并且不是线程安全的。它们旨在一次由一个世界线程拥有；freeze <em>BlockState</em> 值是不可变的并且可以安全共享。</p>
 */
public final class ChunkSection {

    public static final int SIZE = 16;
    public static final int VOLUME = SIZE * SIZE * SIZE;
    public static final int MAX_BITS_PER_ENTRY = 12;
    private static final int MIN_BITS_PER_ENTRY = 1;
    private static final int LINEAR_INDEX_LIMIT = 24;

    private BlockState[] palette;
    private int paletteSize;
    private Map<BlockState, Integer> paletteIndex;
    private int[] counts;
    private int randomTickableCount;
    private int bitsPerEntry;
    private int valuesPerWord;
    private long mask;
    private long[] data;

    /** 创建一个用 {@code defaultState} 均匀填充的部分。 */
    public ChunkSection(BlockState defaultState) {
        Objects.requireNonNull(defaultState, "defaultState");
        this.palette = new BlockState[4];
        this.palette[0] = defaultState;
        this.paletteSize = 1;
        this.counts = new int[4];
        this.counts[0] = VOLUME;
        this.randomTickableCount = defaultState.block().settings().randomTickable() ? VOLUME : 0;
        setBitWidth(MIN_BITS_PER_ENTRY);
        this.data = new long[wordCount(bitsPerEntry)];
    }

    private ChunkSection() {
        this.palette = new BlockState[4];
        this.counts = new int[4];
        setBitWidth(MIN_BITS_PER_ENTRY);
        this.data = new long[0];
    }

    /**
     * 从序列化的调色板和打包的单词中重建一个部分。
     *
     * @param palette 不同的状态，最多 {@code 1 << bitsPerEntry} 条目
     * @param bitsPerEntry {@code [1, 12]} 中每个单元的位数
     * @param packedData 打包字与位宽的预期字数完全匹配
     * @throws IllegalArgumentException 如果调色板、位宽、字数或任何打包索引无效
     */
    public static ChunkSection fromPacked(List<BlockState> palette, int bitsPerEntry, long[] packedData) {
        Objects.requireNonNull(palette, "palette");
        Objects.requireNonNull(packedData, "packedData");
        if (bitsPerEntry < MIN_BITS_PER_ENTRY || bitsPerEntry > MAX_BITS_PER_ENTRY) {
            throw new IllegalArgumentException(
                    "bitsPerEntry must be in [" + MIN_BITS_PER_ENTRY + ", " + MAX_BITS_PER_ENTRY + "], got "
                            + bitsPerEntry);
        }
        int capacity = 1 << bitsPerEntry;
        if (palette.isEmpty() || palette.size() > capacity || palette.size() > VOLUME) {
            throw new IllegalArgumentException(
                    "Palette size " + palette.size() + " is invalid for " + bitsPerEntry + " bits per entry");
        }
        int expectedWords = wordCount(bitsPerEntry);
        if (packedData.length != expectedWords) {
            throw new IllegalArgumentException(
                    "Packed data has " + packedData.length + " words; expected " + expectedWords
                            + " for " + bitsPerEntry + " bits per entry");
        }

        ChunkSection section = new ChunkSection();
        section.setBitWidth(bitsPerEntry);
        int initialCapacity = Math.max(4, Math.min(VOLUME, palette.size() + 1));
        section.palette = new BlockState[initialCapacity];
        section.paletteSize = 0;
        section.counts = new int[initialCapacity];
        for (int index = 0; index < palette.size(); index++) {
            BlockState state = palette.get(index);
            if (state == null) {
                throw new IllegalArgumentException("Palette must not contain null states");
            }
            if (section.paletteIndexOf(state) >= 0) {
                throw new IllegalArgumentException("Palette contains duplicate state " + state);
            }
            section.palette[index] = state;
            section.paletteSize++;
            if (section.paletteIndex != null) {
                section.paletteIndex.put(state, index);
            } else {
                section.maybeBuildIndex();
            }
        }
        section.data = packedData.clone();
        for (int cell = 0; cell < VOLUME; cell++) {
            int index = section.readIndex(cell);
            if (index >= section.paletteSize) {
                throw new IllegalArgumentException(
                        "Packed cell " + cell + " references palette index " + index
                                + " but palette size is " + section.paletteSize);
            }
            section.counts[index]++;
        }
        int tickable = 0;
        for (int index = 0; index < section.paletteSize; index++) {
            if (section.palette[index].block().settings().randomTickable()) {
                tickable += section.counts[index];
            }
        }
        section.randomTickableCount = tickable;
        return section;
    }

    /** 返回每个轴上 {@code [0, 15]} 局部坐标处的状态。 */
    public BlockState get(int x, int y, int z) {
        if (((x | y | z) & ~15) != 0) {
            throw new IndexOutOfBoundsException(
                    "Local section coordinates out of range: (" + x + ", " + y + ", " + z + ")");
        }
        return palette[readIndex((y << 8) | (z << 4) | x)];
    }

    /** 已验证 {@code [0, 15]} 中坐标的调用者无需分配访问。 */
    BlockState getUnchecked(int x, int y, int z) {
        return palette[readIndex((y << 8) | (z << 4) | x)];
    }

    /**
     * 将状态设置为每个轴上 {@code [0, 15]} 中的局部坐标，根据需要增大或压缩调色板。
     */
    public void set(int x, int y, int z, BlockState state) {
        Objects.requireNonNull(state, "state");
        if (((x | y | z) & ~15) != 0) {
            throw new IndexOutOfBoundsException(
                    "Local section coordinates out of range: (" + x + ", " + y + ", " + z + ")");
        }
        setCell((y << 8) | (z << 4) | x, state);
    }

    /** 用于已验证坐标的包私有未检查设置器。 */
    void setUnchecked(int x, int y, int z, BlockState state) {
        setCell((y << 8) | (z << 4) | x, state);
    }

    private void setCell(int cell, BlockState state) {
        int oldIndex = readIndex(cell);
        BlockState oldState = palette[oldIndex];
        boolean oldTickable = oldState.block().settings().randomTickable();
        boolean newTickable = state.block().settings().randomTickable();
        int existing = paletteIndexOf(state);
        if (existing >= 0) {
            if (existing != oldIndex) {
                writeIndex(cell, existing);
                counts[oldIndex]--;
                counts[existing]++;
                if (oldTickable != newTickable) {
                    randomTickableCount += newTickable ? 1 : -1;
                }
            }
            return;
        }

        if (paletteSize >= (1 << bitsPerEntry)) {
            if (bitsPerEntry < MAX_BITS_PER_ENTRY) {
                growBits();
            } else {
                if (counts[oldIndex] == 1) {
                    // 所有 4096 个单元格都拥有不同的状态：重复使用离开的状态的调色板槽位。
                    BlockState departed = palette[oldIndex];
                    palette[oldIndex] = state;
                    if (paletteIndex != null) {
                        paletteIndex.remove(departed);
                        paletteIndex.put(state, oldIndex);
                    }
                    if (oldTickable != newTickable) {
                        randomTickableCount += newTickable ? 1 : -1;
                    }
                    return;
                }
                compactPalette();
                oldIndex = readIndex(cell);
            }
        }

        if (paletteSize == palette.length) {
            int newCapacity = Math.min(VOLUME, Math.max(paletteSize + 1, palette.length * 2));
            palette = Arrays.copyOf(palette, newCapacity);
            counts = Arrays.copyOf(counts, newCapacity);
        }
        int newIndex = paletteSize++;
        palette[newIndex] = state;
        counts[newIndex] = 0;
        writeIndex(cell, newIndex);
        counts[oldIndex]--;
        counts[newIndex]++;
        if (oldTickable != newTickable) {
            randomTickableCount += newTickable ? 1 : -1;
        }
        if (paletteIndex != null) {
            paletteIndex.put(state, newIndex);
        } else if (paletteSize >= LINEAR_INDEX_LIMIT) {
            maybeBuildIndex();
        }
    }

    /** 将每个单元格替换为 {@code state} 并将调色板重置为单个条目。 */
    public void fill(BlockState state) {
        Objects.requireNonNull(state, "state");
        paletteIndex = null;
        palette = new BlockState[4];
        palette[0] = state;
        paletteSize = 1;
        counts = new int[4];
        counts[0] = VOLUME;
        randomTickableCount = state.block().settings().randomTickable() ? VOLUME : 0;
        setBitWidth(MIN_BITS_PER_ENTRY);
        data = new long[wordCount(bitsPerEntry)];
    }

    /** 返回当前调色板的不可变快照。 */
    public List<BlockState> palette() {
        return java.util.Collections.unmodifiableList(
                Arrays.asList(Arrays.copyOf(palette, paletteSize)));
    }

    /** 捕获不可变的区块快照时使用包私有数组副本。 */
    BlockState[] copyPaletteArray() {
        return Arrays.copyOf(palette, paletteSize);
    }

    public int paletteSize() {
        return paletteSize;
    }

    /** 此部分中方块选择确定性随机刻的单元格数量。 */
    public int randomTickableCount() {
        return randomTickableCount;
    }

    public int bitsPerEntry() {
        return bitsPerEntry;
    }

    /** 返回打包单词的防御性副本。 */
    public long[] copyPackedData() {
        return data.clone();
    }

    /** 当前持有 {@code state} 的单元格数量。 */
    public int count(BlockState state) {
        Objects.requireNonNull(state, "state");
        int index = paletteIndexOf(state);
        return index < 0 ? 0 : counts[index];
    }

    private int paletteIndexOf(BlockState state) {
        Map<BlockState, Integer> index = paletteIndex;
        if (index != null) {
            Integer existing = index.get(state);
            return existing == null ? -1 : existing;
        }
        for (int i = 0; i < paletteSize; i++) {
            BlockState entry = palette[i];
            if (entry == state || entry.equals(state)) {
                return i;
            }
        }
        return -1;
    }

    private void maybeBuildIndex() {
        if (paletteIndex == null && paletteSize >= LINEAR_INDEX_LIMIT) {
            Map<BlockState, Integer> index = new HashMap<>(paletteSize * 2);
            for (int i = 0; i < paletteSize; i++) {
                index.put(palette[i], i);
            }
            paletteIndex = index;
        }
    }

    private void growBits() {
        int oldBits = bitsPerEntry;
        long[] oldData = data;
        int oldValuesPerWord = valuesPerWord;
        int newBits = oldBits + 1;
        while ((1 << newBits) < paletteSize + 1 && newBits < MAX_BITS_PER_ENTRY) {
            newBits++;
        }
        if ((1 << newBits) < paletteSize + 1) {
            throw new IllegalStateException("Section palette cannot grow beyond " + MAX_BITS_PER_ENTRY + " bits");
        }
        long[] newData = new long[wordCount(newBits)];
        int newValuesPerWord = Long.SIZE / newBits;
        long newMask = (1L << newBits) - 1L;
        for (int cell = 0; cell < VOLUME; cell++) {
            int oldWord = cell / oldValuesPerWord;
            int oldOffset = (cell - oldWord * oldValuesPerWord) * oldBits;
            int value = (int) ((oldData[oldWord] >>> oldOffset) & mask);
            int newWord = cell / newValuesPerWord;
            int newOffset = (cell - newWord * newValuesPerWord) * newBits;
            newData[newWord] |= ((long) value & newMask) << newOffset;
        }
        bitsPerEntry = newBits;
        valuesPerWord = newValuesPerWord;
        mask = newMask;
        data = newData;
    }

    private void compactPalette() {
        int oldSize = paletteSize;
        BlockState[] compactedPalette = new BlockState[Math.max(4, oldSize + 1)];
        int[] remap = new int[oldSize];
        int[] compactedCounts = new int[compactedPalette.length];
        int compactedSize = 0;
        for (int index = 0; index < oldSize; index++) {
            if (counts[index] > 0) {
                remap[index] = compactedSize;
                compactedCounts[compactedSize] = counts[index];
                compactedPalette[compactedSize] = palette[index];
                compactedSize++;
            } else {
                remap[index] = -1;
            }
        }
        for (int cell = 0; cell < VOLUME; cell++) {
            int oldValue = readIndex(cell);
            writeIndex(cell, remap[oldValue]);
        }
        palette = compactedPalette;
        paletteSize = compactedSize;
        counts = compactedCounts;
        paletteIndex = null;
        maybeBuildIndex();
    }

    private void setBitWidth(int bits) {
        bitsPerEntry = bits;
        valuesPerWord = Long.SIZE / bits;
        mask = (1L << bits) - 1L;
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

    private void writeIndex(int cell, int value) {
        int bits = bitsPerEntry;
        if (bits == 1) {
            int word = cell >>> 6;
            int shift = cell & 63;
            data[word] = (data[word] & ~(1L << shift)) | ((long) (value & 1) << shift);
            return;
        }
        if (bits == 2) {
            int word = cell >>> 5;
            int shift = (cell & 31) << 1;
            data[word] = (data[word] & ~(3L << shift)) | ((long) (value & 3) << shift);
            return;
        }
        if (bits == 4) {
            int word = cell >>> 4;
            int shift = (cell & 15) << 2;
            data[word] = (data[word] & ~(15L << shift)) | ((long) (value & 15) << shift);
            return;
        }
        if (bits == 8) {
            int word = cell >>> 3;
            int shift = (cell & 7) << 3;
            data[word] = (data[word] & ~(255L << shift)) | ((long) (value & 255) << shift);
            return;
        }
        int word = cell / valuesPerWord;
        int offset = (cell - word * valuesPerWord) * bits;
        data[word] = (data[word] & ~(mask << offset)) | (((long) value & mask) << offset);
    }

    private static int wordCount(int bits) {
        int valuesPerWord = Long.SIZE / bits;
        return (VOLUME + valuesPerWord - 1) / valuesPerWord;
    }
}
