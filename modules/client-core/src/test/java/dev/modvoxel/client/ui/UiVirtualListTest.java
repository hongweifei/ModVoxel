package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.widget.UiVirtualList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiVirtualListTest {

    @Test
    void virtualizesVisibleRowsAndRoutesPointerSelectionAndKeyboard() {
        List<Integer> drawn = new ArrayList<>();
        List<Integer> activated = new ArrayList<>();
        List<Integer> secondary = new ArrayList<>();
        UiVirtualList list = new UiVirtualList(100, 44.0f,
                (painter, index, rowRect, hovered, selected) -> {
                    drawn.add(index);
                    painter.fill(rowRect, selected ? 0x224466 : (hovered ? 0x334455 : 0x111111), 1.0f);
                });
        list.onItemActivated(activated::add).onItemSecondary(secondary::add);
        list.id("virtual.list");
        UiScrollView scroll = new UiScrollView(list);
        list.bindScroll(scroll);
        UiStack root = new UiStack();
        root.add(scroll);

        UiHost host = host(400, 300);
        host.pushImmediate(new TestScreen("virtual.screen", () -> root));
        draw(host, 400, 300);

        assertEquals(4400.0f, list.bounds().height(), 1.0e-4f);
        assertTrue(list.visibleRowCount() > 0 && list.visibleRowCount() < 20,
                "only viewport rows plus overscan should draw, got " + list.visibleRowCount());
        assertEquals(list.visibleRowCount(), drawn.size());

        // 单击第 0 行。
        click(host, list.bounds().x() + 12.0f, list.bounds().y() + 22.0f);
        assertEquals(List.of(0), activated);

        // 向下滚动：不再绘制视口上方的行。
        drawn.clear();
        scroll.scrollTo(44.0f * 20.0f);
        draw(host, 400, 300);
        assertEquals(20, list.indexAt(list.bounds().x() + 12.0f, 22.0f));
        assertTrue(list.firstVisibleIndex() >= 19, "first painted row should follow the scroll offset");
        assertTrue(list.visibleRowCount() < 20 && drawn.size() == list.visibleRowCount());
        assertTrue(!drawn.contains(0), "offscreen rows must not be painted");

        // 左键单击选择+激活第 20 行；键盘按下/Enter 前进至第 21 行。
        click(host, list.bounds().x() + 12.0f, 22.0f);
        assertEquals(List.of(0, 20), activated);
        host.key(UiKeyEvent.of(UiKey.DOWN));
        host.key(UiKeyEvent.of(UiKey.ENTER));
        assertEquals(List.of(0, 20, 21), activated);
        assertEquals(21, list.selectedIndex());

        // 通过视口的键盘导航会滚动绑定的滚动视图以保持选择可见。
        for (int step = 0; step < 10; step++) {
            host.key(UiKeyEvent.of(UiKey.DOWN));
        }
        draw(host, 400, 300);
        assertEquals(31, list.selectedIndex());
        assertTrue(scroll.scrollOffset() > 44.0f * 20.0f, "selection should reveal into the viewport");
        assertTrue(list.firstVisibleIndex() > 20);

        // 右键单击选择可见的按下行并调用辅助操作。
        float visibleX = list.bounds().x() + 12.0f;
        float visibleY = 22.0f;
        host.pointerPress(visibleX, visibleY, UiPointerEvent.Button.RIGHT, false, false, false);
        host.pointerRelease(visibleX, visibleY, UiPointerEvent.Button.RIGHT, false, false, false);
        assertEquals(1, secondary.size());
        assertEquals(list.indexAt(visibleX, visibleY), secondary.get(0));
        assertEquals(list.indexAt(visibleX, visibleY), list.selectedIndex());
    }
}
