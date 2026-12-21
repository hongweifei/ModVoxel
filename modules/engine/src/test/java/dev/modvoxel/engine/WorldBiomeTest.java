package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.BiomeSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBiomeTest {

    private static BlockState topBlock(ChunkColumn chunk, int localX, int localZ, BlockState air) {
        for (int localY = chunk.height() - 1; localY >= 0; localY--) {
            BlockState state = chunk.getBlock(localX, localY, localZ);
            if (!state.equals(air)) {
                return state;
            }
        }
        throw new AssertionError("no solid block in column");
    }

    @Test
    void biomeSourcesDrivePerColumnBiomesAndSurfacesDeterministically() {
        defaultSingleBiomeBehaviorIsPreservedWithoutSource();
        registeredOrInstalledBiomeSourceDrivesPerColumnBiomesAndSurfaces();
    }

    void defaultSingleBiomeBehaviorIsPreservedWithoutSource() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(31L);
        assertTrue(world.biomeSource().isEmpty());
        assertSame(world.defaultBiome(), world.biomeAt(0, 0));
        assertSame(world.defaultBiome(), world.biomeAt(-100, 250));
        assertEquals(GameplayFixture.BIOME_A, fixture.registries.registry(Registries.BIOME)
                .keyOfOrThrow(world.biomeAt(12, -8)).location());
        ChunkColumn chunk = world.getOrCreateChunk(0, 0);
        assertEquals(fixture.dirt, topBlock(chunk, 8, 8, world.emptyState()).block());
    }

    void registeredOrInstalledBiomeSourceDrivesPerColumnBiomesAndSurfaces() {
        BiomeSource source = (world, x, z) -> world.registries().registry(Registries.BIOME)
                .getOrThrow(x < 0 ? GameplayFixture.BIOME_B : GameplayFixture.BIOME_A);
        GameplayFixture fixture = new GameplayFixture(source);
        World world = fixture.newWorld(32L);
        assertTrue(world.biomeSource().isPresent());
        assertEquals(GameplayFixture.BIOME_A, fixture.registries.registry(Registries.BIOME)
                .keyOfOrThrow(world.biomeAt(5, 3)).location());
        assertEquals(GameplayFixture.BIOME_B, fixture.registries.registry(Registries.BIOME)
                .keyOfOrThrow(world.biomeAt(-1, 3)).location());
        assertEquals(GameplayFixture.BIOME_B, fixture.registries.registry(Registries.BIOME)
                .keyOfOrThrow(world.biomeAt(-1, 3)).location(), "biome selection is deterministic");

        ChunkColumn positive = world.getOrCreateChunk(0, 0);
        ChunkColumn negative = world.getOrCreateChunk(-1, 0);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                assertEquals(fixture.dirt, topBlock(positive, x, z, world.emptyState()).block(),
                        "biome A surface at " + x + "," + z);
                assertEquals(fixture.grassBlock, topBlock(negative, x, z, world.emptyState()).block(),
                        "biome B surface at " + x + "," + z);
            }
        }

        GameplayFixture fixtureFallback = new GameplayFixture();
        World installed = fixtureFallback.newWorld(33L);
        assertSame(fixtureFallback.registries.registry(Registries.BIOME)
                .getOrThrow(GameplayFixture.BIOME_A), installed.biomeAt(0, 0));
        installed.setBiomeSource((w, x, z) -> w.registries().registry(Registries.BIOME)
                .getOrThrow(GameplayFixture.BIOME_B));
        assertEquals(GameplayFixture.BIOME_B, fixtureFallback.registries.registry(Registries.BIOME)
                .keyOfOrThrow(installed.biomeAt(0, 0)).location());
        installed.getOrCreateChunk(0, 0);
        assertThrows(IllegalStateException.class, () -> installed.setBiomeSource((w, x, z) -> null));
    }
}
