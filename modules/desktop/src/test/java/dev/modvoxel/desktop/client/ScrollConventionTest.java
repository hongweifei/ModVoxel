package dev.modvoxel.desktop.client;

import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.player.PlayerController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScrollConventionTest {

    @Test
    void glfwWheelConventionDrivesHotbarSelection() {
        InputState input = new InputState();
        input.onScroll(1.0);
        assertEquals(1.0, input.consumeScroll(), 1.0e-9);
        assertEquals(0.0, input.consumeScroll(), 1.0e-9);
        input.onScroll(-1.0);
        input.onScroll(-1.0);
        assertEquals(-2.0, input.consumeScroll(), 1.0e-9);

        assertEquals(8, PlayerController.cycleHotbarSlot(0, 1.0, 9),
                "scroll up (positive GLFW yOffset) must select the previous slot");
        assertEquals(1, PlayerController.cycleHotbarSlot(0, -1.0, 9),
                "scroll down (negative GLFW yOffset) must select the next slot");
        assertEquals(4, PlayerController.cycleHotbarSlot(5, 1.0, 9));
        assertEquals(6, PlayerController.cycleHotbarSlot(5, -1.0, 9));
        assertEquals(7, PlayerController.cycleHotbarSlot(2, 4.0, 9));
        assertEquals(6, PlayerController.cycleHotbarSlot(2, -4.0, 9));
        assertEquals(3, PlayerController.cycleHotbarSlot(3, 0.0, 9));
    }
}
