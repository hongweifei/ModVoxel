package dev.modvoxel.client.scene;

import java.util.List;
import java.util.Objects;

/**
 * 帧应显示内容的不可变平台中立描述：相机姿势、选定的热栏槽位和 HUD 热栏内容。桌面版通过其键盘/鼠标播放器构建此功能，而 Android 则通过触摸输入构建此版；{@code SceneRenderer} 和 {@code HudBuilder}
 * 消耗它而不依赖于任一平台的玩家类别。
 *
 * @param camera 相机姿势和镜头输入；表面方面/远平面由渲染器提供
 * @param selectedHotbarSlot 在 {@code [0, 8]} 中选择了槽位索引
 * @param hotbarSlots 最多九个快捷栏槽位；缺失的尾随条目读作 {@link HotbarSlot#EMPTY}
 */
public record SceneState(SceneCamera camera, int selectedHotbarSlot, List<HotbarSlot> hotbarSlots) {

    /** 共享 HUD 绘制的快捷栏槽位的数量。 */
    public static final int HOTBAR_SLOTS = 9;

    public SceneState {
        Objects.requireNonNull(camera, "camera");
        Objects.requireNonNull(hotbarSlots, "hotbarSlots");
        if (selectedHotbarSlot < 0 || selectedHotbarSlot >= HOTBAR_SLOTS) {
            throw new IllegalArgumentException(
                    "selectedHotbarSlot must be in [0, " + HOTBAR_SLOTS + "), got " + selectedHotbarSlot);
        }
        if (hotbarSlots.size() > HOTBAR_SLOTS) {
            throw new IllegalArgumentException(
                    "hotbarSlots may contain at most " + HOTBAR_SLOTS + " entries, got " + hotbarSlots.size());
        }
        hotbarSlots = List.copyOf(hotbarSlots);
    }

    /** 创建一个带有默认相机和空热栏的状态。 */
    public static SceneState minimal(SceneCamera camera) {
        return new SceneState(camera, 0, List.of());
    }

    /** 返回 {@code index} 处的槽位，如果未提供，则返回 {@link HotbarSlot#EMPTY}。 */
    public HotbarSlot hotbarSlot(int index) {
        if (index < 0 || index >= HOTBAR_SLOTS) {
            throw new IndexOutOfBoundsException(
                    "Hotbar index " + index + " outside [0, " + HOTBAR_SLOTS + ")");
        }
        return index < hotbarSlots.size() ? hotbarSlots.get(index) : HotbarSlot.EMPTY;
    }

    public SceneState withCamera(SceneCamera newCamera) {
        return new SceneState(newCamera, selectedHotbarSlot, hotbarSlots);
    }

    public SceneState withSelectedHotbarSlot(int newSelectedSlot) {
        return new SceneState(camera, newSelectedSlot, hotbarSlots);
    }

    public SceneState withHotbarSlots(List<HotbarSlot> newSlots) {
        return new SceneState(camera, selectedHotbarSlot, newSlots);
    }
}
