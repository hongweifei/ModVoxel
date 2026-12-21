package dev.modvoxel.desktop.session;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.ui.ModInfo;
import dev.modvoxel.client.ui.SettingsScreen;
import dev.modvoxel.client.ui.UiEnvironmentInfo;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiNames;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.desktop.config.ClientDefaults;
import dev.modvoxel.desktop.config.ClientSettingsStore;
import dev.modvoxel.render.BackendKind;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 拥有 UI 主机、持久化 {@link UiSettings}、窗口模式/视口同步、框架文本字段、toast 和会话演示元数据的 IME 候选几何图形。
 */
final class UiSession {

    private final SessionContext ctx;
    private boolean loadingSettings;
    private boolean savingSettings;
    private boolean lastUiTextFocus;
    private UiSettings.WindowMode appliedWindowMode;
    private int appliedResolutionWidth;
    private int appliedResolutionHeight;
    private boolean appliedVsync;
    private int lastSelectedSlot;

    boolean manualScreenshotPending;
    Path manualScreenshotPath;

    UiSession(SessionContext ctx) {
        this.ctx = ctx;
        ClientDefaults defaults = ClientDefaults.get();
        this.appliedResolutionWidth = defaults.windowWidth();
        this.appliedResolutionHeight = defaults.windowHeight();
        this.appliedWindowMode = UiSettings.WindowMode.valueOf(defaults.defaultWindowMode());
        this.appliedVsync = defaults.defaultVsync();
    }

    void prepareSettings() {
        ClientDefaults defaults = ClientDefaults.get();
        ctx.uiSettings = new UiSettings();
        ClientSettingsStore.applyDefaults(ctx.uiSettings);
        loadingSettings = true;
        ctx.settingsStore = !ctx.options.noConfig() && ctx.options.frames() == 0
                ? new ClientSettingsStore(ClientSettingsStore.defaultPath()) : null;
        boolean loaded = ctx.settingsStore != null && ctx.settingsStore.load(ctx.uiSettings);
        if (!loaded) {
            ctx.uiSettings.setThemeIdSilently(ctx.options.theme());
            ctx.uiSettings.setLanguageCodeSilently(ctx.options.language());
            ctx.uiSettings.setUiScaleSilently(ctx.options.uiScale());
            ctx.uiSettings.setVsyncSilently(ctx.options.vsync());
            ctx.uiSettings.setResolutionSilently(ctx.options.width(), ctx.options.height());
            ctx.uiSettings.setWindowModeSilently(UiSettings.WindowMode.valueOf(defaults.defaultWindowMode()));
        } else {
            if (!defaults.defaultTheme().equals(ctx.options.theme())) {
                ctx.uiSettings.setThemeIdSilently(ctx.options.theme());
            }
            if (!defaults.defaultLanguage().equals(ctx.options.language())) {
                ctx.uiSettings.setLanguageCodeSilently(ctx.options.language());
            }
            if (ctx.options.uiScale() != defaults.defaultUiScale()) {
                ctx.uiSettings.setUiScaleSilently(ctx.options.uiScale());
            }
            if (!ctx.options.vsync()) {
                ctx.uiSettings.setVsyncSilently(false);
            }
            if (ctx.options.width() != defaults.windowWidth()
                    || ctx.options.height() != defaults.windowHeight()) {
                ctx.uiSettings.setResolutionSilently(ctx.options.width(), ctx.options.height());
                ctx.uiSettings.setWindowModeSilently(UiSettings.WindowMode.valueOf(defaults.defaultWindowMode()));
            }
        }
        ctx.uiSettings.setBackendName(ctx.options.backend().name());
        if (!ctx.options.audioDevice().isEmpty()) {
            ctx.uiSettings.setAudioDeviceIdSilently(ctx.options.audioDevice());
        }
        loadingSettings = false;
    }

