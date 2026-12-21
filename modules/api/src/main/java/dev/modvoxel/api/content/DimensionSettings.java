package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 不可变的维度定义。世界生成器仅从注册尺寸和生物群系读取其垂直边界、海平面和结构方块。
 */
public final class DimensionSettings {

    private final ResourceLocation emptyBlock;
    private final ResourceLocation baseBlock;
    private final ResourceLocation fluidBlock;
    private final ResourceLocation defaultBiome;
    private final int minY;
    private final int height;
    private final int seaLevel;

    private DimensionSettings(Builder builder) {
        this.emptyBlock = builder.emptyBlock;
        this.baseBlock = builder.baseBlock;
        this.fluidBlock = builder.fluidBlock;
        this.defaultBiome = builder.defaultBiome;
        this.minY = builder.minY;
        this.height = builder.height;
        this.seaLevel = builder.seaLevel;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 方块用于未触及的区块细胞，并且作为破坏方块的结果。 */
    public ResourceLocation emptyBlock() {
        return emptyBlock;
    }

    /** 固体填料方块在表面以下使用。 */
    public ResourceLocation baseBlock() {
        return baseBlock;
    }

    /** 流体将单元填充至海平面，或 null 填充没有海洋的维度。 */
    public ResourceLocation fluidBlock() {
        return fluidBlock;
    }

    public ResourceLocation defaultBiome() {
        return defaultBiome;
    }

    public int minY() {
        return minY;
    }

    public int height() {
        return height;
    }

    public int seaLevel() {
        return seaLevel;
    }

    public int maxYExclusive() {
        return minY + height;
    }

    public int sectionCount() {
        return height / 16;
    }

    /** {@link DimensionSettings} 的可变构建器。 */
    public static final class Builder {

        private ResourceLocation emptyBlock;
        private ResourceLocation baseBlock;
        private ResourceLocation fluidBlock;
        private ResourceLocation defaultBiome;
        private int minY = -64;
        private int height = 384;
        private int seaLevel = 64;

        private Builder() {
        }

        public Builder emptyBlock(ResourceLocation emptyBlock) {
            this.emptyBlock = Objects.requireNonNull(emptyBlock, "emptyBlock");
            return this;
        }

        public Builder baseBlock(ResourceLocation baseBlock) {
            this.baseBlock = Objects.requireNonNull(baseBlock, "baseBlock");
            return this;
        }

        public Builder fluidBlock(ResourceLocation fluidBlock) {
            this.fluidBlock = Objects.requireNonNull(fluidBlock, "fluidBlock");
            return this;
        }

        public Builder defaultBiome(ResourceLocation defaultBiome) {
            this.defaultBiome = Objects.requireNonNull(defaultBiome, "defaultBiome");
            return this;
        }

        public Builder minY(int minY) {
            if (minY < -1_000_000 || minY > 1_000_000) {
                throw new IllegalArgumentException("Dimension minY must be in [-1000000, 1000000]");
            }
            this.minY = minY;
            return this;
        }

        public Builder height(int height) {
            if (height < 16 || height > 1024 || height % 16 != 0) {
                throw new IllegalArgumentException("Dimension height must be a multiple of 16 in [16, 1024]");
            }
            this.height = height;
            return this;
        }

        public Builder seaLevel(int seaLevel) {
            this.seaLevel = seaLevel;
            return this;
        }

        public DimensionSettings build() {
            if (emptyBlock == null || baseBlock == null || defaultBiome == null) {
                throw new IllegalStateException("Dimension requires emptyBlock, baseBlock and defaultBiome");
            }
            long maxExclusive = (long) minY + height;
            if (seaLevel < minY || seaLevel >= maxExclusive) {
                throw new IllegalStateException(
                        "Dimension seaLevel " + seaLevel + " must lie inside [" + minY + ", " + maxExclusive + ")");
            }
            return new DimensionSettings(this);
        }
    }
}
