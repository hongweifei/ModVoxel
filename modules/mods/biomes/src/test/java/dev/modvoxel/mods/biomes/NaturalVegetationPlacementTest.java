package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.NaturalFeatureGenerator;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 地表植被生成不得以树叶或原木作为种植地面。 */
class NaturalVegetationPlacementTest {

    @Test
    void floraNeverGrowsOnTreeCanopyOrTrunks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(4242L);
        ChunkColumn chunk = world.getOrCreateChunk(0, 0);
        Registry<Block> blocks = harness.registries.registry(Registries.BLOCK);
        Registry<Biome> biomes = harness.registries.registry(Registries.BIOME);
        Block plant = harness.block("dandelion");
        Block leaves = harness.block("oak_leaves");
        Block log = harness.block("oak_log");
        BlockState empty = world.emptyState();
        int[][] groundY = new int[16][16];
        Set<ResourceLocation> floraBiomes = new LinkedHashSet<>();

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = localX;
                int worldZ = localZ;
                Biome biome = world.biomeAt(worldX, worldZ);
                ResourceLocation biomeId = biomes.keyOf(biome).orElseThrow().location();
                floraBiomes.add(biomeId);
                Block surface = blocks.get(biome.settings().surfaceBlock()).orElse(null);
                groundY[localX][localZ] = -1;
                if (surface == null) {
                    continue;
                }
                int groundLocal = -1;
                for (int localY = chunk.height() - 1; localY >= 0; localY--) {
                    if (chunk.getBlock(localX, localY, localZ).block() == surface) {
                        groundLocal = localY;
                        break;
                    }
                }
                if (groundLocal < 1 || groundLocal + 5 >= chunk.height()) {
                    continue;
                }
                groundY[localX][localZ] = groundLocal;
                // 清空地面以上区域，避免既有树木/植被干扰。
                for (int localY = groundLocal + 1;
                     localY < Math.min(chunk.height(), groundLocal + 16);
                     localY++) {
                    chunk.setBlock(localX, localY, localZ, empty);
                }
                // 交替构造树叶树冠和原木树干，二者都不能成为植物地面。
                if (((localX + localZ) & 1) == 0) {
                    for (int offset = 2; offset <= 4; offset++) {
                        chunk.setBlock(localX, groundLocal + offset, localZ, leaves.defaultState());
                    }
                } else {
                    for (int offset = 1; offset <= 3; offset++) {
                        chunk.setBlock(localX, groundLocal + offset, localZ, log.defaultState());
                    }
                }
            }
        }

        List<ResourceLocation> plantIds = List.of(harness.id("dandelion"));
        NaturalFeatureGenerator.Config config = new NaturalFeatureGenerator.Config(
                List.of(world.settings().dimensionId()),
                false,
                false,
                false,
                false,
                new ArrayList<>(floraBiomes),
                plantIds,
                List.of(),
                null,
                null);
        NaturalFeatureGenerator.generate(world, chunk, config);

        int groundPlants = 0;
        int plantsOnWood = 0;
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int localY = 1; localY < chunk.height(); localY++) {
                    if (chunk.getBlock(localX, localY, localZ).block() != plant) {
                        continue;
                    }
                    Block below = chunk.getBlock(localX, localY - 1, localZ).block();
                    if (below == leaves || below == log) {
                        plantsOnWood++;
                    }
                    int expected = groundY[localX][localZ];
                    if (expected >= 0 && localY == expected + 1
                            && chunk.getBlock(localX, localY - 1, localZ).block()
                            == blocks.get(world.biomeAt(localX, localZ).settings().surfaceBlock())
                            .orElseThrow()) {
                        groundPlants++;
                    }
                }
            }
        }
        assertEquals(0, plantsOnWood, "植物不得生成在树叶或原木上");
        assertTrue(groundPlants > 0, "测试应至少在地面生成一株植物");
    }
}
