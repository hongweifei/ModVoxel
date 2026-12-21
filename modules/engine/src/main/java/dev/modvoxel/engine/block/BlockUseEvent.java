package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当物品或空手用于方块时，由 {@code BlockActions.useBlock} 触发。
 *
 * <p>事件是可取消的：调用 {@link #cancel()} 将交互标记为已处理，这使得 {@code BlockActions.useBlock} 返回 {@code true}。监听器可以通过 {@link #container()} 和 {@link #slot()} 变异容器槽位来实现插入、提取或交换。</p>
 */
public final class BlockUseEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState state;
    private final ItemStack held;
    private final Container container;
    private final int slot;

    public BlockUseEvent(
            World world,
            BlockPos position,
            BlockState state,
            ItemStack held,
            Container container,
            int slot) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.state = Objects.requireNonNull(state, "state");
        this.held = Objects.requireNonNull(held, "held");
        this.container = container;
        this.slot = slot;
    }

    public World world() {
        return world;
    }

    public BlockPos position() {
        return position;
    }

    public BlockState state() {
        return state;
    }

    /** 当未提供容器时，堆栈保存在交互的槽位或 {@link ItemStack#EMPTY} 中。 */
    public ItemStack held() {
        return held;
    }

    /** 容器保存交互堆栈，或 {@code null} 当没有提供时。 */
    public Container container() {
        return container;
    }

    /** {@link #container()} 中的 {@link #held()} 的槽位，或当未提供时为 {@code -1}。 */
    public int slot() {
        return slot;
    }
}
