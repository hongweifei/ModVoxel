package dev.modvoxel.api.content;

import dev.modvoxel.api.collision.BlockShapeProvider;
import dev.modvoxel.api.collision.VoxelShape;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 描述 {@link Block} 的一种变体的不可变属性值包。
 *
 * <p>每个方块都拥有有限的状态列表。状态知道其在该列表中的变体索引，并且仅与具有相同属性值的相同方块的状态进行比较。</p>
 */
public final class BlockState {

    private final Block block;
    private final Map<String, Object> values;
    private final int variantIndex;
    private final int hash;
    private volatile VoxelShape collisionShape;
    private volatile VoxelShape outlineShape;

    BlockState(Block block, Map<String, Object> values, int variantIndex) {
        this.block = Objects.requireNonNull(block, "block");
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        this.variantIndex = variantIndex;
        this.hash = 31 * System.identityHashCode(block) + this.values.hashCode();
    }

    public Block block() {
        return block;
    }

    /** 返回由此状态的方块声明的属性的值。 */
    @SuppressWarnings("unchecked")
    public <T> T get(BlockProperty<T> property) {
        Objects.requireNonNull(property, "property");
        BlockProperty<?> declared = block.propertyOrNull(property.name());
        if (declared == null) {
            throw new IllegalArgumentException("Block has no property '" + property.name() + "'");
        }
        if (!declared.valueType().equals(property.valueType())) {
            throw new IllegalArgumentException(
                    "Property '" + property.name() + "' has type " + property.valueType().getName()
                            + " on the block but " + declared.valueType().getName() + " on the query");
        }
        return (T) values.get(declared.name());
    }

    /**
     * 返回相同方块的状态，但替换了一个属性。
     *
     * @throws IllegalArgumentException 如果未声明该属性，则该值是不允许的，
     * 或者所得组合不表示有效的状态
     */
    public <T> BlockState with(BlockProperty<T> property, T value) {
        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(value, "value");
        if (!property.allows(value)) {
            throw new IllegalArgumentException(
                    "Value '" + value + "' is not allowed for block property '" + property.name() + "'");
        }
        return block.withProperty(this, property, value);
    }

    /** 该状态在 {@link Block#states()} 中的索引。 */
    public int variantIndex() {
        return variantIndex;
    }

    /** 声明顺序中的不可变属性值。 */
    public Map<String, Object> values() {
        return values;
    }

    /**
     * 缓存了方块-此状态的局部碰撞形状。通过 {@link BlockSettings.Builder#collisionShape(BlockShapeProvider)} 提供的自定义提供商获胜；否则，实心方块默认为完整立方体，非实心方块没有碰撞。
     */
    public VoxelShape collisionShape() {
        VoxelShape shape = collisionShape;
        if (shape == null) {
            BlockShapeProvider provider = block.settings().collisionShapeProvider().orElse(null);
            if (provider != null) {
                shape = provider.shape(this);
            } else {
                shape = block.settings().solid() ? VoxelShape.FULL_CUBE : VoxelShape.EMPTY;
            }
            if (shape == null) {
                shape = VoxelShape.EMPTY;
            }
            collisionShape = shape;
        }
        return shape;
    }

    /**
     * 缓存方块-局部轮廓/光线投射形状。如果存在显式轮廓提供程序，则使用显式轮廓提供程序，否则使用碰撞形状。
     */
    public VoxelShape outlineShape() {
        VoxelShape shape = outlineShape;
        if (shape == null) {
            BlockShapeProvider provider = block.settings().outlineShapeProvider().orElse(null);
            if (provider != null) {
                shape = provider.shape(this);
            }
            if (shape == null) {
                shape = collisionShape();
            }
            outlineShape = shape;
        }
        return shape;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BlockState state && block == state.block && values.equals(state.values);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "BlockState[" + values + ", variant=" + variantIndex + "]";
    }
}
