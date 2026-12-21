package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.ClientResources;
import dev.modvoxel.client.ui.lang.UiFontCatalog;
import dev.modvoxel.client.ui.lang.UiStringCatalog;
import dev.modvoxel.client.ui.lang.UiTsvTable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiResourceCatalogTest {

    @Test
    void builtInThemesLoadCompleteResourcesAndPreserveSnapshotValues() {
        for (String resource : new String[] {"modvoxel:ui/themes/dark.json",
                "modvoxel:ui/themes/light.json", "modvoxel:ui/themes/high-contrast.json"}) {
            String json = ClientResources.readUtf8(resource);
            assertFalse(json.contains("\"extends\""), resource + " must be a complete standalone theme");
        }
        assertEquals(0x0F141C, UiTheme.DARK.palette().surface());
        assertEquals(0x0B0F16, UiTheme.DARK.palette().surfaceOverlay());
        assertEquals(0xFFC857, UiTheme.DARK.palette().accent());
        assertEquals(0x111923, UiTheme.DARK.palette().inputSurface());
        assertEquals(0xF2F5F9, UiTheme.LIGHT.palette().surface());
        assertEquals(0x0B5FA8, UiTheme.LIGHT.palette().accent());
        assertEquals(0xFFFFFF, UiTheme.LIGHT.palette().surfaceRaised());
        assertEquals(0x000000, UiTheme.HIGH_CONTRAST.palette().surface());
        assertEquals(0xFFE600, UiTheme.HIGH_CONTRAST.palette().accent());
        assertEquals(0x00FFFF, UiTheme.HIGH_CONTRAST.palette().focus());
        assertEquals(15.0f, UiTheme.HIGH_CONTRAST.typography().bodyPx());
        assertEquals(3.0f, UiTheme.HIGH_CONTRAST.borders().strong());
        assertEquals(0.78f, UiTheme.HIGH_CONTRAST.elevation().scrimAlpha());
        assertEquals(46.0f, UiTheme.HIGH_CONTRAST.controls().rowHeight());
        assertEquals(UiTheme.Easing.OUT_CUBIC, UiTheme.DARK.motion().easing());
        assertEquals(List.of(UiTheme.DARK, UiTheme.LIGHT, UiTheme.HIGH_CONTRAST), UiTheme.BUILT_IN);
        assertEquals(UiTheme.DARK, UiThemeLoader.loadBuiltIn("modvoxel:ui/themes/dark.json"));
        assertEquals(UiTheme.HIGH_CONTRAST, UiThemeLoader.loadBuiltIn("modvoxel:ui/themes/high-contrast.json"));
    }

    @Test
    void completeStandaloneThemeJsonDoesNotDependOnCodeDefaults() {
        String dark = ClientResources.readUtf8("modvoxel:ui/themes/dark.json");
        String custom = dark.replace("\"id\": \"dark\"", "\"id\": \"custom\"")
                .replace("\"accent\": \"#FFC857\"", "\"accent\": \"#123456\"");
        UiTheme theme = UiThemeLoader.parse(custom, name -> {
            throw new AssertionError("standalone theme must not resolve a base: " + name);
        });
        assertEquals("custom", theme.id());
        assertEquals(0x123456, theme.palette().accent());
        assertEquals(0x0F141C, theme.palette().surface());
        assertEquals(UiTheme.DARK.controls(), theme.controls());
    }

    @Test
    void themeResourcesFailFastOnMissingUnknownOrMalformedFields() {
        UiTestResources empty = new UiTestResources();
        assertThrows(ResourceException.class,
                () -> UiThemeLoader.loadBuiltIn(empty, "modvoxel:ui/themes/dark.json"));

        UiTestResources malformed = new UiTestResources().putUtf8(
                "modvoxel:ui/themes/bad.json", "{\"id\":\"bad\",\"dark\":true");
        assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.loadBuiltIn(malformed, "modvoxel:ui/themes/bad.json"));

        String dark = ClientResources.readUtf8("modvoxel:ui/themes/dark.json");
        String unknown = dark.replace("\"highContrast\": false,", "\"highContrast\": false, \"extra\": 1,");
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(unknown, name -> UiTheme.DARK));
        String missing = dark.replace("\"accent\": \"#FFC857\",", "");
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(missing, name -> UiTheme.DARK));
        String invalid = dark.replace("\"accent\": \"#FFC857\"", "\"accent\": \"#12345\"");
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(invalid, name -> UiTheme.DARK));
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(
                dark.replace("\"dark\": true", "\"dark\": \"yes\""), name -> UiTheme.DARK));
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(
                "{\"id\":\"bad\",\"extends\":\"dark\",\"palette\":{\"unknown\":1}}",
                name -> UiTheme.DARK));
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(
                "{\"id\":\"bad\",\"extends\":null}", name -> UiTheme.DARK));
        assertThrows(IllegalArgumentException.class, () -> UiThemeLoader.parse(
                "{\"id\":\"bad\",\"extends\":\"dark\",\"palette\":null}", name -> UiTheme.DARK));
    }

    @Test
    void defaultsResourceDrivesSettingsValuesAndBounds() {
        UiSettings settings = new UiSettings();
        assertEquals(6, settings.renderDistance());
        assertEquals(70.0f, settings.fov(), 1.0e-4f);
        assertTrue(settings.vsync());
        assertEquals(UiSettings.WindowMode.WINDOWED, settings.windowMode());
        assertEquals(1280, settings.resolutionWidth());
        assertEquals(720, settings.resolutionHeight());
        assertEquals(2, settings.particleLevel());
        assertFalse(settings.smoothLighting());
        assertEquals(UiTheme.DARK.id(), settings.themeId());
        assertEquals(UiStrings.ENGLISH, settings.languageCode());
        assertEquals(UiSettings.UI_SCALE_AUTO, settings.uiScale(), 1.0e-4f);
        assertEquals(0.8f, settings.masterVolume(), 1.0e-4f);
        assertEquals(0.6f, settings.musicVolume(), 1.0e-4f);
        assertEquals(0.8f, settings.effectsVolume(), 1.0e-4f);
        assertEquals(0.65f, settings.ambientVolume(), 1.0e-4f);
        assertEquals("OPENGL", settings.backendName());
        assertEquals(2, UiSettings.MIN_RENDER_DISTANCE);
        assertEquals(16, UiSettings.MAX_RENDER_DISTANCE);
        assertEquals(50.0f, UiSettings.MIN_FOV, 1.0e-4f);
        assertEquals(110.0f, UiSettings.MAX_FOV, 1.0e-4f);
        assertEquals(7680, UiSettings.MAX_RESOLUTION);
        assertEquals(1.0f, UiSettings.MIN_UI_SCALE, 1.0e-4f);
        assertEquals(3.0f, UiSettings.MAX_UI_SCALE, 1.0e-4f);
        assertArrayEquals(new float[] {0.0f, 1.0f, 1.5f, 2.0f, 3.0f}, UiSettings.UI_SCALE_PRESETS);

        String json = ClientResources.readUtf8(UiSettingsDefaults.RESOURCE);
        UiSettingsDefaults.Data fixture = UiSettingsDefaults.load(
                new UiTestResources().putUtf8(UiSettingsDefaults.RESOURCE, json));
        assertEquals(UiSettingsDefaults.data(), fixture);
        assertThrows(ResourceException.class,
                () -> UiSettingsDefaults.load(new UiTestResources()));
        assertThrows(IllegalArgumentException.class, () -> UiSettingsDefaults.parse("{"));
        assertThrows(IllegalArgumentException.class,
                () -> UiSettingsDefaults.parse("{\"defaults\":{},\"bounds\":{}}"));
        String unknown = json.replace("\"defaults\": {", "\"defaults\": { \"extra\": 1,");
        assertThrows(IllegalArgumentException.class, () -> UiSettingsDefaults.parse(unknown));
        String outOfBounds = json.replace("\"renderDistance\": 6", "\"renderDistance\": 99");
        assertThrows(IllegalArgumentException.class, () -> UiSettingsDefaults.parse(outOfBounds));
    }

    @Test
    void layoutResourceDrivesViewportBreakpointsAndSettingsDimensions() {
        assertEquals(640.0f, UiViewport.MIN_VIRTUAL_WIDTH);
        assertEquals(360.0f, UiViewport.MIN_VIRTUAL_HEIGHT);
        assertEquals(720.0f, UiViewport.COMPACT_MAX_WIDTH);
        assertEquals(1100.0f, UiViewport.REGULAR_MAX_WIDTH);
        assertEquals(4.0f, UiViewport.MAX_SCALE);
        assertEquals(1280.0f, UiViewport.TARGET_VIRTUAL_WIDTH);
        assertEquals(720.0f, UiViewport.TARGET_VIRTUAL_HEIGHT);
        assertEquals(1040.0f, UiLayoutData.data().settings().panelMaxWidth());
        assertEquals(760.0f, UiLayoutData.data().settings().panelMaxHeight());
        assertEquals(220.0f, UiLayoutData.data().settings().controlWidth());

        String json = ClientResources.readUtf8(UiLayoutData.RESOURCE);
        UiLayoutData fixture = UiLayoutData.load(
                new UiTestResources().putUtf8(UiLayoutData.RESOURCE, json));
        assertEquals(UiLayoutData.data().viewport(), fixture.viewport());
        assertEquals(UiLayoutData.data().settings(), fixture.settings());
        assertThrows(ResourceException.class, () -> UiLayoutData.load(new UiTestResources()));
        assertThrows(IllegalArgumentException.class, () -> UiLayoutData.parse("[]"));
        assertThrows(IllegalArgumentException.class,
                () -> UiLayoutData.parse(json.replace("\"maxScale\": 4.0", "\"maxScale\": 0")));
        assertThrows(IllegalArgumentException.class,
                () -> UiLayoutData.parse(json.replace("\"viewport\": {", "\"viewport\": { \"unknown\": 1,")));
    }

    @Test
    void languageCatalogUsesLanguagesTsvAndMatchingMessageTables() {
        assertEquals(List.of(
                new UiStrings.Language("en_us", "English", "English"),
                new UiStrings.Language("zh_cn", "\u7b80\u4f53\u4e2d\u6587", "Simplified Chinese")),
                UiStrings.LANGUAGES);
        assertTrue(UiStringCatalog.languages().stream().anyMatch(entry -> entry.code().equals("zh_cn")));

        UiTestResources resources = new UiTestResources()
                .putUtf8(UiStringCatalog.LANGUAGES_RESOURCE,
                        ClientResources.readUtf8(UiStringCatalog.LANGUAGES_RESOURCE))
                .putUtf8("modvoxel:ui/strings/en_us.tsv",
                        ClientResources.readUtf8("modvoxel:ui/strings/en_us.tsv"))
                .putUtf8("modvoxel:ui/strings/zh_cn.tsv",
                        ClientResources.readUtf8("modvoxel:ui/strings/zh_cn.tsv"));
        UiStringCatalog.Catalog catalog = UiStringCatalog.load(resources);
        assertEquals(2, catalog.languages().size());
        assertEquals(UiStrings.english().text("common.back"), catalog.messages().get("en_us").get("common.back"));
        assertEquals(UiStrings.simplifiedChinese().text("common.back"),
                catalog.messages().get("zh_cn").get("common.back"));

        assertThrows(ResourceException.class, () -> UiStringCatalog.load(new UiTestResources()));
        UiTestResources malformed = new UiTestResources()
                .putUtf8(UiStringCatalog.LANGUAGES_RESOURCE, "en_us\tEnglish\n");
        assertThrows(IllegalStateException.class, () -> UiStringCatalog.load(malformed));
        UiTestResources missingMessages = new UiTestResources()
                .putUtf8(UiStringCatalog.LANGUAGES_RESOURCE, "en_us\tEnglish\tEnglish\nfr_fr\tFran\u00e7ais\tFrench\n")
                .putUtf8("modvoxel:ui/strings/en_us.tsv", "common.back\tBack\n");
        assertThrows(ResourceException.class, () -> UiStringCatalog.load(missingMessages));
        UiTestResources missingEnglish = new UiTestResources()
                .putUtf8(UiStringCatalog.LANGUAGES_RESOURCE, "zh_cn\t\u7b80\u4f53\u4e2d\u6587\tSimplified Chinese\n")
                .putUtf8("modvoxel:ui/strings/zh_cn.tsv", "common.back\t\u8fd4\u56de\n");
        assertThrows(IllegalStateException.class, () -> UiStringCatalog.load(missingEnglish));
    }

    @Test
    void fontFamilyResourcesDrivePlatformDefaultsAndRejectMalformedData() {
        assertEquals(List.of("Microsoft YaHei UI", "Microsoft YaHei", "Noto Sans SC", "SimSun",
                "DengXian", "Microsoft JhengHei", "Yu Gothic", "Malgun Gothic", "Segoe UI", "Arial",
                "Dialog", "SansSerif"), UiFontCatalog.desktopFamilies());
        assertEquals(List.of("sans-serif"), UiFontCatalog.androidFamilies());
        assertEquals(List.of("Arial", "Dialog"), UiFontCatalog.parseFamilies("test", "# comment\n\nArial\nDialog\n"));
        assertThrows(ResourceException.class,
                () -> UiFontCatalog.loadFamilies(new UiTestResources(), "modvoxel:ui/fonts/missing.txt"));
        assertThrows(IllegalStateException.class, () -> UiFontCatalog.parseFamilies("test", "# only comment\n"));
        assertThrows(IllegalStateException.class, () -> UiFontCatalog.parseFamilies("test", "Arial\nArial\n"));
        assertThrows(IllegalStateException.class, () -> UiFontCatalog.parseFamilies("test", "Arial\tDialog\n"));
    }

    @Test
    void jsonResourceErrorsIncludeResourceIdAndFieldPath() {
        String dark = ClientResources.readUtf8("modvoxel:ui/themes/dark.json");
        String unknown = dark.replace("\"highContrast\": false,",
                "\"highContrast\": false,\n  \"extra\": 1,");
        UiTestResources themeResources = new UiTestResources()
                .putUtf8("modvoxel:ui/themes/bad.json", unknown);
        IllegalArgumentException unknownField = assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.loadBuiltIn(themeResources, "modvoxel:ui/themes/bad.json"));
        assertTrue(unknownField.getMessage().contains("modvoxel:ui/themes/bad.json"));
        assertTrue(unknownField.getMessage().contains("$.extra"));

        String badAccent = dark.replace("\"accent\": \"#FFC857\"", "\"accent\": 12.5");
        UiTestResources accentResources = new UiTestResources()
                .putUtf8("modvoxel:ui/themes/accent.json", badAccent);
        IllegalArgumentException accent = assertThrows(IllegalArgumentException.class,
                () -> UiThemeLoader.loadBuiltIn(accentResources, "modvoxel:ui/themes/accent.json"));
        assertTrue(accent.getMessage().contains("modvoxel:ui/themes/accent.json:"));
        assertTrue(accent.getMessage().contains("palette.accent"));

        String badDefaults = ClientResources.readUtf8(UiSettingsDefaults.RESOURCE)
                .replace("\"fov\": 70.0", "\"fov\": +70");
        IllegalArgumentException defaults = assertThrows(IllegalArgumentException.class,
                () -> UiSettingsDefaults.parse(badDefaults));
        assertTrue(defaults.getMessage().contains(UiSettingsDefaults.RESOURCE + ":"));
        assertTrue(defaults.getMessage().contains("$.defaults.fov"));

        String badLayout = ClientResources.readUtf8(UiLayoutData.RESOURCE)
                .replace("\"maxScale\": 4.0", "\"maxScale\": +4.0");
        IllegalArgumentException layout = assertThrows(IllegalArgumentException.class,
                () -> UiLayoutData.parse(badLayout));
        assertTrue(layout.getMessage().contains(UiLayoutData.RESOURCE + ":"));
        assertTrue(layout.getMessage().contains("$.viewport.maxScale"));
    }

    @Test
    void tsvParserSkipsBomBlankLinesAndRejectsWhitespaceOnlyKeys() {
        Map<String, String> parsed = UiTsvTable.parse("test", "\uFEFF# comment\n   \nkey\tvalue\nkey2\ta\tb\n");
        assertEquals(Map.of("key", "value", "key2", "a\tb"), parsed);
        assertThrows(IllegalStateException.class, () -> UiTsvTable.parse("test", " \tvalue\n"));
        assertThrows(IllegalStateException.class, () -> UiTsvTable.parse("test", "key\tvalue\nkey\tother\n"));
    }

    @Test
    void bitmapFontLoadsGlyphTableFromResourceAndRejectsMalformedTables() {
        assertArrayEquals(new int[] {15, 17, 17, 15, 5, 9, 17}, BitmapFont.glyph('R'));
        assertArrayEquals(new int[] {14, 17, 17, 17, 17, 17, 14}, BitmapFont.glyph('o'));
        int[][] loaded = BitmapFont.loadGlyphTable(new UiTestResources().putUtf8(BitmapFont.GLYPH_RESOURCE,
                ClientResources.readUtf8(BitmapFont.GLYPH_RESOURCE)));
        for (char character = BitmapFont.FIRST_CHAR; character <= BitmapFont.LAST_CHAR; character++) {
            assertArrayEquals(BitmapFont.glyph(character), loaded[character], "glyph " + (int) character);
        }
        assertThrows(ResourceException.class,
                () -> BitmapFont.loadGlyphTable(new UiTestResources()));
        String table = ClientResources.readUtf8(BitmapFont.GLYPH_RESOURCE);
        String missing = table.replace("65\t01110/10001/10001/11111/10001/10001/10001\n", "");
        assertThrows(IllegalStateException.class, () -> BitmapFont.parseGlyphTable("test", missing));
        String invalidWidth = table.replace("65\t01110/", "65\t0111/");
        assertThrows(IllegalStateException.class, () -> BitmapFont.parseGlyphTable("test", invalidWidth));
        String invalidBits = table.replace("65\t01110/", "65\t01210/");
        assertThrows(IllegalStateException.class, () -> BitmapFont.parseGlyphTable("test", invalidBits));
        String outOfRange = table + "127\t00000/00000/00000/00000/00000/00000/00000\n";
        assertThrows(IllegalStateException.class, () -> BitmapFont.parseGlyphTable("test", outOfRange));
    }
}
