package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.ServerStatus;
import dev.modvoxel.network.protocol.Protocol;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DedicatedServerMainTest {

    @Test
    void cliParsingBootStatusAndGracefulStop() throws Exception {
        resourceDefaultsEnvironmentAndCliOverrides();
        parsesStrictOptionsAndRejectsInvalidArguments();
        mainBootsServesStatusAndSavesOnInterrupt();
    }

    private void resourceDefaultsEnvironmentAndCliOverrides() {
        ServerDefaults defaults = ServerDefaults.current();
        DedicatedServerMain.Parsed defaulted = DedicatedServerMain.parse(new String[0], Map.of());
        assertEquals(defaults.cliBindHost(), defaulted.bind());
        assertEquals(defaults.port(), defaulted.port());
        assertEquals(defaults.modsDirectory().toString(), defaulted.mods());
        assertEquals(defaults.seed(), defaulted.seed());
        assertEquals(defaults.maxPlayers(), defaulted.maxPlayers());
        assertEquals(defaults.chunkRadius(), defaulted.chunkRadius());
        assertEquals(defaults.motd(), defaulted.motd());
        assertEquals(defaults.keepaliveIntervalMillis(), defaulted.keepaliveIntervalMillis());
        assertEquals(defaults.keepaliveTimeoutMillis(), defaulted.keepaliveTimeoutMillis());
        assertEquals(defaults.tickRate(), defaulted.tickRate());

        Map<String, String> environment = new HashMap<>();
        environment.put("MODVOXEL_SERVER_BIND", "192.0.2.10");
        environment.put("MODVOXEL_SERVER_PORT", "12345");
        environment.put("MODVOXEL_SERVER_MODS", "env/mods");
        environment.put("MODVOXEL_SERVER_SEED", "77");
        environment.put("MODVOXEL_SERVER_SAVE", "env/world.mvxw");
        environment.put("MODVOXEL_SERVER_MAX_PLAYERS", "5");
        environment.put("MODVOXEL_SERVER_CHUNK_RADIUS", "2");
        environment.put("MODVOXEL_SERVER_MOTD", "Env MOTD");
        environment.put("MODVOXEL_SERVER_KEEPALIVE_INTERVAL_MS", "250");
        environment.put("MODVOXEL_SERVER_KEEPALIVE_TIMEOUT_MS", "1500");
        environment.put("MODVOXEL_SERVER_TICK_RATE", "30");
        DedicatedServerMain.Parsed fromEnvironment = DedicatedServerMain.parse(new String[0], environment);
        assertEquals("192.0.2.10", fromEnvironment.bind());
        assertEquals(12345, fromEnvironment.port());
        assertEquals("env/mods", fromEnvironment.mods());
        assertEquals(77L, fromEnvironment.seed());
        assertEquals("env/world.mvxw", fromEnvironment.save());
        assertEquals(5, fromEnvironment.maxPlayers());
        assertEquals(2, fromEnvironment.chunkRadius());
        assertEquals("Env MOTD", fromEnvironment.motd());
        assertEquals(250L, fromEnvironment.keepaliveIntervalMillis());
        assertEquals(1500L, fromEnvironment.keepaliveTimeoutMillis());
        assertEquals(30, fromEnvironment.tickRate());
        ServerConfig envConfig = fromEnvironment.toConfig();
        assertEquals("192.0.2.10", envConfig.bindHost());
        assertEquals(12345, envConfig.port());
        assertEquals("env/mods", envConfig.modsDirectory().toString().replace('\\', '/'));
        assertEquals(77L, envConfig.seed());
        assertEquals("env/world.mvxw", envConfig.saveFile().toString().replace('\\', '/'));
        assertEquals(5, envConfig.maxPlayers());
        assertEquals(2, envConfig.chunkRadius());
        assertEquals("Env MOTD", envConfig.motd());
        assertEquals(250L, envConfig.keepaliveIntervalMillis());
        assertEquals(1500L, envConfig.keepaliveTimeoutMillis());
        assertEquals(30, envConfig.tickRate());

        DedicatedServerMain.Parsed cliOverrides = DedicatedServerMain.parse(new String[] {
                "--port", "23456",
                "--motd", "CLI MOTD",
                "--tick-rate", "25"
        }, environment);
        assertEquals(23456, cliOverrides.port());
        assertEquals("CLI MOTD", cliOverrides.motd());
        assertEquals(25, cliOverrides.tickRate());
        assertEquals("192.0.2.10", cliOverrides.bind());
        assertEquals(5, cliOverrides.maxPlayers());

        assertThrows(IllegalArgumentException.class,
                () -> DedicatedServerMain.parse(new String[0], Map.of("MODVOXEL_SERVER_BIND", " ")));
        assertThrows(IllegalArgumentException.class,
                () -> DedicatedServerMain.parse(new String[0], Map.of("MODVOXEL_SERVER_PORT", "abc")));
        assertThrows(IllegalArgumentException.class,
                () -> DedicatedServerMain.parse(new String[0], Map.of("MODVOXEL_SERVER_PORT", "70000")).toConfig());
        assertThrows(IllegalArgumentException.class,
                () -> DedicatedServerMain.parse(new String[0], Map.of("MODVOXEL_SERVER_TICK_RATE", "0")).toConfig());
    }

    private void parsesStrictOptionsAndRejectsInvalidArguments() {
        DedicatedServerMain.Parsed parsed = DedicatedServerMain.parse(new String[] {
                "--bind", "127.0.0.1",
                "--port=0",
                "--mods", "some/mods",
                "--seed", "-42",
                "--save", "out/world.mvxw",
                "--max-players", "3",
                "--chunk-radius", "8",
                "--motd", "CLI test server",
                "--keepalive-interval-ms", "750",
                "--keepalive-timeout-ms", "2500",
                "--tick-rate", "25"
        });
        assertFalse(parsed.help());
        assertEquals("127.0.0.1", parsed.bind());
        assertEquals(0, parsed.port());
        assertEquals("some/mods", parsed.mods());
        assertEquals(-42L, parsed.seed());
        assertEquals("out/world.mvxw", parsed.save());
        assertEquals(3, parsed.maxPlayers());
        assertEquals(8, parsed.chunkRadius());
        assertEquals("CLI test server", parsed.motd());
        assertEquals(750L, parsed.keepaliveIntervalMillis());
        assertEquals(2500L, parsed.keepaliveTimeoutMillis());
        assertEquals(25, parsed.tickRate());
        ServerConfig config = parsed.toConfig();
        assertEquals("some/mods", config.modsDirectory().toString().replace('\\', '/'));
        assertEquals("CLI test server", config.motd());
        assertEquals(750L, config.keepaliveIntervalMillis());
        assertEquals(2500L, config.keepaliveTimeoutMillis());
        assertEquals(25, config.tickRate());
        assertTrue(DedicatedServerMain.parse(new String[] {"--help"}).help());

        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--unknown", "x"}));
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--port"}));
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--port", "abc"}));
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--port", "1", "--port", "2"}));
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"positional"}));
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--port="}));

        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--port", "70000"}).toConfig());
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--chunk-radius", "9"}).toConfig());
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--max-players", "0"}).toConfig());
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--tick-rate", "0"}).toConfig());
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--keepalive-timeout-ms", "0"}).toConfig());
        assertThrows(IllegalArgumentException.class, () -> DedicatedServerMain.parse(new String[] {"--motd"}));
    }

    private void mainBootsServesStatusAndSavesOnInterrupt() throws Exception {
        Path workRoot = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                .toAbsolutePath().resolve("network-cli-tests");
        Files.createDirectories(workRoot);
        Path root = Files.createTempDirectory(workRoot, "case-");
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        Path mods = root.resolve("mods");
        Files.createDirectories(mods);
        String modJars = System.getProperty("modvoxel.modJars");
        assertNotNull(modJars, "modvoxel.modJars must be set by the build");
        for (String jar : modJars.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            Path source = Path.of(jar);
            Files.copy(source, mods.resolve(source.getFileName()));
        }
        Path saveFile = root.resolve("cli-world.mvxw");
        Thread serverThread = new Thread(() -> DedicatedServerMain.main(new String[] {
                "--bind", "127.0.0.1",
                "--port", Integer.toString(port),
                "--mods", mods.toString(),
                "--seed", "9",
                "--save", saveFile.toString(),
                "--max-players", "2",
                "--chunk-radius", "0"
        }), "modvoxel-cli-test");
        serverThread.setDaemon(true);
        try {
            serverThread.start();
            ServerStatus status = null;
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            IOException lastFailure = null;
            while (System.nanoTime() < deadline) {
                try {
                    status = NetworkClient.ping("127.0.0.1", port, Duration.ofMillis(2000));
                    break;
                } catch (IOException failure) {
                    lastFailure = failure;
                    Thread.sleep(25);
                }
            }
            assertNotNull(status, "CLI server never answered status ping: " + lastFailure);
            assertEquals(Protocol.VERSION, status.protocolVersion());
            assertEquals(0, status.players());
            assertEquals(2, status.maxPlayers());
            serverThread.interrupt();
            serverThread.join(10000);
            assertFalse(serverThread.isAlive(), "CLI server main did not stop on interrupt");
            assertTrue(Files.isRegularFile(saveFile), "CLI server must save the world on graceful stop");
            try (GameRuntime loaded = GameRuntime.load(
                    RuntimeOptions.of(mods, 0L).withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                    saveFile, List.of(), null)) {
                assertEquals(9L, loaded.world().seed());
            }
        } finally {
            serverThread.interrupt();
            serverThread.join(1000);
            if (Files.exists(root)) {
                try (var walk = Files.walk(root)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // 尽力进行温度清理。
                        }
                    });
                }
            }
        }
    }
}
