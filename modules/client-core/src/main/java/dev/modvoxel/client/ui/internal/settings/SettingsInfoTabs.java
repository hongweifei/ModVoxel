package dev.modvoxel.client.ui.internal.settings;

import dev.modvoxel.client.ui.ModInfo;
import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPanel;
import dev.modvoxel.client.ui.UiRadioGroup;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiSeparator;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiSlider;
import dev.modvoxel.client.ui.UiSpacer;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;

import java.util.List;
import java.util.function.Consumer;

/** 音频、语言、辅助功能、模组和关于设置选项卡。 */
public final class SettingsInfoTabs {

    private SettingsInfoTabs() {
    }

    public static UiColumn buildAudio(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiSettings settings = ctx.settings();
        UiColumn content = new UiColumn(theme.spacing().md());
        content.add(new UiLabel(strings.text("settings.audio.desc"), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).wrap(true));
        content.add(audioSlider(strings, theme, "audio.master", "settings.audio.master",
                settings.masterVolume(), settings::setMasterVolume));
        content.add(audioSlider(strings, theme, "audio.music", "settings.audio.music",
                settings.musicVolume(), settings::setMusicVolume));
        content.add(audioSlider(strings, theme, "audio.effects", "settings.audio.effects",
                settings.effectsVolume(), settings::setEffectsVolume));
        content.add(audioSlider(strings, theme, "audio.ambient", "settings.audio.ambient",
                settings.ambientVolume(), settings::setAmbientVolume));
        content.add(SettingsLayout.checkbox(strings, theme, "audio.muted", "settings.audio.muted",
                "settings.audio.muted.desc", settings.audioMuted(), settings::setAudioMuted, true, null));
        return content;
    }

    private static UiNode audioSlider(UiStrings strings, UiTheme theme, String id, String labelKey,
            float value, Consumer<Float> setter) {
        UiSlider slider = new UiSlider(strings.text(labelKey), 0.0f, 1.0f, 0.05f, value, setter,
                v -> Math.round(v * 100.0f) + "%");
        slider.id(id);
        slider.width(220.0f);
        return SettingsLayout.settingRow(theme, strings.text(labelKey), "", slider);
    }

    public static UiColumn buildLanguage(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiSettings settings = ctx.settings();
        UiColumn content = new UiColumn(theme.spacing().md());
        content.add(new UiLabel(strings.text("settings.language.title"), UiTextRole.LABEL).tone(UiTone.MUTED));
        content.add(new UiLabel(strings.text("settings.language.desc"), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).wrap(true));
        List<UiStrings.Language> languages = UiStrings.LANGUAGES;
        List<String> labels = languages.stream().map(UiStrings.Language::nativeName).toList();
        int selected = 0;
        for (int index = 0; index < languages.size(); index++) {
            if (languages.get(index).code().equals(settings.languageCode())) {
                selected = index;
            }
        }
        UiRadioGroup group = new UiRadioGroup(labels, selected, index -> {
            UiStrings.Language language = languages.get(index);
            settings.setLanguageCode(language.code());
            UiStrings next = UiStrings.of(language.code());
            UiHost host = ctx.host();
            if (host != null) {
                if (!host.strings().languageCode().equals(next.languageCode())) {
                    host.setStrings(next);
                } else {
                    ctx.rebuild();
                }
                host.toast(host.strings().format("toast.language_changed", language.nativeName()),
                        UiTheme.Status.INFO);
            }
        });
        group.id("language.group");
        content.add(group);
        return content;
    }

