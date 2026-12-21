package dev.modvoxel.engine.action;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 方块突破尝试的结果。
 *
 * @param broken 方块是否被移除
 * @param previousState 动作开始时存在的状态
 * @param drops 所有物品堆栈都滚动以供休息（当没有生成战利品时为空）
 * @param overflow 掉落物不适合所提供的库存
 */
public record BreakResult(
        boolean broken,
        BlockState previousState,
        List<ItemStack> drops,
        List<ItemStack> overflow) {

    public BreakResult {
        Objects.requireNonNull(previousState, "previousState");
        drops = copyStacks(drops, "drops");
        overflow = copyStacks(overflow, "overflow");
    }

    static BreakResult notBroken(BlockState previousState) {
        return new BreakResult(false, previousState, List.of(), List.of());
    }

    private static List<ItemStack> copyStacks(List<ItemStack> stacks, String name) {
        Objects.requireNonNull(stacks, name);
        List<ItemStack> copy = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (stack == null) {
                throw new IllegalArgumentException(name + " must not contain null stacks");
            }
            copy.add(stack);
        }
        return List.copyOf(copy);
    }
}
