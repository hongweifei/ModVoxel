package dev.modvoxel.api.content;

import java.util.Objects;
import java.util.Optional;

/**
 * 不可变的物品堆栈值：一个物品、一个正计数和规范化的数据组件映射。
 *
 * <p>{@link #EMPTY} 代表不存在物品且始终没有组件。非空堆栈根据物品的最大堆栈大小验证计数，
 * 伤害（{@link DataComponents#DAMAGE}）参与组件映射并通过物品的最大伤害验证。
 * 组件参与相等性、哈希和堆叠合并判断，因此不同附魔、药水、容器或自定义数据的堆栈不会合并。</p>
 */
public final class ItemStack {

    /** 规范的空堆栈。 */
    public static final ItemStack EMPTY = new ItemStack();

    private final Item item;
    private final int count;
    private final DataComponentMap components;

    private ItemStack() {
        this.item = null;
        this.count = 0;
        this.components = DataComponentMap.empty();
    }

    private ItemStack(Item item, int count, DataComponentMap components) {
        this.item = item;
        this.count = count;
        this.components = components;
    }

    /** 创建一堆 {@code count} 未损坏且无额外组件的物品。 */
    public static ItemStack of(Item item, int count) {
        return of(item, count, 0);
    }

    /**
     * 创建一个具有明确伤害值的堆栈；伤害 0 规范化为无伤害组件。
     *
     * @throws IllegalArgumentException 如果物品是 null，计数在 {@code [1, maxStackSize]} 之外，
     * 或伤害超出 {@code [0, maxDamage]}
     */
    public static ItemStack of(Item item, int count, int damage) {
        Objects.requireNonNull(item, "item");
        validateDamage(item, damage);
        DataComponentMap components = damage == 0
                ? DataComponentMap.empty()
                : DataComponentMap.builder().put(DataComponents.DAMAGE, damage).build();
        return create(item, count, components);
    }

    /** 创建一个携带规范数据组件映射的堆栈。 */
    public static ItemStack of(Item item, int count, DataComponentMap components) {
        Objects.requireNonNull(item, "item");
        return create(item, count, Objects.requireNonNull(components, "components"));
    }

