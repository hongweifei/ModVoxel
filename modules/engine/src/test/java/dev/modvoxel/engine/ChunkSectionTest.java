package dev.modvoxel.engine;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.engine.world.ChunkSection;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSectionTest {

    private static Block fullStateBlock() {
        return new Block(BlockSettings.builder()
                .property(BlockProperty.integer("a", 0, 7, 0))
                .property(BlockProperty.integer("b", 0, 7, 0))
                .property(BlockProperty.integer("c", 0, 7, 0))
                .property(BlockProperty.integer("d", 0, 7, 0))
                .build());
    }

    private static int[] coordinates(int cell) {
        return new int[] {cell & 15, (cell >>> 8) & 15, (cell >>> 4) & 15};
    }

    private static void setCell(ChunkSection section, int cell, BlockState state) {
        int[] c = coordinates(cell);
        section.set(c[0], c[1], c[2], state);
    }

    private static BlockState getCell(ChunkSection section, int cell) {
        int[] c = coordinates(cell);
        return section.get(c[0], c[1], c[2]);
    }

    @Test
    void paletteGrowthOverflowCompactionAndPackedRoundTripStayCorrect() {
        growsPaletteThroughBitBoundariesAndStaysCorrect();
        handlesFullPaletteOverflowAndCompaction();
        roundTripsThroughPackedRepresentationAndValidatesInputs();
    }

    @Test
    void initialUniformStateFillResetAndCoordinateChecks() {
        initializesUniformlyWithDefaultState();
        fillResetsAndCoordinatesAreChecked();
    }

    void initializesUniformlyWithDefaultState() {
        Block block = fullStateBlock();
        ChunkSection section = new ChunkSection(block.defaultState());

        assertEquals(1, section.paletteSize());
        assertEquals(1, section.bitsPerEntry());
        assertEquals(ChunkSection.VOLUME, section.count(block.defaultState()));
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            assertEquals(block.defaultState(), getCell(section, cell));
        }
    }

    void growsPaletteThroughBitBoundariesAndStaysCorrect() {
        Block block = fullStateBlock();
        assertEquals(4096, block.states().size());
        ChunkSection section = new ChunkSection(block.defaultState());

        // 300 个不同的状态跨越容量 2、4、8、16、32、64、128 和 256。
        for (int cell = 0; cell < 512; cell++) {
            setCell(section, cell, block.state(cell % 300));
        }
        assertEquals(9, section.bitsPerEntry());
        assertEquals(300, section.paletteSize());
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            BlockState expected = cell < 512 ? block.state(cell % 300) : block.defaultState();
            assertEquals(expected, getCell(section, cell));
        }

        // 用 1024 个不同状态重写每个单元，强制增长到 10 位并替换
        // 不再使用的调色板条目。
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            setCell(section, cell, block.state((cell * 37 + 11) % 1024));
        }
        assertTrue(section.bitsPerEntry() >= 10);
        Set<BlockState> distinctStates = new HashSet<>();
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            BlockState expected = block.state((cell * 37 + 11) % 1024);
            assertEquals(expected, getCell(section, cell), "cell " + cell);
            distinctStates.add(expected);
        }
        long totalCount = 0;
        for (BlockState state : distinctStates) {
            totalCount += section.count(state);
        }
        assertEquals(ChunkSection.VOLUME, totalCount);
    }

    void handlesFullPaletteOverflowAndCompaction() {
        Block block = fullStateBlock();
        Block other = new Block(BlockSettings.builder().hardness(2.0f).build());
        Block third = new Block(BlockSettings.builder().hardness(3.0f).build());
        ChunkSection section = new ChunkSection(other.defaultState());

        // 用 4096 种不同的状态填充所有 4096 个单元格；初始调色板条目被替换。
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            setCell(section, cell, block.state(cell));
        }
        assertEquals(ChunkSection.MAX_BITS_PER_ENTRY, section.bitsPerEntry());
        assertEquals(ChunkSection.VOLUME, section.paletteSize());
        assertEquals(0, section.count(other.defaultState()));
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            assertEquals(block.state(cell), getCell(section, cell), "cell " + cell);
        }

        // 替换状态唯一的单元格会重复使用离开的调色板槽位。
        setCell(section, 100, other.defaultState());
        assertEquals(ChunkSection.VOLUME, section.paletteSize());
        assertEquals(other.defaultState(), getCell(section, 100));
        assertEquals(block.state(101), getCell(section, 101));
        assertEquals(1, section.count(other.defaultState()));
        assertEquals(0, section.count(block.state(100)));

        // 将另一个单元格设置为现有的状态会增加其计数；调色板保持满。
        setCell(section, 200, other.defaultState());
        assertEquals(2, section.count(other.defaultState()));
        assertEquals(0, section.count(block.state(200)));
        assertEquals(other.defaultState(), getCell(section, 200));

        // 现在替换单元格的状态计数为 2，因此在添加之前必须压缩调色板
        // 全新状态。
        setCell(section, 100, third.defaultState());
        assertEquals(third.defaultState(), getCell(section, 100));
        assertEquals(other.defaultState(), getCell(section, 200));
        assertEquals(ChunkSection.VOLUME, section.paletteSize());
        assertEquals(1, section.count(third.defaultState()));
        assertEquals(1, section.count(other.defaultState()));
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            if (cell == 100) {
                assertEquals(third.defaultState(), getCell(section, cell));
            } else if (cell == 200) {
                assertEquals(other.defaultState(), getCell(section, cell));
            } else {
                assertEquals(block.state(cell), getCell(section, cell), "cell " + cell);
            }
        }
    }

    void roundTripsThroughPackedRepresentationAndValidatesInputs() {
        Block block = fullStateBlock();
        ChunkSection section = new ChunkSection(block.defaultState());
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            setCell(section, cell, block.state((cell * 13) % 700));
        }
        List<BlockState> palette = section.palette();
        int bits = section.bitsPerEntry();
        long[] packed = section.copyPackedData();

        ChunkSection restored = ChunkSection.fromPacked(palette, bits, packed);

        assertEquals(bits, restored.bitsPerEntry());
        assertEquals(palette, restored.palette());
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            assertEquals(getCell(section, cell), getCell(restored, cell));
            assertEquals(section.count(getCell(section, cell)), restored.count(getCell(section, cell)));
        }

        List<BlockState> empty = List.of();
        assertThrows(IllegalArgumentException.class, () -> ChunkSection.fromPacked(empty, 1, new long[64]));
        assertThrows(IllegalArgumentException.class, () -> ChunkSection.fromPacked(palette, 0, packed));
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSection.fromPacked(palette, ChunkSection.MAX_BITS_PER_ENTRY + 1, packed));
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSection.fromPacked(palette, bits, new long[packed.length - 1]));
        List<BlockState> duplicatePalette = new ArrayList<>();
        duplicatePalette.add(block.state(0));
        duplicatePalette.add(block.state(0));
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSection.fromPacked(duplicatePalette, 1, new long[64]));

        long[] badIndex = new long[64];
        badIndex[0] = 1L;
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSection.fromPacked(List.of(block.state(0)), 1, badIndex));
    }

    void fillResetsAndCoordinatesAreChecked() {
        Block block = fullStateBlock();
        Block other = new Block(BlockSettings.builder().hardness(2.0f).build());
        ChunkSection section = new ChunkSection(block.defaultState());
        setCell(section, 5, block.state(42));
        section.fill(other.defaultState());

        assertEquals(1, section.bitsPerEntry());
        assertEquals(1, section.paletteSize());
        assertEquals(ChunkSection.VOLUME, section.count(other.defaultState()));
        for (int cell = 0; cell < ChunkSection.VOLUME; cell++) {
            assertEquals(other.defaultState(), getCell(section, cell));
        }

        assertThrows(IndexOutOfBoundsException.class, () -> section.get(-1, 0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> section.get(0, 16, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> section.set(0, 0, 16, other.defaultState()));
        assertThrows(NullPointerException.class, () -> section.set(0, 0, 0, null));
    }
}
