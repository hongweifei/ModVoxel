package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.RegistryType;

import java.util.List;
import java.util.Objects;

/**
 * 结构放置规则：声明模板、区块网格间距、盐值、允许群系和允许维度。
 *
 * <p>放置网格以区块为单位。{@code spacing} 是每个网格单元的宽度，{@code separation}
 * 是结构原点距离单元边缘的最小保留区块数。只要 {@code spacing - 2 * separation > 0}，
 * 相邻单元中的结构就不会因为网格重叠。</p>
 */
public final class StructurePlacement {

    /** 结构放置规则注册表类型。 */
    public static final RegistryType<StructurePlacement> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "structure_placement");

    private final ResourceLocation template;
    private final int spacing;
    private final int separation;
    private final long salt;
    private final List<ResourceLocation> biomes;
    private final List<ResourceLocation> dimensions;
    private final boolean underwater;

    public StructurePlacement(
            ResourceLocation template,
            int spacing,
            int separation,
            long salt,
            List<ResourceLocation> biomes,
            List<ResourceLocation> dimensions) {
        this(template, spacing, separation, salt, biomes, dimensions, false);
    }

    /**
     * 完整放置规则。
     *
     * @param underwater 为 true 时仅允许放在液体海平面以下的地面，用于海底神殿等水下结构
     */
    public StructurePlacement(
            ResourceLocation template,
            int spacing,
            int separation,
            long salt,
            List<ResourceLocation> biomes,
            List<ResourceLocation> dimensions,
            boolean underwater) {
        this.template = Objects.requireNonNull(template, "template");
        if (spacing < 2 || spacing > 1024) {
            throw new IllegalArgumentException("Structure spacing must be in [2, 1024], got " + spacing);
        }
        if (separation < 0 || separation * 2 >= spacing) {
            throw new IllegalArgumentException(
                    "Structure separation " + separation + " must satisfy 2 * separation < spacing " + spacing);
        }
        this.spacing = spacing;
        this.separation = separation;
        this.salt = salt;
        this.biomes = biomes == null ? List.of() : List.copyOf(biomes);
        this.dimensions = dimensions == null ? List.of() : List.copyOf(dimensions);
        this.underwater = underwater;
    }

    public ResourceLocation template() {
        return template;
    }

    public int spacing() {
        return spacing;
    }

    public int separation() {
        return separation;
    }

    public long salt() {
        return salt;
    }

    public List<ResourceLocation> biomes() {
        return biomes;
    }

    public List<ResourceLocation> dimensions() {
        return dimensions;
    }

    /** 是否为必须位于液体海平面以下的水下结构。 */
    public boolean underwater() {
        return underwater;
    }

    public boolean allowsDimension(ResourceLocation dimensionId) {
        return dimensions.isEmpty() || dimensions.contains(dimensionId);
    }

    public boolean allowsBiome(ResourceLocation biomeId) {
        return biomes.isEmpty() || biomes.contains(biomeId);
    }
}
