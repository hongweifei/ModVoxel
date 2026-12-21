package dev.modvoxel.client.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiDropdownTest {

    @Test
    void clickOpensVisiblePopupAndSelectsOptionAcrossThemesAndScales() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                int width = Math.round(960.0f * scale);
                int height = Math.round(540.0f * scale);
                UiHost host = new UiHost(theme, UiViewport.of(width, height, scale), UiStrings.simplifiedChinese());
                host.setReducedMotion(true);
                host.setTextRenderer(renderer());
                List<Integer> chosen = new ArrayList<>();
                UiDropdown dropdown = new UiDropdown("画质", List.of("自动", "低", "中", "高"), 0, chosen::add);
                dropdown.id("quality").width(260.0f);
                UiColumn root = new UiColumn(12.0f).padding(24.0f);
                root.add(dropdown);
                host.pushImmediate(new TestScreen("dropdown.screen", () -> root));

                int closedVertices = draw(host, width, height).solid().vertexCount();
                clickNode(host, "quality");
                assertTrue(dropdown.isOpen(), "click opens dropdown at " + theme.id() + "@" + scale);
                UiMesh open = draw(host, width, height);
                assertTrue(open.solid().vertexCount() > closedVertices,
                        "open option panel must be painted at " + theme.id() + "@" + scale);

                UiHost.AccessibilityNode popup = node(host, "quality.popup");
                assertEquals("listbox", popup.role());
                UiRect popupBounds = popup.bounds();
                assertTrue(popupBounds.height() >= 4.0f * 44.0f,
                        "all four options fit in the popup at " + theme.id() + "@" + scale);
                for (int index = 0; index < 4; index++) {
                    UiHost.AccessibilityNode option = node(host, "quality.option." + index);
                    assertEquals("option", option.role());
                    assertEquals(List.of("自动", "低", "中", "高").get(index), option.label());
                    assertTrue(option.bounds().y() >= popupBounds.y() - 0.01f);
                    assertTrue(option.bounds().y1() <= popupBounds.y1() + 0.01f);
                }

                clickNode(host, "quality.option.2");
                assertFalse(dropdown.isOpen());
                assertEquals(2, dropdown.selectedIndex());
                assertEquals(List.of(2), chosen);
                int reopenedVertices = draw(host, width, height).solid().vertexCount();
                assertTrue(reopenedVertices < open.solid().vertexCount());
                assertTrue(host.accessibilityTree().stream().noneMatch(node -> node.id().equals("quality.popup")));
            }
        }
    }

    @Test
    void popupEscapesScrollClipAndClosesOnOutsideClickOrEscape() {
        UiHost host = host(960, 540);
        List<Integer> chosen = new ArrayList<>();
        int[] outsideClicks = {0};
        UiDropdown dropdown = new UiDropdown("主题", List.of("深色", "浅色", "高对比"), 0, chosen::add);
        dropdown.id("drop").width(220.0f);
        UiButton outside = UiButton.secondary("外部按钮", () -> outsideClicks[0]++);
        outside.id("outside");

        UiColumn content = new UiColumn(8.0f);
        content.add(UiSpacer.vertical(72.0f));
        content.add(dropdown);
        content.add(UiSpacer.vertical(360.0f));
        UiScrollView scroll = new UiScrollView(content);
        scroll.id("scroll").width(380.0f).height(120.0f).grow(0.0f);
        UiColumn root = new UiColumn(10.0f).padding(20.0f);
        root.add(scroll);
        root.add(outside);
        host.pushImmediate(new TestScreen("scroll.dropdown", () -> root));
        draw(host);

        clickNode(host, "drop");
        draw(host);
        UiRect scrollBounds = scroll.bounds();
        UiRect popupBounds = dropdown.popupBounds();
        assertTrue(popupBounds.y1() > scrollBounds.y1() + 20.0f,
                "popup list must extend beyond the scroll viewport");
        UiHost.AccessibilityNode option = node(host, "drop.option.2");
        assertTrue(option.bounds().centerY() > scrollBounds.y1(),
                "clicked option must lie outside the scroll viewport");
        clickNode(host, "drop.option.2");
        assertFalse(dropdown.isOpen());
        assertEquals(2, dropdown.selectedIndex());
        assertEquals(List.of(2), chosen);

        clickNode(host, "drop");
        key(host, UiKey.ESCAPE, false);
        assertFalse(dropdown.isOpen());
        assertEquals(1, chosen.size());

        clickNode(host, "drop");
        clickNode(host, "outside");
        assertFalse(dropdown.isOpen(), "outside press closes the popup");
        assertEquals(1, outsideClicks[0]);
        assertEquals(1, chosen.size());
    }

    @Test
    void keyboardNavigationScrollsLongListAndConfirmsSelection() {
        UiHost host = host(960, 540);
        List<Integer> chosen = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            labels.add("选项 " + index);
        }
        UiDropdown dropdown = new UiDropdown("长列表", List.copyOf(labels), 0, chosen::add);
        dropdown.id("long").width(260.0f);
        UiColumn root = new UiColumn(10.0f).padding(24.0f);
        root.add(dropdown);
        root.add(UiSpacer.flexible());
        host.pushImmediate(new TestScreen("long.dropdown", () -> root));
        draw(host);

        clickNode(host, "long");
        draw(host);
        UiRect popupBounds = dropdown.popupBounds();
        assertTrue(popupBounds.height() < 20.0f * 44.0f, "long option list must be height-constrained");
        assertTrue(popupBounds.y() >= 0.0f && popupBounds.y1() <= host.viewport().virtualHeight());

        UiRect firstBefore = node(host, "long.option.0").bounds();
        host.pointerWheel(firstBefore.centerX(), firstBefore.centerY(), -2.0f, false, false, false);
        draw(host);
        UiRect firstAfter = node(host, "long.option.0").bounds();
        assertTrue(firstAfter.y() < firstBefore.y() - 1.0f, "wheel scrolls the option list");

        key(host, UiKey.END, false);
        draw(host);
        assertEquals(19, dropdown.highlightedIndex());
        UiRect last = node(host, "long.option.19").bounds();
        assertTrue(last.y() >= popupBounds.y() - 0.01f);
        assertTrue(last.y1() <= popupBounds.y1() + 0.01f);

        key(host, UiKey.UP, false);
        draw(host);
        assertEquals(18, dropdown.highlightedIndex());
        assertTrue(dropdown.isOpen());
        assertEquals(0, dropdown.selectedIndex());
        assertTrue(chosen.isEmpty());

        key(host, UiKey.ENTER, false);
        assertFalse(dropdown.isOpen());
        assertEquals(18, dropdown.selectedIndex());
        assertEquals(List.of(18), chosen);

        key(host, UiKey.ENTER, false);
        assertTrue(dropdown.isOpen());
        key(host, UiKey.UP, false);
        key(host, UiKey.SPACE, false);
        assertFalse(dropdown.isOpen());
        assertEquals(17, dropdown.selectedIndex());
        assertEquals(List.of(18, 17), chosen);

        key(host, UiKey.DOWN, false);
        assertTrue(dropdown.isOpen());
        key(host, UiKey.ESCAPE, false);
        assertFalse(dropdown.isOpen());
        assertEquals(17, dropdown.selectedIndex());
        assertEquals(List.of(18, 17), chosen);
    }

    @Test
    void popupFlipsAboveAndStaysInsideViewportNearBottomEdge() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            UiHost host = new UiHost(theme, UiViewport.of(960, 540, 1.0f), UiStrings.simplifiedChinese());
            host.setReducedMotion(true);
            host.setTextRenderer(renderer());
            UiDropdown dropdown = new UiDropdown("主题", List.of("深色", "浅色", "高对比"), 0, index -> { });
            dropdown.id("bottom").width(220.0f);
            UiColumn root = new UiColumn(0.0f).padding(24.0f).mainAlign(UiAlign.END);
            root.height(540.0f);
            root.add(dropdown);
            host.pushImmediate(new TestScreen("bottom.dropdown", () -> root));
            draw(host);

            clickNode(host, "bottom");
            draw(host);
            UiRect popup = dropdown.popupBounds();
            UiRect field = dropdown.bounds();
            assertTrue(popup.y1() <= field.y() - 4.0f + 0.01f,
                    "popup must flip above near the bottom edge in " + theme.id());
            assertTrue(popup.y() >= 6.0f - 0.01f);
            assertTrue(popup.y1() <= host.viewport().virtualHeight() - 6.0f + 0.01f);
            clickNode(host, "bottom.option.1");
            assertFalse(dropdown.isOpen());
            assertEquals(1, dropdown.selectedIndex());
        }
    }
}
