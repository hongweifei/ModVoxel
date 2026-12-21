package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 世界生成使用的不可变生物群系定义。表面和树引用是方块注册表 id，因此生成器永远不需要硬编码内容。
 */
public final class BiomeSettings {

    private final ResourceLocation surfaceBlock;
    private final ResourceLocation subsurfaceBlock;
    private final int surfaceDepth;
    private final double temperature;
    private final double humidity;
    private final int grassColor;
    private final int fogColor;
    private final ResourceLocation treeTrunkBlock;
    private final ResourceLocation treeLeavesBlock;
    private final double treeDensity;

    private BiomeSettings(Builder builder) {
        this.surfaceBlock = builder.surfaceBlock;
        this.subsurfaceBlock = builder.subsurfaceBlock;
        this.surfaceDepth = builder.surfaceDepth;
        this.temperature = builder.temperature;
        this.humidity = builder.humidity;
        this.grassColor = builder.grassColor;
        this.fogColor = builder.fogColor;
        this.treeTrunkBlock = builder.treeTrunkBlock;
        this.treeLeavesBlock = builder.treeLeavesBlock;
        this.treeDensity = builder.treeDensity;
    }

    public static Builder builder() {
        return new Builder();
    }

    public ResourceLocation surfaceBlock() {
        return surfaceBlock;
    }

    public ResourceLocation subsurfaceBlock() {
        return subsurfaceBlock;
    }

    public int surfaceDepth() {
        return surfaceDepth;
    }

    public double temperature() {
        return temperature;
    }

    public double humidity() {
        return humidity;
    }

    public int grassColor() {
        return grassColor;
    }

    public int fogColor() {
        return fogColor;
    }

    /** 装饰阶段使用的树干方块，或者当树木被禁用时使用 null。 */
    public ResourceLocation treeTrunkBlock() {
        return treeTrunkBlock;
    }

    /** 装饰阶段使用的叶子方块，或者当树木被禁用时使用 null。 */
    public ResourceLocation treeLeavesBlock() {
        return treeLeavesBlock;
    }

    public double treeDensity() {
        return treeDensity;
    }

    public boolean hasTrees() {
        return treeTrunkBlock != null && treeLeavesBlock != null && treeDensity > 0.0;
    }

    /** {@link BiomeSettings} 的可变构建器。 */
    public static final class Builder {

        private ResourceLocation surfaceBlock;
        private ResourceLocation subsurfaceBlock;
        private int surfaceDepth = 3;
        private double temperature = 0.5;
        private double humidity = 0.5;
        private int grassColor = 0x7FB85A;
        private int fogColor = 0xC0D8F0;
        private ResourceLocation treeTrunkBlock;
        private ResourceLocation treeLeavesBlock;
        private double treeDensity;

        private Builder() {
        }

        public Builder surfaceBlock(ResourceLocation surfaceBlock) {
            this.surfaceBlock = Objects.requireNonNull(surfaceBlock, "surfaceBlock");
            return this;
        }

        public Builder subsurfaceBlock(ResourceLocation subsurfaceBlock) {
            this.subsurfaceBlock = Objects.requireNonNull(subsurfaceBlock, "subsurfaceBlock");
            return this;
        }

        public Builder surfaceDepth(int surfaceDepth) {
            if (surfaceDepth < 1 || surfaceDepth > 16) {
                throw new IllegalArgumentException("Biome surfaceDepth must be in [1, 16]");
            }
            this.surfaceDepth = surfaceDepth;
            return this;
        }

        public Builder temperature(double temperature) {
            this.temperature = ContentValidation.finiteInRange(
                    temperature, -2.0, 2.0, "Biome temperature must be finite and in [-2, 2]");
            return this;
        }

        public Builder humidity(double humidity) {
            this.humidity = ContentValidation.finiteInRange(
                    humidity, 0.0, 1.0, "Biome humidity must be finite and in [0, 1]");
            return this;
        }

        public Builder grassColor(int grassColor) {
            this.grassColor = ContentValidation.rgb(grassColor, "grassColor");
            return this;
        }

        public Builder fogColor(int fogColor) {
            this.fogColor = ContentValidation.rgb(fogColor, "fogColor");
            return this;
        }

        public Builder trees(ResourceLocation trunkBlock, ResourceLocation leavesBlock, double density) {
            this.treeTrunkBlock = Objects.requireNonNull(trunkBlock, "trunkBlock");
            this.treeLeavesBlock = Objects.requireNonNull(leavesBlock, "leavesBlock");
            this.treeDensity = ContentValidation.finiteInRange(
                    density, 0.0, 1.0, "Biome tree density must be finite and in [0, 1]");
            return this;
        }

        public BiomeSettings build() {
            if (surfaceBlock == null || subsurfaceBlock == null) {
                throw new IllegalStateException("Biome requires surfaceBlock and subsurfaceBlock");
            }
            if ((treeTrunkBlock == null) != (treeLeavesBlock == null)) {
                throw new IllegalStateException("Biome tree trunk and leaves blocks must be set together");
            }
            return new BiomeSettings(this);
        }
    }
}
