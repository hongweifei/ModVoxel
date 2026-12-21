package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 库存/制作界面的确定性像素布局。槽位矩形仅从帧缓冲区尺寸派生，因此桌面输入和渲染器共享相同的命中测试。
 */
public final class InventoryLayout {

    /** 以左上角为原点的像素矩形。 */
    public record Rect(float x0, float y0, float x1, float y1) {
        public Rect {
            if (!Float.isFinite(x0) || !Float.isFinite(y0) || !Float.isFinite(x1) || !Float.isFinite(y1)) {
                throw new IllegalArgumentException("Rect bounds must be finite");
            }
        }

        public float width() {
            return x1 - x0;
        }

        public float height() {
            return y1 - y0;
        }

        public float centerX() {
            return (x0 + x1) * 0.5f;
        }

        public float centerY() {
            return (y0 + y1) * 0.5f;
        }

        public boolean contains(float x, float y) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1;
        }

        public Rect inset(float amount) {
            return new Rect(x0 + amount, y0 + amount, x1 - amount, y1 - amount);
        }
    }

    private final int width;
    private final int height;
    private final int slotSize;
    private final int gap;
    private final Rect panel;
    private final Rect arrow;
    private final Map<SlotTarget, Rect> slots;

    private InventoryLayout(
            int width,
            int height,
            int slotSize,
            int gap,
            Rect panel,
            Rect arrow,
            Map<SlotTarget, Rect> slots) {
        this.width = width;
        this.height = height;
        this.slotSize = slotSize;
        this.gap = gap;
        this.panel = panel;
        this.arrow = arrow;
        this.slots = slots;
    }

    public static InventoryLayout compute(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Layout dimensions must not be negative");
        }
        if (width == 0 || height == 0) {
            return new InventoryLayout(width, height, 0, 0,
                    new Rect(0, 0, 0, 0), new Rect(0, 0, 0, 0), new LinkedHashMap<>());
        }
        int slot = Math.max(12, Math.min(42, (int) Math.floor(Math.min(width / 24.0, height / 13.5))));
        int gap;
        int padding;
        int titleHeight;
        int gridWidth;
        int topHeight;
        int inventoryWidth;
        int panelWidth;
        int storageHeight;
        int panelHeight;
        int sectionGap;
        while (true) {
            gap = Math.max(2, slot / 10);
            padding = Math.max(6, Math.min(16, slot / 2));
            titleHeight = Math.max(26, slot * 3 / 4);
            gridWidth = 3 * slot + 2 * gap;
            topHeight = 5 * slot + 4 * gap;
            inventoryWidth = 9 * slot + 8 * gap;
            panelWidth = Math.max(inventoryWidth, gridWidth + slot + 3 * gap) + padding * 2;
            storageHeight = 3 * slot + 2 * gap;
            sectionGap = Math.max(18, slot / 2);
            panelHeight = padding * 2 + titleHeight + topHeight
                    + sectionGap + storageHeight + sectionGap + slot;
            if (slot <= 12 || panelWidth <= width && panelHeight <= height) {
                break;
            }
            slot--;
        }
        float panelX = Math.max(0, (width - panelWidth) * 0.5f);
        float panelY = Math.max(0, (height - panelHeight) * 0.5f);
        Rect panel = new Rect(panelX, panelY, panelX + panelWidth, panelY + panelHeight);

        float topY = panelY + padding + titleHeight;
        float gridX = panelX + padding;
        float outputX = gridX + gridWidth + gap * 2;
        float outputY = topY + (3 * slot + 2 * gap - slot) * 0.5f;
        float equipmentX = panelX + panelWidth - padding - slot;
        float storageY = topY + topHeight + sectionGap;
        float hotbarY = storageY + storageHeight + sectionGap;

        Map<SlotTarget, Rect> map = new LinkedHashMap<>();
        for (int index = 0; index < InventoryScreen.HOTBAR_SLOTS; index++) {
            float x = panelX + padding + index * (slot + gap);
            map.put(SlotTarget.inventory(index), new Rect(x, hotbarY, x + slot, hotbarY + slot));
        }
        for (int offset = 0; offset < InventoryScreen.STORAGE_SLOTS; offset++) {
            int row = offset / 9;
            int column = offset % 9;
            float x = panelX + padding + column * (slot + gap);
            float y = storageY + row * (slot + gap);
            map.put(SlotTarget.inventory(InventoryScreen.HOTBAR_SLOTS + offset),
                    new Rect(x, y, x + slot, y + slot));
        }
        for (int index = 0; index < InventoryScreen.CRAFTING_SIZE * InventoryScreen.CRAFTING_SIZE; index++) {
            int row = index / InventoryScreen.CRAFTING_SIZE;
            int column = index % InventoryScreen.CRAFTING_SIZE;
            float x = gridX + column * (slot + gap);
            float y = topY + row * (slot + gap);
            map.put(SlotTarget.crafting(index), new Rect(x, y, x + slot, y + slot));
        }
        map.put(SlotTarget.output(), new Rect(outputX, outputY, outputX + slot, outputY + slot));
        for (int index = 0; index < InventoryScreen.EQUIPMENT_ORDER.size(); index++) {
            float y = topY + index * (slot + gap);
            map.put(SlotTarget.equipment(index),
                    new Rect(equipmentX, y, equipmentX + slot, y + slot));
        }
        Rect arrow = new Rect(
                gridX + gridWidth + gap * 0.5f,
                outputY + slot * 0.35f,
                outputX - gap * 0.5f,
                outputY + slot * 0.65f);
        return new InventoryLayout(width, height, slot, gap, panel, arrow, map);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int slotSize() {
        return slotSize;
    }

    public int gap() {
        return gap;
    }

    public Rect panel() {
        return panel;
    }

    public Rect arrow() {
        return arrow;
    }

    public List<SlotTarget> targets() {
        return List.copyOf(slots.keySet());
    }

    public Rect slotRect(SlotTarget target) {
        Objects.requireNonNull(target, "target");
        Rect rect = slots.get(target);
        if (rect == null) {
            throw new IllegalArgumentException("No layout rectangle for " + target);
        }
        return rect;
    }

    /** 返回包含像素位置的槽位，或者在所有槽位之外时返回 null。 */
    public SlotTarget slotAt(float x, float y) {
        for (Map.Entry<SlotTarget, Rect> entry : slots.entrySet()) {
            if (entry.getValue().contains(x, y)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** 已排序槽位条目用于渲染。 */
    public List<Map.Entry<SlotTarget, Rect>> entries() {
        return new ArrayList<>(slots.entrySet());
    }

    public boolean hitsPanel(float x, float y) {
        return panel.contains(x, y);
    }
}
