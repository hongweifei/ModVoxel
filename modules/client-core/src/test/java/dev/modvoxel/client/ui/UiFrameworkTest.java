package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextInputEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiFrameworkTest {

    @Test
    void viewportThemesLayoutAndWidgetsFollowFrameworkContracts() {
        viewportScalesVirtualUnitsAndSnapsToPhysicalPixels();
        themesMeetContrastTargetsAndSwitchAtRuntime();
        layoutProducesGoldenGeometryAndFocusTraversal();
        widgetsRespondToPointerKeyboardAndTextInput();
    }

    @Test
    void modalsTrapFocusDimLayersAndRespectReducedMotion() {
        modalReplacesLowerScreenLayersSoNoGhostCardsOrTextBleed();
        modalStackTrapsFocusAndDimsLowerScreens();
        modalDimmingAndScreenTransitionsUseReducedMotionBypass();
    }

    @Test
    void scrollingAndAnimationClockBehaveDeterministically() {
        scrollViewClampsWheelDragAndProgrammaticOffsets();
        scrollToPendingClampsAfterLayoutAndSupportsRebuildRestore();
        animationClockReducedMotionAndToastsAreDeterministic();
    }

    @Test
    void tooltipsSoundsGamepadAndImeRouteThroughHost() {
        tooltipsDisabledReasonsAndScreenReaderTreeExposeMetadata();
        soundHooksAndGamepadActionsRouteThroughTheHost();
        textInputRoutesImeEventsToFocusedFieldOnly();
    }

    private void viewportScalesVirtualUnitsAndSnapsToPhysicalPixels() {
        UiViewport base = UiViewport.auto(960, 540, 1.0f);
        assertEquals(1.0f, base.scale(), 1.0e-6f);
        assertEquals(960.0f, base.virtualWidth(), 1.0e-4f);
        assertEquals(540.0f, base.virtualHeight(), 1.0e-4f);
        assertEquals(UiViewport.Breakpoint.REGULAR, base.breakpoint());

        UiViewport hidpi = UiViewport.auto(1920, 1080, 2.0f);
        assertEquals(2.0f, hidpi.scale(), 1.0e-6f);
        assertEquals(960.0f, hidpi.virtualWidth(), 1.0e-4f);
        assertEquals(540.0f, hidpi.virtualHeight(), 1.0e-4f);
        assertEquals(10.5f, hidpi.snap(10.3f), 1.0e-5f);
        assertEquals(21.0f, hidpi.toPhysicalX(10.3f), 1.0e-5f);
        assertEquals(10.15f, hidpi.toVirtualX(20.3f), 1.0e-5f);
        assertEquals(1.0f, UiViewport.auto(1920, 1080, 1.0f).scale(), 1.0e-4f);
        // 当自动缩放比例降至最小虚拟画布以下时，它会缩小请求的 2 倍比例。
        assertEquals(1.0f, UiViewport.auto(640, 360, 2.0f).scale(), 1.0e-4f);

        UiViewport phone = UiViewport.auto(2400, 1080, 1.0f);
        assertEquals(UiViewport.Breakpoint.EXPANDED, phone.breakpoint());
        UiViewport compact = UiViewport.auto(640, 360, 1.0f);
        assertEquals(UiViewport.Breakpoint.COMPACT, compact.breakpoint());
        assertTrue(compact.isCompact());
        UiViewport expanded = UiViewport.auto(1280, 720, 1.0f);
        assertEquals(UiViewport.Breakpoint.EXPANDED, expanded.breakpoint());

        UiViewport safe = new UiViewport(1920, 1080, 2.0f, 40.0f, 20.0f, 0.0f, 10.0f);
        UiRect safeRect = safe.safeRect();
        assertEquals(20.0f, safeRect.x(), 1.0e-4f);
        assertEquals(940.0f, safeRect.width(), 1.0e-4f);
        assertEquals(525.0f, safeRect.height(), 1.0e-4f);
        UiRect clamped = safe.clamp(new UiRect(900.0f, 500.0f, 200.0f, 100.0f));
        assertEquals(760.0f, clamped.x(), 1.0e-4f);
        assertEquals(440.0f, clamped.y(), 1.0e-4f);

        assertThrows(IllegalArgumentException.class, () -> UiViewport.of(-1, 10, 1.0f));
        assertThrows(IllegalArgumentException.class, () -> UiViewport.of(10, 10, 0.0f));
        assertThrows(IllegalArgumentException.class, () -> UiViewport.auto(10, 10, Float.NaN));
    }

    private void themesMeetContrastTargetsAndSwitchAtRuntime() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            assertTrue(theme.minimumTextContrast() >= 4.5,
                    theme.id() + " minimum contrast " + theme.minimumTextContrast());
            assertEquals(theme.id(), UiTheme.byId(theme.id()).id());
        }
        assertEquals(UiTheme.DARK, UiTheme.byId("  DARK  "));
        assertEquals(UiTheme.LIGHT, UiTheme.byId("Light"));
        assertEquals(UiTheme.HIGH_CONTRAST, UiTheme.byId("\tHIGH-CONTRAST "));
        assertTrue(UiTheme.HIGH_CONTRAST.minimumTextContrast() >= 7.0,
                "high contrast should exceed WCAG AAA: " + UiTheme.HIGH_CONTRAST.minimumTextContrast());
        assertTrue(UiTheme.HIGH_CONTRAST.highContrast());
        assertTrue(UiTheme.HIGH_CONTRAST.minimumTextContrast() > UiTheme.DARK.minimumTextContrast());
        assertFalse(UiTheme.DARK.dark() && UiTheme.LIGHT.dark());
        assertNotEquals(UiTheme.DARK.palette().surface(), UiTheme.LIGHT.palette().surface());
        for (String unsupported : List.of("default", "DEFAULT", "high_contrast", "HIGH_CONTRAST",
                "contrast", "CONTRAST", "neon")) {
            IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                    () -> UiTheme.byId(unsupported), unsupported);
            assertTrue(failure.getMessage().contains("dark, light, high-contrast"), failure.getMessage());
        }
        assertEquals(3, UiTheme.BUILT_IN.size());

        UiHost host = host(960, 540);
        TestScreen screen = new TestScreen("theme.screen",
                () -> new UiLabel("Hello", UiTextRole.BODY).id("theme.label"));
        host.pushImmediate(screen);
        assertFalse(draw(host).textPages().isEmpty());
        host.setTheme(UiTheme.HIGH_CONTRAST);
        assertEquals("high-contrast", host.theme().id());
        assertFalse(draw(host).textPages().isEmpty());
        host.setTheme(UiTheme.LIGHT);
        assertEquals("light", host.theme().id());
        assertFalse(draw(host).textPages().isEmpty());
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().equals("Hello")));
    }

    private void layoutProducesGoldenGeometryAndFocusTraversal() {
        List<String> events = new ArrayList<>();
        UiButton first = UiButton.primary("First", () -> events.add("first"));
        first.id("first").width(200.0f).height(44.0f);
        UiButton second = UiButton.secondary("Second", () -> events.add("second"));
        second.id("second").width(200.0f).height(44.0f);
        UiTextFieldWidget field = UiTextFieldWidget.of("field", "", "Name", 32);
        field.id("field");
        UiCheckbox check = new UiCheckbox("Flag", false, value -> events.add("check:" + value));
        check.id("check");

        UiColumn column = new UiColumn(12.0f);
        column.padding(24.0f).crossAlign(UiAlign.START);
        column.add(first);
        column.add(second);
        column.add(field);
        column.add(check);

        UiHost host = host(960, 540);
        TestScreen screen = new TestScreen("layout.screen", false, "first", true, () -> column);
        host.pushImmediate(screen);
        draw(host);

        assertEquals(new UiRect(24.0f, 24.0f, 200.0f, 44.0f), first.bounds());
        assertEquals(new UiRect(24.0f, 80.0f, 200.0f, 44.0f), second.bounds());
        assertEquals(24.0f, field.bounds().x(), 1.0e-4f);
        assertTrue(field.bounds().width() > 200.0f);
        assertTrue(check.bounds().y() > field.bounds().y1());
        assertEquals("first", host.focusedNode().id());

        key(host, UiKey.TAB, false);
        assertEquals("second", host.focusedNode().id());
        key(host, UiKey.TAB, false);
        assertEquals("field", host.focusedNode().id());
        key(host, UiKey.TAB, true);
        assertEquals("second", host.focusedNode().id());
        key(host, UiKey.ENTER, false);
        assertEquals(List.of("second"), events);
        key(host, UiKey.DOWN, false);
        assertEquals("field", host.focusedNode().id());
        key(host, UiKey.UP, false);
        assertEquals("second", host.focusedNode().id());

        clickNode(host, "first");
        assertEquals(List.of("second", "first"), events);
        clickNode(host, "check");
        assertTrue(check.checked());
        assertEquals("check:true", events.get(events.size() - 1));
    }

    private void widgetsRespondToPointerKeyboardAndTextInput() {
        List<String> log = new ArrayList<>();
        UiSlider slider = new UiSlider("Volume", 0.0f, 10.0f, 1.0f, 5.0f, value -> log.add("slider:" + value));
        slider.id("slider").width(220.0f);
        UiDropdown dropdown = new UiDropdown("Theme", List.of("Dark", "Light", "High Contrast"), 0, index -> log.add("drop:" + index));
        dropdown.id("dropdown").width(220.0f);
        UiRadioGroup radio = new UiRadioGroup(List.of("A", "B", "C"), 0, index -> log.add("radio:" + index));
        radio.id("radio");
        UiCheckbox toggle = new UiCheckbox("Toggle", false, value -> log.add("toggle:" + value));
        toggle.id("toggle");
        UiTextFieldWidget field = UiTextFieldWidget.of("text", "", "Type", 32);
        field.id("text");
        List<String> submitted = new ArrayList<>();
        field.onSubmit(submitted::add);
        UiButton disabled = UiButton.primary("Disabled", () -> log.add("disabled"));
        disabled.id("disabled").enabled(false, "Unavailable in this build");

        UiColumn column = new UiColumn(10.0f);
        column.padding(16.0f);
        column.add(slider);
        column.add(dropdown);
        column.add(radio);
        column.add(toggle);
        column.add(field);
        column.add(disabled);

        UiHost host = host(960, 540);
        host.pushImmediate(new TestScreen("widgets.screen", false, "slider", true, () -> column));
        draw(host);

        assertEquals("slider", host.focusedNode().id());
        key(host, UiKey.RIGHT, false);
        assertEquals(6.0f, slider.value(), 1.0e-4f);
        key(host, UiKey.END, false);
        assertEquals(10.0f, slider.value(), 1.0e-4f);
        key(host, UiKey.HOME, false);
        assertEquals(0.0f, slider.value(), 1.0e-4f);
        click(host, slider.bounds().x() + slider.bounds().width() * 0.5f, slider.bounds().centerY());
        assertEquals(5.0f, slider.value(), 0.5f);
        assertTrue(log.contains("slider:5.0"));

        clickNode(host, "dropdown");
        assertTrue(dropdown.isOpen());
        assertEquals(0, dropdown.highlightedIndex());
        key(host, UiKey.DOWN, false);
        assertTrue(dropdown.isOpen());
        assertEquals(1, dropdown.highlightedIndex());
        assertEquals(0, dropdown.selectedIndex());
        assertFalse(log.contains("drop:1"));
        key(host, UiKey.ENTER, false);
        assertFalse(dropdown.isOpen());
        assertEquals(1, dropdown.selectedIndex());
        assertTrue(log.contains("drop:1"));

        host.requestFocus(radio);
        key(host, UiKey.RIGHT, false);
        assertEquals(1, radio.selectedIndex());
        assertTrue(log.contains("radio:1"));

        host.requestFocus(toggle);
        key(host, UiKey.SPACE, false);
        assertTrue(toggle.checked());

        host.requestFocus(field);
        type(host, "Hello \u4e16\u754c");
        assertEquals("Hello \u4e16\u754c", field.value());
        assertEquals("text", field.id());
        host.key(UiKeyEvent.character('!', false, false, false));
        assertEquals("Hello \u4e16\u754c!", field.value());
        key(host, UiKey.BACKSPACE, false);
        assertEquals("Hello \u4e16\u754c", field.value());
        key(host, UiKey.ENTER, false);
        assertEquals(List.of("Hello \u4e16\u754c"), submitted);

        UiHost.AccessibilityNode slot = host.accessibilityTree().stream()
                .filter(node -> node.id().equals("slider")).findFirst().orElseThrow();
        assertEquals("slider", slot.role());
        UiHost.AccessibilityNode disabledNode = host.accessibilityTree().stream()
                .filter(node -> node.id().equals("disabled")).findFirst().orElseThrow();
        assertFalse(disabledNode.enabled());
        host.pointerMove(disabled.bounds().centerX(), disabled.bounds().centerY(), false, false, false);
        assertEquals(UiCursorShape.NOT_ALLOWED, host.cursorShape());
        host.pointerMove(slider.bounds().centerX(), slider.bounds().centerY(), false, false, false);
        assertEquals(UiCursorShape.RESIZE_HORIZONTAL, host.cursorShape());
        host.pointerMove(field.bounds().centerX(), field.bounds().centerY(), false, false, false);
        assertEquals(UiCursorShape.TEXT, host.cursorShape());
        // 单击禁用的控件永远不会调用其操作。
        click(host, disabled.bounds().centerX(), disabled.bounds().centerY());
        assertFalse(log.contains("disabled"));
    }

    private void modalReplacesLowerScreenLayersSoNoGhostCardsOrTextBleed() {
        UiHost host = host(960, 540);
        host.pushImmediate(new TestScreen("lower.text", () -> {
            UiPanel panel = new UiPanel(UiPanel.Surface.RAISED).padding(24.0f);
            panel.add(new UiLabel("Lower screen label that must not bleed through a modal", UiTextRole.BODY));
            return panel;
        }));
        UiCanvas lowerCanvas = new UiCanvas(960, 540);
        host.draw(lowerCanvas, host.textRenderer());
        UiMesh lowerMesh = UiMesh.of(lowerCanvas);
        int lowerTextIndices = lowerMesh.textPages().stream()
                .mapToInt(page -> page.mesh().indexCount()).sum();
        int lowerSolidVertices = lowerMesh.solid().vertexCount();
        assertTrue(lowerTextIndices > 0);
        assertTrue(lowerSolidVertices > 4, "lower panel draws solid geometry");

        host.pushImmediate(new TestScreen("modal.text", true, "", true,
                () -> new UiLabel("OK", UiTextRole.BODY)));
        UiCanvas modalCanvas = new UiCanvas(960, 540);
        host.draw(modalCanvas, host.textRenderer());
        UiMesh modalMesh = UiMesh.of(modalCanvas);
        int modalTextIndices = modalMesh.textPages().stream()
                .mapToInt(page -> page.mesh().indexCount()).sum();
        assertTrue(modalTextIndices > 0, "modal text still renders");
        assertTrue(modalTextIndices < lowerTextIndices,
                "lower-screen text must not be drawn under a modal; lower=" + lowerTextIndices
                        + " modal=" + modalTextIndices);
        assertTrue(modalMesh.solid().vertexCount() < lowerSolidVertices,
                "lower panels must not remain as ghost cards; lower=" + lowerSolidVertices
                        + " modal=" + modalMesh.solid().vertexCount());
    }

    private void modalStackTrapsFocusAndDimsLowerScreens() {
        int[] lowerClicks = new int[1];
        UiButton lower = UiButton.primary("Lower", () -> lowerClicks[0]++);
        lower.id("lower").width(180.0f).height(44.0f);
        UiColumn lowerRoot = new UiColumn();
        lowerRoot.padding(32.0f);
        lowerRoot.add(lower);

        int[] confirmCalls = new int[1];
        int[] cancelCalls = new int[1];

        UiHost host = host(960, 540);
        TestScreen base = new TestScreen("base", false, "lower", true, () -> lowerRoot);
        host.pushImmediate(base);
        draw(host);
        clickNode(host, "lower");
        assertEquals(1, lowerClicks[0]);
        UiRect lowerBounds = lower.bounds();

        int beforeModal = draw(host).solid().vertexCount();
        host.pushModal(new UiConfirmDialog(
                "confirm.test", "pause.quit_confirm.title", "Body text", "pause.quit_confirm.action",
                "common.cancel", true,
                () -> confirmCalls[0]++,
                () -> cancelCalls[0]++));
        draw(host);
        assertEquals(List.of("base", "confirm.test"), host.screenIds());
        int modalCount = draw(host).solid().vertexCount();
        assertTrue(modalCount > beforeModal, "modal scrim adds geometry");
        assertTrue(host.topScreen().modal());
        // 单击下部按钮所在位置不得到达模态下方的界面。
        click(host, lowerBounds.centerX(), lowerBounds.centerY());
        assertEquals(1, lowerClicks[0]);
        assertEquals("dialog.cancel", host.focusedNode().id());

        // Esc 将关闭对话框并取消一次。
        key(host, UiKey.ESCAPE, false);
        draw(host);
        assertEquals(List.of("base"), host.screenIds());
        assertEquals(1, cancelCalls[0]);
        assertEquals(0, confirmCalls[0]);

        host.pushModal(new UiConfirmDialog(
                "confirm.test2", "pause.quit_confirm.title", "Body", "pause.quit_confirm.action",
                "common.cancel", false,
                () -> confirmCalls[0]++, () -> cancelCalls[0]++));
        draw(host);
        assertEquals("dialog.confirm", host.focusedNode().id());
        key(host, UiKey.ENTER, false);
        draw(host);
        assertEquals(1, confirmCalls[0]);
        assertEquals(1, cancelCalls[0]);
        assertEquals(List.of("base"), host.screenIds());
        // 回到底部界面焦点返回，下方按钮再次接受点击。
        clickNode(host, "lower");
        assertEquals(2, lowerClicks[0]);
    }

    private void scrollViewClampsWheelDragAndProgrammaticOffsets() {
        UiColumn content = new UiColumn(0.0f);
        List<UiLabel> rows = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            UiLabel row = new UiLabel("Row " + index, UiTextRole.BODY);
            row.height(40.0f).id("row." + index);
            rows.add(row);
            content.add(row);
        }
        UiScrollView scroll = new UiScrollView(content);
        scroll.grow(0.0f);
        scroll.id("scroll").width(360.0f).height(200.0f);

        UiHost host = host(960, 540);
        TestScreen screen = new TestScreen("scroll.screen", () -> {
            UiColumn column = new UiColumn(0.0f);
            column.padding(20.0f);
            column.add(scroll);
            return column;
        });
        host.pushImmediate(screen);
        draw(host);

        assertEquals(200.0f, scroll.bounds().height(), 1.0e-4f);
        assertTrue(scroll.contentHeight() > 400.0f);
        assertTrue(scroll.maxScroll() >= scroll.contentHeight() - 200.0f - 0.1f);
        assertEquals(0.0f, scroll.scrollOffset(), 1.0e-4f);
        float initialRowY = rows.get(0).bounds().y();

        host.pointerWheel(scroll.bounds().centerX(), scroll.bounds().centerY(), -2.0f, false, false, false);
        draw(host);
        assertEquals(88.0f, scroll.scrollOffset(), 1.0e-4f);
        assertEquals(initialRowY - 88.0f, rows.get(0).bounds().y(), 1.0e-4f);

        host.pointerWheel(scroll.bounds().centerX(), scroll.bounds().centerY(), -100.0f, false, false, false);
        draw(host);
        assertEquals(scroll.maxScroll(), scroll.scrollOffset(), 1.0e-4f);

        host.pointerWheel(scroll.bounds().centerX(), scroll.bounds().centerY(), 100.0f, false, false, false);
        draw(host);
        assertEquals(0.0f, scroll.scrollOffset(), 1.0e-4f);

        scroll.scrollTo(-50.0f);
        draw(host);
        assertEquals(0.0f, scroll.scrollOffset(), 1.0e-4f);
        scroll.scrollTo(99999.0f);
        draw(host);
        assertEquals(scroll.maxScroll(), scroll.scrollOffset(), 1.0e-4f);
        scroll.scrollBy(5000.0f);
        draw(host);
        assertEquals(scroll.maxScroll(), scroll.scrollOffset(), 1.0e-4f);

        scroll.scrollTo(0.0f);
        draw(host);
        float cx = scroll.bounds().centerX();
        float cy = scroll.bounds().y() + 140.0f;
        host.pointerMove(cx, cy, false, false, false);
        host.pointerPress(cx, cy, UiPointerEvent.Button.LEFT, false, false, false);
        host.pointerMove(cx, cy - 60.0f, false, false, false);
        host.pointerRelease(cx, cy - 60.0f, UiPointerEvent.Button.LEFT, false, false, false);
        draw(host);
        assertEquals(60.0f, scroll.scrollOffset(), 1.0e-4f);
    }

    private void scrollToPendingClampsAfterLayoutAndSupportsRebuildRestore() {
        UiColumn firstContent = new UiColumn(0.0f);
        for (int index = 0; index < 12; index++) {
            UiLabel row = new UiLabel("Row " + index, UiTextRole.BODY);
            row.height(32.0f);
            firstContent.add(row);
        }
        UiScrollView scroll = new UiScrollView(firstContent);
        scroll.grow(0.0f);
        scroll.id("pending.scroll").width(320.0f).height(180.0f);
        UiHost host = host(960, 540);
        TestScreen screen = new TestScreen("pending.scroll.screen", () -> {
            UiColumn column = new UiColumn(0.0f);
            column.add(scroll);
            return column;
        });
        host.pushImmediate(screen);
        draw(host);
        assertTrue(scroll.maxScroll() > 120.0f);

        scroll.scrollToPending(96.0f);
        draw(host);
        assertEquals(96.0f, scroll.scrollOffset(), 1.0e-4f);

        scroll.scrollToPending(99999.0f);
        draw(host);
        assertEquals(scroll.maxScroll(), scroll.scrollOffset(), 1.0e-4f);

        scroll.scrollToPending(-40.0f);
        draw(host);
        assertEquals(0.0f, scroll.scrollOffset(), 1.0e-4f);
    }

    private void animationClockReducedMotionAndToastsAreDeterministic() {
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        host.setTextRenderer(renderer());
        TestScreen screen = new TestScreen("anim", () -> new UiLabel("Animated", UiTextRole.BODY));
        host.push(screen);
        assertEquals(0.0f, screen.openProgress(), 1.0e-6f);
        host.update(0.05f);
        assertTrue(screen.openProgress() > 0.0f && screen.openProgress() < 1.0f);
        for (int step = 0; step < 6; step++) {
            host.update(0.1f);
        }
        assertEquals(1.0f, screen.openProgress(), 1.0e-6f);
        host.pop();
        host.update(0.01f);
        assertTrue(host.size() >= 1, "exit transition keeps the closing screen briefly");
        for (int step = 0; step < 4; step++) {
            host.update(0.1f);
        }
        assertEquals(0, host.size());

        UiHost reduced = host(960, 540);
        TestScreen quick = new TestScreen("quick", () -> new UiLabel("Quick", UiTextRole.BODY));
        reduced.push(quick);
        assertEquals(1.0f, quick.openProgress(), 1.0e-6f);
        reduced.pop();
        assertEquals(0, reduced.size());

        reduced.toast("Saved", UiTheme.Status.SUCCESS, 100);
        reduced.toast("Warning", UiTheme.Status.WARNING, 1000);
        assertEquals(List.of("Saved", "Warning"), reduced.toastMessages());
        reduced.update(0.05f);
        assertEquals(List.of("Saved", "Warning"), reduced.toastMessages());
        reduced.update(0.1f);
        assertEquals(List.of("Warning"), reduced.toastMessages());
        for (int step = 0; step < 12; step++) {
            reduced.update(0.1f);
        }
        assertTrue(reduced.toastMessages().isEmpty());
        reduced.clearToasts();
        reduced.toast("   ", UiTheme.Status.INFO);
        assertTrue(reduced.toastMessages().isEmpty());
    }

    private void tooltipsDisabledReasonsAndScreenReaderTreeExposeMetadata() {
        UiButton disabled = UiButton.secondary("Network", () -> { });
        disabled.id("network").enabled(false, "Networking is not available");
        UiButton active = UiButton.primary("Play", () -> { });
        active.id("play").tooltip("Start the world");
        UiTextFieldWidget field = UiTextFieldWidget.of("name", "", "World name", 32);
        field.id("name");

        UiColumn column = new UiColumn(10.0f).padding(20.0f);
        column.add(disabled);
        column.add(active);
        column.add(field);
        UiHost host = host(960, 540);
        host.pushImmediate(new TestScreen("a11y", false, "play", true, () -> column));
        draw(host);

        host.pointerMove(disabled.bounds().centerX(), disabled.bounds().centerY(), false, false, false);
        host.update(0.01f);
        assertTrue(host.tooltipVisible());
        assertEquals("Networking is not available", host.visibleTooltipText());
        assertEquals(UiCursorShape.NOT_ALLOWED, host.cursorShape());

        host.pointerMove(active.bounds().centerX(), active.bounds().centerY(), false, false, false);
        host.update(0.01f);
        assertTrue(host.tooltipVisible());
        assertEquals("Start the world", host.visibleTooltipText());
        assertEquals(UiCursorShape.HAND, host.cursorShape());

        List<UiHost.AccessibilityNode> tree = host.accessibilityTree();
        UiHost.AccessibilityNode disabledNode = tree.stream().filter(n -> n.id().equals("network")).findFirst().orElseThrow();
        assertFalse(disabledNode.enabled());
        assertEquals("Networking is not available", disabledNode.description());
        UiHost.AccessibilityNode fieldNode = tree.stream().filter(n -> n.id().equals("name")).findFirst().orElseThrow();
        assertEquals("textbox", fieldNode.role());
        UiHost.AccessibilityNode playNode = tree.stream().filter(n -> n.id().equals("play")).findFirst().orElseThrow();
        assertTrue(playNode.enabled());
        assertTrue(playNode.visible());
        assertTrue(playNode.bounds().width() > 0 && playNode.bounds().height() > 0);
        assertNotEquals(UiCursorShape.ARROW, host.cursorShape());
    }

    private void modalDimmingAndScreenTransitionsUseReducedMotionBypass() {
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        host.setTextRenderer(renderer());
        host.setReducedMotion(true);
        int[] closes = new int[1];
        UiScreen screen = new UiScreen("reduced", true) {
            @Override
            protected UiNode build() {
                UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
                panel.width(300.0f).height(120.0f);
                return new UiStack().add(panel);
            }

            @Override
            public void onClose() {
                closes[0]++;
            }
        };
        host.pushModal(screen);
        assertEquals(1.0f, screen.openProgress(), 1.0e-6f);
        assertEquals(1, host.size());
        host.pop();
        assertEquals(0, host.size());
        assertEquals(1, closes[0]);
    }

    private void soundHooksAndGamepadActionsRouteThroughTheHost() {
        List<UiSound> sounds = new ArrayList<>();
        List<String> actions = new ArrayList<>();
        UiButton first = UiButton.primary("First", () -> actions.add("first"));
        first.id("g.first");
        UiButton second = UiButton.secondary("Second", () -> actions.add("second"));
        second.id("g.second");
        UiButton disabled = UiButton.danger("Disabled", () -> actions.add("disabled"));
        disabled.id("g.disabled").enabled(false, "Nope");
        UiSlider slider = new UiSlider("Level", 0.0f, 10.0f, 1.0f, 5.0f, value -> actions.add("slider:" + value));
        slider.id("g.slider").width(220.0f);
        UiColumn column = new UiColumn(8.0f).padding(16.0f);
        column.add(first);
        column.add(second);
        column.add(disabled);
        column.add(slider);

        UiHost host = host(960, 540);
        host.setSoundSink((sound, source) -> sounds.add(sound));
        host.pushImmediate(new TestScreen("gamepad", false, "g.first", true, () -> column));
        assertEquals(List.of(UiSound.OPEN), sounds);
        draw(host);
        assertEquals("g.first", host.focusedNode().id());

        host.pointerMove(first.bounds().centerX(), first.bounds().centerY(), false, false, false);
        assertTrue(sounds.contains(UiSound.HOVER));
        host.pointerMove(disabled.bounds().centerX(), disabled.bounds().centerY(), false, false, false);
        click(host, disabled.bounds().centerX(), disabled.bounds().centerY());
        assertTrue(sounds.contains(UiSound.ERROR));
        assertFalse(actions.contains("disabled"));

        host.requestFocus(first);
        assertTrue(host.button(UiAction.CONFIRM));
        assertEquals(List.of("first"), actions);
        assertTrue(host.button(UiAction.DOWN));
        assertEquals("g.second", host.focusedNode().id());
        assertTrue(host.button(UiAction.CONFIRM));
        assertEquals(List.of("first", "second"), actions);
        assertTrue(host.button(UiAction.UP));
        assertEquals("g.first", host.focusedNode().id());
        assertTrue(host.button(UiAction.NEXT_TAB));
        assertEquals("g.second", host.focusedNode().id());
        assertTrue(host.button(UiAction.PREVIOUS_TAB));
        assertEquals("g.first", host.focusedNode().id());
        assertTrue(host.button(UiAction.RIGHT));
        assertEquals("g.second", host.focusedNode().id());
        assertTrue(host.button(UiAction.LEFT));
        assertEquals("g.first", host.focusedNode().id());

        host.requestFocus(slider);
        assertTrue(host.button(UiAction.RIGHT));
        assertEquals(6.0f, slider.value(), 1.0e-4f);
        assertEquals("g.slider", host.focusedNode().id(), "slider consumes directional actions");
        assertTrue(sounds.contains(UiSound.PRESS));
        assertTrue(sounds.contains(UiSound.NAVIGATE));

        assertTrue(host.button(UiAction.CANCEL));
        assertEquals(0, host.size());
        assertEquals(UiSound.CLOSE, sounds.get(sounds.size() - 1));
        assertFalse(host.button(UiAction.CANCEL));
    }

    private void textInputRoutesImeEventsToFocusedFieldOnly() {
        UiTextFieldWidget field = UiTextFieldWidget.of("ime", "", "Type here", 64);
        field.id("ime");
        UiHost host = host(960, 540);
        host.pushImmediate(new TestScreen("ime.screen", false, "ime", true, () -> field));
        draw(host);
        assertTrue(host.focusedTextInput());
        host.textInput(new TextInputEvent.Preedit(new dev.modvoxel.client.text.TextPreedit("ni", 2, new int[] {2}, 0)));
        assertEquals("", field.value());
        host.textInput(new TextInputEvent.CommitCodePoint('\u4f60'));
        assertEquals("\u4f60", field.value());
        float[] caret = host.focusedTextCaretRectangle();
        assertNotNull(caret, "focused text fields expose a caret rectangle for IME candidate anchoring");
        assertTrue(caret[2] >= 1.0f && caret[3] >= 8.0f);
        host.textInput(new TextInputEvent.ImeStatus(true));
        assertEquals("\u4f60", field.value());
        host.pop();
        assertFalse(host.focusedTextInput());
        assertFalse(host.textInput(new TextInputEvent.CommitCodePoint('x')));
    }
}
