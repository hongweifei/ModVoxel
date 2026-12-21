package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.ModInfo;
import dev.modvoxel.client.ui.PauseScreen;
import dev.modvoxel.client.ui.SettingsScreen;
import dev.modvoxel.client.ui.TitleScreen;
import dev.modvoxel.client.ui.UiEnvironmentInfo;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.WorldAccess;
import dev.modvoxel.client.ui.WorldSave;
import dev.modvoxel.client.ui.WorldSelectScreen;
import dev.modvoxel.loader.ModContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 拥有暂停、标题、世界选择和设置界面导航和游戏菜单回调。 */
final class UiMenus {

    private final UiCoordinator ui;
    private final GameRenderer renderer;
    private final UiInventoryScreens inventory;

    UiMenus(UiCoordinator ui, GameRenderer renderer, UiInventoryScreens inventory) {
        this.ui = ui;
        this.renderer = renderer;
        this.inventory = inventory;
    }

    void openStartupScreenIfRequested() {
        String requested = ui.startupScreen;
        ui.startupScreen = null;
        if (requested == null || requested.isBlank() || ui.uiHost == null) {
            return;
        }
        switch (requested.toLowerCase(Locale.ROOT)) {
            case "title" -> openTitleScreen();
            case "worlds" -> {
                openTitleScreen();
                openWorldSelectScreen();
            }
            case "settings", "settings-video" -> openSettingsOverTitle(SettingsScreen.TAB_VIDEO);
            case "settings-controls" -> openSettingsOverTitle(SettingsScreen.TAB_CONTROLS);
            case "settings-audio" -> openSettingsOverTitle(SettingsScreen.TAB_AUDIO);
            case "settings-language" -> openSettingsOverTitle(SettingsScreen.TAB_LANGUAGE);
            case "settings-accessibility" -> openSettingsOverTitle(SettingsScreen.TAB_ACCESSIBILITY);
            case "settings-mods" -> openSettingsOverTitle(SettingsScreen.TAB_MODS);
            case "settings-about" -> openSettingsOverTitle(SettingsScreen.TAB_ABOUT);
            case "pause" -> requestPauseMenu();
            case "inventory" -> inventory.request();
            case "inventory-crafting" -> inventory.openTab(InventoryScreenView.TAB_CRAFTING);
            case "inventory-equipment" -> inventory.openTab(InventoryScreenView.TAB_EQUIPMENT);
            default -> Log.w(GameRenderer.TAG, "Unknown modvoxel.screen value: " + requested);
        }
    }

    void requestPauseMenu() {
        if (ui.uiHost == null || ui.uiHost.topScreen() != null) {
            return;
        }
        renderer.touchControls.cancel();
        resetTargeting();
        ui.uiHost.push(createPauseScreen());
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened pause menu");
    }

    void onGameplayScreenClosed() {
        resetTargeting();
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Closed modal screen");
    }

