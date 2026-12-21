package dev.modvoxel.client.resource;

import dev.modvoxel.api.resource.ResourceException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrictJsonTest {

    @Test
    void parsesStrictDocumentsAndTypedFields() {
        StrictJson.JsonValue value = StrictJson.parse("test:strict",
                "{\"name\":\"test\",\"number\":1,\"decimal\":0.5,\"flag\":true,"
                        + "\"colour\":\"#A1B2C3\",\"items\":[1,2]}");
        value.requireOnly("name", "number", "decimal", "flag", "colour", "items");
        assertEquals("test", value.field("name").string());
        assertEquals(1, value.field("number").integer());
        assertEquals(0.5f, value.field("decimal").decimal(), 1.0e-6f);
        assertTrue(value.field("flag").bool());
        assertEquals(0xA1B2C3, value.field("colour").color());
        assertEquals(2, value.field("items").array().size());
    }

    @Test
    void rejectsDuplicateTrailingMalformedNumbersAndIllegalTypes() {
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("test:duplicate", "{\"a\":1,\"a\":2}"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("test:trailing", "{\"a\":1} trailing"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("test:leadingZero", "{\"a\":01}"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("test:escape", "{\"a\":\"\\q\"}"));
        StrictJson.JsonValue value = StrictJson.parse("test:types", "{\"a\":1,\"b\":\"x\"}");
        assertThrows(IllegalStateException.class, () -> value.field("a").string());
        assertThrows(IllegalStateException.class, () -> value.field("b").integer());
        assertThrows(IllegalStateException.class, () -> value.field("missing"));
        assertThrows(IllegalStateException.class, () -> value.requireOnly("a"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("test:colour", "{\"a\":\"red\"}").field("a").color());
    }

    @Test
    void missingResourcesFailThroughClientResources() {
        assertThrows(ResourceException.class,
                () -> StrictJson.load("modvoxel:visual/missing.json"));
        assertThrows(ResourceException.class,
                () -> ClientResources.readUtf8("modvoxel:world/liquid/missing.json"));
    }

    @Test
    void conditionsSupportCompositionAndRejectUnknownOperatorsAndDuplicates() {
        StrictJson.JsonValue conditionJson = StrictJson.parse("test:condition",
                "{\"all\":[{\"tokens\":[\"red\",\"blue\"]},{\"not\":{\"token\":\"sand\"}}]}");
        ResourceCondition condition = ResourceCondition.parse(conditionJson, Set.of("dyePresent"));
        assertTrue(condition.matches("red_wool", Set.of("red", "wool"), name -> false));
        assertFalse(condition.matches("red_sand", Set.of("red", "sand"), name -> false));
        assertFalse(condition.matches("stone", Set.of("stone"), name -> false));

        StrictJson.JsonValue dyeJson = StrictJson.parse("test:condition", "{\"dyePresent\":true}");
        ResourceCondition dye = ResourceCondition.parse(dyeJson, Set.of("dyePresent"));
        assertTrue(dye.matches("anything", Set.of(), name -> "dyePresent".equals(name)));

        assertThrows(IllegalStateException.class,
                () -> ResourceCondition.parse(
                        StrictJson.parse("test:condition", "{\"unknown\":true}"), Set.of()));
        assertThrows(IllegalStateException.class,
                () -> ResourceCondition.parse(
                        StrictJson.parse("test:condition", "{\"tokens\":[\"red\",\"red\"]}"), Set.of()));
    }
}
