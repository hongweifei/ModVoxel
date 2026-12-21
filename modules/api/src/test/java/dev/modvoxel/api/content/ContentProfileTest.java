package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModMetadata;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.resource.ResourceSource;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.api.version.VersionConstraint;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentProfileTest {

    @Test
    void loadsBundledProfileWithTwentyThreePackagesAndTwentyTwoLoadableMods() {
        ContentProfile profile = ContentProfile.load();

        assertEquals("26.4.1", profile.target());
        assertEquals("Minecraft Java Edition 26.4.1", profile.displayName());
        assertEquals(SemanticVersion.parse("0.1.0"), profile.productVersion());
        assertEquals(ContentProfile.TargetStatus.MIGRATION, profile.status());
        assertEquals(23, profile.packages().size());
        assertEquals(22, profile.loadablePackages().size());
        assertEquals(1, profile.libraryPackages().size());
        ContentProfile.ContentPackage base = profile.findPackage("modvoxel.base").orElseThrow();
        assertEquals(ContentProfile.Kind.CORE, base.kind());
        assertEquals(ContentProfile.PackageStatus.PARTIAL, base.status());
        assertEquals(List.of("modvoxel.kit"), base.libraries());
        assertTrue(base.requires().isEmpty());
        ContentProfile.ContentPackage kit = profile.findPackage("modvoxel.kit").orElseThrow();
        assertEquals(ContentProfile.Kind.LIBRARY, kit.kind());
        assertEquals(ContentProfile.PackageStatus.COMPLETE, kit.status());
        assertEquals(List.of("library"), kit.contentScopes());
        assertEquals(ContentProfile.PackageStatus.PARTIAL,
                profile.findPackage("modvoxel.color").orElseThrow().status());
        assertTrue(profile.findPackage("modvoxel.deepfreeze").isPresent());
        assertTrue(profile.loadablePackages().stream().noneMatch(pkg -> pkg.id().equals("modvoxel.kit")));
    }

    @Test
    void parsesStrictProfileAndRejectsDuplicateUnknownMissingAndTypeErrors() {
        String valid = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of("modvoxel.kit")),
                packageJson("modvoxel.kit", "LIBRARY", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.base"), List.of("modvoxel.kit"))
        ));
        ContentProfile profile = ContentProfile.parse(valid, "test-profile");
        assertEquals("26.4.1", profile.target());
        assertEquals(3, profile.packages().size());
        assertEquals(2, profile.loadablePackages().size());
        assertEquals(List.of("modvoxel.base"),
                profile.findPackage("modvoxel.theme").orElseThrow().requires());

        String duplicate = valid.replaceFirst("\"schema\":1,", "\"schema\":1,\"schema\":1,");
        IllegalStateException duplicateFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(duplicate, "duplicate.json"));
        assertTrue(duplicateFailure.getMessage().contains("duplicate field 'schema'"));
        assertTrue(duplicateFailure.getMessage().contains("/schema"));

        String unknown = valid.replaceFirst("\"target\":\"26.4.1\",", "\"target\":\"26.4.1\",\"extra\":1,");
        IllegalStateException unknownFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(unknown, "unknown.json"));
        assertTrue(unknownFailure.getMessage().contains("unknown field(s): [extra]"));

        String missing = valid.replaceFirst("\"id\":\"modvoxel.theme\",", "");
        IllegalStateException missingFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(missing, "missing.json"));
        assertTrue(missingFailure.getMessage().contains("/packages/2"));
        assertTrue(missingFailure.getMessage().contains("missing field(s): [id]"));

        String wrongType = valid.replaceFirst("\"schema\":1,", "\"schema\":\"one\",");
        IllegalStateException typeFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(wrongType, "type.json"));
        assertTrue(typeFailure.getMessage().contains("/schema"));
        assertTrue(typeFailure.getMessage().contains("expected integer"));

        String badVersion = valid.replaceFirst("\"version\":\"0.1.0\"", "\"version\":\"bad\"");
        IllegalStateException versionFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(badVersion, "version.json"));
        assertTrue(versionFailure.getMessage().contains("invalid semantic version"));

        String unknownStatus = valid.replaceFirst("\"status\":\"migration\"", "\"status\":\"frozen\"");
        IllegalStateException statusFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(unknownStatus, "status.json"));
        assertTrue(statusFailure.getMessage().contains("unknown target status 'frozen'"));

        String packageStatus = valid.replaceFirst("\"status\":\"partial\"", "\"status\":\"half\"");
        IllegalStateException packageStatusFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(packageStatus, "package-status.json"));
        assertTrue(packageStatusFailure.getMessage().contains("unknown pack status 'half'"));
    }

    @Test
    void enforcesTargetStatusRulesOnSelectedPackages() {
        String completeWithPartial = "{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Complete\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"complete\",\"packages\":["
                + packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of())
                + "," + packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.base"), List.of())
                + "]}";
        IllegalStateException completeFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(completeWithPartial, "complete.json"));
        assertTrue(completeFailure.getMessage().contains("complete target cannot select non-complete THEME"));

        String migrationWithPlaceholder = "{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Migration\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"migration\",\"packages\":["
                + packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of())
                + "," + packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.base"), List.of(), "placeholder")
                + "]}";
        IllegalStateException migrationFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(migrationWithPlaceholder, "migration.json"));
        assertTrue(migrationFailure.getMessage().contains("migration target must not select placeholder THEME"));

        String complete = "{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Complete\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"complete\",\"packages\":["
                + packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of())
                + "," + packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.base"), List.of(), "complete")
                + "]}";
        assertEquals(ContentProfile.TargetStatus.COMPLETE,
                ContentProfile.parse(complete, "complete-ok.json").status());
    }

    @Test
    void rejectsBrokenReferencesLibrariesAndDependencyCycles() {
        String missingDependency = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.missing"), List.of())
        ));
        IllegalStateException missingFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(missingDependency, "missing-dep.json"));
        assertTrue(missingFailure.getMessage().contains("unknown package 'modvoxel.missing'"));
        assertTrue(missingFailure.getMessage().contains("/packages/1/requires/0"));

        String libraryAsRequires = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of("modvoxel.kit")),
                packageJson("modvoxel.kit", "LIBRARY", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.kit"), List.of())
        ));
        IllegalStateException libraryFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(libraryAsRequires, "library.json"));
        assertTrue(libraryFailure.getMessage().contains("must be listed in libraries"));

        String cycle = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.one", "THEME", "0.1.0", List.of("modvoxel.base", "modvoxel.two"), List.of()),
                packageJson("modvoxel.two", "THEME", "0.1.0", List.of("modvoxel.base", "modvoxel.one"), List.of())
        ));
        IllegalStateException cycleFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(cycle, "cycle.json"));
        assertTrue(cycleFailure.getMessage().contains("dependency cycle"));
        assertTrue(cycleFailure.getMessage().contains("/packages/1/requires"));

        String duplicatePackage = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of())
        ));
        IllegalStateException duplicateFailure = assertThrows(
                IllegalStateException.class, () -> ContentProfile.parse(duplicatePackage, "duplicate-pack.json"));
        assertTrue(duplicateFailure.getMessage().contains("duplicate package id 'modvoxel.base'"));
    }

    @Test
    void validatesLoadedPackagesAgainstProfileAndFailsOnMismatch() {
        ContentProfile profile = ContentProfile.parse(profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of("modvoxel.kit")),
                packageJson("modvoxel.kit", "LIBRARY", "0.1.0", List.of(), List.of()),
                packageJson("modvoxel.theme", "THEME", "0.1.0", List.of("modvoxel.base"), List.of("modvoxel.kit"))
        )), "validation.json");

        Map<String, SemanticVersion> loaded = new LinkedHashMap<>();
        loaded.put("modvoxel.base", SemanticVersion.parse("0.1.0"));
        loaded.put("modvoxel.theme", SemanticVersion.parse("0.1.0"));
        profile.validateLoadedPackages(loaded);

        List<ModDescriptor> descriptors = new ArrayList<>();
        descriptors.add(descriptor("modvoxel.base", "0.1.0"));
        descriptors.add(descriptor("modvoxel.theme", "0.1.0"));
        profile.validateLoadedMods(descriptors);

        Map<String, SemanticVersion> missing = new LinkedHashMap<>(loaded);
        missing.remove("modvoxel.theme");
        IllegalStateException missingFailure = assertThrows(
                IllegalStateException.class, () -> profile.validateLoadedPackages(missing));
        assertTrue(missingFailure.getMessage().contains("missing packages=[modvoxel.theme]"));

        Map<String, SemanticVersion> extra = new LinkedHashMap<>(loaded);
        extra.put("modvoxel.kit", SemanticVersion.parse("0.1.0"));
        IllegalStateException extraFailure = assertThrows(
                IllegalStateException.class, () -> profile.validateLoadedPackages(extra));
        assertTrue(extraFailure.getMessage().contains("unexpected packages=[modvoxel.kit]"));

        Map<String, SemanticVersion> mismatched = new LinkedHashMap<>(loaded);
        mismatched.put("modvoxel.theme", SemanticVersion.parse("0.2.0"));
        IllegalStateException mismatchFailure = assertThrows(
                IllegalStateException.class, () -> profile.validateLoadedPackages(mismatched));
        assertTrue(mismatchFailure.getMessage().contains("version mismatches=[modvoxel.theme (loaded 0.2.0, expected 0.1.0)]"));

        List<ModDescriptor> duplicate = List.of(descriptor("modvoxel.base", "0.1.0"), descriptor("modvoxel.base", "0.1.0"));
        IllegalStateException duplicateFailure = assertThrows(
                IllegalStateException.class, () -> profile.validateLoadedMods(duplicate));
        assertTrue(duplicateFailure.getMessage().contains("duplicate loaded mod id 'modvoxel.base'"));
    }

    @Test
    void loadsProfileThroughResourceManagerAndFailsFastOnMissingOrMalformedResource() {
        String valid = profileJson(List.of(
                packageJson("modvoxel.base", "CORE", "0.1.0", List.of(), List.of())
        ));
        ResourceLocation location = ContentProfile.RESOURCE;
        try (ResourceManager manager = resourceManager("profile-test", valid.getBytes(StandardCharsets.UTF_8))) {
            assertEquals("26.4.1", ContentProfile.load(manager, location).target());
        }

        try (ResourceManager manager = resourceManager("profile-empty", new byte[0])) {
            ResourceException malformed = assertThrows(
                    ResourceException.class, () -> ContentProfile.load(manager, location));
            assertEquals(location.toString(), malformed.resourceId());
            assertEquals("content-profile", malformed.source());
            assertInstanceOf(IllegalStateException.class, malformed.getCause());
        }

        ResourceManager missing = new ClasspathResourceManager(List.of(new ResourceSource() {
            @Override
            public String name() {
                return "profile-missing";
            }

            @Override
            public Optional<InputStream> open(ResourceLocation locationToOpen) {
                return Optional.empty();
            }
        }));
        try {
            ResourceException failure = assertThrows(
                    ResourceException.class, () -> ContentProfile.load(missing, location));
            assertEquals(location.toString(), failure.resourceId());
            assertTrue(failure.source().contains("profile-missing"));
        } finally {
            missing.close();
        }
    }

    private static ResourceManager resourceManager(String sourceName, byte[] content) {
        return new ClasspathResourceManager(List.of(new ResourceSource() {
            @Override
            public String name() {
                return sourceName;
            }

            @Override
            public Optional<InputStream> open(ResourceLocation location) {
                return location.equals(ContentProfile.RESOURCE)
                        ? Optional.of(new ByteArrayInputStream(content))
                        : Optional.empty();
            }
        }));
    }

    private static ModDescriptor descriptor(String id, String version) {
        return ModDescriptor.of(
                new ModMetadata(id, id, SemanticVersion.parse(version), "test"),
                List.of("test.Entry"),
                List.of(),
                List.of());
    }

    private static String profileJson(List<String> packages) {
        return "{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Test target\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"migration\",\"packages\":["
                + String.join(",", packages) + "]}";
    }

    private static String packageJson(
            String id,
            String kind,
            String version,
            List<String> requires,
            List<String> libraries) {
        String status = switch (kind) {
            case "LIBRARY" -> "complete";
            case "CORE" -> "partial";
            default -> "partial";
        };
        return packageJson(id, kind, version, requires, libraries, status);
    }

    private static String packageJson(
            String id,
            String kind,
            String version,
            List<String> requires,
            List<String> libraries,
            String status) {
        return "{\"id\":\"" + id + "\",\"kind\":\"" + kind + "\",\"status\":\"" + status
                + "\",\"version\":\"" + version
                + "\",\"requires\":" + jsonArray(requires)
                + ",\"libraries\":" + jsonArray(libraries)
                + ",\"contentScopes\":[\"test\"],\"originUpdates\":[\"1.0\"]}";
    }

    private static String jsonArray(List<String> values) {
        return "[" + values.stream().map(value -> "\"" + value + "\"").reduce((a, b) -> a + "," + b).orElse("") + "]";
    }
}
