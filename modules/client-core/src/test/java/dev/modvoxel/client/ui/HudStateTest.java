package dev.modvoxel.client.ui;

import dev.modvoxel.client.scene.HotbarSlot;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudStateTest {

    @Test
    void acceptsNullItemIconsForEmptySlotsAndPreservesSlotAlignment() {
        UiIcon first = new UiIcon(2, 2, new int[] {0xFFFFFFFF, 0, 0, 0xFFFFFFFF});
        UiIcon third = new UiIcon(2, 2, new int[] {0xFFFFFFFF, 0, 0, 0xFFFFFFFF});
        HudState state = new HudState(
                0,
                Arrays.asList(HotbarSlot.EMPTY, new HotbarSlot(0x112233, "modvoxel:test", 2), HotbarSlot.EMPTY),
                Arrays.asList(-1.0f, 0.5f, -1.0f),
                HotbarSlot.EMPTY,
                HudState.Bars.NONE,
                null,
                "",
                HudState.CrosshairStyle.DEFAULT,
                false,
                Arrays.asList(first, null, third),
                null,
                0.0f,
                0.0f);

        assertEquals(3, state.itemIcons().size());
        assertSame(first, state.iconAt(0));
        assertNull(state.iconAt(1));
        assertSame(third, state.iconAt(2));
        assertThrows(UnsupportedOperationException.class, () -> state.itemIcons().set(1, first));

        UiHost host = UiTestSupport.host(960, 540);
        UiCanvas canvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(canvas, host, host.textRenderer(), state, null, null);
        assertTrue(UiMesh.of(canvas).solid().vertexCount() > 0);

        HudState emptyIcons = new HudState(0, List.of(), List.of(), HotbarSlot.EMPTY,
                HudState.Bars.NONE, null, "", HudState.CrosshairStyle.DEFAULT, false,
                null, null, 0.0f, 0.0f);
        assertTrue(emptyIcons.itemIcons().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> emptyIcons.itemIcons().add(first));

        HudState replaced = state.withIcons(Arrays.asList(null, third), null);
        assertNull(replaced.iconAt(0));
        assertSame(third, replaced.iconAt(1));
        assertNull(replaced.iconAt(2));
    }
}
