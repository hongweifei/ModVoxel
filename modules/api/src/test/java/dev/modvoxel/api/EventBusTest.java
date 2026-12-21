package dev.modvoxel.api;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.event.Subscription;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventBusTest {

    private static final class PlainEvent extends Event {
        PlainEvent() {
            super(false);
        }
    }

    private static final class CancelableEvent extends Event {
        CancelableEvent() {
            super(true);
        }
    }

    private static final class OtherEvent extends Event {
        OtherEvent() {
            super(false);
        }
    }

    @Test
    void dispatchesByPriorityExactTypeAndSubscriptionLifecycle() {
        dispatchesByPriorityThenSubscriptionOrder();
        dispatchIsExactType();
        unsubscribeRemovesListenerAndIsIdempotent();
    }

    @Test
    void cancellationAndListenerFailuresStopDispatch() {
        cancellationStopsLaterListeners();
        preCanceledEventInvokesNobody();
        nonCancelableEventRejectsCancel();
        listenerExceptionPropagatesAndAbortsRemainingDispatch();
    }

    private void dispatchesByPriorityThenSubscriptionOrder() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        bus.subscribe(PlainEvent.class, EventPriority.LOW, event -> calls.add("low"));
        bus.subscribe(PlainEvent.class, EventPriority.HIGHEST, event -> calls.add("highest-1"));
        bus.subscribe(PlainEvent.class, EventPriority.NORMAL, event -> calls.add("normal"));
        bus.subscribe(PlainEvent.class, EventPriority.HIGH, event -> calls.add("high"));
        bus.subscribe(PlainEvent.class, EventPriority.HIGHEST, event -> calls.add("highest-2"));
        bus.subscribe(PlainEvent.class, EventPriority.LOWEST, event -> calls.add("lowest"));

        PlainEvent posted = new PlainEvent();
        PlainEvent returned = bus.post(posted);

        assertEquals(posted, returned);
        assertEquals(
                List.of("highest-1", "highest-2", "high", "normal", "low", "lowest"),
                calls);
    }

    private void cancellationStopsLaterListeners() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        bus.subscribe(CancelableEvent.class, EventPriority.HIGH, event -> {
            calls.add("cancelling");
            event.cancel();
        });
        bus.subscribe(CancelableEvent.class, EventPriority.LOW, event -> calls.add("should-not-run"));

        CancelableEvent event = bus.post(new CancelableEvent());

        assertTrue(event.isCanceled());
        assertTrue(event.isCancelable());
        assertEquals(List.of("cancelling"), calls);
    }

    private void preCanceledEventInvokesNobody() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        bus.subscribe(CancelableEvent.class, event -> calls.add("listener"));
        CancelableEvent event = new CancelableEvent();
        event.cancel();

        bus.post(event);

        assertTrue(calls.isEmpty());
    }

    private void nonCancelableEventRejectsCancel() {
        PlainEvent event = new PlainEvent();
        assertFalse(event.isCancelable());
        assertThrows(IllegalStateException.class, event::cancel);
        assertFalse(event.isCanceled());
    }

    private void unsubscribeRemovesListenerAndIsIdempotent() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        Subscription subscription = bus.subscribe(PlainEvent.class, event -> calls.add("first"));
        Subscription other = bus.subscribe(PlainEvent.class, event -> calls.add("second"));
        assertTrue(bus.hasListeners(PlainEvent.class));

        bus.post(new PlainEvent());
        subscription.unsubscribe();
        subscription.unsubscribe();
        bus.post(new PlainEvent());

        assertEquals(List.of("first", "second", "second"), calls);
        other.close();
        assertFalse(bus.hasListeners(PlainEvent.class));
        other.unsubscribe();
    }

    private void dispatchIsExactType() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        bus.subscribe(PlainEvent.class, event -> calls.add("plain"));
        bus.subscribe(OtherEvent.class, event -> calls.add("other"));

        bus.post(new CancelableEvent());
        bus.post(new OtherEvent());

        assertEquals(List.of("other"), calls);
    }

    private void listenerExceptionPropagatesAndAbortsRemainingDispatch() {
        EventBus bus = new SimpleEventBus();
        List<String> calls = new ArrayList<>();
        bus.subscribe(PlainEvent.class, EventPriority.HIGH, event -> {
            calls.add("throwing");
            throw new IllegalStateException("listener boom");
        });
        bus.subscribe(PlainEvent.class, EventPriority.LOW, event -> calls.add("later"));

        IllegalStateException failure = assertThrows(
                IllegalStateException.class, () -> bus.post(new PlainEvent()));
        assertEquals("listener boom", failure.getMessage());
        assertEquals(List.of("throwing"), calls);
    }
}
