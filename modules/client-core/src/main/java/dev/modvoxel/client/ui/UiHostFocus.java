package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.internal.host.UiNodeNavigator;

import java.util.ArrayList;
import java.util.List;

/**
 * 拥有顶部界面的聚焦-节点状态：界面重建后的恢复、初始焦点分辨率、视觉顺序 Tab/Shift+Tab 遍历和焦点验证助手。
 */
final class UiHostFocus {

    private final List<UiNode> focusScratch = new ArrayList<>(16);
    private UiNode focusedNode;

    UiNode focusedNode() {
        return focusedNode;
    }

    void clear() {
        focusedNode = null;
    }

    void focus(UiNode node, UiHostScreens.Entry top) {
        focusedNode = node;
        if (top != null) {
            top.focusedId = node == null ? "" : node.id();
        }
    }

    boolean canRequest(UiNode root, UiNode node) {
        return node != null && UiNodeNavigator.inTree(root, node) && node.focusable()
                && node.visible() && node.enabled();
    }

    /** 在界面重建后通过稳定 ID 恢复焦点引用。 */
    void validate(UiNode root) {
        if (!UiNodeNavigator.inTree(root, focusedNode)) {
            focusedNode = UiNodeNavigator.restoreNode(root, focusedNode);
            if (focusedNode == null || !focusedNode.focusable() || !focusedNode.visible()
                    || !focusedNode.enabled()) {
                focusedNode = null;
            }
        }
    }

    /** 解析并验证顶部界面的焦点，更新其保存的焦点 id。 */
    void resolve(UiHostScreens.Entry top) {
        if (top == null) {
            focusedNode = null;
            return;
        }
        UiNode root = top.screen.root();
        if (root == null) {
            focusedNode = null;
            return;
        }
        if (focusedNode != null && UiNodeNavigator.inTree(root, focusedNode) && focusedNode.focusable()
                && focusedNode.visible() && focusedNode.enabled()) {
            top.focusedId = focusedNode.id();
            return;
        }
        focusedNode = null;
        if (!top.focusedId.isEmpty()) {
            UiNode restored = UiNodeNavigator.findById(root, top.focusedId);
            if (restored != null && restored.focusable() && restored.visible() && restored.enabled()
                    && UiNodeNavigator.effectivelyVisible(root, restored)) {
                focusedNode = restored;
                return;
            }
        }
        String initial = top.screen.initialFocusId();
        if (initial != null && !initial.isEmpty()) {
            UiNode initialNode = UiNodeNavigator.findById(root, initial);
            if (initialNode != null && initialNode.focusable() && initialNode.visible() && initialNode.enabled()
                    && UiNodeNavigator.effectivelyVisible(root, initialNode)) {
                focusedNode = initialNode;
                top.focusedId = initialNode.id();
                return;
            }
        }
        focusScratch.clear();
        UiNodeNavigator.collectFocusables(root, focusScratch);
        if (!focusScratch.isEmpty()) {
            focusedNode = focusScratch.get(0);
            top.focusedId = focusedNode.id();
        }
    }

    /** 按视觉顺序返回下一个可聚焦的节点（换行），或者当不存在时返回 null。 */
    UiNode next(UiNode root, boolean backward) {
        if (root == null) {
            return null;
        }
        focusScratch.clear();
        UiNodeNavigator.collectFocusables(root, focusScratch);
        if (focusScratch.isEmpty()) {
            return null;
        }
        int index = focusScratch.indexOf(focusedNode);
        int next;
        if (index < 0) {
            next = backward ? focusScratch.size() - 1 : 0;
        } else {
            next = (index + (backward ? -1 : 1) + focusScratch.size()) % focusScratch.size();
        }
        return focusScratch.get(next);
    }
}
