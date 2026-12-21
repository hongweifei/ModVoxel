package dev.modvoxel.api.content;

/**
 * 布局菜单描述。
 *
 * @param slots 菜单数量槽位，在 {@code [1, 256]}
 * @param includesPlayerInventory 菜单是否也会暴露玩家的库存
 * @param titleKey 菜单标题的翻译键
 */
public record MenuSettings(int slots, boolean includesPlayerInventory, String titleKey) {

    public MenuSettings {
        ContentValidation.inRange(slots, 1, 256, "Menu slots");
        if (titleKey == null || titleKey.isBlank()) {
            throw new IllegalArgumentException("Menu titleKey must not be blank");
        }
    }
}
