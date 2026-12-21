package dev.modvoxel.mods.deepfreeze;

import java.util.Objects;

/** 进度条目元数据：触发器条件与是否要求同时拥有 Freezing 效果。 */
public record ProgressEntry(String criterion, boolean requiresFreezing) {
    public ProgressEntry {
        Objects.requireNonNull(criterion, "criterion");
        if (criterion.isBlank()) {
            throw new IllegalArgumentException("Progress criterion must not be blank");
        }
    }
}
