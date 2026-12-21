package dev.modvoxel.client.ui.internal.settings;

import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiButton;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiKeybindButton;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiSlider;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;

import java.util.Locale;

/** 控制选项卡：鼠标灵敏度、切换、滚轮音符和按键绑定捕获行。 */
public final class SettingsControlsTab {

    private SettingsControlsTab() {
    }

    public static UiColumn build(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiColumn content = new UiColumn(theme.spacing().sm());
        UiSlider sensitivity = new UiSlider(
                strings.text("settings.controls.sensitivity"), 0.2f, 3.0f, 0.05f,
                ctx.settings().mouseSensitivity(), ctx.settings()::setMouseSensitivity,
                value -> String.format(Locale.ROOT, "%.2fx", value));
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.controls.sensitivity"), "",
                SettingsLayout.sliderControl(sensitivity, "controls.sensitivity")));

        UiRow toggles = new UiRow(theme.spacing().lg()).crossAlign(UiAlign.CENTER).wrap(true);
        toggles.add(SettingsLayout.checkbox(strings, theme, "controls.invert_y", "settings.controls.invert_y", null,
                ctx.settings().invertY(), ctx.settings()::setInvertY, true, null));
        toggles.add(SettingsLayout.checkbox(strings, theme, "controls.touch", "settings.controls.touch",
                "settings.controls.touch.desc", ctx.settings().touchControls(),
                ctx.settings()::setTouchControls, true, null));
        content.add(toggles);

        content.add(SettingsLayout.settingRow(theme, strings.text("settings.controls.wheel"),
                strings.text("settings.controls.wheel.desc"),
                SettingsLayout.readOnlyValue(theme, strings.text("settings.controls.wheel.standard"))));

        content.add(new UiLabel(strings.text("settings.controls.keybinds"), UiTextRole.LABEL)
                .tone(UiTone.MUTED).tooltip(strings.text("settings.controls.rebind_hint")));
        if (!ctx.keybindError().isEmpty()) {
            content.add(new UiLabel(ctx.keybindError(), UiTextRole.CAPTION).tone(UiTone.DANGER).wrap(true));
        }
        String currentCategory = "";
        UiKeybindings keybindings = ctx.keybindings();
        for (UiKeybindings.Binding binding : UiKeybindings.BINDINGS) {
            if (!binding.categoryKey().equals(currentCategory)) {
                currentCategory = binding.categoryKey();
                content.add(new UiLabel(strings.text(currentCategory), UiTextRole.CAPTION).tone(UiTone.ACCENT));
            }
            boolean capturing = binding.id().equals(ctx.capturingAction());
            UiKeybindButton button = new UiKeybindButton(
                    binding.id(),
                    UiKeybindings.displayName(keybindings.key(binding.id())),
                    capturing,
                    () -> ctx.beginCapture(binding.id()),
                    ctx::cancelCapture,
                    key -> ctx.finishCapture(binding.id(), key));
            button.id("keybind." + binding.id());
            content.add(SettingsLayout.settingRow(theme, strings.text(binding.nameKey()), "", button));
        }
        UiButton reset = UiButton.secondary(strings.text("settings.controls.reset"), () -> {
            keybindings.resetDefaults();
            ctx.cancelCapture();
            ctx.rebuild();
        });
        reset.id("controls.reset");
        content.add(reset);
        return content;
    }
}
