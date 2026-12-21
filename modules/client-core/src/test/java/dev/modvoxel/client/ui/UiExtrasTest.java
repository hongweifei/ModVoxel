package dev.modvoxel.client.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiExtrasTest {

    @Test
    void themeJsonDeepMergesOverridesAndHotReloads(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("midnight.json");
        Files.writeString(file, """
                {
                  "id": "midnight",
                  "extends": "dark",
                  "palette": { "accent": "#112233", "focus": "0x445566" },
                  "spacing": { "md": 14 },
                  "radii": { "md": 10 },
                  "borders": { "regular": 2.0 },
                  "typography": { "bodyPx": 15 },
                  "motion": { "normalMs": 180, "easing": "LINEAR" },
                  "controls": { "buttonHeight": 44 }
                }
                """, StandardCharsets.UTF_8);
        UiRegistry registry = new UiRegistry();
        List<UiTheme> loaded = UiThemeLoader.loadDirectory(directory, registry);
        assertEquals(1, loaded.size());
        UiTheme midnight = registry.theme("midnight").orElseThrow();
        assertEquals(0x112233, midnight.palette().accent());
        assertEquals(0x445566, midnight.palette().focus());
        assertEquals(UiTheme.DARK.palette().surface(), midnight.palette().surface(), "unmodified tokens inherit");
        assertEquals(14.0f, midnight.spacing().md());
        assertEquals(UiTheme.DARK.spacing().lg(), midnight.spacing().lg());
        assertEquals(10.0f, midnight.radii().md());
        assertEquals(2.0f, midnight.borders().regular());
        assertEquals(15.0f, midnight.typography().bodyPx());
        assertEquals(180, midnight.motion().normalMs());
        assertEquals(UiTheme.Easing.LINEAR, midnight.motion().easing());
        assertEquals(44.0f, midnight.controls().buttonHeight());
        assertEquals(0xFFC857, UiTheme.DARK.palette().accent(), "built-in base is untouched");

        // 编辑文件并重新加载：注册表替换了模组主题。
        Files.writeString(file, """
                { "id": "midnight", "extends": "dark", "palette": { "accent": "#ABCDEF" } }
                """, StandardCharsets.UTF_8);
        UiThemeLoader.loadDirectory(directory, registry);
        assertEquals(0xABCDEF, registry.theme("midnight").orElseThrow().palette().accent());
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.parse("{\"id\":\"bad\",\"palette\":{\"accent\":\"#12345\"}}", registry));
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.parse("{\"id\":\"bad\",\"extends\":\"missing\"}", registry));
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.parse("{\"id\":\"bad\",\"unknownFutureToken\":true}", registry));
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.parse("{\"id\":\"bad\",\"palette\":{\"mystery\":1}}", registry));
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.parse("{\"id\":\"bad\",\"motion\":{\"easing\":\"IN_OUT_CUBIC\",\"bogus\":1}}",
                        registry));
        Path invalid = directory.resolve("invalid.json");
        Files.writeString(invalid, "{\"id\":\"invalid\",\"controls\":{\"unknown\":1}}", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.loadDirectory(directory, registry));
    }

    @Test
    void settingsChatWorldPromptsAndKeybindingsWork() {
        pluralizationAndKeybindingConflictDetection();
        settingsSearchResetDefaultsAndKeybindConflict();
        chatHistoryAndCommandDescriptions();
        worldRenameAndDuplicatePromptFlows();
    }

    @Test
    void localizationDebugHistoryAndRegistryFacadeAreComplete() {
        newUiStringsAndItemNamesAreLocalizedInBothLanguages();
        debugHistoryParticlesAndDialogVariants();
        screenRegistryFacadeLayersAndIconRegistry();
    }

    private void pluralizationAndKeybindingConflictDetection() {
        UiStrings strings = UiStrings.english().withOverrides(Map.of(
                "blocks.one", "{0} block",
                "blocks.other", "{0} blocks"));
        assertEquals("1 block", strings.plural("blocks", 1));
        assertEquals("4 blocks", strings.plural("blocks", 4));
        assertEquals("plain", strings.plural("plain", 2));
        UiStrings args = UiStrings.english().withOverrides(Map.of(
                "items.other", "{0} items for {1}"));
        assertEquals("3 items for Alex", args.plural("items", 3, "Alex"));

        UiKeybindings bindings = new UiKeybindings();
        assertTrue(bindings.conflictingAction(UiKeybindings.FORWARD, "S").isPresent());
        assertEquals(UiKeybindings.BACK, bindings.conflictingAction(UiKeybindings.FORWARD, "s").orElseThrow().id());
        assertTrue(bindings.conflictingAction(UiKeybindings.FORWARD, "G").isEmpty());
        bindings.rebind(UiKeybindings.FORWARD, "G");
        assertTrue(bindings.conflictingAction(UiKeybindings.FORWARD, "G").isEmpty(),
                "an action never conflicts with itself");
        assertEquals(UiKeybindings.FORWARD,
                bindings.conflictingAction(UiKeybindings.BACK, "G").orElseThrow().id());
    }

    private void settingsSearchResetDefaultsAndKeybindConflict() {
        UiSettings settings = new UiSettings();
        UiKeybindings bindings = new UiKeybindings();
        settings.setFov(100.0f);
        settings.setRenderDistance(12);
        settings.setLanguageCode(UiStrings.SIMPLIFIED_CHINESE);
        bindings.rebind(UiKeybindings.FORWARD, "G");
        SettingsScreen screen = new SettingsScreen(settings, bindings, List.of(),
                new UiEnvironmentInfo("0.1.0", "25", "OPENGL", "Test GPU", 0),
                SettingsScreen.TAB_VIDEO, null);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);

        screen.setSearchText("field of view");
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().toLowerCase().contains("field of view")));
        assertFalse(host.accessibilityTree().stream().anyMatch(node -> node.label().toLowerCase().contains("render distance")));
        screen.setSearchText("no-such-setting-xyz");
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(
                node -> node.label().equals(UiStrings.english().text("settings.no_matches"))));
        screen.setSearchText("");
        draw(host);

        clickNode(host, "settings.reset");
        assertEquals(70.0f, settings.fov(), 1.0e-4f);
        assertEquals(6, settings.renderDistance());
        assertEquals(UiStrings.ENGLISH, settings.languageCode());
        assertEquals("W", bindings.key(UiKeybindings.FORWARD));

        screen.selectTab(SettingsScreen.TAB_CONTROLS);
        draw(host);
        clickNode(host, "keybind." + UiKeybindings.FORWARD);
        draw(host);
        rawKey(host, "S");
        draw(host);
        assertEquals("W", bindings.key(UiKeybindings.FORWARD), "conflicting rebind is rejected");
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().contains("S")
                && node.label().toLowerCase().contains("bound")));
    }

    private void chatHistoryAndCommandDescriptions() {
        ChatModel model = new ChatModel();
        model.registerCommand("time", "Shows world time");
        model.registerCommand("teleport", "Teleports the player");
        ChatScreen screen = new ChatScreen(model, null);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        type(host, "hello");
        key(host, UiKey.ENTER, false);
        type(host, "world");
        key(host, UiKey.ENTER, false);
        assertEquals(List.of("hello", "world"), model.sentHistory());

        key(host, UiKey.UP, false);
        assertEquals("world", screen.inputField().value());
        key(host, UiKey.UP, false);
        assertEquals("hello", screen.inputField().value());
        key(host, UiKey.DOWN, false);
        assertEquals("world", screen.inputField().value());
        key(host, UiKey.DOWN, false);
        assertEquals("", screen.inputField().value());

        type(host, "/ti");
        draw(host);
        assertTrue(host.accessibilityTree().stream().anyMatch(
                node -> node.label().contains("Shows world time")));
        key(host, UiKey.ENTER, false);
        assertEquals("/ti", model.sentHistory().get(model.sentHistory().size() - 1));
        screen.inputField().editor().setText("/help");
        key(host, UiKey.ENTER, false);
        assertTrue(model.messages().stream().anyMatch(message -> message.text().equals("/time \u2014 Shows world time")));
    }

    private void worldRenameAndDuplicatePromptFlows() {
        InMemoryWorlds access = new InMemoryWorlds(List.of(
                new WorldSave("Saved", 7L, 2048L, false, 1_700_000_000_000L, "Sandbox")));
        WorldSelectScreen screen = new WorldSelectScreen(access, null, null);
        UiHost host = host(960, 540);
        host.pushImmediate(screen);
        draw(host);
        assertNotNull(node(host, "world.rename.Saved"));
        assertNotNull(node(host, "world.duplicate.Saved"));

        clickNode(host, "world.rename.Saved");
        draw(host);
        assertTrue(host.topScreen() instanceof UiTextPromptDialog);
        UiTextPromptDialog rename = (UiTextPromptDialog) host.topScreen();
        rename.inputField().editor().setText("Renamed");
        clickNode(host, "dialog.confirm");
        draw(host);
        assertEquals("Renamed", access.renamed);
        assertTrue(access.list().stream().anyMatch(save -> save.name().equals("Renamed")));
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().equals("world.rename.Renamed")));

        clickNode(host, "world.duplicate.Renamed");
        draw(host);
        UiTextPromptDialog duplicate = (UiTextPromptDialog) host.topScreen();
        duplicate.inputField().editor().setText("Copy");
        clickNode(host, "dialog.confirm");
        draw(host);
        assertEquals("Copy", access.duplicated);
        assertEquals(2, access.list().size());
    }

    private void debugHistoryParticlesAndDialogVariants() {
        DebugHistory history = new DebugHistory();
        history.record(60.0, 16.0f, 12);
        history.record(30.0, 33.0f, 48);
        assertEquals(12, history.particlesAt(0));
        assertEquals(48, history.particlesAt(1));
        assertEquals(48, history.maxParticles());

        List<String> events = new ArrayList<>();
        DisconnectScreen disconnect = new DisconnectScreen("Lost connection", () -> events.add("title"),
                () -> events.add("retry"));
        UiHost host = host(960, 540);
        host.pushImmediate(disconnect);
        draw(host);
        clickNode(host, "disconnect.retry");
        assertEquals(List.of("retry"), events);

        DeathScreen death = new DeathScreen("00:01:00", "Fell from a high place",
                () -> events.add("respawn"), () -> events.add("death.title"));
        UiHost deathHost = host(960, 540);
        deathHost.pushImmediate(death);
        draw(deathHost);
        assertTrue(deathHost.accessibilityTree().stream().anyMatch(
                node -> node.label().contains("Fell from a high place")));
    }

    private void newUiStringsAndItemNamesAreLocalizedInBothLanguages() {
        UiStrings en = UiStrings.english();
        UiStrings zh = UiStrings.simplifiedChinese();
        for (String key : new String[] {"settings.video.window_mode", "settings.video.resolution",
                "settings.video.window_mode.borderless", "inv.recipe.search.placeholder",
                "inv.recipe.category.craftable", "inv.recipe.empty_filtered", "inv.footer.keys",
                "toast.window_mode_changed", "inv.tab.inventory", "inv.tab.crafting",
                "inv.tab.equipment", "inv.recipe_book", "inv.recipe.category",
                "inv.recipe.category.all", "inv.recipe.category.building",
                "inv.recipe.category.decoration", "inv.recipe.category.equipment",
                "inv.recipe.category.misc", "inv.recipe.prev", "inv.recipe.next",
                "inv.recipe_book.empty", "inv.recipe_book.tooltip", "inv.recipe.search.clear",
                "inv.result", "inv.storage", "inv.hotbar"}) {
            assertNotEquals(key, en.text(key), "English key missing: " + key);
            assertNotEquals(key, zh.text(key), "Chinese key missing: " + key);
            assertNotEquals(en.text(key), zh.text(key), "Chinese key should be translated: " + key);
            assertTrue(zh.text(key).matches(".*[\\u4e00-\\u9fff].*"), "Chinese label needs CJK text: " + key);
        }
        assertTrue(zh.format("inv.recipe.page", 1, 137).contains("\u9875"));
        assertFalse(zh.format("inv.recipe.page", 1, 137).contains("Page"));
        assertEquals("Page 1 / 137", en.format("inv.recipe.page", 1, 137));
        for (String key : new String[] {"inv.recipe.tooltip.result", "inv.recipe.tooltip.ingredients",
                "inv.recipe.tooltip.ingredient", "inv.recipe.tooltip.shaped",
                "inv.recipe.tooltip.shapeless", "inv.recipe.tooltip.hint"}) {
            assertNotEquals(key, en.text(key), "English recipe tooltip key missing: " + key);
            assertNotEquals(key, zh.text(key), "Chinese recipe tooltip key missing: " + key);
        }
        assertEquals("Oak Planks", UiNames.display("modvoxel.wood:oak_planks", "en_us"));
        assertEquals("\u6a61\u6728\u6728\u677f", UiNames.display("modvoxel.wood:oak_planks", "zh_cn"));
        assertEquals("\u5b89\u5c71\u5ca9\u697c\u68af", UiNames.display("modvoxel.stone:andesite_stairs", "zh_cn"));
        assertEquals("\u94c1\u7827", UiNames.display("modvoxel.workstations:anvil", "zh_cn"));
        assertEquals("\u7d2b\u6c34\u6676\u5757", UiNames.display("modvoxel.amethyst:amethyst_block", "zh_cn"));
        assertFalse(UiNames.display("samplemod:some_new_block", "en_us").contains(":"));
        String fallback = UiNames.display("samplemod:some_new_block", "zh_cn");
        assertFalse(fallback.contains(":"));
        assertTrue(fallback.endsWith("\u65b9\u5757"), "mixed fallback keeps translated tokens: " + fallback);
    }

    private void screenRegistryFacadeLayersAndIconRegistry() {
        UiRegistry registry = new UiRegistry();
        ScreenRegistry screens = registry.screenRegistry();
        dev.modvoxel.api.ResourceLocation id = dev.modvoxel.api.ResourceLocation.of("samplemod", "panel");
        screens.register(id, "samplemod.panel.title", true,
                host -> new UiModalDialog(id.toString(), "samplemod.panel.title") {
                    @Override
                    protected UiNode buildBody(UiStrings strings, UiTheme theme) {
                        return new UiLabel("Body", UiTextRole.BODY);
                    }

                    @Override
                    protected void addFooterActions(UiRow footer, UiStrings strings) {
                        footer.add(UiButton.primary("OK", this::onBack));
                    }
                });
        assertTrue(screens.contains(id));
        assertEquals(1, screens.descriptors().size());
        assertEquals(id, registry.screens().get(0).id());
        UiHost host = host(960, 540);
        assertTrue(screens.open(id, host));
        assertEquals(1, host.size());
        assertTrue(host.topScreen().modal());
        assertThrows(IllegalStateException.class,
                () -> screens.register(id, "samplemod.panel.title", true, h -> null));
        assertThrows(IllegalArgumentException.class,
                () -> screens.register(dev.modvoxel.api.ResourceLocation.of("modvoxel", "reserved"),
                        "title", false, h -> null));

        int previous = Integer.MIN_VALUE;
        for (UiLayer layer : UiLayer.values()) {
            assertTrue(layer.zIndex() > previous, "layers must be strictly ordered");
            previous = layer.zIndex();
        }

        UiIconRegistry icons = new UiIconRegistry();
        dev.modvoxel.api.ResourceLocation iconId = dev.modvoxel.api.ResourceLocation.of("samplemod", "gem");
        int[] generated = {0};
        icons.register(iconId, context -> {
            generated[0]++;
            return new UiIcon(1, 1, new int[] {0xFF44AAFF});
        });
        UiIcon first = icons.resolve(iconId, null);
        UiIcon second = icons.resolve(iconId, null);
        assertNotNull(first);
        assertEquals(first, second, "provider icons are cached");
        assertEquals(1, generated[0]);
        UiIcon replacement = new UiIcon(1, 1, new int[] {0xFFFF2244});
        icons.register(iconId, replacement);
        assertEquals(replacement, icons.resolve(iconId, null));
    }

}
