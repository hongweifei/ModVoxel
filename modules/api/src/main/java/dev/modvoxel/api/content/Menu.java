package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的菜单内容对象。
 */
public final class Menu {

    private final MenuSettings settings;

    public Menu(MenuSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public MenuSettings settings() {
        return settings;
    }
}
