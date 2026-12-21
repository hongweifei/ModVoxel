package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.storage.WorldStorageException;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.engine.world.ChunkSection;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BinaryWorldStorageTest {

    @Test
    void roundTripAndCorruptFileBoundariesAreStrict() throws IOException {
        saveLoadRoundTripRestoresEveryCellAndSettings();
        corruptAndTruncatedFilesFailWithStorageException();
    }

    void saveLoadRoundTripRestoresEveryCellAndSettings() throws IOException {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            TestContent content = TestContent.create();
            BinaryWorldStorage storage = new BinaryWorldStorage();
            World world = content.newWorld(20260419L);

            world.getOrCreateChunk(0, 0);
            world.getOrCreateChunk(-1, 2);
            world.getOrCreateChunk(1, -1);
            world.setBlockState(5, 10, 7, content.oakPlanks.defaultState());
            world.setBlockState(-3, -20, 35, content.oakLog.state(0));
            world.setBlockState(0, -64, 0, content.oakPlanks.defaultState());
            world.setBlockState(15, 63, 15, content.stone.defaultState());
            world.setBlockState(17, 0, -17, content.water.defaultState());
            world.setBlockState(-1, 0, 32, content.oakPlanks.defaultState());

            Path saveFile = workspace.path("world.mvxw");
            Path secondSave = workspace.path("world-second.mvxw");
            storage.save(world, saveFile);
            storage.save(world, secondSave);

            byte[] savedBytes = Files.readAllBytes(saveFile);
            assertTrue(savedBytes.length > 16);
            assertEquals('M', savedBytes[0]);
            assertEquals('V', savedBytes[1]);
            assertEquals('X', savedBytes[2]);
            assertEquals('W', savedBytes[3]);
            assertArrayEquals(savedBytes, Files.readAllBytes(secondSave), "save output must be deterministic");

            DefaultWorldPipeline reloadedPipeline = new DefaultWorldPipeline(content.events);
            World loaded = storage.load(saveFile, content.registries, content.events, reloadedPipeline);

            assertEquals(world.settings(), loaded.settings());
            assertEquals(world.minY(), loaded.minY());
            assertEquals(world.height(), loaded.height());
            assertEquals(world.loadedChunkCount(), loaded.loadedChunkCount());
            assertFalse(loaded.getLoadedChunk(2, 2).isPresent(), "loading must not generate extra chunks");

            Map<ChunkPos, ChunkColumn> expectedChunks = byPosition(world);
            Map<ChunkPos, ChunkColumn> actualChunks = byPosition(loaded);
            assertEquals(expectedChunks.keySet(), actualChunks.keySet());
            for (Map.Entry<ChunkPos, ChunkColumn> entry : expectedChunks.entrySet()) {
                ChunkColumn expected = entry.getValue();
                ChunkColumn actual = actualChunks.get(entry.getKey());
                assertEquals(expected.sectionCount(), actual.sectionCount());
                for (int sectionIndex = 0; sectionIndex < expected.sectionCount(); sectionIndex++) {
                    ChunkSection expectedSection = expected.section(sectionIndex);
                    ChunkSection actualSection = actual.section(sectionIndex);
                    assertEquals(expectedSection.bitsPerEntry(), actualSection.bitsPerEntry());
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                assertEquals(
                                        expectedSection.get(x, y, z),
                                        actualSection.get(x, y, z),
                                        "section " + sectionIndex + " cell " + x + "," + y + "," + z);
                            }
                        }
                    }
                }
            }
            assertEquals(content.oakLog.state(0), loaded.getBlockState(new BlockPos(-3, -20, 35)));
            assertEquals(content.stone.defaultState(), loaded.getBlockState(new BlockPos(15, 63, 15)));
            assertEquals(content.water.defaultState(), loaded.getBlockState(new BlockPos(17, 0, -17)));
            assertEquals(content.oakPlanks.defaultState(), loaded.getBlockState(new BlockPos(-1, 0, 32)));
        }
    }

    private static Map<ChunkPos, ChunkColumn> byPosition(World world) {
        Map<ChunkPos, ChunkColumn> result = new LinkedHashMap<>();
        for (ChunkColumn chunk : world.loadedChunks()) {
            result.put(chunk.position(), chunk);
        }
        return result;
    }

    void corruptAndTruncatedFilesFailWithStorageException() throws IOException {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            TestContent content = TestContent.create();
            BinaryWorldStorage storage = new BinaryWorldStorage();
            Path badMagic = workspace.path("bad-magic.mvxw");
            Files.write(badMagic, new byte[] {1, 2, 3, 4, 5, 6, 7, 8});

            WorldStorageException magicFailure = assertThrows(
                    WorldStorageException.class, () -> storage.load(
                            badMagic, content.registries, content.events, content.newPipeline()));
            assertTrue(magicFailure.getMessage().contains("Invalid world save magic"));

            World world = content.newWorld(9L);
            world.getOrCreateChunk(0, 0);
            Path valid = workspace.path("valid.mvxw");
            storage.save(world, valid);
            byte[] bytes = Files.readAllBytes(valid);
            Path truncated = workspace.path("truncated.mvxw");
            Files.write(truncated, Arrays.copyOf(bytes, bytes.length / 2));

            WorldStorageException truncatedFailure = assertThrows(
                    WorldStorageException.class, () -> storage.load(
                            truncated, content.registries, content.events, content.newPipeline()));
            assertTrue(truncatedFailure.getMessage().contains("Unexpected end of world save"));
        }
    }
}
