package dev.modvoxel.desktop;

import dev.modvoxel.client.ui.UiKey;
import dev.modvoxel.desktop.input.UiInputMapping;
import dev.modvoxel.client.ui.UiKeyEvent;
import dev.modvoxel.client.ui.UiKeybindings;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiInputMappingTest {

    @Test
    void mapsKeysNamesRoundTripsDefaultsAndBuildsEvents() {
        mapsGlfwKeysToUiKeysAndCanonicalNames();
        roundTripsEveryDefaultKeybindingName();
        buildsKeyEventsWithModifiersAndRawNames();
    }

    private void mapsGlfwKeysToUiKeysAndCanonicalNames() {
        assertEquals(UiKey.TAB, UiInputMapping.toUiKey(GLFW.GLFW_KEY_TAB));
        assertEquals(UiKey.ESCAPE, UiInputMapping.toUiKey(GLFW.GLFW_KEY_ESCAPE));
        assertEquals(UiKey.ENTER, UiInputMapping.toUiKey(GLFW.GLFW_KEY_KP_ENTER));
        assertEquals(UiKey.SPACE, UiInputMapping.toUiKey(GLFW.GLFW_KEY_SPACE));
        assertEquals(UiKey.LEFT, UiInputMapping.toUiKey(GLFW.GLFW_KEY_LEFT));
        assertEquals(UiKey.PAGE_DOWN, UiInputMapping.toUiKey(GLFW.GLFW_KEY_PAGE_DOWN));
        assertEquals(UiKey.OTHER, UiInputMapping.toUiKey(GLFW.GLFW_KEY_F3));

        assertEquals("W", UiInputMapping.keyName(GLFW.GLFW_KEY_W));
        assertEquals("7", UiInputMapping.keyName(GLFW.GLFW_KEY_7));
        assertEquals("F3", UiInputMapping.keyName(GLFW.GLFW_KEY_F3));
        assertEquals("LEFT_SHIFT", UiInputMapping.keyName(GLFW.GLFW_KEY_LEFT_SHIFT));
        assertEquals("LEFT_CONTROL", UiInputMapping.keyName(GLFW.GLFW_KEY_LEFT_CONTROL));
        assertEquals("SLASH", UiInputMapping.keyName(GLFW.GLFW_KEY_SLASH));
        assertEquals("UP", UiInputMapping.keyName(GLFW.GLFW_KEY_UP));
        assertEquals("KP_4", UiInputMapping.keyName(GLFW.GLFW_KEY_KP_4));
    }

    private void roundTripsEveryDefaultKeybindingName() {
        for (UiKeybindings.Binding binding : UiKeybindings.BINDINGS) {
            int glfw = UiInputMapping.toGlfw(binding.defaultKey());
            assertTrue(glfw >= 0, "unmapped default key " + binding.defaultKey());
            assertEquals(binding.defaultKey(), UiInputMapping.keyName(glfw), "round trip " + binding.defaultKey());
        }
        assertEquals(GLFW.GLFW_KEY_ESCAPE, UiInputMapping.toGlfw("escape"));
        assertEquals(GLFW.GLFW_KEY_LEFT_SHIFT, UiInputMapping.toGlfw("shift"));
        assertEquals(-1, UiInputMapping.toGlfw(""));
        assertEquals(-1, UiInputMapping.toGlfw("not-a-key"));
        assertEquals("", UiInputMapping.keyName(-1));
    }

    private void buildsKeyEventsWithModifiersAndRawNames() {
        UiKeyEvent event = UiInputMapping.keyEvent(GLFW.GLFW_KEY_F3, true, false, true, false);
        assertEquals(UiKey.OTHER, event.key());
        assertEquals("F3", event.rawName());
        assertTrue(event.shift());
        assertFalse(event.ctrl());
        assertTrue(event.alt());
        assertFalse(event.repeat());
        assertFalse(event.printable());
        UiKeyEvent repeat = UiInputMapping.keyEvent(GLFW.GLFW_KEY_BACKSPACE, false, false, false, true);
        assertEquals(UiKey.BACKSPACE, repeat.key());
        assertEquals("BACKSPACE", repeat.rawName());
        assertTrue(repeat.repeat());
    }
}
