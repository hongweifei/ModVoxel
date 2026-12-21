package dev.modvoxel.engine.tick;

import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * 确定性逻辑刻调度程序。
 *
 * <p>{@link #currentTick()} 是完成刻的数量。任务按到期时间刻排序，然后按提交顺序排序。{@link #schedule(long, Runnable)} 以零延迟为下一个 {@link #tick()} 调用安排任务。如果任务抛出，异常将传播，剩余的到期任务将保持排队并在下一个刻调用时运行。</p>
 *
 * <p>不是线程安全的；用于模拟线程。</p>
 */
public final class TickScheduler {

    private record ScheduledTask(long dueTick, long sequence, Runnable action) {
    }

    private static final Comparator<ScheduledTask> ORDER = Comparator
            .comparingLong(ScheduledTask::dueTick)
            .thenComparingLong(ScheduledTask::sequence);

    private final PriorityQueue<ScheduledTask> queue = new PriorityQueue<>(ORDER);
    private long currentTick;
    private long nextSequence;

    public long currentTick() {
        return currentTick;
    }

    public int pendingTasks() {
        return queue.size();
    }

    /** 将任务安排在 {@code delayTicks}刻之后；零表示下一个刻。 */
    public void schedule(long delayTicks, Runnable action) {
        if (delayTicks < 0) {
            throw new IllegalArgumentException("Tick delay must not be negative: " + delayTicks);
        }
        Objects.requireNonNull(action, "action");
        long dueTick = Math.addExact(currentTick, delayTicks);
        queue.add(new ScheduledTask(dueTick, nextSequence++, action));
    }

    /**
     * 为绝对刻数安排任务。刻不能是过去的；{@code currentTick()} 处的调度仍会在下一个刻调用中运行。
     */
    public void scheduleAt(long dueTick, Runnable action) {
        Objects.requireNonNull(action, "action");
        if (dueTick < currentTick) {
            throw new IllegalArgumentException(
                    "Cannot schedule task at tick " + dueTick + " because current tick is " + currentTick);
        }
        queue.add(new ScheduledTask(dueTick, nextSequence++, action));
    }

    /**
     * 将逻辑时钟提前 1 刻，并按顺序运行其到期时间刻等于或早于新时钟值的每个任务。
     *
     * @return 新当前刻
     */
    public long tick() {
        currentTick = Math.addExact(currentTick, 1L);
        while (!queue.isEmpty() && queue.peek().dueTick() <= currentTick) {
            ScheduledTask task = queue.poll();
            task.action().run();
        }
        return currentTick;
    }

    /** 删除所有待处理任务而不更改当前刻。 */
    public void clear() {
        queue.clear();
    }
}
