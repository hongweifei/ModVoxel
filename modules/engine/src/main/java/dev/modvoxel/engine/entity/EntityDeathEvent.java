package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 当伤害将实体的生命值降至零时触发。监听器可能会取消死亡，在这种情况下，实体会存活下来，生命值被限制在 {@code min(1.0, maxHealth)} 并保持在世界。监听器还可以与 {@link #addDrop(ItemStack)} 一起添加物品滴。
 */
public final class EntityDeathEvent extends Event {

    private final World world;
    private final Entity entity;
    private final DamageSource source;
    private final List<ItemStack> drops = new ArrayList<>();

    public EntityDeathEvent(World world, Entity entity, DamageSource source) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.source = Objects.requireNonNull(source, "source");
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    public DamageSource source() {
        return source;
    }

    /** 为这次死亡添加一个非空的掉落堆栈。 */
    public void addDrop(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Death drops must not be empty stacks");
        }
        drops.add(stack);
    }

    /** 添加的滴数不变快照。 */
    public List<ItemStack> drops() {
        return List.copyOf(drops);
    }
}
