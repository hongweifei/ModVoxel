package dev.modvoxel.engine;

import dev.modvoxel.engine.tick.FixedTimestepLoop;
import dev.modvoxel.engine.tick.TickScheduler;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickTest {

    @Test
    void schedulerOrderingFailureIsolationAndFixedStepBacklogStayDeterministic() {
        schedulerRunsTasksByDueTickThenSubmissionOrder();
        schedulerValidatesAndKeepsTasksAfterListenerFailure();
        fixedTimestepAccumulatesRunsAndCapsBacklog();
    }

    void schedulerRunsTasksByDueTickThenSubmissionOrder() {
        TickScheduler scheduler = new TickScheduler();
        List<String> calls = new ArrayList<>();
        scheduler.schedule(2, () -> calls.add("A"));
        scheduler.schedule(0, () -> calls.add("B"));
        scheduler.schedule(1, () -> calls.add("C"));
        scheduler.scheduleAt(3, () -> calls.add("D"));

        assertEquals(1L, scheduler.tick());
        assertEquals(List.of("B", "C"), calls);
        assertEquals(2, scheduler.pendingTasks());

        assertEquals(2L, scheduler.tick());
        assertEquals(List.of("B", "C", "A"), calls);
        assertEquals(1, scheduler.pendingTasks());

        assertEquals(3L, scheduler.tick());
        assertEquals(List.of("B", "C", "A", "D"), calls);
        assertEquals(0, scheduler.pendingTasks());
        assertEquals(3L, scheduler.currentTick());
    }

    void schedulerValidatesAndKeepsTasksAfterListenerFailure() {
        TickScheduler scheduler = new TickScheduler();
        assertThrows(IllegalArgumentException.class, () -> scheduler.schedule(-1, () -> { }));
        assertThrows(NullPointerException.class, () -> scheduler.schedule(0, null));
        scheduler.tick();
        assertThrows(IllegalArgumentException.class, () -> scheduler.scheduleAt(0, () -> { }));

        AtomicBoolean laterRan = new AtomicBoolean();
        scheduler.schedule(0, () -> {
            throw new IllegalStateException("task boom");
        });
        scheduler.schedule(0, () -> laterRan.set(true));

        IllegalStateException failure = assertThrows(IllegalStateException.class, scheduler::tick);
        assertEquals("task boom", failure.getMessage());
        assertEquals(1, scheduler.pendingTasks());
        assertEquals(false, laterRan.get());

        scheduler.tick();
        assertTrue(laterRan.get());
        assertEquals(0, scheduler.pendingTasks());
    }

    void fixedTimestepAccumulatesRunsAndCapsBacklog() {
        FixedTimestepLoop loop = new FixedTimestepLoop(50_000_000L, 3);
        List<Long> ticks = new ArrayList<>();

        assertEquals(0, loop.advance(25_000_000L, ticks::add));
        assertEquals(0.5, loop.interpolationAlpha(), 1.0e-12);
        assertTrue(ticks.isEmpty());

        assertEquals(1, loop.advance(30_000_000L, ticks::add));
        assertEquals(List.of(1L), ticks);
        assertEquals(1L, loop.tickCount());
        assertEquals(0.1, loop.interpolationAlpha(), 1.0e-12);

        assertEquals(3, loop.advance(240_000_000L, ticks::add));
        assertEquals(List.of(1L, 2L, 3L, 4L), ticks);
        assertEquals(4L, loop.tickCount());
        assertEquals(1L, loop.droppedTicks());
        assertEquals(0.9, loop.interpolationAlpha(), 1.0e-12);
        assertEquals(0, loop.advance(0L, ticks::add));

        assertThrows(IllegalArgumentException.class, () -> loop.advance(-1L, ticks::add));
        assertThrows(IllegalArgumentException.class, () -> new FixedTimestepLoop(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new FixedTimestepLoop(1, 0));
    }
}
