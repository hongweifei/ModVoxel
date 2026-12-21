package dev.modvoxel.android.game;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStateStoreTest {

    private static final class Workspace implements AutoCloseable {
        private final Path root;

        private Workspace(Path root) {
            this.root = root;
        }

        static Workspace create() {
            Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                    .toAbsolutePath().resolve("android-tests");
            try {
                Files.createDirectories(base);
                return new Workspace(Files.createTempDirectory(base, "player-"));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        @Override
        public void close() {
            try (var walk = Files.walk(root)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                });
            } catch (IOException failure) {
                throw new UncheckedIOException("Failed to clean test workspace " + root, failure);
            }
        }
    }

    @Test
    void roundTripsRejectsCorruptAndWritesAtomicState() throws IOException {
        roundTripsPlayerStateAndClampsOnLoad();
        missingFileIsNotAnErrorAndCorruptFilesWarn();
        writesAtomicallyWithoutLeavingTemporaryFile();
    }

    void roundTripsPlayerStateAndClampsOnLoad() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path file = workspace.root.resolve("saves/player.properties");
            PlayerState state = new PlayerState(8.5, 77.0, 8.5, 35.0f, -18.0f, 4, true, 0.25f,
                    13.5, 15, 7.5f, 1.25f, 240, false, true, 10.5, 65.0, 9.5);
            PlayerStateStore.save(file, state);
            assertTrue(Files.isRegularFile(file));

            PlayerStateStore.LoadResult result = PlayerStateStore.load(file);
            assertNull(result.warning());
            PlayerState loaded = result.state().orElseThrow();
            assertEquals(8.5, loaded.x(), 0.0);
            assertEquals(77.0, loaded.y(), 0.0);
            assertEquals(8.5, loaded.z(), 0.0);
            assertEquals(35.0f, loaded.yawDegrees(), 0.0f);
            assertEquals(-18.0f, loaded.pitchDegrees(), 0.0f);
            assertEquals(4, loaded.selectedSlot());
            assertTrue(loaded.flying());
            assertEquals(0.25f, loaded.timeOfDay(), 0.0f);
            assertEquals(13.5, loaded.health(), 0.0);
            assertEquals(15, loaded.foodLevel());
            assertEquals(7.5f, loaded.saturation(), 0.0f);
            assertEquals(1.25f, loaded.exhaustion(), 0.0f);
            assertEquals(240, loaded.airSupply());
            assertFalse(loaded.dead());
            assertTrue(loaded.hasRespawnPoint());
            assertEquals(10.5, loaded.respawnX(), 0.0);
            assertEquals(65.0, loaded.respawnY(), 0.0);
            assertEquals(9.5, loaded.respawnZ(), 0.0);

            PlayerState unclamped = new PlayerState(1.0, 2.0, 3.0, 10.0f, 123.0f, 42, false, 1.25f,
                    20.0, 20, 5.0f, 0.0f, 300, false, false, 0.0, 0.0, 0.0);
            assertEquals(89.0f, unclamped.pitchDegrees(), 0.0f);
            assertEquals(8, unclamped.selectedSlot());
            assertEquals(0.25f, unclamped.timeOfDay(), 1.0e-6f);
        }
    }

    void missingFileIsNotAnErrorAndCorruptFilesWarn() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path missing = workspace.root.resolve("saves/player.properties");
            PlayerStateStore.LoadResult absent = PlayerStateStore.load(missing);
            assertTrue(absent.state().isEmpty());
            assertNull(absent.warning());

            Path corrupt = workspace.root.resolve("corrupt.properties");
            Files.writeString(corrupt, "formatVersion=2\nx=NaN\ny=70\nz=8\n", StandardCharsets.US_ASCII);
            PlayerStateStore.LoadResult nan = PlayerStateStore.load(corrupt);
            assertTrue(nan.state().isEmpty());
            assertNotNull(nan.warning());
            assertTrue(nan.warning().contains("invalid player state"));
            assertTrue(nan.warning().contains("finite") || nan.warning().contains("not a number"));

            Files.writeString(corrupt, "formatVersion=2\nx=1\ny=2\nz=3\nyaw=4\npitch=5\n"
                    + "selectedSlot=0\nflying=maybe\ntimeOfDay=0.25\n", StandardCharsets.US_ASCII);
            PlayerStateStore.LoadResult badBool = PlayerStateStore.load(corrupt);
            assertTrue(badBool.state().isEmpty());
            assertNotNull(badBool.warning());
            assertTrue(badBool.warning().contains("boolean"));

            Files.writeString(corrupt, "formatVersion=9\n", StandardCharsets.US_ASCII);
            PlayerStateStore.LoadResult badVersion = PlayerStateStore.load(corrupt);
            assertTrue(badVersion.state().isEmpty());
            assertTrue(badVersion.warning().contains("formatVersion"));
        }
    }

    void writesAtomicallyWithoutLeavingTemporaryFile() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path file = workspace.root.resolve("nested/saves/player.properties");
            PlayerStateStore.save(file, new PlayerState(1.0, 2.0, 3.0, 4.0f, 5.0f, 0, false, 0.5f,
                    20.0, 20, 5.0f, 0.0f, 300, false, false, 0.0, 0.0, 0.0));
            assertTrue(Files.isRegularFile(file));
            assertFalse(Files.exists(file.resolveSibling("player.properties.tmp")));
        }
    }
}
