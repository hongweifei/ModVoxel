package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 拥有 UiHost 界面堆栈：有序条目、关闭转换删除以及绘画使用的模态/不透明层查询。公共主机 API 保持在 {@link UiHost}；该合作者使条目生命周期和排序规则保持隔离和可测试。
 */
final class UiHostScreens {

    static final class Entry {
        final UiScreen screen;
        float open;
        boolean closing;
        String focusedId;

        Entry(UiScreen screen, float open) {
            this.screen = screen;
            this.open = open;
            this.focusedId = "";
        }
    }

    private final List<Entry> entries = new ArrayList<>(4);

    List<Entry> entries() {
        return entries;
    }

    void add(Entry entry) {
        entries.add(entry);
    }

    int size() {
        return entries.size();
    }

    List<String> screenIds() {
        List<String> ids = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            if (!entry.closing) {
                ids.add(entry.screen.id());
            }
        }
        return Collections.unmodifiableList(ids);
    }

    UiScreen topScreen() {
        Entry entry = topEntry();
        return entry == null ? null : entry.screen;
    }

    boolean isOpen(String screenId) {
        for (int index = 0; index < entries.size(); index++) {
            Entry entry = entries.get(index);
            if (!entry.closing && entry.screen.id().equals(screenId)) {
                return true;
            }
        }
        return false;
    }

    Entry topEntry() {
        for (int index = entries.size() - 1; index >= 0; index--) {
            Entry entry = entries.get(index);
            if (!entry.closing) {
                return entry;
            }
        }
        return null;
    }

    Entry entryOf(UiScreen screen) {
        for (Entry entry : entries) {
            if (entry.screen == screen) {
                return entry;
            }
        }
        return null;
    }

    void markClosing(Entry entry) {
        entry.closing = true;
        entry.screen.setClosing(true);
    }

    void remove(Entry entry) {
        entries.remove(entry);
    }

    void clear() {
        entries.clear();
    }

    void rebuildAll() {
        for (Entry entry : entries) {
            entry.screen.rebuildInternal();
        }
    }

    void completeAllTransitions(boolean reducedMotion) {
        if (!reducedMotion) {
            return;
        }
        for (Entry entry : entries) {
            entry.open = entry.closing ? 0.0f : 1.0f;
        }
    }

    /**
     * 将进入/退出进度推进一帧并删除已完成的关闭条目。
     *
     * @return true 当条目被删除且主机布局必须失效时
     */
    boolean advanceTransitions(float dt, float enterSeconds, float exitSeconds, boolean reducedMotion) {
        boolean layoutChanged = false;
        for (int index = entries.size() - 1; index >= 0; index--) {
            Entry entry = entries.get(index);
            if (reducedMotion) {
                entry.open = entry.closing ? 0.0f : 1.0f;
            } else if (entry.closing) {
                entry.open = Math.max(0.0f, entry.open - dt / exitSeconds);
            } else {
                entry.open = Math.min(1.0f, entry.open + dt / enterSeconds);
            }
            entry.screen.setOpenProgress(entry.open);
            if (entry.closing && entry.open <= 0.0f) {
                entries.remove(index);
                layoutChanged = true;
            }
        }
        return layoutChanged;
    }
}
