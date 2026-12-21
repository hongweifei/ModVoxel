package dev.modvoxel.client.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiJsonTest {

    private static final String RESOURCE = "modvoxel:ui/test.json";

    @Test
    void parsesStrictValuesAndKeepsContainerOrder() {
        assertEquals(0L, UiJson.parse(RESOURCE, "0"));
        assertEquals(-42L, UiJson.parse(RESOURCE, "-42"));
        assertEquals(1.5d, UiJson.parse(RESOURCE, "1.5"));
        assertEquals(-2250.0d, UiJson.parse(RESOURCE, "-2.25e+3"));
        assertEquals(0.01d, UiJson.parse(RESOURCE, "1E-2"));
        assertEquals(Boolean.TRUE, UiJson.parse(RESOURCE, "true"));
        assertEquals(Boolean.FALSE, UiJson.parse(RESOURCE, "false"));
        assertEquals("line\nbreak", UiJson.parse(RESOURCE, "\"line\\nbreak\""));
        assertNull(UiJson.parse(RESOURCE, "null"));
        assertEquals(java.util.Arrays.asList(1L, null), UiJson.parse(RESOURCE, "[1, null]"));

        Map<String, Object> object = UiJson.object(
                RESOURCE, UiJson.parse(RESOURCE, "{\"b\": [1, 2], \"a\": {\"nested\": true}}"), "$");
        assertEquals(List.of("b", "a"), List.copyOf(object.keySet()));
        assertEquals(List.of(1L, 2L), object.get("b"));
    }

    @Test
    void rejectsUnescapedControlCharactersInStringsWithResourceAndPath() {
        String rawControl = "{\"label\": \"bad" + (char) 1 + "value\"}";
        IllegalArgumentException control = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, rawControl));
        assertTrue(control.getMessage().contains(RESOURCE));
        assertTrue(control.getMessage().contains("$.label"));
        assertTrue(control.getMessage().contains("Unescaped control character"));

        String rawTab = "{\"outer\": {\"label\": \"a\tb\"}}";
        IllegalArgumentException tab = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, rawTab));
        assertTrue(tab.getMessage().contains("$.outer.label"));

        String badUnicode = "{\"label\": \"\\u12G4\"}";
        IllegalArgumentException unicode = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, badUnicode));
        assertTrue(unicode.getMessage().contains(RESOURCE));
        assertTrue(unicode.getMessage().contains("$.label"));
    }

    @Test
    void rejectsNonStandardNumbersWithResourceAndPath() {
        for (String token : List.of("+1", ".5", "01", "-01", "1.", "1e", "1e+", "1e-", "NaN",
                "Infinity", "-Infinity", "9223372036854775808", "1e9999")) {
            IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                    () -> UiJson.parse(RESOURCE, "{\"n\": " + token + "}"), token);
            assertTrue(failure.getMessage().contains(RESOURCE), token);
            assertTrue(failure.getMessage().contains("$.n"), token + " -> " + failure.getMessage());
        }
    }

    @Test
    void rejectsDuplicateKeysTrailingContentAndNonJsonWhitespace() {
        IllegalArgumentException duplicate = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, "{\"outer\": {\"x\": 1, \"x\": 2}}"));
        assertTrue(duplicate.getMessage().contains(RESOURCE));
        assertTrue(duplicate.getMessage().contains("$.outer.x"));

        IllegalArgumentException trailing = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, "{\"a\": 1} trailing"));
        assertTrue(trailing.getMessage().contains(RESOURCE));
        assertTrue(trailing.getMessage().contains("$"));

        String nonJsonWhitespace = "{" + (char) 0x00A0 + "\"a\": 1}";
        IllegalArgumentException whitespace = assertThrows(IllegalArgumentException.class,
                () -> UiJson.parse(RESOURCE, nonJsonWhitespace));
        assertTrue(whitespace.getMessage().contains(RESOURCE));
    }

    @Test
    void semanticHelpersIncludeResourcePathInErrors() {
        Map<String, Object> root = UiJson.object(RESOURCE, UiJson.parse(RESOURCE, "{\"known\": 1}"), "$");
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                () -> UiJson.validateKeys(RESOURCE, root, "palette", new String[] {"accent"}));
        assertTrue(unknown.getMessage().contains(RESOURCE + ":"));
        assertTrue(unknown.getMessage().contains("$.palette.known"));

        IllegalArgumentException object = assertThrows(IllegalArgumentException.class,
                () -> UiJson.object(RESOURCE, List.of(), "$.palette"));
        assertTrue(object.getMessage().contains(RESOURCE + ":"));
        assertTrue(object.getMessage().contains("$.palette"));
    }
}
