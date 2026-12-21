package dev.modvoxel.network.server;

import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.resource.ResourceSource;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerDefaultsTest {

    @Test
    void serverDefaultsLoadStrictlyAndRejectInvalidResources() {
        ServerDefaults defaults = ServerDefaults.current();
        assertSame(defaults, ServerDefaults.current());
        assertEquals("127.0.0.1", defaults.bindHost());
        assertEquals("0.0.0.0", defaults.cliBindHost());
        assertEquals(25565, defaults.port());
        assertEquals(Path.of("mods"), defaults.modsDirectory());
        assertEquals(0L, defaults.seed());
        assertEquals(16, defaults.maxPlayers());
        assertEquals(4, defaults.chunkRadius());
        assertEquals("ModVoxel dedicated server", defaults.motd());
        assertEquals(5000L, defaults.keepaliveIntervalMillis());
        assertEquals(30000L, defaults.keepaliveTimeoutMillis());
        assertEquals(20, defaults.tickRate());

        ServerConfig config = ServerConfig.builder().build();
        assertEquals(defaults.bindHost(), config.bindHost());
        assertEquals(defaults.port(), config.port());
        assertEquals(defaults.modsDirectory(), config.modsDirectory());
        assertEquals(defaults.seed(), config.seed());
        assertNull(config.saveFile());
        assertEquals(defaults.maxPlayers(), config.maxPlayers());
        assertEquals(defaults.chunkRadius(), config.chunkRadius());
        assertEquals(defaults.motd(), config.motd());
        assertEquals(defaults.keepaliveIntervalMillis(), config.keepaliveIntervalMillis());
        assertEquals(defaults.keepaliveTimeoutMillis(), config.keepaliveTimeoutMillis());
        assertEquals(defaults.tickRate(), config.tickRate());
        assertEquals(50_000_000L, config.tickNanos());

        String resourceText = ClasspathResourceManager.core().readUtf8(ServerDefaults.RESOURCE);
        assertEquals(defaults, ServerDefaults.load(resources(resourceText)));

        ResourceException missing = assertThrows(
                ResourceException.class, () -> ServerDefaults.load(resources(null)));
        assertTrue(missing.getMessage().contains("modvoxel:network/server-defaults.json"),
                missing.getMessage());

        assertRejected(resourceText + "{}", "trailing");
        assertRejected(withExtraField(resourceText, "\"unknown\": 1"), "unknown field 'unknown'");
        assertRejected(withExtraField(resourceText, "\"port\": 25565"), "duplicate field 'port'");
        assertRejected(
                resourceText.replaceFirst("(?m)^\\s*\"port\"\\s*:\\s*\\d+,\\s*\\r?\\n", ""),
                "missing required field 'port'");
        assertRejected(
                resourceText.replace("\"port\": 25565", "\"port\": \"25565\""),
                "field 'port' must be an integer");
        assertRejected(
                resourceText.replace("\"port\": 25565", "\"port\": 70000"),
                "field 'port' must be in [0, 65535]");
        assertRejected(
                resourceText.replace("\"tickRate\": 20", "\"tickRate\": 0"),
                "field 'tickRate' must be in [1, 1000]");
        assertRejected(
                resourceText.replace("\"motd\": \"ModVoxel dedicated server\"", "\"motd\": 7"),
                "field 'motd' must be a string");
        assertRejected(
                resourceText.replace("\"keepaliveIntervalMillis\": 5000",
                        "\"keepaliveIntervalMillis\": -1"),
                "field 'keepaliveIntervalMillis' must be positive");
        assertRejected("[]", "root must be a JSON object");
        assertRejected("{\"bindHost\": }", "malformed JSON");
    }

    private static String withExtraField(String json, String field) {
        int closing = json.lastIndexOf('}');
        return json.substring(0, closing) + ",\n  " + field + "\n}";
    }

    private static ResourceManager resources(String text) {
        ResourceSource source = location -> location.equals(ServerDefaults.RESOURCE) && text != null
                ? Optional.of(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)))
                : Optional.empty();
        return new ClasspathResourceManager(List.of(source));
    }

    private static void assertRejected(String text, String expectedDetail) {
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class, () -> ServerDefaults.load(resources(text)));
        assertTrue(failure.getMessage().contains("modvoxel:network/server-defaults.json"),
                failure.getMessage());
        assertTrue(failure.getMessage().contains(expectedDetail), failure.getMessage());
    }
}