    void initUi() {
        ctx.sessionStartNanos = System.nanoTime();
        ctx.uiKeybindings = new UiKeybindings();
        ctx.player.setKeybindings(ctx.uiKeybindings);
        UiViewport viewport = UiViewport.auto(
                Math.max(0, ctx.window.framebufferWidth()), Math.max(0, ctx.window.framebufferHeight()),
                ctx.uiSettings.effectiveUiScale(), ctx.window.contentScale(), 0.0f, 0.0f, 0.0f, 0.0f);
        ctx.uiHost = new UiHost(UiTheme.byId(ctx.uiSettings.themeId()), viewport,
                UiStrings.of(ctx.uiSettings.languageCode()));
        ctx.uiHost.setTextRenderer(ctx.textRenderer);
        ctx.uiHost.setReducedMotion(ctx.uiSettings.reducedMotion());
        appliedVsync = ctx.uiSettings.vsync();
        appliedWindowMode = ctx.window.windowMode();
        appliedResolutionWidth = ctx.uiSettings.resolutionWidth();
        appliedResolutionHeight = ctx.uiSettings.resolutionHeight();
        ctx.window.setResizeListener(this::handleWindowResize);
        ctx.uiSettings.addListener(this::applyUiSettings);
        applyUiSettings();
        ctx.cursors.registerDefaultCursor();
        syncSelectedSlot();
    }

    void applyUiSettings() {
        if (ctx.uiHost == null) {
            return;
        }
        UiTheme target = UiTheme.byId(ctx.uiSettings.themeId());
        if (!ctx.uiHost.theme().id().equals(target.id())) {
            ctx.uiHost.setTheme(target);
        }
        UiStrings next = UiStrings.of(ctx.uiSettings.languageCode());
        if (!ctx.uiHost.strings().languageCode().equals(next.languageCode())) {
            ctx.uiHost.setStrings(next);
        }
        ctx.uiHost.setReducedMotion(ctx.uiSettings.reducedMotion());
        updateViewport();
        applyWindowSettings();
        if (ctx.player != null) {
            ctx.player.setFovDegrees(ctx.uiSettings.fov());
            ctx.player.setLookOptions(ctx.uiSettings.mouseSensitivity(), ctx.uiSettings.invertY());
        }
        ctx.audio.applySettings();
        if (ctx.window != null && ctx.backend != null && ctx.options.backend() != BackendKind.VULKAN
                && ctx.uiSettings.vsync() != appliedVsync) {
            appliedVsync = ctx.uiSettings.vsync();
            ctx.window.setVsync(ctx.uiSettings.vsync());
        }
        if (ctx.chunks != null && !ctx.closed
                && ctx.uiSettings.renderDistance() != ctx.chunks.renderDistance()) {
            ctx.chunks.close();
            ctx.chunks = new ChunkRenderer(ctx.device, ctx.runtime.world(), ctx.visuals,
                    ctx.uiSettings.renderDistance(), true);
        }
        if (!loadingSettings) {
            persistSettings();
        }
    }

    void persistSettings() {
        if (ctx.settingsStore == null || loadingSettings || savingSettings) {
            return;
        }
        savingSettings = true;
        try {
            ctx.settingsStore.save(ctx.uiSettings);
        } finally {
            savingSettings = false;
        }
    }