    /** 创建一个同时带伤害与额外组件（不得重复声明伤害）的堆栈。 */
    public static ItemStack of(Item item, int count, int damage, DataComponentMap components) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(components, "components");
        validateDamage(item, damage);
        if (components.contains(DataComponents.DAMAGE)) {
            throw new IllegalArgumentException("Components must not contain DAMAGE when damage argument is used");
        }
        DataComponentMap merged = damage == 0
                ? components
                : components.with(DataComponents.DAMAGE, damage);
        return create(item, count, merged);
    }

    private static void validateDamage(Item item, int damage) {
        if (damage < 0 || damage > item.maxDamage()) {
            throw new IllegalArgumentException(
                    "Damage " + damage + " is outside [0, " + item.maxDamage() + "] for item");
        }
    }

    private static ItemStack create(Item item, int count, DataComponentMap components) {
        if (count < 1 || count > item.maxStackSize()) {
            throw new IllegalArgumentException(
                    "Stack count " + count + " is outside [1, " + item.maxStackSize() + "] for item");
        }
        DataComponentMap checked = components;
        Optional<Integer> damage = checked.get(DataComponents.DAMAGE);
        if (damage.isPresent()) {
            if (item.maxDamage() <= 0) {
                throw new IllegalArgumentException(
                        "Item with maxDamage 0 cannot carry DAMAGE component");
            }
            if (damage.get() > item.maxDamage()) {
                throw new IllegalArgumentException(
                        "Damage " + damage.get() + " exceeds item maxDamage " + item.maxDamage());
            }
        }
        return new ItemStack(item, count, checked);
    }

    public boolean isEmpty() {
        return item == null;
    }

    /** 返回物品，{@link #EMPTY} 失败。 */
    public Item item() {
        if (item == null) {
            throw new IllegalStateException("EMPTY stack has no item");
        }
        return item;
    }

    public int count() {
        return count;
    }

    /** 当前耐久损伤；没有伤害组件时为 0。 */
    public int damage() {
        return item == null ? 0 : components.get(DataComponents.DAMAGE).orElse(0);
    }

    public int maxStackSize() {
        return item == null ? 0 : item.maxStackSize();
    }

    public boolean isStackable() {
        return item != null && item.isStackable();
    }

    /** 返回该堆栈的不可变规范化组件映射。 */
    public DataComponentMap components() {
        return components;
    }

    public boolean hasComponent(DataComponentType<?> type) {
        return components.contains(type);
    }

    public <T> Optional<T> component(DataComponentType<T> type) {
        return components.get(type);
    }

    public <T> Optional<T> getComponent(DataComponentType<T> type) {
        return components.get(type);
    }

    /** 返回替换或新增单个组件后的堆栈。 */
    public <T> ItemStack withComponent(DataComponentType<T> type, T value) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        if (item == null) {
            throw new IllegalStateException("EMPTY stack cannot carry components");
        }
        return create(item, count, components.with(type, value));
    }

    /** 返回移除单个组件后的堆栈。 */
    public ItemStack withoutComponent(DataComponentType<?> type) {
        Objects.requireNonNull(type, "type");
        if (item == null) {
            return EMPTY;
        }
        DataComponentMap updated = components.without(type);
        return updated == components ? this : create(item, count, updated);
    }

    /** 返回使用给定组件映射替换全部组件后的堆栈。 */
    public ItemStack withComponents(DataComponentMap replacement) {
        Objects.requireNonNull(replacement, "replacement");
        if (item == null) {
            if (replacement.isEmpty()) {
                return EMPTY;
            }
            throw new IllegalStateException("EMPTY stack cannot carry components");
        }
        return create(item, count, replacement);
    }

    /** 应用组件补丁（先移除后设置）后的堆栈。 */
    public ItemStack withComponents(DataComponentPatch patch) {
        Objects.requireNonNull(patch, "patch");
        if (patch.isEmpty()) {
            return this;
        }
        if (item == null) {
            throw new IllegalStateException("EMPTY stack cannot carry components");
        }
        return create(item, count, patch.applyTo(components));
    }

    /** 返回表示当前完整组件映射的补丁。 */
    public DataComponentPatch componentPatch() {
        return DataComponentPatch.of(components);
    }

    /**
     * 返回具有请求计数的堆栈；零收益率 {@link #EMPTY}。
     *
     * @throws IllegalArgumentException 如果计数为负数或超过最大堆栈大小
     */
    public ItemStack withCount(int newCount) {
        if (newCount < 0) {
            throw new IllegalArgumentException("Stack count must not be negative: " + newCount);
        }
        if (newCount == 0) {
            return EMPTY;
        }
        if (item == null) {
            throw new IllegalArgumentException("Cannot give a positive count to EMPTY");
        }
        if (newCount > item.maxStackSize()) {
            throw new IllegalArgumentException(
                    "Stack count " + newCount + " exceeds maximum " + item.maxStackSize());
        }
        return new ItemStack(item, newCount, components);
    }

    /** 增加计数；空堆栈必须保持为空。 */
    public ItemStack grow(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Growth amount must not be negative");
        }
        if (item == null) {
            if (amount == 0) {
                return EMPTY;
            }
            throw new IllegalArgumentException("Cannot grow EMPTY");
        }
        return withCount(Math.addExact(count, amount));
    }

    /** 减少计数；删除所有物品会产生 {@link #EMPTY}。 */
    public ItemStack shrink(int amount) {
        if (amount < 0 || amount > count) {
            throw new IllegalArgumentException(
                    "Cannot shrink stack of " + count + " by " + amount);
        }
        return amount == count ? EMPTY : withCount(count - amount);
    }

    /** 返回具有不同伤害值的堆栈；伤害 0 移除伤害组件并保留其他组件。 */
    public ItemStack withDamage(int newDamage) {
        if (item == null) {
            throw new IllegalStateException("EMPTY stack has no damage");
        }
        validateDamage(item, newDamage);
        if (newDamage == 0) {
            return withoutComponent(DataComponents.DAMAGE);
        }
        return withComponent(DataComponents.DAMAGE, newDamage);
    }

    /**
     * 当两个非空堆栈可以合并时返回 true：相同的物品实例、相等的完整组件映射且堆栈大小大于 1。
     */
    public boolean canStackWith(ItemStack other) {
        Objects.requireNonNull(other, "other");
        return item != null && other.item != null
                && item == other.item && components.equals(other.components) && isStackable();
    }

    /** 当两个堆栈引用相同的物品实例和相同的完整组件映射时返回 true。 */
    public boolean matches(ItemStack other) {
        Objects.requireNonNull(other, "other");
        return item == other.item && components.equals(other.components);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof ItemStack stack
                && item == stack.item
                && count == stack.count
                && components.equals(stack.components);
    }

    @Override
    public int hashCode() {
        int result = System.identityHashCode(item);
        result = 31 * result + count;
        result = 31 * result + components.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return item == null
                ? "ItemStack.EMPTY"
                : "ItemStack[count=" + count + ", components=" + components + "]";
    }
}
