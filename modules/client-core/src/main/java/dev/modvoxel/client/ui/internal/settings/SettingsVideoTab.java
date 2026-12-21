package dev.modvoxel.client.ui.internal.settings;

import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiCheckbox;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiDropdown;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiLayoutData;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiSlider;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;
import dev.modvoxel.client.ui.UiWindowCapabilities;

import java.util.ArrayList;
import java.util.List;

/** 视频选项卡加上 GUI 比例、窗口模式和分辨率下拉构建器。 */
public final class SettingsVideoTab {

    private static final String[] THEME_IDS = {"dark", "light", "high-contrast"};
    private static final String[] THEME_KEYS = {"theme.dark", "theme.light", "theme.high_contrast"};

    private SettingsVideoTab() {
    }

    public static UiColumn build(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiSettings settings = ctx.settings();
        UiWindowCapabilities windowCapabilities = ctx.windowCapabilities();
        UiColumn content = new UiColumn(theme.spacing().md());
        UiSlider distance = new UiSlider(
                strings.text("settings.video.render_distance"), UiSettings.MIN_RENDER_DISTANCE,
                UiSettings.MAX_RENDER_DISTANCE, 1.0f, settings.renderDistance(),
                value -> settings.setRenderDistance(Math.round(value)),
                value -> Integer.toString(Math.round(value)));
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.render_distance"),
                strings.text("settings.video.render_distance.desc"),
                SettingsLayout.sliderControl(distance, "video.render_distance")));

        UiSlider fov = new UiSlider(
                strings.text("settings.video.fov"), UiSettings.MIN_FOV, UiSettings.MAX_FOV, 1.0f,
                settings.fov(), value -> settings.setFov(value),
                value -> Math.round(value) + "\u00b0");
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.fov"), "",
                SettingsLayout.sliderControl(fov, "video.fov")));

        UiDropdown uiScale = uiScaleDropdown(ctx, strings, "video.ui_scale");
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.ui_scale"),
                strings.text("settings.video.ui_scale.desc"), uiScale));

        String windowDesc = strings.text("settings.video.window_mode.desc");
        if (!windowCapabilities.fullscreenSupported() && !windowCapabilities.unavailableReason().isEmpty()) {
            windowDesc = windowDesc + " \u2014 " + windowCapabilities.unavailableReason();
        }
        UiDropdown windowMode = windowModeDropdown(ctx, strings);
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.window_mode"), windowDesc,
                windowMode));

        String resolutionDesc = strings.text("settings.video.resolution.desc");
        if (!windowCapabilities.resolutionSupported() && !windowCapabilities.unavailableReason().isEmpty()) {
            resolutionDesc = resolutionDesc + " \u2014 " + windowCapabilities.unavailableReason();
        }
        UiDropdown resolution = resolutionDropdown(ctx, strings);
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.resolution"), resolutionDesc,
                resolution));

        int themeIndex = 0;
        String[] themeLabels = new String[THEME_IDS.length];
        for (int index = 0; index < THEME_IDS.length; index++) {
            themeLabels[index] = strings.text(THEME_KEYS[index]);
            if (THEME_IDS[index].equals(settings.themeId())) {
                themeIndex = index;
            }
        }
        UiDropdown themeDropdown = new UiDropdown(strings.text("settings.video.theme"), List.of(themeLabels),
                themeIndex, index -> {
                    settings.setThemeId(THEME_IDS[index]);
                    ctx.applyTheme();
                    UiHost host = ctx.host();
                    if (host != null) {
                        host.toast(host.strings().format("toast.theme_changed", themeLabels[index]),
                                UiTheme.Status.INFO);
                    }
                });
        themeDropdown.id("video.theme").width(UiLayoutData.data().settings().controlWidth());
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.theme"), "", themeDropdown));

        UiCheckbox vsync = SettingsLayout.checkbox(strings, theme, "video.vsync", "settings.video.vsync",
                "settings.video.vsync.desc", settings.vsync(), settings::setVsync, true, null);
        content.add(vsync);

        UiLabel backendValue = SettingsLayout.readOnlyValue(theme, settings.backendName());
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.backend"),
                strings.text("settings.video.restart"), backendValue));

        String[] particleLabels = {
                strings.text("settings.video.particles.off"), strings.text("settings.video.particles.low"),
                strings.text("settings.video.particles.medium"), strings.text("settings.video.particles.high")
        };
        int level = Math.max(0, Math.min(3, settings.particleLevel()));
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.video.particles"),
                strings.text("settings.video.particles.reason"),
                SettingsLayout.readOnlyValue(theme, particleLabels[level])));

        UiCheckbox smooth = SettingsLayout.checkbox(strings, theme, "video.smooth_lighting",
                "settings.video.smooth_lighting", "settings.video.smooth_lighting.desc",
                settings.smoothLighting(), settings::setSmoothLighting, false,
                "settings.video.smooth_lighting.desc");
        content.add(smooth);
        return content;
    }

    public static UiDropdown uiScaleDropdown(SettingsTabContext ctx, UiStrings strings, String id) {
        UiSettings settings = ctx.settings();
        String[] keys = {
                "settings.ui_scale.auto", "settings.ui_scale.1", "settings.ui_scale.1_5",
                "settings.ui_scale.2", "settings.ui_scale.3"
        };
        String[] labels = new String[keys.length];
        int selected = 0;
        float current = settings.uiScale();
        float bestDelta = Float.MAX_VALUE;
        for (int index = 0; index < keys.length; index++) {
            labels[index] = strings.text(keys[index]);
            float delta = Math.abs(current - UiSettings.UI_SCALE_PRESETS[index]);
            if (delta < bestDelta) {
                bestDelta = delta;
                selected = index;
            }
        }
        UiDropdown dropdown = new UiDropdown(strings.text("settings.video.ui_scale"), List.of(labels), selected,
                index -> {
                    settings.setUiScale(UiSettings.UI_SCALE_PRESETS[index]);
                    ctx.applyViewport();
                    UiHost host = ctx.host();
                    if (host != null) {
                        host.toast(host.strings().format("toast.ui_scale_changed", labels[index]),
                                UiTheme.Status.INFO);
                    }
                });
        dropdown.id(id).width(UiLayoutData.data().settings().controlWidth());
        return dropdown;
    }

    private static UiDropdown windowModeDropdown(SettingsTabContext ctx, UiStrings strings) {
        UiSettings settings = ctx.settings();
        UiWindowCapabilities windowCapabilities = ctx.windowCapabilities();
        List<UiSettings.WindowMode> modes = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        modes.add(UiSettings.WindowMode.WINDOWED);
        labels.add(strings.text("settings.video.window_mode.windowed"));
        if (windowCapabilities.borderlessSupported()) {
            modes.add(UiSettings.WindowMode.BORDERLESS);
            labels.add(strings.text("settings.video.window_mode.borderless"));
        }
        if (windowCapabilities.fullscreenSupported()) {
            modes.add(UiSettings.WindowMode.FULLSCREEN);
            labels.add(strings.text("settings.video.window_mode.fullscreen"));
        }
        int selected = Math.max(0, modes.indexOf(settings.windowMode()));
        UiDropdown dropdown = new UiDropdown(strings.text("settings.video.window_mode"), List.copyOf(labels),
                selected, index -> {
                    UiSettings.WindowMode mode = modes.get(index);
                    settings.setWindowMode(mode);
                    UiHost host = ctx.host();
                    if (host != null) {
                        host.toast(host.strings().format("toast.window_mode_changed", labels.get(index)),
                                UiTheme.Status.INFO);
                    }
                });
        dropdown.id("video.window_mode").width(UiLayoutData.data().settings().controlWidth());
        if (modes.size() <= 1) {
            String reason = windowCapabilities.unavailableReason().isEmpty()
                    ? strings.text("settings.video.fullscreen.reason")
                    : windowCapabilities.unavailableReason();
            dropdown.enabled(false, reason).tooltip(reason);
        }
        return dropdown;
    }

    private static UiDropdown resolutionDropdown(SettingsTabContext ctx, UiStrings strings) {
        UiSettings settings = ctx.settings();
        UiWindowCapabilities windowCapabilities = ctx.windowCapabilities();
        List<int[]> sizes = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        addResolutionOption(sizes, labels, strings, 1280, 720, false);
        addResolutionOption(sizes, labels, strings, 1600, 900, false);
        addResolutionOption(sizes, labels, strings, 1920, 1080, false);
        if (windowCapabilities.hasNativeSize()) {
            addResolutionOption(sizes, labels, strings,
                    windowCapabilities.monitorWidth(), windowCapabilities.monitorHeight(), true);
        }
        addResolutionOption(sizes, labels, strings, settings.resolutionWidth(), settings.resolutionHeight(), false);
        int selected = 0;
        for (int index = 0; index < sizes.size(); index++) {
            if (sizes.get(index)[0] == settings.resolutionWidth()
                    && sizes.get(index)[1] == settings.resolutionHeight()) {
                selected = index;
                break;
            }
        }
        UiDropdown dropdown = new UiDropdown(strings.text("settings.video.resolution"), List.copyOf(labels),
                selected, index -> {
                    int[] size = sizes.get(index);
                    settings.setResolution(size[0], size[1]);
                    UiHost host = ctx.host();
                    if (host != null) {
                        host.toast(host.strings().format("toast.resolution_changed", labels.get(index)),
                                UiTheme.Status.INFO);
                    }
                });
        dropdown.id("video.resolution").width(UiLayoutData.data().settings().controlWidth());
        if (!windowCapabilities.resolutionSupported()) {
            String reason = windowCapabilities.unavailableReason().isEmpty()
                    ? strings.text("settings.video.resolution.reason") : windowCapabilities.unavailableReason();
            dropdown.enabled(false, reason).tooltip(reason);
        }
        return dropdown;
    }

    private static void addResolutionOption(List<int[]> sizes, List<String> labels, UiStrings strings,
            int width, int height, boolean nativeSize) {
        if (width < 1 || height < 1) {
            return;
        }
        for (int[] existing : sizes) {
            if (existing[0] == width && existing[1] == height) {
                return;
            }
        }
        sizes.add(new int[] {width, height});
        labels.add(nativeSize
                ? strings.format("settings.video.resolution.native", width + "x" + height)
                : width + "x" + height);
    }
}
