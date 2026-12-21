package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.RegistryType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 可复用的确定性结构模板。模板在本地坐标内声明方块、战利品容器和实体标记，
 * 由 {@link StructureGenerator} 在区块生成完成后按世界种子和模板锚点放置。
 *
 * <p>所有坐标使用模板局部整数坐标：{@code x/z} 在 {@code [0, sizeX/sizeZ)}，{@code y} 在
 * {@code [0, sizeY)}。锚点定义模板与地面接触的基准点，默认位于底部中心。</p>
 */
public final class StructureTemplate {

    /** 结构模板注册表类型，按模板 id 键控。 */
    public static final RegistryType<StructureTemplate> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "structure_template");

    /** 单个方块放置：局部坐标、方块注册 id 和可选的方块属性覆盖。 */
    public record BlockPlacement(int x, int y, int z, ResourceLocation block, Map<String, Object> properties) {
        public BlockPlacement {
            Objects.requireNonNull(block, "block");
            properties = properties == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        }
    }

    /** 容器标记：局部坐标和填充时使用的战利品表 id。 */
    public record ContainerPlacement(int x, int y, int z, ResourceLocation lootTable) {
        public ContainerPlacement {
            Objects.requireNonNull(lootTable, "lootTable");
        }
    }

    /** 实体标记：局部坐标和实体类型注册 id。 */
    public record EntityPlacement(int x, int y, int z, ResourceLocation entityType) {
        public EntityPlacement {
            Objects.requireNonNull(entityType, "entityType");
        }
    }

    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final List<BlockPlacement> blocks;
    private final List<ContainerPlacement> containers;
    private final List<EntityPlacement> entities;

    private StructureTemplate(Builder builder) {
        this.sizeX = builder.sizeX;
        this.sizeY = builder.sizeY;
        this.sizeZ = builder.sizeZ;
        this.anchorX = builder.anchorX;
        this.anchorY = builder.anchorY;
        this.anchorZ = builder.anchorZ;
        this.blocks = List.copyOf(builder.blocks.values());
        this.containers = List.copyOf(builder.containers);
        this.entities = List.copyOf(builder.entities);
    }

    public static Builder builder(int sizeX, int sizeY, int sizeZ) {
        return new Builder(sizeX, sizeY, sizeZ);
    }

    public int sizeX() {
        return sizeX;
    }

    public int sizeY() {
        return sizeY;
    }

    public int sizeZ() {
        return sizeZ;
    }

    public int anchorX() {
        return anchorX;
    }

    public int anchorY() {
        return anchorY;
    }

    public int anchorZ() {
        return anchorZ;
    }

    public List<BlockPlacement> blocks() {
        return blocks;
    }

    public List<ContainerPlacement> containers() {
        return containers;
    }

    public List<EntityPlacement> entities() {
        return entities;
    }

    /** 模板构建器；相同坐标的方块声明会以后声明覆盖前者。 */
    public static final class Builder {
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final Map<Integer, BlockPlacement> blocks = new LinkedHashMap<>();
        private final List<ContainerPlacement> containers = new ArrayList<>();
        private final List<EntityPlacement> entities = new ArrayList<>();
        private int anchorX;
        private int anchorY;
        private int anchorZ;

        private Builder(int sizeX, int sizeY, int sizeZ) {
            if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
                throw new IllegalArgumentException(
                        "Structure template size must be positive, got " + sizeX + "x" + sizeY + "x" + sizeZ);
            }
            if (sizeX > 64 || sizeY > 64 || sizeZ > 64) {
                throw new IllegalArgumentException("Structure template dimensions must not exceed 64 blocks");
            }
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.anchorX = sizeX / 2;
            this.anchorY = 0;
            this.anchorZ = sizeZ / 2;
        }

        public Builder anchor(int x, int y, int z) {
            requireCoordinate(x, sizeX, "anchorX");
            requireCoordinate(y, sizeY, "anchorY");
            requireCoordinate(z, sizeZ, "anchorZ");
            this.anchorX = x;
            this.anchorY = y;
            this.anchorZ = z;
            return this;
        }

        public Builder block(int x, int y, int z, ResourceLocation block) {
            return block(x, y, z, block, Map.of());
        }

        public Builder block(int x, int y, int z, ResourceLocation block, Map<String, Object> properties) {
            requireCoordinate(x, sizeX, "x");
            requireCoordinate(y, sizeY, "y");
            requireCoordinate(z, sizeZ, "z");
            Objects.requireNonNull(block, "block");
            int key = cellKey(x, y, z);
            blocks.put(key, new BlockPlacement(x, y, z, block, properties));
            return this;
        }

        public Builder air(int x, int y, int z) {
            return block(x, y, z, StructureGenerator.AIR);
        }

        public Builder container(int x, int y, int z, ResourceLocation lootTable) {
            requireCoordinate(x, sizeX, "x");
            requireCoordinate(y, sizeY, "y");
            requireCoordinate(z, sizeZ, "z");
            containers.add(new ContainerPlacement(x, y, z, Objects.requireNonNull(lootTable, "lootTable")));
            return this;
        }

        public Builder entity(int x, int y, int z, ResourceLocation entityType) {
            requireCoordinate(x, sizeX, "x");
            if (y < 0 || y >= sizeY) {
                throw new IllegalArgumentException("Entity y " + y + " outside template height " + sizeY);
            }
            requireCoordinate(z, sizeZ, "z");
            entities.add(new EntityPlacement(x, y, z, Objects.requireNonNull(entityType, "entityType")));
            return this;
        }

        public StructureTemplate build() {
            for (ContainerPlacement container : containers) {
                if (!blocks.containsKey(cellKey(container.x(), container.y(), container.z()))) {
                    throw new IllegalStateException(
                            "Container at (" + container.x() + ", " + container.y() + ", " + container.z()
                                    + ") has no matching block placement");
                }
            }
            return new StructureTemplate(this);
        }

        private static int cellKey(int x, int y, int z) {
            return (y << 12) | (z << 6) | x;
        }

        private static void requireCoordinate(int value, int size, String name) {
            if (value < 0 || value >= size) {
                throw new IllegalArgumentException(
                        "Template " + name + " " + value + " outside [0, " + size + ")");
            }
        }
    }
}