    public static UiColumn buildAccessibility(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiSettings settings = ctx.settings();
        UiColumn content = new UiColumn(theme.spacing().md());
        content.add(SettingsLayout.settingRow(theme, strings.text("settings.a11y.scale"),
                strings.text("settings.a11y.scale.desc"),
                SettingsVideoTab.uiScaleDropdown(ctx, strings, "a11y.scale")));

        content.add(SettingsLayout.checkbox(strings, theme, "a11y.high_contrast",
                "settings.a11y.high_contrast", "settings.a11y.high_contrast.desc",
                settings.isHighContrast(), value -> {
                    settings.setHighContrast(value);
                    ctx.applyTheme();
                }, true, null));

        content.add(SettingsLayout.checkbox(strings, theme, "a11y.reduced_motion",
                "settings.a11y.reduced_motion", "settings.a11y.reduced_motion.desc",
                settings.reducedMotion(), value -> {
                    settings.setReducedMotion(value);
                    UiHost host = ctx.host();
                    if (host != null) {
                        host.setReducedMotion(value);
                    }
                }, true, null));

        content.add(SettingsLayout.checkbox(strings, theme, "a11y.subtitles", "settings.a11y.subtitles",
                "settings.a11y.subtitles.desc", settings.subtitles(), settings::setSubtitles, false,
                "settings.a11y.subtitles.desc"));
        return content;
    }

    public static UiColumn buildMods(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiColumn content = new UiColumn(theme.spacing().md());
        content.add(new UiLabel(strings.text("settings.mods.title"), UiTextRole.LABEL).tone(UiTone.MUTED));
        content.add(new UiLabel(strings.text("settings.mods.readonly"), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).wrap(true));
        List<ModInfo> mods = ctx.mods();
        if (mods.isEmpty()) {
            content.add(new UiLabel(strings.text("settings.mods.none"), UiTextRole.BODY).tone(UiTone.MUTED));
            return content;
        }
        for (ModInfo mod : mods) {
            UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(false).radius(UiPanel.Radius.SM)
                    .padding(theme.spacing().md()).gap(theme.spacing().xxs());
            UiRow titleRow = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
            titleRow.add(new UiLabel(mod.name(), UiTextRole.BODY).singleLine());
            titleRow.add(UiSpacer.flexible());
            titleRow.add(new UiLabel(strings.format("settings.mods.version", mod.version()), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
            card.add(titleRow);
            card.add(new UiLabel(strings.format("settings.mods.id", mod.id()), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
            if (!mod.state().isEmpty()) {
                card.add(new UiLabel(strings.format("settings.mods.state", mod.state()), UiTextRole.CAPTION)
                        .tone(UiTone.SUCCESS).singleLine());
            }
            if (!mod.description().isEmpty()) {
                card.add(new UiLabel(mod.description(), UiTextRole.CAPTION).tone(UiTone.DEFAULT).wrap(true));
            }
            if (!mod.dependencies().isEmpty()) {
                card.add(new UiLabel(strings.format("settings.mods.dependencies",
                        String.join(", ", mod.dependencies())), UiTextRole.CAPTION)
                        .tone(UiTone.MUTED).wrap(true));
            }
            content.add(card);
        }
        return content;
    }

    public static UiColumn buildAbout(SettingsTabContext ctx, UiStrings strings, UiTheme theme) {
        UiColumn content = new UiColumn(theme.spacing().md());
        content.add(new UiLabel(strings.text("about.title"), UiTextRole.LABEL).tone(UiTone.MUTED));
        content.add(SettingsLayout.settingRow(theme, strings.text("about.version"), "",
                SettingsLayout.readOnlyValue(theme, ctx.environment().clientVersion())));
        content.add(SettingsLayout.settingRow(theme, strings.text("about.jdk"), "",
                SettingsLayout.readOnlyValue(theme, ctx.environment().javaVersion())));
        content.add(SettingsLayout.settingRow(theme, strings.text("about.backend"), "",
                SettingsLayout.readOnlyValue(theme, ctx.environment().backend())));
        content.add(SettingsLayout.settingRow(theme, strings.text("about.gpu"), "",
                SettingsLayout.readOnlyValue(theme, ctx.environment().renderer())));
        content.add(SettingsLayout.settingRow(theme, strings.text("about.mods"), "",
                SettingsLayout.readOnlyValue(theme, Integer.toString(ctx.environment().loadedMods()))));
        content.add(UiSeparator.horizontal());
        content.add(new UiLabel(strings.text("about.licenses"), UiTextRole.LABEL).tone(UiTone.MUTED));
        UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(false).radius(UiPanel.Radius.SM)
                .padding(theme.spacing().md());
        card.add(new UiLabel(strings.text("about.licenses.body"), UiTextRole.CAPTION).wrap(true));
        content.add(card);
        return content;
    }
}