    private void openTitleScreen() {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || ui.uiHost.isOpen("title")
                || session.runtime == null || session.player == null) {
            return;
        }
        renderer.touchControls.cancel();
        session.player.resetTargeting();
        ui.uiHost.push(new TitleScreen(
                "world",
                session.runtime.world().seed(),
                session.runtime.mods().size(),
                RuntimeVersion.text(),
                this::enterGameplayFromMenu,
                this::openWorldSelectScreen,
                () -> openSettingsOverTitle(SettingsScreen.TAB_VIDEO),
                renderer::quitClient,
                this::toggleUiLanguage,
                this::cycleUiTheme));
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened title screen");
    }

    private void enterGameplayFromMenu() {
        if (ui.uiHost != null) {
            ui.uiHost.clearScreens();
        }
        ui.refreshModalState();
        ui.syncFrameworkTextInput();
        Log.i(GameRenderer.TAG, "Entered gameplay from menu");
    }

    private void openWorldSelectScreen() {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || ui.uiHost.isOpen("worlds") || session.runtime == null) {
            return;
        }
        renderer.touchControls.cancel();
        resetTargeting();
        ui.uiHost.push(new WorldSelectScreen(
                activeWorldAccess(), this::enterGameplayFromMenu, this::enterGameplayFromMenu));
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened world select screen");
    }

    private void openSettingsOverTitle(int initialTab) {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || session.runtime == null || session.player == null) {
            return;
        }
        if (!ui.uiHost.isOpen("title")) {
            openTitleScreen();
        }
        if (!ui.uiHost.isOpen("settings")) {
            ui.uiHost.push(createSettingsScreen(initialTab));
            ui.refreshModalState();
            Log.i(GameRenderer.TAG, "Opened settings screen tab=" + initialTab);
        }
    }

    private void toggleUiLanguage() {
        if (ui.uiSettings == null) {
            return;
        }
        String next = UiStrings.ENGLISH.equals(ui.uiSettings.languageCode())
                ? UiStrings.SIMPLIFIED_CHINESE : UiStrings.ENGLISH;
        ui.uiSettings.setLanguageCode(next);
    }

    private void cycleUiTheme() {
        if (ui.uiSettings == null) {
            return;
        }
        String current = ui.uiSettings.themeId();
        String next = UiTheme.DARK.id().equals(current) ? UiTheme.LIGHT.id()
                : (UiTheme.LIGHT.id().equals(current) ? UiTheme.HIGH_CONTRAST.id() : UiTheme.DARK.id());
        ui.uiSettings.setThemeId(next);
    }

    /**
     * {@code modvoxel.screen=worlds} 验证启动额外的只读世界访问权限。Android 拥有一个活动保存；破坏性/多世界突变会被拒绝并显示用户可见的消息，不会被静默忽略。
     */
    private WorldAccess activeWorldAccess() {
        return new WorldAccess() {
            @Override
            public List<WorldSave> list() {
                return List.of(current());
            }

            @Override
            public WorldSave current() {
                GameRuntime runtime = renderer.session.runtime;
                long seed = runtime == null ? 0L : runtime.world().seed();
                long size = 0L;
                long modified = 0L;
                try {
                    if (Files.isRegularFile(renderer.saveFile)) {
                        size = Files.size(renderer.saveFile);
                        modified = Files.getLastModifiedTime(renderer.saveFile).toMillis();
                    }
                } catch (IOException ignored) {
                    // 该行仍然以未知的大小/时间呈现。
                }
                return new WorldSave("world", seed, size, true, modified, "Android");
            }

            @Override
            public Result create(String name, long seed) {
                return Result.error("Creating additional worlds is not available on Android");
            }

            @Override
            public Result load(WorldSave save) {
                return Result.error("Loading another world requires restarting the Android client");
            }

            @Override
            public Result delete(WorldSave save) {
                return Result.error("The active world cannot be deleted");
            }
        };
    }

    private PauseScreen createPauseScreen() {
        return new PauseScreen(
                this::pauseInfo,
                this::onGameplayScreenClosed,
                () -> createSettingsScreen(SettingsScreen.TAB_VIDEO),
                () -> {
                    renderer.loop.manualScreenshotPending = true;
                    Log.i(GameRenderer.TAG, "Pause menu screenshot requested "
                            + renderer.manualScreenshotFile);
                },
                renderer::quitClient,
                renderer::quitClient,
                () -> {
                    AndroidPlayer player = renderer.session.player;
                    if (player != null) {
                        player.setFlying(!player.isFlying());
                    }
                });
    }

    private PauseScreen.PauseInfo pauseInfo() {
        ClientSession session = renderer.session;
        Vec3 position = session.player.feetPosition();
        long playtime = Math.max(0L, (System.nanoTime() - session.sessionStartNanos) / 1_000_000_000L);
        return new PauseScreen.PauseInfo(
                "ModVoxel",
                session.runtime.world().settings().seed(),
                position.x(), position.y(), position.z(),
                playtime,
                session.runtime.world().settings().dimensionId().toString(),
                renderer.gl.chunks == null ? 0 : renderer.gl.chunks.chunkCount(),
                session.player.isFlying());
    }

    private SettingsScreen createSettingsScreen(int initialTab) {
        return new SettingsScreen(
                ui.uiSettings, ui.uiKeybindings, modInfos(), environmentInfo(), initialTab, null);
    }

    private List<ModInfo> modInfos() {
        List<ModInfo> infos = new ArrayList<>();
        GameRuntime runtime = renderer.session.runtime;
        if (runtime != null) {
            for (ModContainer mod : runtime.mods().mods()) {
                var descriptor = mod.descriptor();
                infos.add(new ModInfo(
                        descriptor.id(), descriptor.name(),
                        descriptor.version().toString(), descriptor.description()));
            }
        }
        return infos;
    }

    private UiEnvironmentInfo environmentInfo() {
        GameRuntime runtime = renderer.session.runtime;
        var backend = renderer.gl.backend;
        String backendName = backend == null ? "OPENGL_ES" : backend.kind().name();
        String rendererName = backend == null ? "unknown" : backend.renderer();
        int mods = runtime == null ? 0 : runtime.mods().size();
        return new UiEnvironmentInfo(
                RuntimeVersion.text(),
                System.getProperty("java.version", "ART"),
                backendName,
                rendererName,
                mods);
    }

    private void resetTargeting() {
        AndroidPlayer player = renderer.session.player;
        if (player != null) {
            player.resetTargeting();
        }
    }
}
