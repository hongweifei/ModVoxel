package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.ChunkGenerateEvent;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.engine.worldgen.WorldGenStage;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldGenerationTest {

    @Test
    void generationIsDeterministicAcrossSeedsAndChunkRequestOrders() {
        generationIsDeterministicForSeedAndVariesWithSeed();
        generationIsIndependentOfChunkRequestOrder();
    }

    @Test
    void chunkEventsCancellationAndCustomStagesRemainOrdered() {
        chunkEventsFireAndPreEventCancellationSkipsStages();
        customStageRunsInOrderAndCanModifyChunks();
    }

    void generationIsDeterministicForSeedAndVariesWithSeed() {
        TestContent content = TestContent.create();
        World first = content.newWorld(123456789L);
        World second = content.newWorld(123456789L);
        World differentSeed = content.newWorld(987654321L);

        ChunkColumn a = first.getOrCreateChunk(0, 0);
        ChunkColumn b = second.getOrCreateChunk(0, 0);
        ChunkColumn c = differentSeed.getOrCreateChunk(0, 0);

        assertEquals(a.height(), b.height());
        assertEquals(128, a.height());
        boolean anyDifference = false;
        boolean sawStone = false;
        boolean sawGrass = false;
        for (int localX = 0; localX < 16; localX++) {
            for (int localY = 0; localY < a.height(); localY++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    BlockState expected = a.getBlock(localX, localY, localZ);
                    BlockState sameSeed = b.getBlock(localX, localY, localZ);
                    BlockState otherSeed = c.getBlock(localX, localY, localZ);
                    assertEquals(expected, sameSeed, "same seed mismatch at " + localX + "," + localY + "," + localZ);
                    if (!expected.equals(otherSeed)) {
                        anyDifference = true;
                    }
                    sawStone |= expected.block() == content.stone;
                    sawGrass |= expected.block() == content.grassBlock;
                }
            }
        }
        assertTrue(sawStone, "terrain should contain the dimension's base block");
        assertTrue(sawGrass, "surface stage should place the biome surface block");
        assertTrue(anyDifference, "different seeds should produce different terrain");
    }

    void generationIsIndependentOfChunkRequestOrder() {
        TestContent content = TestContent.create();
        World forward = content.newWorld(77L);
        ChunkColumn direct = forward.getOrCreateChunk(0, 0);

        World reverse = content.newWorld(77L);
        reverse.getOrCreateChunk(3, -2);
        reverse.getOrCreateChunk(-5, 7);
        ChunkColumn later = reverse.getOrCreateChunk(0, 0);

        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < direct.height(); y++) {
                for (int z = 0; z < 16; z++) {
                    assertEquals(direct.getBlock(x, y, z), later.getBlock(x, y, z));
                }
            }
        }
    }

    void chunkEventsFireAndPreEventCancellationSkipsStages() {
        TestContent content = TestContent.create();
        DefaultWorldPipeline pipeline = content.newPipeline();
        World world = content.newWorld(5L, pipeline);
        AtomicInteger preCount = new AtomicInteger();
        AtomicInteger postCount = new AtomicInteger();
        content.events.subscribe(ChunkGenerateEvent.class, EventPriority.HIGH, event -> {
            preCount.incrementAndGet();
            if (event.chunk().chunkX() == 9 && event.chunk().chunkZ() == 9) {
                event.cancel();
            }
        });
        content.events.subscribe(ChunkGeneratedEvent.class, event -> postCount.incrementAndGet());

        ChunkColumn normal = world.getOrCreateChunk(0, 0);
        assertEquals(1, preCount.get());
        assertEquals(1, postCount.get());
        assertEquals(content.stone.defaultState(), normal.getBlock(8, 0, 8));

        ChunkColumn canceled = world.getOrCreateChunk(9, 9);
        assertEquals(2, preCount.get());
        assertEquals(1, postCount.get(), "post event must not fire when generation is canceled");
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < canceled.height(); y++) {
                for (int z = 0; z < 16; z++) {
                    assertEquals(content.air.defaultState(), canceled.getBlock(x, y, z));
                }
            }
        }
    }

    void customStageRunsInOrderAndCanModifyChunks() {
        TestContent content = TestContent.create();
        DefaultWorldPipeline pipeline = content.newPipeline();
        AtomicReference<String> order = new AtomicReference<>("");
        pipeline.addStage(new WorldGenStage() {
            @Override
            public String name() {
                return "marker";
            }

            @Override
            public int order() {
                return 300;
            }

            @Override
            public void generate(dev.modvoxel.engine.worldgen.WorldGenContext context) {
                order.set(order.get() + "marker");
                context.chunk().setBlock(1, 100, 1, content.oakPlanks.defaultState());
            }
        });
        assertEquals(java.util.List.of("terrain", "surface", "decoration", "marker"),
                pipeline.stages().stream().map(WorldGenStage::name).toList());

        World world = content.newWorld(11L, pipeline);
        ChunkColumn chunk = world.getOrCreateChunk(0, 0);

        assertEquals("marker", order.get());
        assertEquals(content.oakPlanks.defaultState(), chunk.getBlock(1, 100, 1));
        assertEquals(Set.of("terrain", "surface", "decoration", "marker"),
                pipeline.stages().stream().map(WorldGenStage::name).collect(java.util.stream.Collectors.toSet()));
        assertFalse(pipeline.stages().isEmpty());
    }
}
