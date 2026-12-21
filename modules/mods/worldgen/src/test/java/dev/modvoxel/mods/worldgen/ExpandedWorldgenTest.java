package dev.modvoxel.mods.worldgen;

import dev.modvoxel.mods.base.BaseTestHarness;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpandedWorldgenTest {

    private static final List<String> STONE_ORES = List.of(
            "coal_ore", "iron_ore", "copper_ore", "gold_ore", "diamond_ore", "redstone_ore", "lapis_ore",
            "emerald_ore");
    private static final List<String> DEEPSLATE_ORES = List.of(
            "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_copper_ore", "deepslate_gold_ore",
            "deepslate_diamond_ore", "deepslate_redstone_ore", "deepslate_lapis_ore",
            "deepslate_emerald_ore");

    @Test
    void worldGenerationIsDeterministicDrivesBiomesSurfacesOresAndCaves() {
        biomeDistributionIsDeterministicAndDrivesSurfaceBlocks();
        oreVeinsDeepslateCavesAndSeedStability();
    }

    private void biomeDistributionIsDeterministicAndDrivesSurfaceBlocks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World first = harness.newWorld(777L);
        World second = harness.newWorld(777L);
        World different = harness.newWorld(778L);
        Registry<dev.modvoxel.api.content.Biome> biomes = harness.registries.registry(Registries.BIOME);

        boolean differsBySeed = false;
        for (int x = -200; x <= 200; x += 37) {
            for (int z = -200; z <= 200; z += 41) {
                ResourceLocation a = biomes.keyOfOrThrow(first.biomeAt(x, z)).location();
                ResourceLocation b = biomes.keyOfOrThrow(second.biomeAt(x, z)).location();
                ResourceLocation c = biomes.keyOfOrThrow(different.biomeAt(x, z)).location();
                assertEquals(a, b, "biome selection must be deterministic per seed");
                if (!a.equals(c)) {
                    differsBySeed = true;
                }
            }
        }
        assertTrue(differsBySeed, "different seeds must produce different biome distributions");

        Set<ResourceLocation> foundTypes = new LinkedHashSet<>();
        int coldChunkX = Integer.MIN_VALUE;
        int coldChunkZ = Integer.MIN_VALUE;
        int forestChunkX = Integer.MIN_VALUE;
        int forestChunkZ = Integer.MIN_VALUE;
        for (int chunkX = -12; chunkX <= 12; chunkX++) {
            for (int chunkZ = -12; chunkZ <= 12; chunkZ++) {
                ResourceLocation biomeId = biomes.keyOfOrThrow(
                        first.biomeAt(chunkX * 16 + 8, chunkZ * 16 + 8)).location();
                foundTypes.add(biomeId);
                if (biomeId.equals(harness.id("cold_peaks")) && coldChunkX == Integer.MIN_VALUE) {
                    coldChunkX = chunkX;
                    coldChunkZ = chunkZ;
                }
                if (biomeId.equals(harness.id("forest")) && forestChunkX == Integer.MIN_VALUE) {
                    forestChunkX = chunkX;
                    forestChunkZ = chunkZ;
                }
            }
        }
        assertTrue(foundTypes.contains(harness.id("plains")), "plains biome should appear");
        assertTrue(foundTypes.contains(harness.id("forest")), "forest biome should appear");
        assertTrue(foundTypes.contains(harness.id("taiga")), "taiga biome should appear");
        assertTrue(foundTypes.contains(harness.id("cold_peaks")), "cold peaks biome should appear");
        assertTrue(coldChunkX != Integer.MIN_VALUE && forestChunkX != Integer.MIN_VALUE);

        Block snowBlock = harness.block("snow_block");
        Block grassBlock = harness.block("grass_block");
        ChunkColumn coldChunk = first.getOrCreateChunk(coldChunkX, coldChunkZ);
        ChunkColumn coldAgain = second.getOrCreateChunk(coldChunkX, coldChunkZ);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                ResourceLocation biomeId = biomes.keyOfOrThrow(
                        first.biomeAt(coldChunkX * 16 + x, coldChunkZ * 16 + z)).location();
                if (!biomeId.equals(harness.id("cold_peaks"))) {
                    continue;
                }
                assertEquals(snowBlock, topBlock(coldChunk, x, z, first.emptyState()).block(),
                        "cold peaks surface must be snow");
                assertEquals(coldChunk.getBlock(x, 0, z), coldAgain.getBlock(x, 0, z));
            }
        }

        ChunkColumn forestChunk = first.getOrCreateChunk(forestChunkX, forestChunkZ);
        Block oakLog = harness.block("oak_log");
        Block oakLeaves = harness.block("oak_leaves");
        int logs = 0;
        int grassSurface = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < forestChunk.height(); y++) {
                    Block block = forestChunk.getBlock(x, y, z).block();
                    if (block == oakLog) {
                        logs++;
                    }
                }
                Block top = topBlock(forestChunk, x, z, first.emptyState()).block();
                ResourceLocation columnBiome = biomes.keyOfOrThrow(
                        first.biomeAt(forestChunkX * 16 + x, forestChunkZ * 16 + z)).location();
                if (top == grassBlock) {
                    grassSurface++;
                } else {
                    assertTrue(top == oakLog || top == oakLeaves
                                    || !columnBiome.equals(harness.id("forest")),
                            "forest column top should be surface grassBlock or tree blocks, got " + top);
                }
            }
        }
        assertTrue(logs > 0, "forest biome should generate trees");
        assertTrue(grassSurface > 40, "forest biome surface should be grassBlock on non-tree columns");
    }

    private void oreVeinsDeepslateCavesAndSeedStability() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World first = harness.newWorld(4242L);
        World second = harness.newWorld(4242L);
        World other = harness.newWorld(4243L);
        ChunkColumn a = first.getOrCreateChunk(0, 0);
        ChunkColumn b = second.getOrCreateChunk(0, 0);
        ChunkColumn c = other.getOrCreateChunk(0, 0);

        Set<Block> stoneOreBlocks = new LinkedHashSet<>();
        Set<Block> deepslateOreBlocks = new LinkedHashSet<>();
        for (String path : STONE_ORES) {
            stoneOreBlocks.add(harness.block(path));
        }
        for (String path : DEEPSLATE_ORES) {
            deepslateOreBlocks.add(harness.block(path));
        }
        Set<Block> foundStone = new LinkedHashSet<>();
        Set<Block> foundDeepslate = new LinkedHashSet<>();
        boolean differsBySeed = false;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < a.height(); y++) {
                int worldY = first.minY() + y;
                for (int z = 0; z < 16; z++) {
                    BlockState expected = a.getBlock(x, y, z);
                    assertEquals(expected, b.getBlock(x, y, z), "same seed must generate identical chunks");
                    if (!expected.equals(c.getBlock(x, y, z))) {
                        differsBySeed = true;
                    }
                    Block block = expected.block();
                    if (stoneOreBlocks.contains(block)) {
                        foundStone.add(block);
                        assertTrue(worldY > 0, "stone ore must be generated above y=0");
                    } else if (deepslateOreBlocks.contains(block)) {
                        foundDeepslate.add(block);
                        assertTrue(worldY < 0, "deepslate ore must be generated below y=0");
                    }
                }
            }
        }
        assertEquals(stoneOreBlocks, foundStone, "every stone ore variant should generate");
        assertEquals(deepslateOreBlocks, foundDeepslate, "every deepslate ore variant should generate");
        assertTrue(differsBySeed, "different seeds should produce different chunks");

        // 非寒冷区块在地表以下包含一个普通的石洞口袋。
        Registry<dev.modvoxel.api.content.Biome> biomes = harness.registries.registry(Registries.BIOME);
        int warmX = Integer.MIN_VALUE;
        int warmZ = Integer.MIN_VALUE;
        for (int chunkX = -6; chunkX <= 6 && warmX == Integer.MIN_VALUE; chunkX++) {
            for (int chunkZ = -6; chunkZ <= 6 && warmX == Integer.MIN_VALUE; chunkZ++) {
                ResourceLocation id = biomes.keyOfOrThrow(
                        first.biomeAt(chunkX * 16 + 8, chunkZ * 16 + 8)).location();
                if (id.equals(harness.id("plains")) || id.equals(harness.id("forest"))) {
                    boolean allWarm = true;
                    for (int lx : new int[] {6, 9}) {
                        for (int lz : new int[] {6, 9}) {
                            ResourceLocation sample = biomes.keyOfOrThrow(
                                    first.biomeAt(chunkX * 16 + lx, chunkZ * 16 + lz)).location();
                            if (sample.equals(harness.id("cold_peaks")) || sample.equals(harness.id("taiga"))) {
                                allWarm = false;
                            }
                        }
                    }
                    if (allWarm) {
                        warmX = chunkX;
                        warmZ = chunkZ;
                    }
                }
            }
        }
        assertTrue(warmX != Integer.MIN_VALUE, "warm chunk should exist");
        ChunkColumn warmChunk = first.getOrCreateChunk(warmX, warmZ);
        boolean foundCaveAir = false;
        for (int x = 0; x < 16 && !foundCaveAir; x++) {
            for (int y = 0; y < warmChunk.height() && !foundCaveAir; y++) {
                int worldY = first.minY() + y;
                if (worldY < 15 || worldY > 38) {
                    continue;
                }
                for (int z = 0; z < 16; z++) {
                    if (warmChunk.getBlock(x, y, z).equals(first.emptyState())) {
                        foundCaveAir = true;
                        break;
                    }
                }
            }
        }
        assertTrue(foundCaveAir, "ordinary stone cave should carve air below the surface");
    }

    private static BlockState topBlock(ChunkColumn chunk, int localX, int localZ, BlockState air) {
        for (int localY = chunk.height() - 1; localY >= 0; localY--) {
            BlockState state = chunk.getBlock(localX, localY, localZ);
            if (!state.equals(air) && !state.block().settings().liquid()) {
                return state;
            }
        }
        throw new AssertionError("no solid block in column " + localX + "," + localZ);
    }
}
