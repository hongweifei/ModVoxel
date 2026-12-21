package dev.modvoxel.client.ui.internal.host;

import dev.modvoxel.client.ui.UiCursorShape;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiScrollbar;
import dev.modvoxel.client.ui.UiSlider;
import dev.modvoxel.client.ui.UiTextFieldWidget;

import java.util.List;

/**
 * {@link UiHost} 分享的无状态树导航助手：命中测试、焦点收集、交互引用恢复、光标分辨率和可访问性扁平化。
 *
 * <p>保持在 {@link UiHost} 之外，因此公共主机外观仍然专注于编排，而这些确定性的遍历规则仍然可以直接测试和重用。</p>
 */
public final class UiNodeNavigator {

    private UiNodeNavigator() {
    }

    public static UiNode hitTest(UiNode node, float x, float y, UiRect ancestorClip) {
        if (node == null || !node.visible()) {
            return null;
        }
        if (!ancestorClip.contains(x, y)) {
            return null;
        }
        UiRect bounds = node.bounds();
        UiRect childClip = node.clipsChildren() ? ancestorClip.intersect(bounds) : ancestorClip;
        List<UiNode> children = node.children();
        for (int index = children.size() - 1; index >= 0; index--) {
            UiNode hit = hitTest(children.get(index), x, y, childClip);
            if (hit != null) {
                return hit;
            }
        }
        if (bounds.contains(x, y) && (node.interactive() || node.focusable() || node.scrollable()
                || !node.tooltip().isEmpty() || !node.disabledReason().isEmpty())) {
            return node;
        }
        return null;
    }

    /**
     * 命中测试由 {@code root} 拥有的弹出窗口覆盖在正常树上方和祖先剪裁之外，然后回退到剪裁的界面树命中测试。
     */
    public static UiNode hitTestIncludingOverlays(UiNode root, float x, float y, UiRect viewportClip) {
        UiNode overlayHit = hitTestOverlays(root, x, y, viewportClip);
        return overlayHit != null ? overlayHit : hitTest(root, x, y, viewportClip);
    }

