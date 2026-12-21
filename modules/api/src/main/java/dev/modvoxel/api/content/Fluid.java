package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 不可变的流体定义在 {@code Registries.FLUID} 中注册，并与一种已注册液体方块到 {@link #block()} 关联。引擎仅使用此设置对象，并且从不硬编码流体 id。
 */
public final class Fluid {

    private final ResourceLocation block;
    private final FluidSettings settings;

    public Fluid(ResourceLocation block, FluidSettings settings) {
        this.block = Objects.requireNonNull(block, "block");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /** 代表此流体的液体方块的资源位置。 */
    public ResourceLocation block() {
        return block;
    }

    public FluidSettings settings() {
        return settings;
    }

    @Override
    public String toString() {
        return "Fluid[block=" + block + ", settings=" + settings + "]";
    }
}
