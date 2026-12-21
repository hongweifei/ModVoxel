package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的物品堆栈值：一个物品，一个正计数和一个可选的伤害值。
 *
 * <p>{@link #EMPTY} 代表不存在物品。非空堆栈根据物品的最大堆栈大小和最大伤害进行验证。操作会返回新的堆栈，不会修改共享实例，这使得库存和制作逻辑易于推理。</p>
 */
public final class ItemStack {

    /** 规范的空堆栈。 */
    public static final ItemStack EMPTY = new ItemStack();

    private final Item item;
    private final int count;
    private final int damage;

    private ItemStack() {
        this.item = null;
        this.count = 0;
        this.damage = 0;
    }

    private ItemStack(Item item, int count, int damage) {
        this.item = item;
        this.count = count;
        this.damage = damage;
    }

    /** 创建一堆 {@code count} 未损坏的物品。 */
    public static ItemStack of(Item item, int count) {
        return of(item, count, 0);
    }

    /**
     * 创建一个具有明确伤害值的堆栈。
     *
     * @throws IllegalArgumentException 如果物品是 null，则计数在 {@code [1, maxStackSize]} 之外，
     * 或损坏超出 {@code [0, maxDamage]}
     */
    public static ItemStack of(Item item, int count, int damage) {
        Objects.requireNonNull(item, "item");
        if (count < 1 || count > item.maxStackSize()) {
            throw new IllegalArgumentException(
                    "Stack count " + count + " is outside [1, " + item.maxStackSize() + "] for item");
        }
        if (damage < 0 || damage > item.maxDamage()) {
            throw new IllegalArgumentException(
                    "Damage " + damage + " is outside [0, " + item.maxDamage() + "] for item");
        }
        return new ItemStack(item, count, damage);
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

    public int damage() {
        return damage;
    }

    public int maxStackSize() {
        return item == null ? 0 : item.maxStackSize();
    }

    public boolean isStackable() {
        return item != null && item.isStackable();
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
        return new ItemStack(item, newCount, damage);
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

    /** 返回具有不同伤害值的堆栈。 */
    public ItemStack withDamage(int newDamage) {
        if (item == null) {
            throw new IllegalStateException("EMPTY stack has no damage");
        }
        return of(item, count, newDamage);
    }

    /**
     * 当两个非空堆栈可以合并时返回 true：相同的物品实例、相同的伤害且堆栈大小大于 1。
     */
    public boolean canStackWith(ItemStack other) {
        Objects.requireNonNull(other, "other");
        return item != null && other.item != null
                && item == other.item && damage == other.damage && isStackable();
    }

    /** 当两个堆栈引用相同的物品实例和伤害值时，返回 true。 */
    public boolean matches(ItemStack other) {
        Objects.requireNonNull(other, "other");
        return item == other.item && damage == other.damage;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof ItemStack stack
                && item == stack.item
                && count == stack.count
                && damage == stack.damage;
    }

    @Override
    public int hashCode() {
        int result = System.identityHashCode(item);
        result = 31 * result + count;
        result = 31 * result + damage;
        return result;
    }

    @Override
    public String toString() {
        return item == null ? "ItemStack.EMPTY" : "ItemStack[count=" + count + ", damage=" + damage + "]";
    }
}
