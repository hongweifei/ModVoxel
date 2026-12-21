package dev.modvoxel.client.ui.internal.settings;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.ui.UiCheckbox;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiLayoutData;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiSlider;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

/** 设置选项卡的共享行/控件布局和实时搜索过滤助手。 */
public final class SettingsLayout {

    private SettingsLayout() {
    }

    public static UiRow settingRow(UiTheme theme, String label, String description, UiNode control) {
        UiRow row = new UiRow(theme.spacing().md()).crossAlign(dev.modvoxel.client.ui.UiAlign.CENTER);
        UiColumn text = new UiColumn(theme.spacing().xxs());
        text.grow(1.0f);
        text.add(new UiLabel(label, UiTextRole.BODY).singleLine());
        if (description != null && !description.isEmpty()) {
            text.add(new UiLabel(description, UiTextRole.CAPTION).tone(UiTone.MUTED).wrap(true));
        }
        row.add(text);
        if (control != null) {
            row.add(control);
        }
        return row;
    }

    public static UiNode sliderControl(UiSlider slider, String id) {
        slider.id(id).width(UiLayoutData.data().settings().controlWidth());
        slider.showValue(true);
        // 周围的 settingRow 已经渲染出标签；仅绘制值标题。
        slider.label("");
        return slider;
    }

    public static UiLabel readOnlyValue(UiTheme theme, String value) {
        UiLabel label = new UiLabel(value, UiTextRole.BODY).tone(UiTone.MUTED).singleLine()
                .align(TextAlignment.RIGHT);
        label.width(UiLayoutData.data().settings().controlWidth());
        return label;
    }

    public static UiCheckbox checkbox(UiStrings strings, UiTheme theme, String id, String labelKey, String descKey,
            boolean value, Consumer<Boolean> onChange, boolean enabled, String reasonKey) {
        String description = descKey == null ? "" : strings.text(descKey);
        if (!enabled && reasonKey != null) {
            String reason = strings.text(reasonKey);
            if (description.isEmpty()) {
                description = reason;
            } else if (!description.contains(reason)) {
                description = description + " \u2014 " + reason;
            }
        }
        UiCheckbox checkbox = new UiCheckbox(strings.text(labelKey), description, value, onChange);
        checkbox.id(id);
        checkbox.enabled(enabled, reasonKey == null ? "" : strings.text(reasonKey));
        if (!enabled) {
            checkbox.checked(value);
        }
        return checkbox;
    }

    public static void applySearchFilter(UiColumn content, String query, UiStrings strings, UiTheme theme) {
        if (query.isEmpty()) {
            return;
        }
        boolean any = false;
        for (UiNode child : new ArrayList<>(content.children())) {
            boolean match = containsText(child, query);
            child.visible(match);
            any |= match;
        }
        if (!any) {
            content.add(new UiLabel(strings.text("settings.no_matches"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).wrap(true));
        }
    }

    private static boolean containsText(UiNode node, String query) {
        if (node == null) {
            return false;
        }
        if (node.accessibilityLabel().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (UiNode child : node.children()) {
            if (containsText(child, query)) {
                return true;
            }
        }
        return false;
    }

    public static String formatScale(float value) {
        if (Math.abs(value - Math.round(value)) < 0.01f) {
            return Math.round(value) + "x";
        }
        return String.format(Locale.ROOT, "%.2fx", value);
    }
}
