package dev.modvoxel.engine.spawn;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.api.content.Biome;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 不可变自然刷怪规则：按权重选择实体类型，并约束生成介质、群系（id、路径或标签）、温度、高度、
 * 光照、群体规模以及可选的位置谓词。规则内容完全由模组定义，引擎不硬编码任何生物。
 */
public final class SpawnRule {

    /** 生成介质。 */
    public enum Medium {
        LAND,
        WATER,
        AIR
    }

    @FunctionalInterface
    public interface SpawnPredicate {
        boolean test(SpawnContext context);
    }

    private final ResourceLocation entityType;
    private final SpawnGroup group;
    private final int weight;
    private final int minGroupSize;
    private final int maxGroupSize;
    private final int minY;
    private final int maxY;
    private final int minLight;
    private final int maxLight;
    private final Medium medium;
    private final Set<ResourceLocation> dimensions;
    private final Set<ResourceLocation> biomes;
    private final Set<TagKey<Biome>> biomeTags;
    private final Set<String> biomePaths;
    private final double minTemperature;
    private final double maxTemperature;
    private final SpawnPredicate predicate;

    private SpawnRule(Builder builder) {
        this.entityType = Objects.requireNonNull(builder.entityType, "entityType");
        this.group = Objects.requireNonNull(builder.group, "group");
        if (builder.weight < 1) {
            throw new IllegalArgumentException("Spawn weight must be positive");
        }
        if (builder.minGroupSize < 1 || builder.maxGroupSize < builder.minGroupSize) {
            throw new IllegalArgumentException("Invalid spawn group size range");
        }
        if (builder.minY > builder.maxY) {
            throw new IllegalArgumentException("Spawn minY must not exceed maxY");
        }
        if (builder.minLight < 0 || builder.maxLight > WorldLight.MAX_LIGHT
                || builder.minLight > builder.maxLight) {
            throw new IllegalArgumentException("Spawn light range must satisfy 0 <= min <= max <= 15");
        }
        if (!Double.isFinite(builder.minTemperature) || !Double.isFinite(builder.maxTemperature)
                || builder.minTemperature > builder.maxTemperature) {
            throw new IllegalArgumentException("Invalid spawn temperature range");
        }
        this.weight = builder.weight;
        this.minGroupSize = builder.minGroupSize;
        this.maxGroupSize = builder.maxGroupSize;
        this.minY = builder.minY;
        this.maxY = builder.maxY;
        this.minLight = builder.minLight;
        this.maxLight = builder.maxLight;
        this.medium = Objects.requireNonNull(builder.medium, "medium");
        this.dimensions = Collections.unmodifiableSet(new LinkedHashSet<>(builder.dimensions));
        this.biomes = Collections.unmodifiableSet(new LinkedHashSet<>(builder.biomes));
        this.biomeTags = Collections.unmodifiableSet(new LinkedHashSet<>(builder.biomeTags));
        this.biomePaths = Collections.unmodifiableSet(new LinkedHashSet<>(builder.biomePaths));
        this.minTemperature = builder.minTemperature;
        this.maxTemperature = builder.maxTemperature;
        this.predicate = builder.predicate;
    }

    public static Builder builder(ResourceLocation entityType) {
        return new Builder(entityType);
    }

    public ResourceLocation entityType() {
        return entityType;
    }

    public SpawnGroup group() {
        return group;
    }

    public Set<ResourceLocation> dimensions() {
        return dimensions;
    }

    public int weight() {
        return weight;
    }

    public int minGroupSize() {
        return minGroupSize;
    }

    public int maxGroupSize() {
        return maxGroupSize;
    }

    public int minY() {
        return minY;
    }

    public int maxY() {
        return maxY;
    }

    public int minLight() {
        return minLight;
    }

    public int maxLight() {
        return maxLight;
    }

    public Medium medium() {
        return medium;
    }

    public Set<ResourceLocation> biomes() {
        return biomes;
    }

    public Set<TagKey<Biome>> biomeTags() {
        return biomeTags;
    }

    public Set<String> biomePaths() {
        return biomePaths;
    }

    public double minTemperature() {
        return minTemperature;
    }

    public double maxTemperature() {
        return maxTemperature;
    }

    public SpawnPredicate predicate() {
        return predicate;
    }

    public static final class Builder {
        private final ResourceLocation entityType;
        private SpawnGroup group = SpawnGroup.MISC;
        private int weight = 1;
        private int minGroupSize = 1;
        private int maxGroupSize = 1;
        private int minY = Integer.MIN_VALUE;
        private int maxY = Integer.MAX_VALUE;
        private int minLight = 0;
        private int maxLight = WorldLight.MAX_LIGHT;
        private Medium medium = Medium.LAND;
        private final Set<ResourceLocation> dimensions = new LinkedHashSet<>();
        private final Set<ResourceLocation> biomes = new LinkedHashSet<>();
        private final Set<TagKey<Biome>> biomeTags = new LinkedHashSet<>();
        private final Set<String> biomePaths = new LinkedHashSet<>();
        private double minTemperature = -2.0;
        private double maxTemperature = 2.0;
        private SpawnPredicate predicate;

        private Builder(ResourceLocation entityType) {
            this.entityType = Objects.requireNonNull(entityType, "entityType");
        }

        public Builder group(SpawnGroup group) {
            this.group = Objects.requireNonNull(group, "group");
            return this;
        }

        public Builder weight(int weight) {
            this.weight = weight;
            return this;
        }

        public Builder groupSize(int minimum, int maximum) {
            this.minGroupSize = minimum;
            this.maxGroupSize = maximum;
            return this;
        }

        public Builder height(int minimumY, int maximumY) {
            this.minY = minimumY;
            this.maxY = maximumY;
            return this;
        }

        public Builder light(int minimum, int maximum) {
            this.minLight = minimum;
            this.maxLight = maximum;
            return this;
        }

        public Builder medium(Medium medium) {
            this.medium = Objects.requireNonNull(medium, "medium");
            return this;
        }

        public Builder dimension(ResourceLocation dimension) {
            this.dimensions.add(Objects.requireNonNull(dimension, "dimension"));
            return this;
        }

        public Builder biome(ResourceLocation biome) {
            this.biomes.add(Objects.requireNonNull(biome, "biome"));
            return this;
        }

        public Builder biomeTag(TagKey<Biome> tag) {
            this.biomeTags.add(Objects.requireNonNull(tag, "tag"));
            return this;
        }

        public Builder biomePath(String path) {
            this.biomePaths.add(Objects.requireNonNull(path, "path"));
            return this;
        }

        public Builder temperature(double minimum, double maximum) {
            this.minTemperature = minimum;
            this.maxTemperature = maximum;
            return this;
        }

        public Builder predicate(SpawnPredicate predicate) {
            this.predicate = predicate;
            return this;
        }

        public SpawnRule build() {
            return new SpawnRule(this);
        }
    }
}