    private void applyWindowSettings() {
        if (ctx.window == null || ctx.uiHost == null) {
            return;
        }
        UiSettings.WindowMode mode = ctx.uiSettings.windowMode();
        int width = ctx.uiSettings.resolutionWidth();
        int height = ctx.uiSettings.resolutionHeight();
        boolean resolutionChanged = width != appliedResolutionWidth || height != appliedResolutionHeight;
        if (mode == appliedWindowMode
                && (mode == UiSettings.WindowMode.BORDERLESS || !resolutionChanged)) {
            return;
        }
        ClientWindow.WindowChangeResult result = ctx.window.applyWindowMode(mode, width, height);
        if (!result.success()) {
            loadingSettings = true;
            try {
                ctx.uiSettings.setWindowModeSilently(ctx.window.windowMode());
                ctx.uiSettings.setResolutionSilently(ctx.window.windowedWidth(), ctx.window.windowedHeight());
                appliedWindowMode = ctx.window.windowMode();
                appliedResolutionWidth = ctx.window.windowedWidth();
                appliedResolutionHeight = ctx.window.windowedHeight();
            } finally {
                loadingSettings = false;
            }
            if (result.message() != null && !result.message().isBlank()) {
                ctx.uiHost.toast(result.message(), UiTheme.Status.WARNING);
            }
            return;
        }
        appliedWindowMode = mode;
        appliedResolutionWidth = width;
        appliedResolutionHeight = height;
        handleWindowResize();
    }

    void handleWindowResize() {
        if (ctx.closed || ctx.window == null || ctx.uiHost == null) {
            return;
        }
        if (ctx.window.framebufferWidth() <= 0 || ctx.window.framebufferHeight() <= 0) {
            return;
        }
        updateViewport();
        if (ctx.signEditor.active()) {
            ctx.signEditor.onWindowResize();
        } else {
            updateUiPreeditRectangle();
        }
    }

    void updateViewport() {
        if (ctx.uiHost == null || ctx.window == null) {
            return;
        }
        UiViewport current = ctx.uiHost.viewport();
        UiViewport next = UiViewport.auto(
                Math.max(0, ctx.window.framebufferWidth()), Math.max(0, ctx.window.framebufferHeight()),
                ctx.uiSettings.effectiveUiScale(), ctx.window.contentScale(),
                current.safeLeft(), current.safeTop(), current.safeRight(), current.safeBottom());
        ctx.uiHost.setViewport(next);
    }

    void updateUiTextFocus() {
        if (ctx.signEditor.active()) {
            return;
        }
        boolean uiTextFocus = ctx.uiHost.topScreen() != null && ctx.uiHost.focusedTextInput();
        if (uiTextFocus != lastUiTextFocus) {
            lastUiTextFocus = uiTextFocus;
            updateUiPreeditRectangle();
        }
    }

    void updateUiPreeditRectangle() {
        if (ctx.signEditor.active() || ctx.window == null || ctx.uiHost == null
                || ctx.uiHost.topScreen() == null || !ctx.uiHost.focusedTextInput()) {
            return;
        }
        float[] caret = ctx.uiHost.focusedTextCaretRectangle();
        if (caret == null) {
            return;
        }
        ctx.window.setPreeditCursorRectangleFramebuffer(
                Math.round(caret[0]), Math.round(caret[1]),
                Math.max(1, Math.round(caret[2])), Math.max(1, Math.round(caret[3])));
    }

    boolean isWorldPaused() {
        if (ctx.signEditor.active()) {
            return true;
        }
        if (ctx.uiHost == null || ctx.uiHost.size() == 0) {
            return false;
        }
        return ctx.uiHost.isOpen("pause") || ctx.uiHost.isOpen("settings") || ctx.uiHost.isOpen("death")
                || ctx.uiHost.isOpen("loading") || ctx.uiHost.isOpen("title") || ctx.uiHost.isOpen("worlds")
                || ctx.uiHost.isOpen("disconnect");
    }

    void beginOverlayCursor() {
        if (ctx.uiHost.size() == 0) {
            ctx.returnCapture = ctx.window.isCaptured();
        }
        ctx.window.captureCursor(false);
        ctx.player.resetTargeting();
    }

    void enterGameplayFromMenu() {
        if (ctx.uiHost != null) {
            ctx.uiHost.clearScreens();
        }
        ctx.returnCapture = false;
        ctx.window.captureCursor(true);
        ctx.player.resetTargeting();
    }

    long playtimeSeconds() {
        return Math.max(0L, (System.nanoTime() - ctx.sessionStartNanos) / 1_000_000_000L);
    }