    private static UiNode hitTestOverlays(UiNode node, float x, float y, UiRect viewportClip) {
        if (node == null || !node.visible()) {
            return null;
        }
        UiNode popup = node.popupOverlay();
        if (popup != null && popup.visible()) {
            UiNode hit = hitTest(popup, x, y, viewportClip);
            if (hit != null) {
                return hit;
            }
        }
        List<UiNode> children = node.children();
        for (int index = children.size() - 1; index >= 0; index--) {
            UiNode child = children.get(index);
            if (child == popup) {
                continue;
            }
            UiNode hit = hitTestOverlays(child, x, y, viewportClip);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    /** 返回 {@code root} 树或 null 中最顶层的可见弹出窗口叠加层。 */
    public static UiNode topOpenPopup(UiNode node) {
        if (node == null || !node.visible()) {
            return null;
        }
        UiNode popup = node.popupOverlay();
        if (popup != null && popup.visible()) {
            return popup;
        }
        List<UiNode> children = node.children();
        for (int index = children.size() - 1; index >= 0; index--) {
            UiNode child = children.get(index);
            if (child == popup) {
                continue;
            }
            UiNode found = topOpenPopup(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** 按树顺序在正常界面树上方绘制每个打开的弹出窗口叠加层。 */
    public static void drawPopups(UiNode node, UiPainter painter) {
        if (node == null || !node.visible()) {
            return;
        }
        UiNode popup = node.popupOverlay();
        for (UiNode child : node.children()) {
            if (child != popup) {
                drawPopups(child, painter);
            }
        }
        if (popup != null && popup.visible()) {
            popup.draw(painter);
        }
    }

    /**
     * 当压力机落在其所有者边界和弹出窗口边界之外时，关闭打开的弹出窗口覆盖。当至少一个覆盖层关闭时返回 true。
     */
    public static boolean dismissOverlaysOutside(UiNode node, float x, float y) {
        if (node == null || !node.visible()) {
            return false;
        }
        boolean dismissed = false;
        UiNode popup = node.popupOverlay();
        if (popup != null && popup.visible() && !node.bounds().contains(x, y)
                && !popup.bounds().contains(x, y) && node.dismissOverlay()) {
            dismissed = true;
        }
        for (UiNode child : node.children()) {
            if (child != popup) {
                dismissed |= dismissOverlaysOutside(child, x, y);
            }
        }
        return dismissed;
    }

    /** 关闭最上面打开的弹出窗口覆盖；当有人被解雇时，返回 true。 */
    public static boolean dismissOpenOverlay(UiNode node) {
        if (node == null || !node.visible()) {
            return false;
        }
        UiNode popup = node.popupOverlay();
        List<UiNode> children = node.children();
        for (int index = children.size() - 1; index >= 0; index--) {
            UiNode child = children.get(index);
            if (child != popup && dismissOpenOverlay(child)) {
                return true;
            }
        }
        if (popup != null && popup.visible() && node.dismissOverlay()) {
            return true;
        }
        return false;
    }

    public static void collectFocusables(UiNode node, List<UiNode> out) {
        if (node == null || !node.visible()) {
            return;
        }
        if (node.focusable() && node.enabled()) {
            out.add(node);
        }
        for (UiNode child : node.children()) {
            collectFocusables(child, out);
        }
    }

    public static boolean effectivelyVisible(UiNode root, UiNode target) {
        UiNode cursor = target;
        while (cursor != null) {
            if (!cursor.visible()) {
                return false;
            }
            if (cursor == root) {
                return true;
            }
            cursor = cursor.parent();
        }
        return false;
    }

    public static boolean inTree(UiNode root, UiNode candidate) {
        if (root == null || candidate == null) {
            return false;
        }
        UiNode cursor = candidate;
        while (cursor != null) {
            if (cursor == root) {
                return true;
            }
            cursor = cursor.parent();
        }
        return false;
    }

    public static UiNode findById(UiNode node, String id) {
        if (node == null || id == null || id.isEmpty()) {
            return null;
        }
        if (id.equals(node.id())) {
            return node;
        }
        for (UiNode child : node.children()) {
            UiNode found = findById(child, id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    public static UiNode restoreNode(UiNode root, UiNode previous) {
        if (previous == null || root == null || previous.id().isEmpty()) {
            return null;
        }
        return findById(root, previous.id());
    }

    public static UiCursorShape cursorShape(boolean hasScreen, UiNode activeNode, UiNode hoveredNode,
            UiNode pressTarget) {
        if (!hasScreen) {
            return UiCursorShape.ARROW;
        }
        if (activeNode != null) {
            if (activeNode instanceof UiTextFieldWidget) {
                return UiCursorShape.TEXT;
            }
            if (activeNode instanceof UiSlider) {
                return UiCursorShape.RESIZE_HORIZONTAL;
            }
            if (activeNode instanceof UiScrollbar) {
                return UiCursorShape.RESIZE_VERTICAL;
            }
            if (activeNode == pressTarget && activeNode.interactive()) {
                return UiCursorShape.GRABBING;
            }
        }
        UiNode hover = hoveredNode;
        if (hover == null) {
            return UiCursorShape.ARROW;
        }
        if (!hover.enabled()) {
            return UiCursorShape.NOT_ALLOWED;
        }
        if (hover instanceof UiTextFieldWidget) {
            return UiCursorShape.TEXT;
        }
        if (hover instanceof UiSlider) {
            return UiCursorShape.RESIZE_HORIZONTAL;
        }
        if (hover instanceof UiScrollbar) {
            return UiCursorShape.RESIZE_VERTICAL;
        }
        if (hover.interactive() || hover.focusable()) {
            return UiCursorShape.HAND;
        }
        return UiCursorShape.ARROW;
    }

    public static void collectAccessibility(UiNode node, UiNode focusedNode,
            List<UiHost.AccessibilityNode> out) {
        if (node == null || !node.visible()) {
            return;
        }
        boolean exposed = node.focusable() || node.interactive() || !node.accessibilityRole().isEmpty()
                || !node.accessibilityLabel().isEmpty();
        if (exposed) {
            String role = node.accessibilityRole().isEmpty()
                    ? (node.focusable() ? "control" : "widget") : node.accessibilityRole();
            String label = node.accessibilityLabel().isEmpty()
                    ? (node.id().isEmpty() ? tooltipTextFor(node) : node.id()) : node.accessibilityLabel();
            String description = node.enabled() ? node.tooltip() : tooltipTextFor(node);
            if (description.isEmpty() && node.enabled()) {
                description = node.tooltip();
            }
            out.add(new UiHost.AccessibilityNode(node.id(), role, label, description, node.bounds(),
                    node.enabled(), node == focusedNode, true));
        }
        for (UiNode child : node.children()) {
            collectAccessibility(child, focusedNode, out);
        }
    }

    public static String tooltipTextFor(UiNode node) {
        if (node == null) {
            return "";
        }
        if (!node.enabled() && !node.disabledReason().isEmpty()) {
            return node.disabledReason();
        }
        return node.tooltip();
    }
}
