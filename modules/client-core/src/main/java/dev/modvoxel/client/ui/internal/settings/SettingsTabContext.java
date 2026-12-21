package dev.modvoxel.client.ui.internal.settings;

import dev.modvoxel.client.ui.ModInfo;
import dev.modvoxel.client.ui.UiEnvironmentInfo;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiWindowCapabilities;

import java.util.List;

/** 从提取的设置选项卡构建器桥接到所属的 SettingsScreen。 */
public interface SettingsTabContext {
    UiHost host();

    UiSettings settings();

    UiKeybindings keybindings();

    List<ModInfo> mods();

    UiEnvironmentInfo environment();

    UiWindowCapabilities windowCapabilities();

    void rebuild();

    void applyTheme();

    void applyViewport();

    String capturingAction();

    String keybindError();

    void beginCapture(String actionId);

    void cancelCapture();

    void finishCapture(String actionId, String keyName);
}
