package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的方块实体类型定义。
 */
public final class BlockEntityType {

    private final BlockEntitySettings settings;

    public BlockEntityType(BlockEntitySettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public BlockEntitySettings settings() {
        return settings;
    }
}
