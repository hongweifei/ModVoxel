package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.ui.internal.settings.SettingsControlsTab;
import dev.modvoxel.client.ui.internal.settings.SettingsInfoTabs;
import dev.modvoxel.client.ui.internal.settings.SettingsLayout;
import dev.modvoxel.client.ui.internal.settings.SettingsTabContext;
import dev.modvoxel.client.ui.internal.settings.SettingsVideoTab;
import dev.modvoxel.client.ui.widget.UiGlyphNode;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 选项卡式设置界面：视频、控件、音频、语言、辅助功能、模组和关于。每个控件都连接到 {@link UiSettings}/{@link UiKeybindings}；显示级别设置（主题、区域设置、比例、减少运动）立即应用于实时
 * {@link UiHost}，而引擎/窗口选项则由附加到 {@link UiSettings} 的桌面监听器应用。当前版本未公开的功能（全屏、粒子密度、平滑照明、字幕、运行时模组切换）明显被禁用，并有原因。音频音量滑块和静音实时应用于平台音频引擎。
 */
public final class SettingsScreen extends UiScreen {

    public static final int TAB_VIDEO = 0;
    public static final int TAB_CONTROLS = 1;
    public static final int TAB_AUDIO = 2;
    public static final int TAB_LANGUAGE = 3;
    public static final int TAB_ACCESSIBILITY = 4;
    public static final int TAB_MODS = 5;
    public static final int TAB_ABOUT = 6;
    public static final int TAB_COUNT = 7;

    private static final String[] TAB_KEYS = {
            "settings.tab.video", "settings.tab.controls", "settings.tab.audio",
            "settings.tab.language", "settings.tab.accessibility", "settings.tab.mods",
            "settings.tab.about"
    };
    private final UiSettings settings;
    private final UiKeybindings keybindings;
    private final List<ModInfo> mods;
    private final UiEnvironmentInfo environment;
    private final UiWindowCapabilities windowCapabilities;
    private final Runnable onClosed;
    private UiScrollView scrollView;
    private int builtTab = -1;
    private int selectedTab;
    private String capturingAction = "";
    private String keybindError = "";
    private TextField searchField;
    private String searchLanguage = "";
    private final SettingsTabContext tabContext = new SettingsTabContext() {
        @Override
        public UiHost host() {
            return SettingsScreen.this.host();
        }

        @Override
        public UiSettings settings() {
            return settings;
        }

        @Override
        public UiKeybindings keybindings() {
            return keybindings;
        }

        @Override
        public List<ModInfo> mods() {
            return mods;
        }

        @Override
        public UiEnvironmentInfo environment() {
            return environment;
        }

        @Override
        public UiWindowCapabilities windowCapabilities() {
            return windowCapabilities;
        }

        @Override
        public void rebuild() {
            SettingsScreen.this.rebuild();
        }

        @Override
        public void applyTheme() {
            SettingsScreen.this.applyTheme();
        }

        @Override
        public void applyViewport() {
            SettingsScreen.this.applyViewport();
        }

        @Override
        public String capturingAction() {
            return capturingAction;
        }

        @Override
        public String keybindError() {
            return keybindError;
        }

        @Override
        public void beginCapture(String actionId) {
            SettingsScreen.this.beginCapture(actionId);
        }

        @Override
        public void cancelCapture() {
            SettingsScreen.this.cancelCapture();
        }

        @Override
        public void finishCapture(String actionId, String keyName) {
            SettingsScreen.this.finishCapture(actionId, keyName);
        }
    };

    public SettingsScreen(
            UiSettings settings,
            UiKeybindings keybindings,
            List<ModInfo> mods,
            UiEnvironmentInfo environment,
            int initialTab,
            Runnable onClosed) {
        this(settings, keybindings, mods, environment, initialTab, onClosed, UiWindowCapabilities.headless());
    }

    public SettingsScreen(
            UiSettings settings,
            UiKeybindings keybindings,
            List<ModInfo> mods,
            UiEnvironmentInfo environment,
            int initialTab,
            Runnable onClosed,
            UiWindowCapabilities windowCapabilities) {
        super("settings");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.keybindings = Objects.requireNonNull(keybindings, "keybindings");
        this.mods = mods == null ? List.of() : List.copyOf(mods);
        this.environment = environment == null
                ? new UiEnvironmentInfo("", "", "", "", 0) : environment;
        this.windowCapabilities = windowCapabilities == null
                ? UiWindowCapabilities.headless() : windowCapabilities;
        this.onClosed = onClosed;
        this.selectedTab = Math.max(0, Math.min(TAB_COUNT - 1, initialTab));
    }

