package dev.modvoxel.client.ui;

import dev.modvoxel.client.world.ProceduralAtlas;

/**
 * 将完整的 UI 帧组合成一个 {@link UiCanvas}/{@link UiMesh}：首先添加 HUD 元素（内置 HUD 添加，然后注册模组 HUD 元素），然后是持久的 {@link UiHost}界面/toasts，然后是 F3
 * 调试覆盖层（位于菜单顶部）。排序与渲染管线相匹配：HUD 和 UI 使用实心 HUD 网格，文本使用 Unicode 文本图集页面。
 */
public final class UiOverlayComposer {

    private static final ThreadLocal<UiPainter> REUSABLE_PAINTER = new ThreadLocal<>();

    private UiOverlayComposer() {
    }

    private static UiPainter painter(
            UiCanvas canvas,
            TextRenderer text,
            UiTheme theme,
            UiViewport viewport,
            UiStrings strings,
            UiHost host) {
        UiPainter painter = REUSABLE_PAINTER.get();
        if (painter == null) {
            painter = new UiPainter(canvas, text, theme, viewport, strings,
                    null, null, null, host.pointerX(), host.pointerY(), host.clock(), host.reducedMotion());
            REUSABLE_PAINTER.set(painter);
        } else {
            painter.reset(canvas, text, theme, viewport, strings,
                    null, null, null, host.pointerX(), host.pointerY(), host.clock(), host.reducedMotion());
        }
        return painter;
    }

    /**
     * 绘制 HUD 添加内容，将界面托管并调试覆盖到 {@code canvas} 中。
     *
     * @param host 持久 UI 主机（不得为 null）
     * @param hud HUD 添加或 null 隐藏（菜单）/不可用
     * @param debug 调试信息或 F3 关闭时的 null
     * @param history 可选的 FPS/帧-图形渲染的时间历史
     */
    public static void paint(
            UiCanvas canvas,
            UiHost host,
            TextRenderer text,
            HudState hud,
            DebugInfo debug,
            DebugHistory history) {
        paint(canvas, host, text, hud, debug, history, null);
    }

    /** 喜欢 {@link #paint(UiCanvas, UiHost, TextRenderer, HudState, DebugInfo, DebugHistory)} 但也
     * 当 HUD 可见时，从 {@code registry} 绘制模组注册的 HUD 元素。 */
    public static void paint(
            UiCanvas canvas,
            UiHost host,
            TextRenderer text,
            HudState hud,
            DebugInfo debug,
            DebugHistory history,
            UiRegistry registry) {
        UiViewport viewport = host.viewport();
        int width = Math.round(canvas.width());
        int height = Math.round(canvas.height());
        if (viewport.framebufferWidth() != width || viewport.framebufferHeight() != height) {
            host.setViewport(new UiViewport(width, height, viewport.scale(),
                    viewport.safeLeft(), viewport.safeTop(), viewport.safeRight(), viewport.safeBottom()));
            viewport = host.viewport();
        }
        if (text != null && host.textRenderer() != text) {
            host.setTextRenderer(text);
        }
        UiTheme theme = host.theme();
        UiStrings strings = host.strings();
        if (hud != null) {
            UiPainter hudPainter = painter(canvas, text, theme, viewport, strings, host);
            hudPainter.setTextOcclusions(host.overlayTextOcclusions(hudPainter));
            try {
                HudOverlayRenderer.draw(hudPainter, hud);
                if (registry != null) {
                    paintModHud(hudPainter, registry, host, hud, debug, viewport, theme, strings);
                }
            } finally {
                hudPainter.clearTextOcclusion();
            }
        }
        host.draw(canvas, text);
        if (debug != null) {
            UiPainter debugPainter = painter(canvas, text, theme, viewport, strings, host);
            DebugOverlayView.draw(debugPainter, debug, history, hud != null && hud.minimal());
        }
    }

    private static void paintModHud(UiPainter painter, UiRegistry registry, UiHost host, HudState hud,
            DebugInfo debug, UiViewport viewport, UiTheme theme, UiStrings strings) {
        java.util.List<UiRegistry.HudElement> elements = registry.hudElements();
        for (int elementIndex = 0; elementIndex < elements.size(); elementIndex++) {
            UiRegistry.HudElement element = elements.get(elementIndex);
            if (hud.minimal() && !element.visibleInMinimal()) {
                continue;
            }
            UiRect safe = viewport.safeRect();
            float x = switch (element.anchor()) {
                case TOP_LEFT, CENTER, BOTTOM_LEFT -> safe.x();
                case TOP_CENTER, BOTTOM_CENTER -> safe.x() + safe.width() * 0.5f;
                case TOP_RIGHT, BOTTOM_RIGHT -> safe.x1();
                default -> safe.x() + safe.width() * 0.5f;
            };
            float y = switch (element.anchor()) {
                case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> safe.y();
                case CENTER -> safe.y() + safe.height() * 0.5f;
                case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> safe.y1();
                default -> safe.y() + safe.height() * 0.5f;
            };
            x += element.offsetX();
            y += element.offsetY();
            UiRegistry.HudContext context = new UiRegistry.HudContext(host, hud, debug, viewport, theme, strings,
                    host.clock(), host.reducedMotion(), element.anchor(), x, y);
            element.renderer().render(painter, context);
        }
    }
}
