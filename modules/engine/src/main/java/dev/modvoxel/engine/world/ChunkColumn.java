package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;

import java.util.Objects;

/**
 * 一个区块坐标的 16x16x16 部分的垂直列。本地 Y 坐标从 {@code 0} 到 {@code height() - 1}；{@link World} 通过减去维度的最小 Y 来平移世界 Y。
 *
 * <p>实例是可变的并且不是线程安全的。</p>
 */
public final class ChunkColumn {

    public static final int MAX_SECTIONS = 64;

    private final int chunkX;
    private final int chunkZ;
    private final ChunkSection[] sections;

    public ChunkColumn(int chunkX, int chunkZ, int sectionCount, BlockState defaultState) {
        if (sectionCount < 1 || sectionCount > MAX_SECTIONS) {
            throw new IllegalArgumentException(
                    "sectionCount must be in [1, " + MAX_SECTIONS + "], got " + sectionCount);
        }
        Objects.requireNonNull(defaultState, "defaultState");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.sections = new ChunkSection[sectionCount];
        for (int index = 0; index < sectionCount; index++) {
            sections[index] = new ChunkSection(defaultState);
        }
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    public int sectionCount() {
        return sections.length;
    }

    public int height() {
        return sections.length * ChunkSection.SIZE;
    }

    public ChunkPos position() {
        return new ChunkPos(chunkX, chunkZ);
    }

    /** 返回 {@code [0, sectionCount)} 中垂直截面索引处的截面。 */
    public ChunkSection section(int sectionIndex) {
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            throw new IndexOutOfBoundsException(
                    "Section index " + sectionIndex + " outside [0, " + sections.length + ")");
        }
        return sections[sectionIndex];
    }

    /** 取代一个垂直部分；由装载机和结构阶段使用。 */
    public void setSection(int sectionIndex, ChunkSection section) {
        Objects.requireNonNull(section, "section");
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            throw new IndexOutOfBoundsException(
                    "Section index " + sectionIndex + " outside [0, " + sections.length + ")");
        }
        sections[sectionIndex] = section;
    }

    /** 返回局部 X/Z 和列局部 Y 处的状态。 */
    public BlockState getBlock(int localX, int localY, int localZ) {
        int section = localSectionY(localY);
        return sections[section].get(localX, localY & 15, localZ);
    }

    /** 已验证本地 X/Z 和列本地 Y 的调用者可以快速访问。 */
    BlockState getBlockUnchecked(int localX, int localY, int localZ) {
        return sections[localY >> 4].getUnchecked(localX, localY & 15, localZ);
    }

    /** 设置局部 X/Z 和列局部 Y 处的状态。 */
    public void setBlock(int localX, int localY, int localZ, BlockState state) {
        int section = localSectionY(localY);
        sections[section].set(localX, localY & 15, localZ, state);
    }

    /** 对于已经验证坐标并持有世界写锁的调用者进行快速突变。 */
    void setBlockUnchecked(int localX, int localY, int localZ, BlockState state) {
        sections[localY >> 4].setUnchecked(localX, localY & 15, localZ, state);
    }

    /** 将列中的所有单元格替换为 {@code state}。 */
    public void fill(BlockState state) {
        for (ChunkSection section : sections) {
            section.fill(state);
        }
    }

    private int localSectionY(int localY) {
        if (localY < 0 || localY >= sections.length * ChunkSection.SIZE) {
            throw new IndexOutOfBoundsException(
                    "Local Y " + localY + " outside [0, " + (sections.length * ChunkSection.SIZE)
                            + ") for chunk (" + chunkX + ", " + chunkZ + ")");
        }
        return localY >> 4;
    }

    @Override
    public String toString() {
        return "ChunkColumn[" + chunkX + ", " + chunkZ + ", sections=" + sections.length + "]";
    }
}
