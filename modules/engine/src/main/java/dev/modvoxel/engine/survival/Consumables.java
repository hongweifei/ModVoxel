package dev.modvoxel.engine.survival;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 刻为主的食品及消耗品使用服务。
 *
 * <p>{@link #begin(World, Entity, ItemStack)} 显式验证物品和当前食物水平；服务端权威会话可以使用
 * {@link #begin(ItemStack)} 创建不绑定实体的使用，并在每刻通过
 * {@link ConsumableUse#tick(Container, int, boolean, int)} 传入存活与食物水平。每刻推进 1 刻，
 * 完成 {@code useDurationTicks} 后消耗槽位中的一个物品。</p>
 */
public final class Consumables {

    /** 一种消耗品使用结果刻。 */
    public enum ConsumeStatus {
        IN_PROGRESS,
        CONSUMED,
        CANCELLED,
        FULL
    }

    private Consumables() {
    }

    /**
     * 启动绑定实体的消耗品使用会话。
     *
     * @throws IllegalArgumentException 如果堆栈为空或者其物品不可消耗
     * @throws IllegalStateException 如果实体死了或者它的食物水平已经满了
     */
    public static ConsumableUse begin(World world, Entity entity, ItemStack stack) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Cannot consume an empty item stack");
        }
        ItemSettings settings = stack.item().settings();
        if (!settings.isConsumable()) {
            throw new IllegalArgumentException("Item is not consumable");
        }
        if (entity.isDead()) {
            throw new IllegalStateException("Cannot consume while the entity is dead");
        }
        if (entity.foodLevel() >= Entity.MAX_FOOD_LEVEL) {
            throw new IllegalStateException(
                    "Cannot consume food while food level is full (" + entity.foodLevel() + ")");
        }
        return new ConsumableUse(entity, stack, settings);
    }

    /**
     * 创建不绑定实体的消耗品使用会话；调用者负责在开始和每刻校验存活与食物水平。
     */
    public static ConsumableUse begin(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Cannot consume an empty item stack");
        }
        ItemSettings settings = stack.item().settings();
        if (!settings.isConsumable()) {
            throw new IllegalArgumentException("Item is not consumable");
        }
        return new ConsumableUse(null, stack, settings);
    }

    /** 一项正在进行的消耗品使用与实体相关。 */
    public static final class ConsumableUse {

        private final Entity entity;
        private final Item expectedItem;
        private final int expectedDamage;
        private final int requiredTicks;
        private final int nutrition;
        private final float saturation;
        private int ticksUsed;
        private boolean finished;

        private ConsumableUse(Entity entity, ItemStack stack, ItemSettings settings) {
            this.entity = entity;
            this.expectedItem = stack.item();
            this.expectedDamage = stack.damage();
            this.requiredTicks = settings.useDurationTicks();
            this.nutrition = settings.nutrition();
            this.saturation = settings.saturation();
        }

        public Entity entity() {
            return entity;
        }

        public Item expectedItem() {
            return expectedItem;
        }

        public int expectedDamage() {
            return expectedDamage;
        }

        public int requiredTicks() {
            return requiredTicks;
        }

        public int nutrition() {
            return nutrition;
        }

        public float saturation() {
            return saturation;
        }

        public int ticksUsed() {
            return ticksUsed;
        }

        public int remainingTicks() {
            return Math.max(0, requiredTicks - ticksUsed);
        }

        /** 归一化进度 {@code [0, 1]}。 */
        public float progress() {
            if (requiredTicks <= 0) {
                return 1.0f;
            }
            return Math.max(0.0f, Math.min(1.0f, ticksUsed / (float) requiredTicks));
        }

        public boolean finished() {
            return finished;
        }

        /**
         * 使实体绑定的使用提前 1 刻。槽位必须仍然保持相同的物品和损坏，否则会话将被取消而不消耗任何东西。
         */
        public ConsumeStatus tick(Container container, int slot) {
            if (entity == null) {
                throw new IllegalStateException(
                        "Entity-free consumable use requires tick(container, slot, alive, foodLevel)");
            }
            return tickInternal(container, slot, entity.isAlive(), entity.foodLevel(), entity);
        }

        /**
         * 使服务端权威使用提前 1 刻；{@code alive} 与 {@code foodLevel} 由调用者提供，完成后不直接修改实体。
         */
        public ConsumeStatus tick(Container container, int slot, boolean alive, int foodLevel) {
            return tickInternal(container, slot, alive, foodLevel, null);
        }

        private ConsumeStatus tickInternal(
                Container container,
                int slot,
                boolean alive,
                int foodLevel,
                Entity target) {
            Objects.requireNonNull(container, "container");
            if (finished) {
                return ConsumeStatus.CANCELLED;
            }
            ItemStack current;
            try {
                current = container.getStack(slot);
            } catch (IndexOutOfBoundsException invalid) {
                finished = true;
                return ConsumeStatus.CANCELLED;
            }
            if (current.isEmpty()
                    || current.item() != expectedItem
                    || current.damage() != expectedDamage) {
                finished = true;
                return ConsumeStatus.CANCELLED;
            }
            if (!alive) {
                finished = true;
                return ConsumeStatus.CANCELLED;
            }
            if (foodLevel >= Entity.MAX_FOOD_LEVEL) {
                finished = true;
                return ConsumeStatus.FULL;
            }
            if (ticksUsed >= requiredTicks) {
                finished = true;
                return ConsumeStatus.FULL;
            }
            ticksUsed++;
            if (ticksUsed < requiredTicks) {
                return ConsumeStatus.IN_PROGRESS;
            }
            finished = true;
            container.setStack(slot, current.shrink(1));
            if (target != null) {
                int newFood = Math.min(Entity.MAX_FOOD_LEVEL, target.foodLevel() + nutrition);
                target.setFoodLevel(newFood);
                float newSaturation = Math.min(newFood, target.saturation() + saturation);
                target.setSaturation(newSaturation);
            }
            return ConsumeStatus.CONSUMED;
        }

        /** 取消会话，以便进一步刻报告 {@link ConsumeStatus#CANCELLED}。 */
        public void cancel() {
            finished = true;
        }
    }
}
