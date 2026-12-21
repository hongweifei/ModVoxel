package dev.modvoxel.desktop.client;

import dev.modvoxel.desktop.input.ImeFocusController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImeFocusControllerTest {

    @Test
    void imeOwnershipFollowsTextFieldFocusAndWindowFocus() {
        ImeFocusController idle = new ImeFocusController();
        assertFalse(idle.active(), "IME must start disabled");
        assertFalse(idle.sync(false), "gameplay request is already idle");
        assertFalse(idle.active());
        assertFalse(idle.requested());

        ImeFocusController focused = new ImeFocusController();
        assertTrue(focused.sync(true), "text field focus enables IME");
        assertTrue(focused.active());
        assertTrue(focused.requested());
        assertFalse(focused.sync(true), "repeated frame sync stays idempotent");
        assertTrue(focused.active());
        assertTrue(focused.onWindowFocus(false), "focus loss disables IME");
        assertFalse(focused.active());
        assertTrue(focused.requested(), "text-field request survives temporary focus loss");
        assertFalse(focused.sync(true), "sync while blurred must not re-enable IME");
        assertFalse(focused.active());
        assertTrue(focused.onWindowFocus(true), "focus regain restores requested IME");
        assertTrue(focused.active());

        ImeFocusController closedWhileBlurred = new ImeFocusController();
        closedWhileBlurred.sync(true);
        closedWhileBlurred.onWindowFocus(false);
        assertFalse(closedWhileBlurred.sync(false), "already inactive while blurred");
        assertFalse(closedWhileBlurred.requested());
        assertFalse(closedWhileBlurred.onWindowFocus(true), "closed editor stays disabled on focus regain");
        assertFalse(closedWhileBlurred.active());

        ImeFocusController enforcement = new ImeFocusController();
        assertFalse(enforcement.shouldDisableIme(false), "already off needs no action");
        assertTrue(enforcement.shouldDisableIme(true), "platform-activated IME outside a text field is disabled");
        enforcement.sync(true);
        assertFalse(enforcement.shouldDisableIme(true), "active text field owns IME");
        enforcement.onWindowFocus(false);
        assertTrue(enforcement.shouldDisableIme(true), "blurred text field no longer owns IME");

        ImeFocusController gameplayFocus = new ImeFocusController();
        gameplayFocus.onWindowFocus(false);
        assertFalse(gameplayFocus.onWindowFocus(true));
        assertFalse(gameplayFocus.active());
        assertFalse(gameplayFocus.onWindowFocus(true), "focus notifications are idempotent");
    }
}
