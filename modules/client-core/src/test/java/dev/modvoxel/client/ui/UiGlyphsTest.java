package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.ClientResources;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiGlyphsTest {

    private static final String RESOURCE = UiGlyphCatalog.RESOURCE;

    @Test
    void catalogLoadsEveryGlyphWithDeclarativeCommands() {
        assertEquals(100.0f, UiGlyphCatalog.data().coordinateSize());
        assertEquals(43, UiGlyph.values().length);
        int commandCount = 0;
        for (UiGlyph glyph : UiGlyph.values()) {
            UiGlyphCatalog.Definition definition = UiGlyphCatalog.data().definition(glyph);
            assertNotNull(definition, glyph.name());
            assertTrue(definition.commandCount() > 0, glyph.name());
            commandCount += definition.commandCount();
        }
        assertEquals(158, commandCount);

        UiGlyphCatalog.Definition play = UiGlyphCatalog.data().definition(UiGlyph.PLAY);
        assertEquals(1, play.commandCount());
        UiGlyphCatalog.Command polygon = play.command(0);
        assertEquals(UiGlyphCatalog.Op.POLYGON, polygon.op());
        assertEquals(6, polygon.argCount());
        assertEquals(22.0f, polygon.arg(0));
        assertEquals(88.0f, polygon.arg(2));

        UiGlyphCatalog.Definition quit = UiGlyphCatalog.data().definition(UiGlyph.QUIT);
        assertEquals(UiGlyphCatalog.Op.RING, quit.command(0).op());
        assertEquals(6, quit.command(0).argCount());
        assertEquals(35.0f, quit.command(0).arg(4));
        assertEquals(325.0f, quit.command(0).arg(5));

        UiGlyphCatalog.Definition settings = UiGlyphCatalog.data().definition(UiGlyph.SETTINGS);
        assertEquals(10, settings.commandCount());
        assertEquals(UiGlyphCatalog.Op.RECT, settings.command(3).op());
        assertEquals(69.28427124023438f, settings.command(3).arg(0));
        assertEquals(87.28427124023438f, settings.command(3).arg(2));

        UiGlyphCatalog.Definition controls = UiGlyphCatalog.data().definition(UiGlyph.CONTROLS);
        assertEquals(12, controls.commandCount());
        UiGlyphCatalog.Command keyRow = controls.command(11);
        assertEquals(UiGlyphCatalog.Op.RECT, keyRow.op());
        assertEquals(32.0f, keyRow.arg(0));
        assertEquals(64.0f, keyRow.arg(1));
        assertEquals(68.0f, keyRow.arg(2));
        assertEquals(69.0f, keyRow.arg(3));
    }

    @Test
    void everyGlyphDrawsAndInvalidInputsAreNoOps() {
        UiViewport viewport = UiViewport.of(220, 220, 1.0f);
        UiRect bounds = new UiRect(10.0f, 20.0f, 50.0f, 40.0f);
        for (UiGlyph glyph : UiGlyph.values()) {
            UiCanvas canvas = new UiCanvas(220, 220);
            UiPainter painter = new UiPainter(canvas, null, UiTheme.DARK, viewport, UiStrings.english());
            UiGlyphs.draw(painter, glyph, bounds, 0x123456, 0.75f);
            assertTrue(canvas.toMeshData().indexCount() > 0, glyph.name());
        }

        UiCanvas empty = new UiCanvas(220, 220);
        UiPainter painter = new UiPainter(empty, null, UiTheme.DARK, viewport, UiStrings.english());
        UiGlyphs.draw(null, UiGlyph.PLAY, bounds, 0x123456, 1.0f);
        UiGlyphs.draw(painter, null, bounds, 0x123456, 1.0f);
        UiGlyphs.draw(painter, UiGlyph.PLAY, new UiRect(0.0f, 0.0f, 0.0f, 20.0f), 0x123456, 1.0f);
        UiGlyphs.draw(painter, UiGlyph.PLAY, bounds, 0x123456, 0.0f);
        assertEquals(0, empty.toMeshData().indexCount());
    }

    @Test
    void resourceRejectsMissingUnknownAndIllegalGlyphCommands() {
        String text = ClientResources.readUtf8(RESOURCE);

        IllegalArgumentException unknownCommand = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(text.replace(
                        "[\"polygon\", 22, 12, 88, 12, 12, 88]",
                        "[\"arc\", 22, 12, 88, 12, 12, 88]")));
        assertTrue(unknownCommand.getMessage().contains(RESOURCE + ":"));
        assertTrue(unknownCommand.getMessage().contains("$.glyphs.PLAY.commands[0]"));

        IllegalArgumentException arity = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(text.replace(
                        "[\"rect\", 20, 12, 36, 88]", "[\"rect\", 20, 12, 36]")));
        assertTrue(arity.getMessage().contains(RESOURCE + ":"));
        assertTrue(arity.getMessage().contains("$.glyphs.PAUSE.commands[0]"));

        IllegalArgumentException numberType = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(text.replace(
                        "[\"circle\", 36, 32, 14]", "[\"circle\", 36, \"wide\", 14]")));
        assertTrue(numberType.getMessage().contains("$.glyphs.MULTIPLAYER.commands[0]"));

        IllegalArgumentException radius = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(text.replace(
                        "[\"circle\", 36, 32, 14]", "[\"circle\", 36, 32, 0]")));
        assertTrue(radius.getMessage().contains("$.glyphs.MULTIPLAYER.commands[0]"));

        IllegalArgumentException box = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(text.replace(
                        "[\"rect\", 20, 12, 36, 88]", "[\"rect\", 36, 12, 20, 88]")));
        assertTrue(box.getMessage().contains("$.glyphs.PAUSE.commands[0]"));

        IllegalArgumentException missingGlyph = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse("{\"coordinateSize\": 100.0, \"glyphs\": {}}"));
        assertTrue(missingGlyph.getMessage().contains(RESOURCE + ":"));
        assertTrue(missingGlyph.getMessage().contains("$.glyphs.PLAY"));

        String unknownGlyphText = text.replace("\"glyphs\": {",
                "\"glyphs\": {\n    \"UNKNOWN\": {\"commands\": [[\"rect\", 1, 1, 2, 2]]},");
        IllegalArgumentException unknownGlyph = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(unknownGlyphText));
        assertTrue(unknownGlyph.getMessage().contains("$.glyphs.UNKNOWN"));

        IllegalArgumentException missingSize = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse("{\"glyphs\": {}}"));
        assertTrue(missingSize.getMessage().contains("$.coordinateSize"));

        IllegalArgumentException duplicate = assertThrows(IllegalArgumentException.class,
                () -> UiGlyphCatalog.parse(
                        "{\"coordinateSize\": 100, \"coordinateSize\": 100, \"glyphs\": {}}"));
        assertTrue(duplicate.getMessage().contains("$.coordinateSize"));
    }

    @Test
    void catalogCanLoadFromExplicitResourceAndFailsWhenResourceMissing() {
        String text = ClientResources.readUtf8(RESOURCE);
        UiGlyphCatalog loaded = UiGlyphCatalog.load(
                new UiTestResources().putUtf8(RESOURCE, text));
        assertEquals(UiGlyphCatalog.data().coordinateSize(), loaded.coordinateSize());
        for (UiGlyph glyph : UiGlyph.values()) {
            assertEquals(UiGlyphCatalog.data().definition(glyph).commandCount(),
                    loaded.definition(glyph).commandCount());
        }
        assertThrows(ResourceException.class, () -> UiGlyphCatalog.load(new UiTestResources()));
    }
}
