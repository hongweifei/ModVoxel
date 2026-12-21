package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.content.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 最多 3x3 单元的可变制作网格。每个非空单元格代表一种成分单位；允许计数大于 1，并且当飞船消耗网格时计数会减 1。
 */
public final class CraftingGrid {

    public static final int MAX_WIDTH = 3;
    public static final int MAX_HEIGHT = 3;

    private final int width;
    private final int height;
    private final ItemStack[] cells;

    public CraftingGrid(int width, int height) {
        if (width < 1 || width > MAX_WIDTH || height < 1 || height > MAX_HEIGHT) {
            throw new IllegalArgumentException(
                    "Crafting grid dimensions must each be in [1, " + MAX_WIDTH + "]");
        }
        this.width = width;
        this.height = height;
        this.cells = new ItemStack[width * height];
        Arrays.fill(this.cells, ItemStack.EMPTY);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public ItemStack get(int row, int column) {
        return cells[index(row, column)];
    }

    public void set(int row, int column, ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        cells[index(row, column)] = stack;
    }

    public void clear() {
        Arrays.fill(cells, ItemStack.EMPTY);
    }

    public boolean isEmpty() {
        for (ItemStack cell : cells) {
            if (!cell.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** 所有单元格的不可变行优先快照。 */
    public List<ItemStack> snapshot() {
        return List.copyOf(Arrays.asList(cells.clone()));
    }

    /** 从每个非空单元格消耗一个物品。 */
    void consumeOneFromEachNonEmptyCell() {
        for (int index = 0; index < cells.length; index++) {
            ItemStack cell = cells[index];
            if (!cell.isEmpty()) {
                cells[index] = cell.shrink(1);
            }
        }
    }

    private int index(int row, int column) {
        if (row < 0 || row >= height || column < 0 || column >= width) {
            throw new IndexOutOfBoundsException(
                    "Crafting cell (" + row + ", " + column + ") outside " + height + "x" + width + " grid");
        }
        return row * width + column;
    }
}