    public int selectedTab() {
        return selectedTab;
    }

    public String capturingAction() {
        return capturingAction;
    }

    public void selectTab(int index) {
        int clamped = Math.max(0, Math.min(TAB_COUNT - 1, index));
        if (clamped != selectedTab) {
            selectedTab = clamped;
            capturingAction = "";
            rebuild();
        }
    }

    @Override
    public String initialFocusId() {
        return "settings.tabs";
    }

    public String searchText() {
        return searchField == null ? "" : searchField.value();
    }

    /** 设置设置搜索查询并重建可见行（也由测试使用）。 */
    public void setSearchText(String query) {
        UiStrings strings = host() == null ? UiStrings.english() : host().strings();
        ensureSearchField(strings);
        searchField.editor().setText(query == null ? "" : query);
        searchField.editor().moveToEnd(false);
        rebuild();
    }

    private void ensureSearchField(UiStrings strings) {
        if (searchField == null || !searchLanguage.equals(strings.languageCode())) {
            String previous = searchField == null ? "" : searchField.value();
            searchField = new TextField("settings.search", previous, strings.text("settings.search.placeholder"), 48);
            searchLanguage = strings.languageCode();
        }
    }

    @Override
    public boolean opaque() {
        return true;
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawPageBackdrop(painter);
    }

    @Override
    public void onClose() {
        capturingAction = "";
        if (onClosed != null) {
            onClosed.run();
        }
    }

    @Override
    public boolean onBack() {
        if (!capturingAction.isEmpty()) {
            capturingAction = "";
            rebuild();
            return true;
        }
        return false;
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        float preservedScroll = scrollView != null && builtTab == selectedTab ? scrollView.scrollOffset() : 0.0f;
        UiLayoutData.Settings layout = UiLayoutData.data().settings();
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, layout.panelMaxWidth());
        float panelHeight = Math.min(viewport.virtualHeight() - margin * 2.0f, layout.panelMaxHeight());
        float padding = viewport.virtualWidth() < 720.0f ? theme.spacing().md() : theme.spacing().lg();
        float innerWidth = Math.max(0.0f, panelWidth - padding * 2.0f);

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(padding).gap(theme.spacing().sm());
        panel.width(panelWidth).height(Math.max(layout.panelMinHeight(), panelHeight));
        panel.id("settings.panel");

        ensureSearchField(strings);
        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        titleRow.add(new UiGlyphNode(UiGlyph.SETTINGS, 20.0f, 20.0f, UiTone.ACCENT));
        titleRow.add(new UiLabel(strings.text("settings.title"), UiTextRole.HEADING).singleLine());
        header.add(titleRow);
        header.add(UiSpacer.flexible());
        float searchWidth = Math.min(layout.searchMaxWidth(), Math.max(layout.searchMinWidth(),
                innerWidth * layout.searchWidthFraction()));
        UiRow searchRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        searchRow.width(searchWidth);
        searchRow.add(new UiGlyphNode(UiGlyph.SEARCH, 16.0f, 16.0f, UiTone.ACCENT));
        UiTextFieldWidget search = new UiTextFieldWidget(searchField);
        search.id("settings.search");
        search.grow(1.0f);
        search.onValueChanged(this::rebuild);
        searchRow.add(search);
        if (!searchField.value().isEmpty()) {
            UiButton clear = UiButton.icon("", strings.text("settings.search.clear"), () -> {
                searchField.editor().setText("");
                rebuild();
            }).glyph(UiGlyph.CLOSE);
            clear.id("settings.search.clear");
            searchRow.add(clear);
        }
        header.add(searchRow);
        UiButton back = UiButton.icon("", strings.text("common.back"), this::closeSelf).glyph(UiGlyph.CLOSE);
        back.id("settings.back");
        header.add(back);
        panel.add(header);

