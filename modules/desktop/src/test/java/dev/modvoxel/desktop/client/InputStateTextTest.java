package dev.modvoxel.desktop.client;

import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.text.TextPreedit;
import dev.modvoxel.desktop.input.InputState;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputStateTextTest {

    @Test
    void inputStateSeparatesPressesRepeatsTextAndClicks() {
        InputState keys = new InputState();
        keys.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_PRESS);
        assertTrue(keys.consumeKeyPress(GLFW.GLFW_KEY_BACKSPACE));
        assertFalse(keys.consumeKeyRepeat(GLFW.GLFW_KEY_BACKSPACE));
        keys.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_REPEAT);
        keys.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_REPEAT);
        assertTrue(keys.consumeKeyRepeat(GLFW.GLFW_KEY_BACKSPACE));
        assertTrue(keys.consumeKeyRepeat(GLFW.GLFW_KEY_BACKSPACE));
        assertFalse(keys.consumeKeyRepeat(GLFW.GLFW_KEY_BACKSPACE));
        keys.clearKeyRepeats();
        keys.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_RELEASE);
        assertFalse(keys.isKeyDown(GLFW.GLFW_KEY_BACKSPACE));

        InputState text = new InputState();
        text.onPreedit(new TextPreedit("nihao", 5, new int[] {5}, 0));
        text.onChar(0x4F60);
        text.onChar(0x597D);
        text.onPreedit(TextPreedit.empty());
        text.onImeStatus(true);
        text.onChar(0x110000);
        List<TextInputEvent> events = text.drainTextEvents();
        assertEquals(5, events.size());
        TextInputEvent.Preedit preedit = assertInstanceOf(TextInputEvent.Preedit.class, events.get(0));
        assertEquals("nihao", preedit.preedit().text());
        assertEquals(0x4F60, assertInstanceOf(TextInputEvent.CommitCodePoint.class, events.get(1)).codePoint());
        assertEquals(0x597D, assertInstanceOf(TextInputEvent.CommitCodePoint.class, events.get(2)).codePoint());
        assertTrue(assertInstanceOf(TextInputEvent.Preedit.class, events.get(3)).preedit().text().isEmpty());
        assertTrue(assertInstanceOf(TextInputEvent.ImeStatus.class, events.get(4)).enabled());
        assertTrue(text.drainTextEvents().isEmpty());
        assertTrue(text.imeEnabled());

        InputState clicks = new InputState();
        clicks.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_PRESS);
        assertTrue(clicks.consumeRightPress());
        assertFalse(clicks.consumeRightPress());
        clicks.requeueRightPress();
        assertTrue(clicks.consumeRightPress());
        assertTrue(clicks.isRightDown());
    }
}
