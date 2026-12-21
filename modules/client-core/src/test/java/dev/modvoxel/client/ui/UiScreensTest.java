package dev.modvoxel.client.ui;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.inventory.Inventory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiScreensTest {

    @Test
    void titleSettingsAndResponsiveLayoutsRespectActionsThemesAndCapabilities() {
        titleScreenActionsDisabledReasonAndResponsiveLayout();
        settingsTabsRenderAndApplyThemeLanguageKeybindings();
        settingsWindowModeAndResolutionFollowCapabilities();
        titleAndSettingsFitDesktopAndPhoneAspectRatios();
    }

    @Test
    void worldSelectPauseChatAndDisconnectFlows() {
        worldSelectListsCreatesLoadsAndDeletesWithConfirmation();
        pauseScreenExecutesActionsAndConfirmsQuit();
        pauseConfirmDialogCanBeOpenedProgrammaticallyAndCancelled();
        chatScreenSendsMessagesCompletesCommandsAndCloses();
        deathLoadingAndDisconnectScreens();
    }

    @Test
    void containerModelsAndScreensEnforceTransferAndSlotRules() {
        containerModelsEnforceTransferSplitShiftMoveAndFurnaceRestrictions();
        containerScreenRendersChestFurnaceAndUnsupportedShell();
    }

    private void titleScreenActionsDisabledReasonAndResponsiveLayout() {
        List<String> calls = new ArrayList<>();
        TitleScreen title = new TitleScreen("Alpha", 42L, 3, "1.0",
                () -> calls.add("play"), () -> calls.add("worlds"), () -> calls.add("settings"), () -> calls.add("quit"));
        UiHost host = host(960, 540);
        host.pushImmediate(title);
        UiMesh mesh = draw(host);
        assertTrue(mesh.solid().vertexCount() > 100);
        assertEquals("MODVOXEL", node(host, "title.wordmark").label());

        UiHost.AccessibilityNode multiplayer = node(host, "title.multiplayer");
        assertFalse(multiplayer.enabled());
        assertEquals(UiStrings.english().text("title.multiplayer.reason"), multiplayer.description());
        clickNode(host, "title.multiplayer");
        assertTrue(calls.isEmpty());
        clickNode(host, "title.play");
        assertEquals(List.of("play"), calls);
        clickNode(host, "title.worlds");
        assertEquals("worlds", calls.get(1));
        clickNode(host, "title.settings");
        assertEquals("settings", calls.get(2));

        UiHost compact = host(640, 360);
        compact.pushImmediate(new TitleScreen("Alpha", 42L, 3, "1.0", null, null, null, null));
        UiMesh compactMesh = draw(compact);
        assertTrue(compactMesh.solid().vertexCount() > 100);
        UiHost zh = host(1280, 720, UiTheme.HIGH_CONTRAST, UiStrings.simplifiedChinese());
        zh.pushImmediate(new TitleScreen("Alpha", 42L, 3, "1.0", null, null, null, null));
        assertTrue(draw(zh).solid().vertexCount() > 100);
        String zhPlayLabel = node(zh, "title.play").label();
        assertFalse(zhPlayLabel.equals(UiStrings.english().text("title.continue")));
        assertTrue(zhPlayLabel.contains("\u7ee7\u7eed") || zhPlayLabel.contains("\u5355\u4eba"));
    }

    private void worldSelectListsCreatesLoadsAndDeletesWithConfirmation() {
        InMemoryWorlds access = new InMemoryWorlds(List.of(new WorldSave("Saved", 7L, 2048L, false)));
        List<String> events = new ArrayList<>();
        WorldSelectScreen screen = new WorldSelectScreen(access, null, () -> events.add("entered"));
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().equals("world.load.Saved")));
        assertNotNull(node(host, "worlds.create"));

        // 加载现有的世界。
        clickNode(host, "world.load.Saved");
        assertEquals("Saved", access.loaded);
        assertEquals(List.of("entered"), events);

        // 空白名称将被拒绝并产生内联状态。
        UiHost createHost = host(960, 540);
        InMemoryWorlds createAccess = new InMemoryWorlds(List.of());
        WorldSelectScreen createScreen = new WorldSelectScreen(createAccess, null, () -> events.add("created"));
        createHost.pushImmediate(createScreen);
        draw(createHost);
        clickNode(createHost, "worlds.create");
        assertTrue(createScreen.statusError());
        assertFalse(createScreen.statusMessage().isEmpty());

        // 有效的种子+名称创建一个世界并输入它。
        createScreen.nameField().editor().setText("New World");
        createScreen.seedField().editor().setText("not-a-number");
        clickNode(createHost, "worlds.create");
        assertTrue(createScreen.statusError());
        createScreen.seedField().editor().setText("99");
        draw(createHost);
        clickNode(createHost, "worlds.create");
        assertFalse(createScreen.statusError());
        assertEquals("New World", createAccess.createdName);
        assertEquals(99L, createAccess.createdSeed);
        assertTrue(events.contains("created"));

        // 删除要求确认，然后删除保存并重建列表。
        UiHost deleteHost = host(960, 540);
        InMemoryWorlds deleteAccess = new InMemoryWorlds(List.of(new WorldSave("Trash", 1L, 10L, false)));
        WorldSelectScreen deleteScreen = new WorldSelectScreen(deleteAccess, null, null);
        deleteHost.pushImmediate(deleteScreen);
        draw(deleteHost);
        clickNode(deleteHost, "world.delete.Trash");
        draw(deleteHost);
        assertTrue(deleteHost.isOpen("worlds.delete.confirm"));
        clickNode(deleteHost, "dialog.confirm");
        draw(deleteHost);
        assertFalse(deleteHost.isOpen("worlds.delete.confirm"));
        assertEquals(List.of("Trash"), deleteAccess.deleted);

        // 当前活动世界无法删除。
        UiHost currentHost = host(960, 540);
        InMemoryWorlds currentAccess = new InMemoryWorlds(List.of(new WorldSave("Active", 5L, 100L, true)));
        currentHost.pushImmediate(new WorldSelectScreen(currentAccess, () -> {}, null));
        draw(currentHost);
        UiHost.AccessibilityNode activeDelete = node(currentHost, "world.delete.Active");
        assertFalse(activeDelete.enabled());

        // 紧凑的手机方面布局仍然呈现。
        UiHost compact = host(640, 360);
        compact.pushImmediate(new WorldSelectScreen(new InMemoryWorlds(List.of()), null, null));
        assertTrue(draw(compact).solid().vertexCount() > 20);
    }

    private void pauseScreenExecutesActionsAndConfirmsQuit() {
        List<String> log = new ArrayList<>();
        boolean[] flying = {false};
        PauseScreen screen = new PauseScreen(
                () -> new PauseScreen.PauseInfo("Alpha", 42L, 1.5, 64.0, -3.25, 3661L, "overworld", 12, flying[0]),
                () -> log.add("resume"),
                () -> new TestScreen("settings", () -> new UiLabel("Settings", UiTextRole.BODY)),
                () -> log.add("screenshot"),
                () -> log.add("save_quit"),
                () -> log.add("quit"),
                () -> {
                    flying[0] = !flying[0];
                    log.add("fly");
                });
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().contains("01:01:01")));

        clickNode(host, "pause.fly");
        draw(host);
        assertTrue(flying[0]);
        clickNode(host, "pause.screenshot");
        assertTrue(log.contains("screenshot"));
        clickNode(host, "pause.settings");
        draw(host);
        assertEquals("settings", host.topScreen().id());
        key(host, UiKey.ESCAPE, false);
        draw(host);
        assertEquals("pause", host.topScreen().id());

        clickNode(host, "pause.quit");
        draw(host);
        assertTrue(host.topScreen().modal());
        key(host, UiKey.ESCAPE, false);
        draw(host);
        assertEquals("pause", host.topScreen().id());
        assertFalse(log.contains("quit"));
        clickNode(host, "pause.quit");
        draw(host);
        clickNode(host, "dialog.confirm");
        draw(host);
        assertTrue(log.contains("quit"));
        assertTrue(host.screenIds().isEmpty());

        // 保存并退出运行回调并关闭暂停界面。
        UiHost saveHost = host(960, 540);
        List<String> saveLog = new ArrayList<>();
        saveHost.pushImmediate(new PauseScreen(
                () -> new PauseScreen.PauseInfo("A", 1L, 0, 0, 0, 0L, "overworld", 0, false),
                null, null, null, () -> saveLog.add("saved"), null, null));
        draw(saveHost);
        clickNode(saveHost, "pause.save_quit");
        assertEquals(List.of("saved"), saveLog);
        assertTrue(saveHost.screenIds().isEmpty());
    }

    private void settingsTabsRenderAndApplyThemeLanguageKeybindings() {
        UiSettings settings = new UiSettings();
        UiKeybindings keybindings = new UiKeybindings();
        List<ModInfo> mods = List.of(new ModInfo("samplemod", "Sample Mod", "1.2.3", "Example extension"));
        UiEnvironmentInfo env = new UiEnvironmentInfo("0.1.0", "25", "OPENGL", "Test GPU", 1);
        SettingsScreen screen = new SettingsScreen(settings, keybindings, mods, env, SettingsScreen.TAB_VIDEO, null);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        for (int tab = 0; tab < SettingsScreen.TAB_COUNT; tab++) {
            screen.selectTab(tab);
            UiMesh mesh = draw(host);
            assertTrue(mesh.solid().vertexCount() > 50, "tab " + tab + " should render");
            assertTrue(mesh.textPages().size() > 0, "tab " + tab + " should draw text");
        }
        assertNotNull(node(host, "settings.tabs"));

        // 视频选项卡控件通过共享设置模型应用。
        screen.selectTab(SettingsScreen.TAB_VIDEO);
        draw(host);
        settings.setThemeId("light");
        assertEquals("light", settings.themeId());
        settings.setThemeId(UiTheme.HIGH_CONTRAST.id());
        assertTrue(settings.isHighContrast());
        settings.setHighContrast(false);
        assertEquals("light", settings.themeId());

        // 控件选项卡：按键绑定捕获使用下一个非修饰键。
        screen.selectTab(SettingsScreen.TAB_CONTROLS);
        draw(host);
        clickNode(host, "keybind." + UiKeybindings.FORWARD);
        draw(host);
        assertEquals(UiKeybindings.FORWARD, screen.capturingAction());
        host.key(UiKeyEvent.raw("K", false, false, false));
        assertEquals("K", keybindings.key(UiKeybindings.FORWARD));
        assertEquals("", screen.capturingAction());
        draw(host);
        // Escape 取消主动捕获。
        clickNode(host, "keybind." + UiKeybindings.BACK);
        draw(host);
        assertEquals(UiKeybindings.BACK, screen.capturingAction());
        key(host, UiKey.ESCAPE, false);
        assertEquals("", screen.capturingAction());
        keybindings.resetDefaults();
        assertEquals("W", keybindings.key(UiKeybindings.FORWARD));

        // “辅助功能”选项卡：单击“高对比度”会将实时高对比度主题应用于主机。
        screen.selectTab(SettingsScreen.TAB_ACCESSIBILITY);
        draw(host);
        clickNode(host, "a11y.high_contrast");
        draw(host);
        assertEquals(UiTheme.HIGH_CONTRAST.id(), settings.themeId());
        assertEquals(UiTheme.HIGH_CONTRAST.id(), host.theme().id());
        clickNode(host, "a11y.reduced_motion");
        assertTrue(settings.reducedMotion());
        assertTrue(host.reducedMotion());

        // 语言设置钳制/规范化；主机字符串通过共享模型监听器更新。
        settings.addListener(() -> host.setStrings(UiStrings.of(settings.languageCode())));
        screen.selectTab(SettingsScreen.TAB_LANGUAGE);
        draw(host);
        settings.setLanguageCode("zh-CN");
        assertEquals(UiStrings.SIMPLIFIED_CHINESE, settings.languageCode());
        assertEquals(UiStrings.SIMPLIFIED_CHINESE, host.strings().languageCode());
        draw(host);
        settings.setUiScale(99.0f);
        assertEquals(UiSettings.MAX_UI_SCALE, settings.uiScale(), 1.0e-6f);
        settings.setRenderDistance(999);
        assertEquals(UiSettings.MAX_RENDER_DISTANCE, settings.renderDistance());
        settings.setFov(1.0f);
        assertEquals(UiSettings.MIN_FOV, settings.fov(), 1.0e-6f);
    }

    private void chatScreenSendsMessagesCompletesCommandsAndCloses() {
        ChatModel model = new ChatModel();
        boolean[] closed = {false};
        ChatScreen screen = new ChatScreen(model, () -> closed[0] = true);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        assertTrue(host.focusedTextInput());
        type(host, "hello world");
        draw(host);
        assertEquals("hello world", screen.inputField().value());
        key(host, UiKey.ENTER, false);
        draw(host);
        assertEquals(1, model.messages().size());
        assertEquals("You", model.messages().get(0).author());
        assertEquals("hello world", model.messages().get(0).text());
        assertEquals("", screen.inputField().value());
        assertTrue(host.focusedTextInput(), "input refocuses after sending");

        // /help 没有注册命令。
        type(host, "/help");
        key(host, UiKey.ENTER, false);
        draw(host);
        assertTrue(model.messages().stream().anyMatch(message -> message.system()
                && message.text().equals(UiStrings.english().text("chat.no_commands"))));

        // 注册命令提供建议和 Tab 补全。
        model.registerCommand("time");
        model.registerCommand("teleport");
        type(host, "/te");
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().equals("chat.suggestion.teleport")));
        key(host, UiKey.TAB, false);
        draw(host);
        assertEquals("/teleport ", screen.inputField().value());
        type(host, "x");
        draw(host);
        key(host, UiKey.ENTER, false);
        assertTrue(model.messages().stream().anyMatch(message -> message.text().contains("/teleport")));

        // 未知命令会产生错误消息；普通打字保持本地聊天。
        screen.inputField().editor().setText("/missing");
        key(host, UiKey.ENTER, false);
        assertTrue(model.messages().stream().anyMatch(message -> message.tone() == UiTheme.Status.DANGER));

        // Escape 关闭叠加层。
        key(host, UiKey.ESCAPE, false);
        assertTrue(closed[0]);
        assertEquals(0, host.size());
    }

    private void containerModelsEnforceTransferSplitShiftMoveAndFurnaceRestrictions() {
        Item stone = new Item(ItemSettings.builder().build());
        Item fuel = new Item(ItemSettings.builder().fuelTicks(200).build());
        Inventory chest = new Inventory(27);
        Inventory player = new Inventory(36);
        chest.setStack(0, ItemStack.of(stone, 20));
        player.setStack(9, ItemStack.of(fuel, 4));

        ContainerModel model = new ContainerModel(ContainerModel.Kind.CHEST, chest, player, null, null);
        assertTrue(model.clickPrimary(0, false, false));
        assertEquals(20, model.cursorStack().count());
        assertTrue(chest.getStack(0).isEmpty());
        assertTrue(model.clickPlayer(10, false, false));
        assertEquals(20, player.getStack(10).count());
        assertTrue(model.cursorStack().isEmpty());
        // 按住 Shift 键并单击可将整个堆栈从玩家存储移至箱子中。
        assertTrue(model.clickPlayer(10, false, true));
        assertTrue(player.getStack(10).isEmpty());
        assertEquals(20, chest.getStack(0).count());
        // 右键单击拆分需要 ceil(half) 并一次放置一个。
        assertTrue(model.clickPrimary(0, true, false));
        assertEquals(10, model.cursorStack().count());
        assertEquals(10, chest.getStack(0).count());
        assertTrue(model.clickPrimary(1, true, false));
        assertEquals(9, model.cursorStack().count());
        assertTrue(model.clickPrimary(1, true, true) == false || model.cursorStack().count() == 9);
        // 将剩余光标返回给玩家。
        ItemStack remainder = model.returnCursorToInventory();
        assertTrue(remainder.isEmpty());
        assertTrue(player.getStack(9).isEmpty() == false);

        Inventory furnace = new Inventory(3);
        Inventory furnacePlayer = new Inventory(36);
        furnacePlayer.setStack(9, ItemStack.of(fuel, 4));
        furnace.setStack(FurnaceBlockEntitySlots.INPUT, ItemStack.of(stone, 1));
        furnace.setStack(FurnaceBlockEntitySlots.FUEL, ItemStack.of(fuel, 2));
        furnace.setStack(FurnaceBlockEntitySlots.OUTPUT, ItemStack.of(stone, 3));
        ContainerModel.FurnaceProgress furnaceProgress = new ContainerModel.FurnaceProgress(100, 200, 30, 200);
        ContainerModel furnaceModel = new ContainerModel(ContainerModel.Kind.FURNACE, furnace, furnacePlayer, null,
                () -> furnaceProgress);
        // 玩家按住 Shift 键并单击，将燃料输送到匹配的燃料槽位中。
        assertTrue(furnaceModel.clickPlayer(9, false, true));
        assertTrue(furnacePlayer.getStack(9).isEmpty());
        assertEquals(6, furnace.getStack(FurnaceBlockEntitySlots.FUEL).count());
        // 可以从光标处获取输出，但从不接受光标的放置。
        assertTrue(furnaceModel.clickPrimary(FurnaceBlockEntitySlots.OUTPUT, false, false));
        assertEquals(3, furnaceModel.cursorStack().count());
        assertFalse(furnaceModel.clickPrimary(FurnaceBlockEntitySlots.OUTPUT, false, false));
        assertEquals(3, furnaceModel.cursorStack().count());
        furnaceModel.returnCursorToInventory();
        assertTrue(furnaceModel.cursorStack().isEmpty());
        assertEquals(0.5f, furnaceModel.progress().burnFraction(), 1.0e-4f);
        assertEquals(0.15f, furnaceModel.progress().cookFraction(), 1.0e-4f);
    }

    private void containerScreenRendersChestFurnaceAndUnsupportedShell() {
        Item stone = new Item(ItemSettings.builder().build());
        Item fuel = new Item(ItemSettings.builder().fuelTicks(200).build());
        Inventory chest = new Inventory(27);
        Inventory player = new Inventory(36);
        chest.setStack(0, ItemStack.of(stone, 20));
        player.setStack(9, ItemStack.of(fuel, 4));

        ContainerModel chestModel = new ContainerModel(ContainerModel.Kind.CHEST, chest, player, null, null);
        ContainerScreen chestScreen = new ContainerScreen("container.chest", "Block 1, 2, 3", chestModel, null, null);
        UiHost host = host(960, 540);
        host.pushImmediate(chestScreen);
        UiMesh mesh = draw(host);
        assertTrue(mesh.solid().vertexCount() > 100);
        clickNode(host, "cslot.primary.0");
        draw(host);
        assertEquals(20, chestModel.cursorStack().count());
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().startsWith("cslot.player.")));

        Inventory furnaceInv = new Inventory(3);
        furnaceInv.setStack(0, ItemStack.of(stone, 2));
        furnaceInv.setStack(1, ItemStack.of(fuel, 5));
        ContainerModel furnaceModel = new ContainerModel(ContainerModel.Kind.FURNACE, furnaceInv, player, null,
                () -> new ContainerModel.FurnaceProgress(120, 200, 90, 200));
        UiHost furnaceHost = host(1280, 720);
        furnaceHost.pushImmediate(new ContainerScreen("container.furnace", "Block 0, 0, -2",
                furnaceModel, null, null));
        UiMesh furnaceMesh = draw(furnaceHost, 1280, 720);
        assertTrue(furnaceMesh.solid().vertexCount() > 100);
        assertTrue(furnaceHost.accessibilityTree().stream().anyMatch(node -> node.id().equals("cslot.primary.2")));

        UiHost shellHost = host(960, 540);
        shellHost.pushImmediate(new ContainerScreen("container.title", "Block 0, 0, 0", null));
        UiMesh shell = draw(shellHost);
        assertTrue(shell.solid().vertexCount() > 20);
        assertTrue(shellHost.accessibilityTree().stream().anyMatch(
                node -> node.label().equals(UiStrings.english().text("container.unavailable"))));
        clickNode(shellHost, "container.close");
        assertTrue(shellHost.screenIds().isEmpty());
    }

    private void deathLoadingAndDisconnectScreens() {
        List<String> log = new ArrayList<>();
        DeathScreen death = new DeathScreen("00:01:02", () -> log.add("respawn"), () -> log.add("title"));
        UiHost host = host(960, 540);
        host.pushImmediate(death);
        assertTrue(draw(host).solid().vertexCount() > 50);
        key(host, UiKey.ESCAPE, false);
        assertEquals(List.of("respawn"), log);
        clickNode(host, "death.title");
        assertEquals(List.of("respawn", "title"), log);

        UiHost loadingHost = host(960, 540);
        LoadingScreen loading = new LoadingScreen(() -> new LoadingScreen.Progress(0.5f, 25, 50, "Loading"));
        loadingHost.pushImmediate(loading);
        UiMesh loadingMesh = draw(loadingHost);
        assertTrue(loadingMesh.solid().vertexCount() > 50);
        assertTrue(loadingHost.accessibilityTree().stream().anyMatch(node -> node.label().contains("50%")));

        UiHost errorHost = host(960, 540);
        errorHost.pushImmediate(new DisconnectScreen("Connection refused", () -> log.add("back")));
        draw(errorHost);
        assertTrue(errorHost.accessibilityTree().stream().anyMatch(node -> node.label().contains("Connection refused")));
        clickNode(errorHost, "disconnect.back");
        assertEquals(List.of("respawn", "title", "back"), log);
    }

    private void settingsWindowModeAndResolutionFollowCapabilities() {
        UiSettings settings = new UiSettings();
        UiKeybindings bindings = new UiKeybindings();
        UiEnvironmentInfo environment = new UiEnvironmentInfo("0.1.0", "25", "OPENGL", "Test GPU", 0);
        UiHost host = host(1280, 720);
        SettingsScreen screen = new SettingsScreen(settings, bindings, List.of(), environment,
                SettingsScreen.TAB_VIDEO, null, new UiWindowCapabilities(1920, 1080, true, true, true, ""));
        host.pushImmediate(screen);
        draw(host, 1280, 720);

        clickNode(host, "video.window_mode");
        key(host, UiKey.DOWN, false);
        key(host, UiKey.ENTER, false);
        assertEquals(UiSettings.WindowMode.BORDERLESS, settings.windowMode());
        clickNode(host, "video.window_mode");
        draw(host, 1280, 720);
        clickNode(host, "video.window_mode.option.2");
        assertEquals(UiSettings.WindowMode.FULLSCREEN, settings.windowMode());

        clickNode(host, "video.resolution");
        draw(host, 1280, 720);
        clickNode(host, "video.resolution.option.1");
        assertEquals(1600, settings.resolutionWidth());
        assertEquals(900, settings.resolutionHeight());

        clickNode(host, "video.theme");
        draw(host, 1280, 720);
        clickNode(host, "video.theme.option.1");
        assertEquals(UiTheme.LIGHT.id(), settings.themeId());
        assertEquals(UiTheme.LIGHT.id(), host.theme().id());

        clickNode(host, "video.ui_scale");
        draw(host, 1280, 720);
        clickNode(host, "video.ui_scale.option.2");
        assertEquals(1.5f, settings.uiScale(), 1.0e-4f);
        assertEquals(1.5f, host.viewport().scale(), 1.0e-4f);

        UiHost limitedHost = host(1280, 720);
        SettingsScreen limited = new SettingsScreen(settings, bindings, List.of(), environment,
                SettingsScreen.TAB_VIDEO, null, new UiWindowCapabilities(0, 0, false, false, false, "Headless test window"));
        limitedHost.pushImmediate(limited);
        draw(limitedHost, 1280, 720);
        UiHost.AccessibilityNode mode = node(limitedHost, "video.window_mode");
        assertFalse(mode.enabled());
        assertTrue(mode.description().contains("Headless test window"));
        UiHost.AccessibilityNode resolution = node(limitedHost, "video.resolution");
        assertFalse(resolution.enabled());
        assertTrue(resolution.description().contains("Headless test window"));
    }

    private void pauseConfirmDialogCanBeOpenedProgrammaticallyAndCancelled() {
        List<String> log = new ArrayList<>();
        PauseScreen screen = new PauseScreen(
                () -> new PauseScreen.PauseInfo("Alpha", 7L, 0, 0, 0, 0L, "overworld", 0, false),
                null, null, null, null, () -> log.add("quit"), null);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        screen.requestQuitConfirmation();
        draw(host);
        assertTrue(host.topScreen().modal());
        assertEquals("dialog.cancel", host.topScreen().initialFocusId());
        key(host, UiKey.ESCAPE, false);
        draw(host);
        assertEquals("pause", host.topScreen().id());
        assertFalse(log.contains("quit"));
        screen.requestQuitConfirmation();
        draw(host);
        clickNode(host, "dialog.confirm");
        assertTrue(log.contains("quit"));
        assertTrue(host.screenIds().isEmpty());
    }

    private void titleAndSettingsFitDesktopAndPhoneAspectRatios() {
        for (int[] size : new int[][] {{589, 1237}, {640, 360}, {960, 540}, {1280, 720},
                {1568, 1056}, {1920, 1080}, {2400, 1080}}) {
            UiHost host = new UiHost(UiTheme.DARK, UiViewport.auto(size[0], size[1], UiViewport.AUTO_SCALE),
                    UiStrings.english());
            host.setReducedMotion(true);
            host.setTextRenderer(renderer());
            host.pushImmediate(new TitleScreen("Phone", 1L, 1, "test", null, null, null, null));
            UiMesh mesh = draw(host);
            assertFalse(mesh.isEmpty(), "title at " + size[0] + "x" + size[1]);
            UiHost.AccessibilityNode play = node(host, "title.play");
            assertTrue(play.bounds().height() >= 44.0f, "touch target height at " + size[0] + "x" + size[1]);
            assertTrue(play.bounds().y1() <= host.viewport().virtualHeight() + 0.5f);
            assertFalse(node(host, "title.multiplayer").enabled());
            host.clearScreens();

            UiSettings settings = new UiSettings();
            SettingsScreen screen = new SettingsScreen(settings, new UiKeybindings(), List.of(),
                    new UiEnvironmentInfo("0.1.0", "25", "OPENGL", "Test GPU", 0),
                    SettingsScreen.TAB_VIDEO, null, UiWindowCapabilities.headless());
            host.pushImmediate(screen);
            assertFalse(draw(host).isEmpty(), "settings at " + size[0] + "x" + size[1]);
            assertTrue(node(host, "settings.done").bounds().height() >= 44.0f);
            host.clearScreens();

            WorldSelectScreen worlds = new WorldSelectScreen(new InMemoryWorlds(List.of(
                    new WorldSave("Audit World", 42L, 2048L, false, 1_700_000_000_000L, "Sandbox"))),
                    null, null);
            host.pushImmediate(worlds);
            assertFalse(draw(host).isEmpty(), "worlds at " + size[0] + "x" + size[1]);
            assertTrue(node(host, "world.load.Audit World").bounds().height() >= 44.0f);
            assertTrue(node(host, "worlds.create").bounds().height() >= 44.0f);
            host.clearScreens();

            PauseScreen pause = new PauseScreen(
                    () -> new PauseScreen.PauseInfo("Audit", 42L, 1, 2, 3, 60L, "overworld", 5, false),
                    null, null, null, null, null, null);
            host.pushImmediate(pause);
            assertFalse(draw(host).isEmpty(), "pause at " + size[0] + "x" + size[1]);
            pause.requestQuitConfirmation();
            assertFalse(draw(host).isEmpty(), "pause confirm at " + size[0] + "x" + size[1]);
            assertTrue(host.topScreen().modal());
            host.clearScreens();
        }
    }

    private static final class FurnaceBlockEntitySlots {
        static final int INPUT = 0;
        static final int FUEL = 1;
        static final int OUTPUT = 2;
    }

}
