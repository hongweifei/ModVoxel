package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 节点的基类，它按照绘制/命中测试顺序拥有子控件。 */
public abstract class UiContainer extends UiNode {

    protected final List<UiNode> children = new ArrayList<>(4);
    private final List<UiNode> readOnlyChildren = Collections.unmodifiableList(children);

    protected UiContainer() {
    }

    public final <T extends UiNode> T add(T child) {
        if (child == null) {
            throw new IllegalArgumentException("child must not be null");
        }
        if (child.parent() != null && child.parent() != this) {
            throw new IllegalArgumentException("Node already has a parent");
        }
        child.setParent(this);
        children.add(child);
        return child;
    }

    public final void addAll(UiNode... nodes) {
        for (UiNode node : nodes) {
            add(node);
        }
    }

    public final void clear() {
        for (UiNode child : children) {
            child.setParent(null);
        }
        children.clear();
    }

    public final int childCount() {
        return children.size();
    }

    public final UiNode child(int index) {
        return children.get(index);
    }

    @Override
    public final List<UiNode> children() {
        return readOnlyChildren;
    }

    @Override
    public void draw(UiPainter painter) {
        for (UiNode child : children) {
            if (child.visible()) {
                child.draw(painter);
            }
        }
    }

    /** 可见儿童的计数。 */
    protected final int visibleCount() {
        int count = 0;
        for (UiNode child : children) {
            if (child.visible()) {
                count++;
            }
        }
        return count;
    }
}
