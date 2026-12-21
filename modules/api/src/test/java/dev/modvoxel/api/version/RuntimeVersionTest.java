package dev.modvoxel.api.version;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.resource.ResourceSource;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeVersionTest {

    private static final ResourceLocation LOCATION = RuntimeVersion.RESOURCE;

    @Test
    void bundledRuntimeVersionRetainsProductVersion() {
        assertEquals("0.1.0", RuntimeVersion.text());
        assertEquals(SemanticVersion.parse("0.1.0"), RuntimeVersion.semantic());
    }

    @Test
    void loadsVersionPropertiesThroughResourceManager() {
        try (ResourceManager manager = manager("version-test", bytes("\uFEFF# product version\n\nversion = 1.2.3\n"))) {
            assertEquals(SemanticVersion.parse("1.2.3"), RuntimeVersion.load(manager, LOCATION));
        }
    }

    @Test
    void missingResourceFailsWithLocationAndSource() {
        ResourceManager missing = new ClasspathResourceManager(List.of(new ResourceSource() {
            @Override
            public String name() {
                return "version-missing";
            }

            @Override
            public Optional<InputStream> open(ResourceLocation location) {
                return Optional.empty();
            }
        }));
        try {
            ResourceException failure = assertThrows(
                    ResourceException.class, () -> RuntimeVersion.load(missing, LOCATION));
            assertEquals(LOCATION.toString(), failure.resourceId());
            assertTrue(failure.source().contains("version-missing"));
            assertTrue(failure.getMessage().contains(LOCATION.toString()));
        } finally {
            missing.close();
        }
    }

    @Test
    void invalidUtf8FailsWithLocationAndCause() {
        byte[] invalid = {(byte) 'v', (byte) '=', (byte) 0xC3, (byte) 0x28};
        try (ResourceManager manager = manager("version-bad-utf8", invalid)) {
            ResourceException failure = assertThrows(
                    ResourceException.class, () -> RuntimeVersion.load(manager, LOCATION));
            assertEquals(LOCATION.toString(), failure.resourceId());
            assertEquals("version-bad-utf8", failure.source());
            assertInstanceOf(CharacterCodingException.class, failure.getCause());
            assertTrue(failure.getMessage().contains(LOCATION.toString()));
        }
    }

    @Test
    void malformedVersionPropertiesFailWithLocationAndLine() {
        List<String> malformed = List.of(
                "",
                "other=1.2.3\n",
                "version\n",
                "version=\n",
                "version=1.2.3\nversion=1.2.4\n",
                "version=1.2.3=extra\n",
                "version=not-a-version\n");
        for (String text : malformed) {
            try (ResourceManager manager = manager("version-malformed", bytes(text))) {
                ResourceException failure = assertThrows(
                        ResourceException.class,
                        () -> RuntimeVersion.load(manager, LOCATION),
                        "Expected failure for: " + text);
                assertEquals(LOCATION.toString(), failure.resourceId(), "resource id for: " + text);
                assertTrue(failure.getMessage().contains(LOCATION.toString()), "location for: " + text);
                assertTrue(failure.getMessage().contains("line "), "line for: " + text);
            }
        }
    }

    private static ResourceManager manager(String sourceName, byte[] content) {
        return new ClasspathResourceManager(List.of(new ResourceSource() {
            @Override
            public String name() {
                return sourceName;
            }

            @Override
            public Optional<InputStream> open(ResourceLocation location) {
                return location.equals(LOCATION)
                        ? Optional.of(new ByteArrayInputStream(content))
                        : Optional.empty();
            }
        }));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
