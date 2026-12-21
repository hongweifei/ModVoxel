package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkSnapshot;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSnapshotTest {

    @Test
    void snapshotImmutabilityVersioningAndConcurrentAccessStaySafe() throws Exception {
        snapshotsAreImmutableVersionedAndMatchWorldStates();
        concurrentSnapshotsGenerationEditsAndTicksAreSafe();
        sameChunkConcurrentLoadsGenerateOnceAndShareSnapshots();
    }

    void snapshotsAreImmutableVersionedAndMatchWorldStates() {
        TestContent content = TestContent.create();
        World world = content.newWorld(31L);
        assertTrue(world.snapshotLoadedChunk(0, 0).isEmpty());
        assertEquals(-1L, world.chunkVersion(0, 0));

        world.getOrCreateChunk(0, 0);
        assertEquals(1L, world.chunkVersion(0, 0));
        BlockPos position = new BlockPos(5, 12, 7);
        world.setBlockState(position, content.stone.defaultState());
        assertEquals(2L, world.chunkVersion(0, 0));
        ChunkSnapshot first = world.loadChunkSnapshot(0, 0);
        assertEquals(0, first.chunkX());
        assertEquals(0, first.chunkZ());
        assertEquals(world.minY(), first.minY());
        assertEquals(world.height(), first.height());
        assertEquals(world.sectionCount(), first.sectionCount());
        assertEquals(2L, first.version());
        assertTrue(world.snapshotLoadedChunk(0, 0).isPresent());
        assertEquals(world.loadedChunkCount(), 1, "snapshotLoadedChunk must not generate chunks");

        BlockState snapshotState = first.state(5, 12 - world.minY(), 7);
        assertEquals(content.stone.defaultState(), snapshotState);
        assertEquals(snapshotState, first.stateAtWorld(5, 12, 7));
        int stateId = first.stateId(5, 12 - world.minY(), 7);
        assertEquals(stateId, first.stateIdAtWorld(5, 12, 7));
        assertEquals(snapshotState, first.stateById(stateId));
        assertEquals(first.palette().get(stateId), snapshotState);
        assertTrue(stateId >= 0 && stateId < first.paletteSize());
        ChunkSnapshot.SectionSnapshot section = first.section((12 - world.minY()) >> 4);
        assertEquals((12 - world.minY()) >> 4, section.sectionIndex());
        assertEquals(world.minY() + section.sectionIndex() * 16, section.minY());
        assertEquals(snapshotState, section.state(5, (12 - world.minY()) & 15, 7));
        assertEquals(stateId, section.stateId(5, (12 - world.minY()) & 15, 7));
        assertTrue(section.paletteSize() > 0);
        assertNotNull(section.copyPackedData());

        // 在快照之后改变世界不得更改快照。
        world.setBlockState(position, content.dirt.defaultState());
        assertEquals(content.stone.defaultState(), first.stateAtWorld(5, 12, 7));
        assertEquals(stateId, first.stateIdAtWorld(5, 12, 7));
        assertEquals(2L, first.version());
        assertEquals(3L, world.chunkVersion(0, 0));

        ChunkSnapshot second = world.loadChunkSnapshot(0, 0);
        assertEquals(content.dirt.defaultState(), second.stateAtWorld(5, 12, 7));
        assertNotEquals(stateId, second.stateIdAtWorld(5, 12, 7));
        assertEquals(3L, second.version());

        // 为卸载的区块加载快照会生成它，而加载的快照在其他地方是空的。
        assertTrue(world.snapshotLoadedChunk(9, 9).isEmpty());
        ChunkSnapshot generated = world.loadChunkSnapshot(9, 9);
        assertEquals(9, generated.chunkX());
        assertEquals(9, generated.chunkZ());
        assertTrue(world.snapshotLoadedChunk(9, 9).isPresent());
        assertTrue(world.isChunkLoaded(9, 9));
    }

    void concurrentSnapshotsGenerationEditsAndTicksAreSafe() throws Exception {
        TestContent content = TestContent.create();
        World world = content.newWorld(4242L);
        world.getOrCreateChunk(0, 0);
        BlockPos editPosition = new BlockPos(8, 10, 8);
        world.setBlockState(editPosition, content.stone.defaultState());
        ChunkSnapshot initial = world.loadChunkSnapshot(0, 0);
        long initialVersion = initial.version();
        assertEquals(content.stone.defaultState(), initial.stateAtWorld(8, 10, 8));

        int workers = 6;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch start = new CountDownLatch(1);
        ConcurrentLinkedQueue<Throwable> failures = new ConcurrentLinkedQueue<>();
        List<Future<?>> futures = new ArrayList<>();
        for (int worker = 0; worker < workers; worker++) {
            int workerId = worker;
            futures.add(pool.submit(() -> {
                try {
                    start.await();
                    for (int iteration = 0; iteration < 40; iteration++) {
                        int chunkX = 10 + (workerId % 3);
                        int chunkZ = 10 + (iteration % 3);
                        ChunkSnapshot generated = world.loadChunkSnapshot(chunkX, chunkZ);
                        assertEquals(chunkX, generated.chunkX());
                        assertEquals(chunkZ, generated.chunkZ());
                        assertEquals(world.sectionCount(), generated.sectionCount());
                        BlockState sampled = generated.state(0, 0, 0);
                        assertNotNull(sampled);
                        int id = generated.stateId(0, 0, 0);
                        assertEquals(sampled, generated.stateById(id));
                        assertEquals(sampled, generated.state(0, 0, 0), "snapshot must stay immutable");

                        ChunkSnapshot live = world.loadChunkSnapshot(0, 0);
                        BlockState edited = live.stateAtWorld(8, 10, 8);
                        assertTrue(edited.equals(content.stone.defaultState())
                                || edited.equals(content.dirt.defaultState()),
                                "snapshot observed corrupt state " + edited);
                        assertEquals(edited, live.stateAtWorld(8, 10, 8));
                    }
                } catch (Throwable failure) {
                    failures.add(failure);
                }
            }));
        }
        start.countDown();
        long tick = 0;
        for (int edit = 0; edit < 250; edit++) {
            world.setBlockState(editPosition,
                    (edit & 1) == 0 ? content.dirt.defaultState() : content.stone.defaultState());
            if ((edit & 7) == 0) {
                world.tick(++tick);
            }
        }
        for (Future<?> future : futures) {
            future.get(20, TimeUnit.SECONDS);
        }
        pool.shutdownNow();
        assertTrue(failures.isEmpty(), () -> "worker failures: " + failures);

        assertEquals(content.stone.defaultState(), initial.stateAtWorld(8, 10, 8),
                "snapshot must remain isolated from later edits");
        assertEquals(initialVersion, initial.version());
        ChunkSnapshot latest = world.loadChunkSnapshot(0, 0);
        assertTrue(latest.version() > initialVersion);
        BlockState finalState = world.getBlockState(editPosition);
        assertEquals(finalState, latest.stateAtWorld(8, 10, 8));

        // 确定性地形：同时生成的区块等于顺序参考。
        World reference = content.newWorld(4242L);
        ChunkColumn referenceChunk = reference.getOrCreateChunk(20, 20);
        ChunkSnapshot concurrentChunk = world.loadChunkSnapshot(20, 20);
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int localY = 0; localY < referenceChunk.height(); localY++) {
                    assertEquals(referenceChunk.getBlock(localX, localY, localZ),
                            concurrentChunk.state(localX, localY, localZ),
                            "terrain mismatch at " + localX + "," + localY + "," + localZ);
                }
            }
        }
    }

    void sameChunkConcurrentLoadsGenerateOnceAndShareSnapshots() throws Exception {
        TestContent content = TestContent.create();
        World world = content.newWorld(7L);
        AtomicInteger generated = new AtomicInteger();
        content.events.subscribe(ChunkGeneratedEvent.class, event -> generated.incrementAndGet());
        int workers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ChunkSnapshot>> futures = new ArrayList<>();
        for (int worker = 0; worker < workers; worker++) {
            futures.add(pool.submit(() -> {
                start.await();
                return world.loadChunkSnapshot(7, 7);
            }));
        }
        start.countDown();
        List<ChunkSnapshot> snapshots = new ArrayList<>();
        for (Future<ChunkSnapshot> future : futures) {
            snapshots.add(future.get(20, TimeUnit.SECONDS));
        }
        pool.shutdownNow();
        assertEquals(1, generated.get(), "concurrent same-chunk snapshot loads must generate once");
        ChunkSnapshot first = snapshots.get(0);
        for (ChunkSnapshot snapshot : snapshots) {
            assertEquals(first.version(), snapshot.version());
            assertEquals(first.state(0, 0, 0), snapshot.state(0, 0, 0));
            assertEquals(first.paletteSize(), snapshot.paletteSize());
        }
        assertFalse(world.snapshotLoadedChunk(8, 8).isPresent());
    }
}
