package dev.modvoxel.client.ui.lang;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTsvTableTest {

    @Test
    void parsesCommentsBlankLinesBomAndLineEndings() {
        Map<String, String> entries = UiTsvTable.parse(
                "modvoxel:ui/test.tsv",
                "\uFEFF# comment\r\n\r\nfirst\tone\rsecond\ttwo\n");
        assertEquals(Map.of("first", "one", "second", "two"), entries);
    }

    @Test
    void rejectsMalformedEmptyKeyAndDuplicateRowsWithLocation() {
        IllegalStateException noTab = assertThrows(
                IllegalStateException.class,
                () -> UiTsvTable.parse("modvoxel:ui/test.tsv", "missing-tab"));
        assertTrue(noTab.getMessage().contains("modvoxel:ui/test.tsv:1"));

        IllegalStateException emptyKey = assertThrows(
                IllegalStateException.class,
                () -> UiTsvTable.parse("modvoxel:ui/test.tsv", "\tvalue"));
        assertTrue(emptyKey.getMessage().contains("modvoxel:ui/test.tsv:1"));

        IllegalStateException duplicate = assertThrows(
                IllegalStateException.class,
                () -> UiTsvTable.parse("modvoxel:ui/test.tsv", "key\tone\nkey\ttwo"));
        assertTrue(duplicate.getMessage().contains("Duplicate TSV key 'key'"));
        assertTrue(duplicate.getMessage().contains("modvoxel:ui/test.tsv:2"));
    }
}
