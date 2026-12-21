package dev.modvoxel.desktop.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StartupActivationTest {

    private static final class FakeWindowOps implements StartupActivation.WindowOps {
        final List<String> calls = new ArrayList<>();
        boolean focused;

        @Override
        public void show() {
            calls.add("show");
        }

        @Override
        public void focus() {
            calls.add("focus");
        }

        @Override
        public void requestAttention() {
            calls.add("attention");
        }

        @Override
        public boolean isFocused() {
            return focused;
        }
    }

    @Test
    void startupActivationIsOneShotAndRetriesOnlyWhenUnfocused() {
        FakeWindowOps initialOps = new FakeWindowOps();
        StartupActivation initial = new StartupActivation(initialOps);
        initial.activate();
        initial.activate();
        assertEquals(List.of("show", "focus"), initialOps.calls);

        FakeWindowOps unfocusedOps = new FakeWindowOps();
        StartupActivation unfocused = new StartupActivation(unfocusedOps);
        unfocused.activate();
        unfocused.confirmPresented();
        unfocused.confirmPresented();
        assertEquals(List.of("show", "focus", "show", "focus", "attention"), unfocusedOps.calls);

        FakeWindowOps focusedOps = new FakeWindowOps();
        focusedOps.focused = true;
        StartupActivation focused = new StartupActivation(focusedOps);
        focused.activate();
        focused.confirmPresented();
        focused.confirmPresented();
        assertEquals(List.of("show", "focus"), focusedOps.calls);

        FakeWindowOps confirmOnlyOps = new FakeWindowOps();
        StartupActivation confirmOnly = new StartupActivation(confirmOnlyOps);
        confirmOnly.confirmPresented();
        assertEquals(List.of("show", "show", "focus", "attention"), confirmOnlyOps.calls);
    }
}
