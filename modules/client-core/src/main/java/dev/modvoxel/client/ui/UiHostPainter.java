package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.UiHostScreens.Entry;
import dev.modvoxel.client.ui.internal.host.UiNodeNavigator;
import dev.modvoxel.client.ui.internal.host.UiOverlayPainter;

import java.util.List;

/**
 * 绘制主机界面堆栈，尊重不透明页面和模态替换层，然后在顶层上方绘制 toast 和工具提示覆盖层。模态稀松布和进入/退出变换在这里进行，因此 {@link UiHost} 仅协调生命周期和输入。
 */
final class UiHostPainter {

    private UiHostPainter() {
    }

    static void draw(UiCanvas canvas, UiHostScreens screens, UiHostEnvironment env, UiHostFocus focus,
            UiHostOverlays overlays, UiNode hoveredNode, UiNode pressedNode, float pointerX, float pointerY) {
        UiTheme theme = env.theme();
        UiViewport viewport = env.viewport();
        UiStrings strings = env.strings();
        boolean reducedMotion = env.reducedMotion();
        UiPainter painter = new UiPainter(canvas, env.textRenderer(), theme, viewport, strings,
                hoveredNode, pressedNode, focus.focusedNode(), pointerX, pointerY, env.clock(), reducedMotion);
        UiNode tooltipNode = overlays.tooltipVisible() ? overlays.tooltipNode() : null;
        String tooltipText = tooltipNode == null ? "" : UiNodeNavigator.tooltipTextFor(tooltipNode);
        List<UiRect> overlayOcclusions = UiOverlayPainter.occlusionRects(painter, theme, viewport,
                overlays.toasts(), reducedMotion, tooltipNode, tooltipText, pointerX, pointerY);
        painter.setTextOcclusions(overlayOcclusions);
        List<Entry> entries = screens.entries();
        int startIndex = 0;
        for (int index = entries.size() - 1; index >= 0; index--) {
            if (entries.get(index).screen.opaque()) {
                startIndex = index;
                break;
            }
        }
        int topModalIndex = -1;
        for (int index = startIndex; index < entries.size(); index++) {
            Entry candidate = entries.get(index);
            if (candidate.screen.modal() && candidate.open > 0.0f) {
                topModalIndex = index;
            }
        }
        // 模态层在视觉上取代了其下方的所有内容：绘制下部界面'实心
        // 面板，同时抑制其单独的文本管线留下鬼卡，并绘图
        // 两者都会让下部文本在模式面板上溢出。完全跳过较低的条目并
        // 让模态稀松布调暗底层场景/HUD。
        int layerStart = topModalIndex >= 0 ? topModalIndex : startIndex;
        int firstModal = -1;
        for (int index = layerStart; index < entries.size(); index++) {
            if (entries.get(index).screen.modal() && entries.get(index).open > 0.0f) {
                firstModal = index;
                break;
            }
        }
        for (int index = layerStart; index < entries.size(); index++) {
            Entry entry = entries.get(index);
            UiNode root = entry.screen.root();
            painter.setTextSuppressed(false);
            float eased = reducedMotion ? 1.0f : theme.motion().easing().apply(entry.open);
            if (index == firstModal) {
                float modalAlpha = 0.0f;
                for (int modalIndex = firstModal; modalIndex < entries.size(); modalIndex++) {
                    Entry modal = entries.get(modalIndex);
                    if (modal.screen.modal()) {
                        modalAlpha = Math.max(modalAlpha, reducedMotion ? 1.0f : modal.open);
                    }
                }
                painter.setContentTransform(1.0f, 1.0f, 0.0f);
                UiRect modalCanvas = viewport.canvas();
                float base = theme.highContrast() ? 0.88f : 0.78f;
                painter.fill(modalCanvas, theme.palette().scrim(), Math.min(0.92f, base * modalAlpha));
            }
            boolean opaque = entry.screen.opaque();
            float backdropAlpha = opaque ? 1.0f : (reducedMotion ? 1.0f : eased);
            painter.setContentTransform(1.0f, backdropAlpha, 0.0f);
            entry.screen.drawBackdrop(painter);
            float scale = reducedMotion || opaque ? 1.0f : 0.97f + 0.03f * eased;
            float offsetY = reducedMotion || opaque ? 0.0f : (1.0f - eased) * 10.0f;
            float contentAlpha = reducedMotion || opaque ? 1.0f : eased;
            painter.setContentTransform(scale, contentAlpha, offsetY);
            if (root != null) {
                UiNode popup = UiNodeNavigator.topOpenPopup(root);
                boolean popupOcclusion = popup != null && !popup.bounds().isEmpty();
                if (popupOcclusion) {
                    painter.addTextOcclusion(popup.bounds());
                }
                root.draw(painter);
                if (popupOcclusion) {
                    painter.removeLastTextOcclusion();
                }
                UiNodeNavigator.drawPopups(root, painter);
            }
        }
        painter.setTextSuppressed(false);
        painter.setContentTransform(1.0f, 1.0f, 0.0f);
        UiRect tooltipRect = UiOverlayPainter.tooltipBounds(painter, theme, viewport, tooltipNode,
                tooltipText, pointerX, pointerY);
        painter.setTextOcclusion(tooltipRect);
        UiOverlayPainter.drawToasts(painter, theme, viewport, overlays.toasts(), reducedMotion);
        painter.clearTextOcclusion();
        if (tooltipNode != null) {
            UiOverlayPainter.drawTooltip(painter, theme, viewport, tooltipNode,
                    tooltipText, pointerX, pointerY);
        }
    }
}
