package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.internal.host.UiNodeNavigator;
import dev.modvoxel.client.ui.internal.host.UiToast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 拥有瞬态主机覆盖状态：有界的 Toast 队列和延迟的工具提示可见性。绘画本身停留在 {@code UiOverlayPainter}；该协作者拥有计时和重置语义，因此输入/生命周期代码不会重复工具提示簿记。
 */
final class UiHostOverlays {

    private static final int MAX_TOASTS = 4;

    private final List<UiToast> toasts = new ArrayList<>(4);
    private UiNode tooltipNode;
    private float tooltipHoverSeconds;
    private boolean tooltipVisible;

    List<UiToast> toasts() {
        return toasts;
    }

    UiNode tooltipNode() {
        return tooltipNode;
    }

    void toast(String message, UiTheme.Status status, int durationMs, UiIcon icon) {
        if (message == null || message.isBlank()) {
            return;
        }
        while (toasts.size() >= MAX_TOASTS) {
            toasts.remove(0);
        }
        toasts.add(new UiToast(message, status, durationMs / 1000.0f, icon));
    }

    List<String> toastMessages() {
        List<String> messages = new ArrayList<>(toasts.size());
        for (UiToast toast : toasts) {
            messages.add(toast.message());
        }
        return Collections.unmodifiableList(messages);
    }

    void clearToasts() {
        toasts.clear();
    }

    /** 将 Toast 老化和工具提示悬停延迟提前帧增量。 */
    void update(float dt, UiTheme theme, boolean reducedMotion, UiNode hoveredNode, UiNode activeNode) {
        for (int index = toasts.size() - 1; index >= 0; index--) {
            UiToast toast = toasts.get(index);
            toast.advance(dt);
            if (toast.expired()) {
                toasts.remove(index);
            }
        }
        if (tooltipNode == null || hoveredNode != tooltipNode || activeNode != null) {
            tooltipVisible = false;
            tooltipHoverSeconds = 0.0f;
            return;
        }
        if (UiNodeNavigator.tooltipTextFor(tooltipNode).isEmpty()) {
            tooltipVisible = false;
            return;
        }
        tooltipHoverSeconds += dt;
        float delay = theme.motion().tooltipDelayMs() / 1000.0f;
        if (reducedMotion || tooltipHoverSeconds >= delay) {
            tooltipVisible = true;
        }
    }

    void hoverChanged() {
        tooltipNode = null;
        tooltipVisible = false;
        tooltipHoverSeconds = 0.0f;
    }

    void trackTooltip(UiNode node) {
        tooltipNode = node;
        tooltipHoverSeconds = 0.0f;
        tooltipVisible = false;
    }

    void pointerPressed() {
        tooltipVisible = false;
        tooltipNode = null;
        tooltipHoverSeconds = 0.0f;
    }

    void viewportChanged() {
        tooltipVisible = false;
        tooltipHoverSeconds = 0.0f;
    }

    void dismissTooltip() {
        tooltipNode = null;
        tooltipVisible = false;
    }

    void clearTooltip() {
        tooltipNode = null;
        tooltipVisible = false;
        tooltipHoverSeconds = 0.0f;
    }

    /** 在界面重建后通过稳定 ID 恢复工具提示引用。 */
    void validate(UiNode root) {
        if (!UiNodeNavigator.inTree(root, tooltipNode)) {
            tooltipNode = UiNodeNavigator.restoreNode(root, tooltipNode);
            if (tooltipNode == null) {
                tooltipVisible = false;
            }
        }
    }

    boolean tooltipVisible() {
        return tooltipVisible;
    }

    String visibleTooltipText() {
        return tooltipVisible ? UiNodeNavigator.tooltipTextFor(tooltipNode) : "";
    }
}
