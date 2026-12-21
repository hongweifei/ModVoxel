package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * {@link World} 的确定性调度方块-刻队列。
 *
 * <p>发动机内部和世界螺纹限制。条目按刻排序，然后单调插入序列；当刻运行时安排的任务不会早于下一个刻运行。重复使用到期条目缓冲区以避免按刻分配。</p>
 */
final class WorldScheduledTicks {

    private record ScheduledBlockTick(long dueTick, long sequence, BlockPos position, Block expectedBlock) {
    }

    private final PriorityQueue<ScheduledBlockTick> queue = new PriorityQueue<>(
            Comparator.comparingLong(ScheduledBlockTick::dueTick)
                    .thenComparingLong(ScheduledBlockTick::sequence));
    private final ArrayList<ScheduledBlockTick> dueBuffer = new ArrayList<>();
    private long nextSequence;

    void schedule(World world, BlockPos position, Block expectedBlock, long delayTicks) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(expectedBlock, "expectedBlock");
        if (delayTicks < 0) {
            throw new IllegalArgumentException("Block tick delay must not be negative: " + delayTicks);
        }
        world.requireY(position.y());
        long dueTick = Math.addExact(world.currentTick(), delayTicks);
        queue.add(new ScheduledBlockTick(dueTick, nextSequence++, position, expectedBlock));
    }

    int pending() {
        return queue.size();
    }

    void processDue(World world, WorldEventDispatch dispatch) {
        long currentTick = world.currentTick();
        if (queue.isEmpty() || queue.peek().dueTick() > currentTick) {
            return;
        }
        ArrayList<ScheduledBlockTick> due = dueBuffer;
        due.clear();
        while (!queue.isEmpty() && queue.peek().dueTick() <= currentTick) {
            due.add(queue.poll());
        }
        for (int i = 0; i < due.size(); i++) {
            ScheduledBlockTick entry = due.get(i);
            BlockPos position = entry.position();
            if (!world.containsY(position.y())) {
                continue;
            }
            BlockState state = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
            if (state == null || state.block() != entry.expectedBlock()) {
                continue;
            }
            if (dispatch.hasScheduledTickListeners()) {
                world.events().post(new BlockScheduledTickEvent(world, position, state, currentTick));
            }
        }
    }
}
