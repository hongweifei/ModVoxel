package dev.modvoxel.engine.entity;

import dev.modvoxel.api.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 由一个 {@link Entity} 拥有的命名空间视觉标志集。
 *
 * <p>发动机内部和世界螺纹限制。快照保留插入顺序并且是不可变的副本。</p>
 */
final class EntityVisualFlags {

    private final Set<ResourceLocation> flags = new LinkedHashSet<>();

    void set(ResourceLocation flag, boolean active) {
        Objects.requireNonNull(flag, "flag");
        if (active) {
            flags.add(flag);
        } else {
            flags.remove(flag);
        }
    }

    boolean has(ResourceLocation flag) {
        Objects.requireNonNull(flag, "flag");
        return flags.contains(flag);
    }

    Set<ResourceLocation> snapshot() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(flags));
    }
}
