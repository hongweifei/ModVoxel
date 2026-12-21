package dev.modvoxel.mods.worldgen;

import dev.modvoxel.mods.base.BaseTestHarness;
import dev.modvoxel.mods.base.ClimateBiomeSource;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverworldBiomeTest {

    @Test
    void biomeSelectionCachesCoversOfficialBiomesAndDrivesSurfaces() {
        perChunkBiomeCacheMatchesDirectSelectionAcrossSeedsAndChunks();
        selectorCoversManyOfficialBiomesAndDrivesSurfacesAndDesertCacti();
    }

    private void perChunkBiomeCacheMatchesDirectSelectionAcrossSeedsAndChunks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        long[] seeds = {20261219L, 20261220L};
        World[] worlds = {harness.newWorld(seeds[0]), harness.newWorld(seeds[1])};
        int[][] chunks = {{0, 0}, {1, 0}, {-1, -1}, {17, -23}};
        for (int worldIndex = 0; worldIndex < worlds.length; worldIndex++) {
            World world = worlds[worldIndex];
            for (int[] chunk : chunks) {
                int originX = chunk[0] << 4;
                int originZ = chunk[1] << 4;
                for (int localX = 0; localX < 16; localX++) {
                    for (int localZ = 0; localZ < 16; localZ++) {
                        int worldX = originX + localX;
                        int worldZ = originZ + localZ;
                        ResourceLocation expected = ClimateBiomeSource.biomeIdAt(seeds[worldIndex], worldX, worldZ);
                        ResourceLocation actual = harness.registries.registry(Registries.BIOME)
                                .keyOfOrThrow(world.biomeAt(worldX, worldZ)).location();
                        assertEquals(expected, actual,
                                "cached biome should match direct selection at " + worldX + "," + worldZ);
                    }
                }
            }
        }
    }

    private void selectorCoversManyOfficialBiomesAndDrivesSurfacesAndDesertCacti() {
        BaseTestHarness harness = BaseTestHarness.boot();
        long seed = 20261219L;
        Set<ResourceLocation> found = new LinkedHashSet<>();
        Set<ResourceLocation> official = new LinkedHashSet<>();
        List<int[]> desertSamples = new ArrayList<>();
        int[] stonySample = null;
        for (int x = -4096; x <= 4096; x += 256) {
            for (int z = -4096; z <= 4096; z += 256) {
                ResourceLocation id = ClimateBiomeSource.biomeIdAt(seed, x, z);
                assertEquals(id, ClimateBiomeSource.biomeIdAt(seed, x, z), "biome selection must be deterministic");
                found.add(id);
                if (!id.equals(harness.id("cold_peaks"))) {
                    official.add(id);
                }
                if (id.equals(harness.id("desert")) && desertSamples.size() < 24) {
                    desertSamples.add(new int[] {x, z});
                }
                if (id.equals(harness.id("stony_shore")) && stonySample == null) {
                    stonySample = new int[] {x, z};
                }
            }
        }
        assertTrue(official.size() >= 16,
                "expected >=16 selected official-path biomes, got " + official.size() + ": " + official);
        for (ResourceLocation biome : found) {
            assertTrue(harness.registries.registry(Registries.BIOME).contains(biome),
                    "selected biome must be registered: " + biome);
        }
        assertTrue(stonySample != null, "grid should include stony_shore");
        assertTrue(!desertSamples.isEmpty(), "grid should include desert");

        World world = harness.newWorld(seed);
        ChunkColumn stonyChunk = world.getOrCreateChunk(Math.floorDiv(stonySample[0], 16),
                Math.floorDiv(stonySample[1], 16));
        int localX = Math.floorMod(stonySample[0], 16);
        int localZ = Math.floorMod(stonySample[1], 16);
        assertSurface(stonyChunk, localX, localZ, world, harness.block("stone"),
                harness.block("stone"), harness.block("cactus"));

        Block cactus = harness.block("cactus");
        boolean foundCactus = false;
        Set<Long> visitedChunks = new LinkedHashSet<>();
        for (int[] sample : desertSamples) {
            int chunkX = Math.floorDiv(sample[0], 16);
            int chunkZ = Math.floorDiv(sample[1], 16);
            long key = (((long) chunkX) << 32) ^ (chunkZ & 0xFFFFFFFFL);
            if (!visitedChunks.add(key)) {
                continue;
            }
            ChunkColumn chunk = world.getOrCreateChunk(chunkX, chunkZ);
            int lx = Math.floorMod(sample[0], 16);
            int lz = Math.floorMod(sample[1], 16);
            ResourceLocation columnBiome = harness.registries.registry(Registries.BIOME)
                    .keyOfOrThrow(world.biomeAt(sample[0], sample[1])).location();
            if (columnBiome.equals(harness.id("desert"))) {
                assertSurface(chunk, lx, lz, world, harness.block("sand"), harness.block("sand"), cactus);
            }
            for (int x = 0; x < 16 && !foundCactus; x++) {
                for (int z = 0; z < 16 && !foundCactus; z++) {
                    for (int y = 0; y < chunk.height(); y++) {
                        if (chunk.getBlock(x, y, z).block() == cactus) {
                            foundCactus = true;
                            break;
                        }
                    }
                }
            }
            if (foundCactus || visitedChunks.size() >= 12) {
                break;
            }
        }
        assertTrue(foundCactus, "desert chunks should generate cactus features");
    }

    private static void assertSurface(
            ChunkColumn chunk, int x, int z, World world, Block expectedSurface, Block allowedSecond, Block plant) {
        BlockState air = world.emptyState();
        for (int y = chunk.height() - 1; y >= 0; y--) {
            BlockState state = chunk.getBlock(x, y, z);
            if (state.equals(air) || state.block().settings().liquid()) {
                continue;
            }
            Block block = state.block();
            boolean match = block == expectedSurface || block == allowedSecond || block == plant;
            assertTrue(match, "unexpected top block " + block + " at " + x + "," + z);
            if (block == plant) {
                // 仙人掌位于生物群系表面；它下面的下一个非空气方块一定是表面。
                for (int belowY = y - 1; belowY >= 0; belowY--) {
                    BlockState below = chunk.getBlock(x, belowY, z);
                    if (!below.equals(air) && !below.block().settings().liquid()) {
                        assertTrue(below.block() == expectedSurface || below.block() == plant,
                                "cactus should stand on sand, got " + below.block());
                        break;
                    }
                }
            }
            return;
        }
        throw new AssertionError("no surface block at " + x + "," + z);
    }
}