    static String formatPlaytime(long seconds) {
        long safe = Math.max(0L, seconds);
        return String.format(Locale.ROOT, "%02d:%02d:%02d", safe / 3600L, (safe % 3600L) / 60L, safe % 60L);
    }

    List<ModInfo> modInfos() {
        List<ModInfo> infos = new ArrayList<>();
        for (ModDescriptor descriptor : ctx.runtime.modDescriptors()) {
            List<String> dependencies = new ArrayList<>();
            for (dev.modvoxel.api.mod.ModDependency dependency : descriptor.dependencies()) {
                dependencies.add(dependency.modId() + " " + dependency.constraint());
            }
            infos.add(new ModInfo(descriptor.id(), descriptor.name(), descriptor.version().toString(),
                    descriptor.description(), dependencies, "Loaded (read-only)"));
        }
        return infos;
    }

    UiEnvironmentInfo environmentInfo() {
        return new UiEnvironmentInfo(
                SessionContext.CLIENT_VERSION,
                System.getProperty("java.version", "unknown"),
                ctx.options.backend().name(),
                ctx.rendererDescription,
                ctx.runtime.modDescriptors().size());
    }

    SettingsScreen createSettingsScreen(int initialTab) {
        return new SettingsScreen(ctx.uiSettings, ctx.uiKeybindings, modInfos(), environmentInfo(), initialTab, null,
                ctx.window == null ? dev.modvoxel.client.ui.UiWindowCapabilities.headless()
                        : ctx.window.windowCapabilities());
    }

    void syncSelectedSlot() {
        lastSelectedSlot = ctx.player.selectedSlot();
    }

    void updateToast(float deltaSeconds) {
        int selected = ctx.player.selectedSlot();
        if (selected != lastSelectedSlot) {
            lastSelectedSlot = selected;
            String name = ctx.player.selectedSlotName();
            if (!name.isEmpty()) {
                ItemStack stack = ctx.player.inventory().getStack(selected);
                Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
                ResourceLocation id = items.keyOf(stack.item()).map(key -> key.location())
                        .orElse(ResourceLocation.of("modvoxel", "unknown"));
                UiIcon icon = UiItemIcons.icon(stack, ctx.atlas, id);
                ctx.uiHost.toast(UiNames.display(name, ctx.uiSettings.languageCode()), UiTheme.Status.INFO,
                        ctx.uiHost.theme().motion().toastMs(), icon);
            }
        }
    }

    void showPickupToast(ItemStack picked) {
        if (picked.isEmpty() || ctx.uiHost == null) {
            return;
        }
        Registry<Item> itemRegistry = ctx.runtime.registries().registry(Registries.ITEM);
        ResourceLocation id = itemRegistry.keyOf(picked.item())
                .map(key -> key.location()).orElse(ResourceLocation.of("modvoxel", "unknown"));
        UiIcon icon = UiItemIcons.icon(picked, ctx.atlas, id);
        String name = UiNames.display(id, ctx.uiSettings.languageCode());
        ToastAccumulator.push(ctx.uiHost, ctx.uiHost.strings().format("toast.picked_up", name, picked.count()),
                UiTheme.Status.SUCCESS, icon);
    }

    /** 合并相同物品的快速拾取 Toast，因此堆栈不会向 Toast 列表发送垃圾邮件。 */
    private static final class ToastAccumulator {
        private static String lastMessage = "";
        private static long lastNanos;

        private ToastAccumulator() {
        }

        static void push(UiHost host, String message, UiTheme.Status status, UiIcon icon) {
            long now = System.nanoTime();
            boolean repeat = message.equals(lastMessage) && now - lastNanos < 900_000_000L;
            lastMessage = message;
            lastNanos = now;
            if (!repeat) {
                host.toast(message, status, host.theme().motion().toastMs(), icon);
            }
        }
    }
}
