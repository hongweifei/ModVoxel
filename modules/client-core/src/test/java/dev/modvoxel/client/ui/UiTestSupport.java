package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.GlyphAtlas;

import java.util.function.Supplier;

/** 无头框架/界面测试的共享助手。 */
final class UiTestSupport {

    private UiTestSupport() {
    }

    static TextRenderer renderer() {
        return new TextRenderer(FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
    }

    static UiHost host(int width, int height, UiTheme theme, UiStrings strings) {
        UiHost host = new UiHost(theme, UiViewport.of(width, height, 1.0f), strings);
        host.setReducedMotion(true);
        host.setTextRenderer(renderer());
        return host;
    }

    static UiHost host(int width, int height) {
        return host(width, height, UiTheme.DARK, UiStrings.english());
    }

    static UiMesh draw(UiHost host, int width, int height) {
        UiCanvas canvas = new UiCanvas(width, height);
        host.draw(canvas, host.textRenderer());
        return UiMesh.of(canvas);
    }

    static UiMesh draw(UiHost host) {
        return draw(host, host.viewport().framebufferWidth(), host.viewport().framebufferHeight());
    }

    static UiHost.AccessibilityNode node(UiHost host, String id) {
        return host.accessibilityTree().stream()
                .filter(node -> node.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing accessibility node '" + id + "' in "
                        + host.accessibilityTree()));
    }

    static void click(UiHost host, UiRect bounds) {
        click(host, bounds.centerX(), bounds.centerY());
    }

    static void click(UiHost host, float x, float y) {
        host.pointerMove(x, y, false, false, false);
        host.pointerPress(x, y, UiPointerEvent.Button.LEFT, false, false, false);
        host.pointerRelease(x, y, UiPointerEvent.Button.LEFT, false, false, false);
    }

    static void clickNode(UiHost host, String id) {
        click(host, node(host, id).bounds());
    }

    static void key(UiHost host, UiKey key, boolean shift) {
        host.key(UiKeyEvent.of(key, shift, false, false));
    }

    static void rawKey(UiHost host, String raw) {
        host.key(UiKeyEvent.raw(raw, false, false, false));
    }

    static void type(UiHost host, String text) {
        text.codePoints().forEach(codePoint -> host.textInput(new dev.modvoxel.client.text.TextInputEvent
                .CommitCodePoint(codePoint)));
    }

    /** 最小界面其内容由测试提供。 */
    static final class TestScreen extends UiScreen {
        private final Supplier<UiNode> builder;
        private final String focusId;
        private final boolean closable;
        private int closeCount;

        TestScreen(String id, Supplier<UiNode> builder) {
            this(id, false, "", true, builder);
        }

        TestScreen(String id, boolean modal, String focusId, boolean closable, Supplier<UiNode> builder) {
            super(id, modal);
            this.builder = builder;
            this.focusId = focusId == null ? "" : focusId;
            this.closable = closable;
        }

        @Override
        public boolean closable() {
            return closable;
        }

        @Override
        public String initialFocusId() {
            return focusId;
        }

        @Override
        protected UiNode build() {
            return builder.get();
        }

        @Override
        public void onClose() {
            closeCount++;
        }

        int closeCount() {
            return closeCount;
        }
    }
}
