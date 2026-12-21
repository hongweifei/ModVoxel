package dev.modvoxel.client.ui;

/**
 * 可重复使用的点击/分割/移动/双/拖动状态机器由库存和容器界面共享。在空光标的情况下按下槽位即可拾取堆栈（左：整个堆栈，右：一半）；幽灵物品跟随光标；左键拖动在释放时放置/合并，右键拖动每输入槽位分配一个物品。按住 Shift
 * 键并单击以及按住光标进行单击将保留其现有的模型语义。所有物品动作都会经过支持模型，因此堆栈永远不会重复或消失。
 */
public final class UiSlotDrag<K> {

    /** 每个基于槽位的界面实现的模型桥。 */
    public interface Handler<K> {
        boolean click(K target, boolean rightButton, boolean shift);

        boolean cursorEmpty();

        /** 将剩余光标物品返回给玩家；当任何东西移动时返回 true。 */
        boolean returnCursor();
    }

    private boolean active;
    private K source;
    private K target;
    private K lastDistributed;
    private boolean rightButton;
    private boolean moved;

    public boolean active() {
        return active;
    }

    public K source() {
        return source;
    }

    public K target() {
        return target;
    }

    public boolean rightButton() {
        return rightButton;
    }

    public boolean moved() {
        return moved;
    }

    /** 尝试开始拖累 {@code pressed}。当压力机被消耗时返回 true。 */
    public boolean press(K pressed, boolean right, boolean shift, Handler<K> handler) {
        if (active || pressed == null || shift || !handler.cursorEmpty()) {
            return false;
        }
        boolean changed = handler.click(pressed, right, false);
        if (!changed || handler.cursorEmpty()) {
            return false;
        }
        active = true;
        source = pressed;
        target = pressed;
        lastDistributed = null;
        rightButton = right;
        moved = false;
        return true;
    }

    /**
     * 更新悬停的水滴槽位；当输入新的槽位时，右键拖动会分配一个物品。
     *
     * @return true 当界面应该重建以刷新放置目标高亮/重影时
     */
    public boolean move(K hovered, Handler<K> handler) {
        if (!active) {
            return false;
        }
        if (hovered != null && !hovered.equals(target)) {
            target = hovered;
            moved = true;
            if (rightButton && !hovered.equals(source)
                    && (lastDistributed == null || !lastDistributed.equals(hovered))) {
                lastDistributed = hovered;
                handler.click(hovered, true, false);
            }
            return true;
        }
        return false;
    }

    /**
     * 在初始右键单击拆分/放置一已将物品放在光标上后，开始右按钮分布手势。每输入槽位，移过其他槽位放置一个物品。
     */
    public void beginDistribute(K origin, Handler<K> handler) {
        if (active || handler.cursorEmpty()) {
            return;
        }
        active = true;
        source = origin;
        target = origin;
        lastDistributed = null;
        rightButton = true;
        moved = false;
    }

    /**
     * 在 {@code hovered} 处完成拖动。
     *
     * @return true 当拖动处于活动状态时（原始单击不得再次触发）
     */
    public boolean release(K hovered, Handler<K> handler) {
        if (!active) {
            return false;
        }
        K drop = hovered;
        if (drop == null || drop.equals(source)) {
            // 在源上按下+释放而不移动是正常的单击或拆分：保持
            // 光标堆栈与初始拾取/分割所产生的完全相同。
            if (moved && !handler.cursorEmpty()) {
                handler.click(source, false, false);
                if (!handler.cursorEmpty()) {
                    handler.returnCursor();
                }
            }
        } else if (rightButton) {
            if (lastDistributed == null || !lastDistributed.equals(drop)) {
                handler.click(drop, true, false);
            }
            if (!handler.cursorEmpty()) {
                handler.click(source, false, false);
            }
            if (!handler.cursorEmpty()) {
                handler.returnCursor();
            }
        } else {
            handler.click(drop, false, false);
            if (!handler.cursorEmpty()) {
                handler.click(source, false, false);
            }
            if (!handler.cursorEmpty()) {
                handler.returnCursor();
            }
        }
        active = false;
        source = null;
        target = null;
        lastDistributed = null;
        moved = false;
        return true;
    }

    public void cancel(Handler<K> handler) {
        if (!active) {
            return;
        }
        if (!handler.cursorEmpty()) {
            handler.returnCursor();
        }
        active = false;
        source = null;
        target = null;
        lastDistributed = null;
        moved = false;
    }
}
