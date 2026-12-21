package dev.modvoxel.network.server;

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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DedicatedServerMainTest {

    @Test
    void cliParsingBootStatusAndGracefulStop() throws Exception {
        parsesStrictOptionsAndRejectsInvalidArguments();
        mainBootsServesStatusAndSavesOnInterrupt();
    }

    private void parsesStrictOptionsAndRejectsInvalidArguments() {
        DedicatedServerMain.Parsed parsed = DedicatedServerMain.parse(new String[] {
                "--bind", "127.0.0.1",
                "--port=0",
                "--mods", "some/mods",
                "--seed", "-42",
                "--save", "out/world.mvxw",
                "--max-players", "3",
                "--chunk-radius", "8"
        });
        assertFalse(parsed.help());
        assertEquals("127.0.0.1", parsed.bind());
        assertEquals(0, parsed.port());
        assertEquals("some/mods", parsed.mods());
        assertEquals(-42L, parsed.seed());
        assertEquals("out/world.mvxw", parsed.save());
        assertEquals(3, parsed.maxPlayers());
        assertEquals(8, parsed.chunkRadius());
        ServerConfig config = parsed.toConfig();
        assertEquals("some/mods", config.modsDirectory().toString().replace('\\', '/'));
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
                    RuntimeOptions.of(mods, 0L), saveFile, List.of(), null)) {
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
