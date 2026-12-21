package dev.modvoxel.engine.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 由模组定义的实体控制器共享的有序目标调度程序。
 *
 * <p>进球按 {@link Goal#priority()}
 * 降序排列，按注册顺序打破平局。每个刻主动目标在 {@link Goal#shouldContinue(AiContext)} 成立时继续；{@code canStart} 返回 true 的更高优先级目标可能会中断它。如果活动目标完成或被删除，则可以启动的最高优先级目标将被激活。在刻上激活的目标在同一刻上接收 {@code tick}。</p>
 */
public final class GoalScheduler {

    private record Entry(Goal goal, long sequence) {
    }

    private final List<Entry> entries = new ArrayList<>();
    private long nextSequence;
    private Goal active;

    /**
     * 添加目标并保持列表按优先级降序排列，然后按注册顺序排列。
     *
     * @throws IllegalArgumentException 如果相同的目标实例已经注册
     */
    public GoalScheduler add(Goal goal) {
        Objects.requireNonNull(goal, "goal");
        for (Entry entry : entries) {
            if (entry.goal == goal) {
                throw new IllegalArgumentException("Goal instance is already registered");
            }
        }
        Entry added = new Entry(goal, nextSequence++);
        entries.add(added);
        entries.sort((left, right) -> {
            int byPriority = Integer.compare(right.goal.priority(), left.goal.priority());
            return byPriority != 0 ? byPriority : Long.compare(left.sequence, right.sequence);
        });
        return this;
    }

    /** 删除目标，如果目标处于活动状态，则首先停止它。 */
    public boolean remove(Goal goal, AiContext context) {
        Objects.requireNonNull(goal, "goal");
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index).goal == goal) {
                if (active == goal) {
                    active = null;
                    if (context != null) {
                        goal.stop(context);
                    }
                }
                entries.remove(index);
                return true;
            }
        }
        return false;
    }

    /** 按执行顺序注册目标。 */
    public List<Goal> goals() {
        List<Goal> result = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            result.add(entry.goal);
        }
        return Collections.unmodifiableList(result);
    }

    public Optional<Goal> activeGoal() {
        return Optional.ofNullable(active);
    }

    /** 当没有注册目标且没有活动目标时为 true。 */
    public boolean isEmpty() {
        return entries.isEmpty() && active == null;
    }

    /** 停止活动目标（如果有），而不删除任何目标。 */
    public void reset(AiContext context) {
        if (active != null) {
            Goal stopped = active;
            active = null;
            stopped.stop(context);
        }
    }

    public void clear(AiContext context) {
        reset(context);
        entries.clear();
    }

    /** 将调度程序提前 1 刻。 */
    public void tick(AiContext context) {
        Objects.requireNonNull(context, "context");
        if (context.entity().isDead()) {
            reset(context);
            return;
        }
        Goal candidate = null;
        if (active != null && !active.shouldContinue(context)) {
            Goal stopped = active;
            active = null;
            stopped.stop(context);
        }
        if (active != null) {
            int activePriority = active.priority();
            int size = entries.size();
            for (int index = 0; index < size; index++) {
                Entry entry = entries.get(index);
                if (entry.goal.priority() <= activePriority) {
                    break;
                }
                if (entry.goal != active && entry.goal.canStart(context)) {
                    candidate = entry.goal;
                    active.stop(context);
                    active = null;
                    break;
                }
            }
        }
        if (active == null) {
            Goal selected = candidate;
            if (selected == null) {
                int size = entries.size();
                for (int index = 0; index < size; index++) {
                    Goal goal = entries.get(index).goal;
                    if (goal.canStart(context)) {
                        selected = goal;
                        break;
                    }
                }
            }
            if (selected != null) {
                active = selected;
                active.start(context);
            }
        }
        if (active != null && context.entity().isAlive()) {
            active.tick(context);
        }
    }
}
