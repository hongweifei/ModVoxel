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
 * <p>{@link #begin(World, Entity, ItemStack)} 显式验证物品和当前食物水平：非消耗品抛出 {@link IllegalArgumentException}，空堆栈抛出 {@link IllegalArgumentException}，当食物水平已满或死亡时消耗抛出
 * {@link IllegalStateException}。每 {@link ConsumableUse#tick(Container, int)} 前进 1 刻；配置完 {@code useDurationTicks} 后，服务会消耗槽位中的一个物品，恢复食物和饱和度，并返回 {@link ConsumeStatus#CONSUMED}。</p>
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
     * 启动消耗品使用会话。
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
        return new ConsumableUse(world, entity, stack, settings);
    }

    /** 一项正在进行的消耗品使用与实体相关。 */
    public static final class ConsumableUse {

        private final World world;
        private final Entity entity;
        private final Item expectedItem;
        private final int expectedDamage;
        private final int requiredTicks;
        private final int nutrition;
        private final float saturation;
        private int ticksUsed;
        private boolean finished;

        private ConsumableUse(World world, Entity entity, ItemStack stack, ItemSettings settings) {
            this.world = world;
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

        public int requiredTicks() {
            return requiredTicks;
        }

        public int ticksUsed() {
            return ticksUsed;
        }

        public int remainingTicks() {
            return Math.max(0, requiredTicks - ticksUsed);
        }

        /**
         * 使使用提前 1 刻。槽位必须仍然保持相同的物品和损坏，否则会话将被取消而不消耗任何东西。
         */
        public ConsumeStatus tick(Container container, int slot) {
            Objects.requireNonNull(container, "container");
            if (finished) {
                return ConsumeStatus.CANCELLED;
            }
            ItemStack current = container.getStack(slot);
            if (current.isEmpty()
                    || current.item() != expectedItem
                    || current.damage() != expectedDamage) {
                finished = true;
                return ConsumeStatus.CANCELLED;
            }
            if (!entity.isAlive()) {
                finished = true;
                return ConsumeStatus.CANCELLED;
            }
            ticksUsed++;
            if (ticksUsed < requiredTicks) {
                return ConsumeStatus.IN_PROGRESS;
            }
            if (entity.foodLevel() >= Entity.MAX_FOOD_LEVEL) {
                finished = true;
                return ConsumeStatus.FULL;
            }
            finished = true;
            container.setStack(slot, current.shrink(1));
            int newFood = Math.min(Entity.MAX_FOOD_LEVEL, entity.foodLevel() + nutrition);
            entity.setFoodLevel(newFood);
            float newSaturation = Math.min(newFood, entity.saturation() + saturation);
            entity.setSaturation(newSaturation);
            return ConsumeStatus.CONSUMED;
        }

        /** 取消会话，以便进一步刻报告 {@link ConsumeStatus#CANCELLED}。 */
        public void cancel() {
            finished = true;
        }
    }
}