        String[] labels = new String[TAB_COUNT];
        for (int index = 0; index < TAB_COUNT; index++) {
            labels[index] = strings.text(TAB_KEYS[index]);
        }
        UiTabBar tabs = new UiTabBar(java.util.List.of(labels), selectedTab, this::selectTab);
        tabs.id("settings.tabs");
        panel.add(tabs);

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        scroll.padding(new UiInsets(theme.spacing().xs(), theme.spacing().xs(), theme.spacing().xs(), 0.0f));
        UiColumn content = switch (selectedTab) {
            case TAB_VIDEO -> SettingsVideoTab.build(tabContext, strings, theme);
            case TAB_CONTROLS -> SettingsControlsTab.build(tabContext, strings, theme);
            case TAB_AUDIO -> SettingsInfoTabs.buildAudio(tabContext, strings, theme);
            case TAB_LANGUAGE -> SettingsInfoTabs.buildLanguage(tabContext, strings, theme);
            case TAB_ACCESSIBILITY -> SettingsInfoTabs.buildAccessibility(tabContext, strings, theme);
            case TAB_MODS -> SettingsInfoTabs.buildMods(tabContext, strings, theme);
            default -> SettingsInfoTabs.buildAbout(tabContext, strings, theme);
        };
        content.crossAlign(UiAlign.STRETCH).gap(theme.spacing().md());
        SettingsLayout.applySearchFilter(content, searchField.value().trim().toLowerCase(Locale.ROOT), strings, theme);
        scroll.setContent(content);
        if (preservedScroll > 0.0f) {
            scroll.scrollToPending(preservedScroll);
        }
        scrollView = scroll;
        builtTab = selectedTab;
        panel.add(scroll);

        boolean shortViewport = viewport.virtualHeight() < 430.0f;
        UiRow footer = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER).wrap(true);
        if (!shortViewport) {
            footer.add(UiLabel.caption(strings.text("settings.footer")).singleLine());
            footer.add(UiSpacer.flexible());
        }
        UiButton reset = UiButton.secondary(strings.text("settings.reset"), this::resetDefaults).glyph(UiGlyph.REFRESH);
        reset.id("settings.reset");
        footer.add(reset);
        UiButton done = UiButton.primary(strings.text("common.done"), this::closeSelf);
        done.id("settings.done").width(140.0f);
        footer.add(done);
        panel.add(footer);

        root.add(panel);
        return root;
    }

    private void closeSelf() {
        if (host() != null) {
            host().pop();
        }
    }

    private void resetDefaults() {
        settings.resetDefaults();
        keybindings.resetDefaults();
        capturingAction = "";
        keybindError = "";
        if (host() != null) {
            host().toast(host().strings().text("settings.reset.done"), UiTheme.Status.SUCCESS);
        }
        rebuild();
    }

    private void beginCapture(String actionId) {
        capturingAction = actionId;
        keybindError = "";
        rebuild();
    }

    private void cancelCapture() {
        capturingAction = "";
        rebuild();
    }

    private void finishCapture(String actionId, String keyName) {
        UiStrings strings = host() == null ? UiStrings.english() : host().strings();
        java.util.Optional<UiKeybindings.Binding> conflict = keybindings.conflictingAction(actionId, keyName);
        if (conflict.isPresent()) {
            String other = strings.text(conflict.get().nameKey());
            keybindError = strings.format("settings.controls.conflict", UiKeybindings.displayName(keyName), other);
            capturingAction = "";
            if (host() != null) {
                host().toast(keybindError, UiTheme.Status.WARNING);
            }
            rebuild();
            return;
        }
        keybindError = "";
        keybindings.rebind(actionId, keyName);
        capturingAction = "";
        if (host() != null) {
            host().toast(strings.text("toast.setting_changed"), UiTheme.Status.SUCCESS);
        }
        rebuild();
    }

    // ------------------------------------------------------------------ 直播主申请

    private void applyTheme() {
        if (host() == null) {
            return;
        }
        UiTheme target;
        try {
            target = UiTheme.byId(settings.themeId());
        } catch (IllegalArgumentException unknown) {
            target = UiTheme.DARK;
        }
        if (!host().theme().id().equals(target.id())) {
            host().setTheme(target);
        }
    }

    private void applyViewport() {
        if (host() == null) {
            return;
        }
        UiViewport viewport = host().viewport();
        UiViewport updated = UiViewport.auto(
                viewport.framebufferWidth(), viewport.framebufferHeight(), settings.effectiveUiScale(),
                viewport.safeLeft(), viewport.safeTop(), viewport.safeRight(), viewport.safeBottom());
        host().setViewport(updated);
    }
}
