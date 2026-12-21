package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.version.SemanticVersion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModDescriptorParserTest {

    @Test
    void parsesCompleteAndMinimalDescriptors() {
        parsesCompleteDescriptor();
        defaultsOptionalFields();
    }

    @Test
    void rejectsMalformedAndInvalidDescriptors() {
        rejectsUnknownRootField();
        rejectsUnknownDependencyField();
        rejectsMissingRequiredField();
        rejectsWrongTypes();
        rejectsMalformedJsonAndSchemaVersion();
        rejectsInvalidDependencyConstraintAndInvalidModId();
    }

    private void parsesCompleteDescriptor() {
        String json = TestMods.descriptorJson(
                "example.mod", "1.2.3", "example.Entry",
                List.of(TestMods.Dependency.of("core", ">=1.0.0 <2.0.0")),
                List.of(TestMods.Dependency.of("extra", "^0.3.0")));

        ModDescriptor descriptor = ModDescriptorParser.parse(json, "test-origin");

        assertEquals(ModDescriptor.CURRENT_SCHEMA_VERSION, descriptor.schemaVersion());
        assertEquals("example.mod", descriptor.id());
        assertEquals("example.mod fixture", descriptor.name());
        assertEquals(SemanticVersion.parse("1.2.3"), descriptor.version());
        assertEquals("test fixture", descriptor.description());
        assertEquals(List.of("example.Entry"), descriptor.entrypoints());
        assertEquals(1, descriptor.dependencies().size());
        assertEquals("core", descriptor.dependencies().get(0).modId());
        assertTrue(descriptor.dependencies().get(0).constraint().test(SemanticVersion.parse("1.4.0")));
        assertEquals("extra", descriptor.optionalDependencies().get(0).modId());
        assertTrue(descriptor.optionalDependencies().get(0).constraint().test(SemanticVersion.parse("0.3.9")));
    }

    private void defaultsOptionalFields() {
        String json = """
                {
                  "schemaVersion": 1,
                  "id": "minimal",
                  "name": "Minimal",
                  "version": "0.1.0",
                  "entrypoints": []
                }
                """;

        ModDescriptor descriptor = ModDescriptorParser.parse(json, "minimal.json");

        assertEquals("", descriptor.description());
        assertTrue(descriptor.entrypoints().isEmpty());
        assertTrue(descriptor.dependencies().isEmpty());
        assertTrue(descriptor.optionalDependencies().isEmpty());
    }

    private void rejectsUnknownRootField() {
        String json = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[],\"surprise\":true}";

        ModDescriptorException failure = assertThrows(
                ModDescriptorException.class, () -> ModDescriptorParser.parse(json, "unknown.json"));
        assertTrue(failure.getMessage().contains("unknown.json"));
        assertTrue(failure.getMessage().contains("unknown field 'surprise'"));
    }

    private void rejectsUnknownDependencyField() {
        String json = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[],\"dependencies\":[{\"id\":\"y\",\"version\":\"*\",\"optional\":true}]}";

        ModDescriptorException failure = assertThrows(
                ModDescriptorException.class, () -> ModDescriptorParser.parse(json, "dep.json"));
        assertTrue(failure.getMessage().contains("dependencies[0]"));
        assertTrue(failure.getMessage().contains("unknown field 'optional'"));
    }

    private void rejectsMissingRequiredField() {
        String json = "{\"schemaVersion\":1,\"id\":\"x\",\"version\":\"1.0.0\",\"entrypoints\":[]}";

        ModDescriptorException failure = assertThrows(
                ModDescriptorException.class, () -> ModDescriptorParser.parse(json, "missing.json"));
        assertTrue(failure.getMessage().contains("missing required field 'name'"));
    }

    private void rejectsWrongTypes() {
        String stringVersion = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":1,"
                + "\"entrypoints\":[]}";
        assertTrue(assertThrows(ModDescriptorException.class,
                () -> ModDescriptorParser.parse(stringVersion, "type.json")).getMessage().contains("'version' must be a string"));

        String entrypointsObject = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":{}}";
        assertTrue(assertThrows(ModDescriptorException.class,
                () -> ModDescriptorParser.parse(entrypointsObject, "array.json")).getMessage().contains("'entrypoints' must be an array"));

        String nonStringEntrypoint = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[42]}";
        assertTrue(assertThrows(ModDescriptorException.class,
                () -> ModDescriptorParser.parse(nonStringEntrypoint, "entry.json")).getMessage().contains("entrypoints[0]"));
    }

    private void rejectsMalformedJsonAndSchemaVersion() {
        assertThrows(ModDescriptorException.class, () -> ModDescriptorParser.parse("{not json", "broken.json"));
        assertThrows(ModDescriptorException.class, () -> ModDescriptorParser.parse("[]", "array-root.json"));

        String futureSchema = "{\"schemaVersion\":2,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[]}";
        ModDescriptorException failure = assertThrows(
                ModDescriptorException.class, () -> ModDescriptorParser.parse(futureSchema, "future.json"));
        assertTrue(failure.getMessage().contains("Unsupported mod descriptor schemaVersion 2"));
    }

    private void rejectsInvalidDependencyConstraintAndInvalidModId() {
        String badConstraint = "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[],\"dependencies\":[{\"id\":\"y\",\"version\":\">=\"}]}";
        assertTrue(assertThrows(ModDescriptorException.class,
                () -> ModDescriptorParser.parse(badConstraint, "constraint.json")).getMessage()
                .contains("invalid version constraint"));

        String badId = "{\"schemaVersion\":1,\"id\":\"Bad Id\",\"name\":\"X\",\"version\":\"1.0.0\","
                + "\"entrypoints\":[]}";
        assertTrue(assertThrows(ModDescriptorException.class,
                () -> ModDescriptorParser.parse(badId, "id.json")).getMessage().contains("Invalid mod id"));
    }
}
