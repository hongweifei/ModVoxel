package dev.modvoxel.client.world;

import dev.modvoxel.client.TestWorld;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkBuildSchedulerTest {

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted waiting for test latch", interrupted);
        }
    }

    private static ChunkMesh emptyMesh() {
        MeshData empty = new MeshData(VoxelMesher.LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
        return new ChunkMesh(empty, empty);
    }

    @Test
    void priorityVersioningCancellationAndBackpressureDriveBuildQueue() throws Exception {
        buildsQueuedTasksInNearestPriorityOrder();
        staleVersionIsDiscardedWhenChunkIsEditedWhileBuilding();
        cancellationRemovesPendingAndInFlightResults();
        pollHonorsResultBudgetAndCompletedBackpressure();
    }

    @Test
    void snapshotCaptureIsIsolatedFromLiveEdits() {
        snapshotCaptureIsIsolatedFromLaterLiveEdits();
    }

    private void buildsQueuedTasksInNearestPriorityOrder() throws Exception {
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch allBuilt = new CountDownLatch(4);
        List<Integer> order = Collections.synchronizedList(new ArrayList<>());
        try (ChunkBuildScheduler scheduler = new ChunkBuildScheduler((chunkX, chunkZ, version, cancelled) -> {
            order.add(chunkX);
            if (chunkX == 0) {
                firstStarted.countDown();
                assertTrue(await(releaseFirst));
            }
            allBuilt.countDown();
            return emptyMesh();
        }, 1, 8)) {
            scheduler.schedule(0, 0, 1L, 100);
            assertTrue(firstStarted.await(5, TimeUnit.SECONDS));
            scheduler.schedule(5, 0, 1L, 5);
            scheduler.schedule(1, 0, 1L, 1);
            scheduler.schedule(3, 0, 1L, 3);
            releaseFirst.countDown();
            assertTrue(allBuilt.await(5, TimeUnit.SECONDS));
            // 等待工作人员发布最终完成的结果。
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (scheduler.completedCount() < 4 && System.nanoTime() < deadline) {
                Thread.sleep(2L);
            }
            List<ChunkBuildScheduler.BuildResult> results = scheduler.poll(4, 0L);
            assertEquals(4, results.size());
            assertEquals(List.of(0, 1, 3, 5), order);
            // 排队任务按最近优先顺序构建，完成的结果按最近优先顺序排出。
            assertEquals(1, results.get(0).chunkX());
            assertEquals(3, results.get(1).chunkX());
            assertEquals(5, results.get(2).chunkX());
            assertEquals(0, results.get(3).chunkX());
            assertEquals(List.of(1, 3, 5, 100),
                    results.stream().map(ChunkBuildScheduler.BuildResult::priority).toList());
        }
    }

    private void staleVersionIsDiscardedWhenChunkIsEditedWhileBuilding() throws Exception {
        CountDownLatch v1Started = new CountDownLatch(1);
        CountDownLatch releaseV1 = new CountDownLatch(1);
        try (ChunkBuildScheduler scheduler = new ChunkBuildScheduler((chunkX, chunkZ, version, cancelled) -> {
            if (version == 1L) {
                v1Started.countDown();
                assertTrue(await(releaseV1));
            }
            return emptyMesh();
        }, 1, 8)) {
            scheduler.schedule(0, 0, 1L, 0);
            assertTrue(v1Started.await(5, TimeUnit.SECONDS));
            scheduler.schedule(0, 0, 2L, 0);
            releaseV1.countDown();
            List<ChunkBuildScheduler.BuildResult> results = collect(scheduler, 1);
            assertEquals(1, results.size());
            assertEquals(2L, results.get(0).version());
            assertTrue(scheduler.discardedCount() >= 1);
            assertTrue(scheduler.isDesired(ChunkBuildScheduler.key(0, 0), 2L));
            assertTrue(!scheduler.isDesired(ChunkBuildScheduler.key(0, 0), 1L));
        }
    }

    private void cancellationRemovesPendingAndInFlightResults() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ChunkBuildScheduler scheduler = new ChunkBuildScheduler((chunkX, chunkZ, version, cancelled) -> {
            started.countDown();
            assertTrue(await(release));
            return emptyMesh();
        }, 1, 4)) {
            long key = ChunkBuildScheduler.key(2, 3);
            scheduler.schedule(2, 3, 1L, 0);
            assertTrue(started.await(5, TimeUnit.SECONDS));
            scheduler.cancel(key);
            release.countDown();
            assertEquals(0, scheduler.pendingCount());
            Thread.sleep(50L);
            assertNull(scheduler.pollNext());
            scheduler.cancelIf(keyValue -> keyValue == key);
        }
    }

    private void pollHonorsResultBudgetAndCompletedBackpressure() throws Exception {
        AtomicInteger buildCalls = new AtomicInteger();
        CountDownLatch thirdBuild = new CountDownLatch(1);
        try (ChunkBuildScheduler scheduler = new ChunkBuildScheduler((chunkX, chunkZ, version, cancelled) -> {
            int call = buildCalls.incrementAndGet();
            if (call >= 3) {
                thirdBuild.countDown();
            }
            return emptyMesh();
        }, 1, 2)) {
            for (int index = 0; index < 12; index++) {
                scheduler.schedule(index, 0, 1L, index);
            }
            assertTrue(thirdBuild.await(5, TimeUnit.SECONDS));
            Thread.sleep(30L);
            assertTrue(scheduler.completedCount() <= 2,
                    "completed queue must stay bounded at maxCompleted=2");
            List<ChunkBuildScheduler.BuildResult> limited = scheduler.poll(1, 0L);
            assertEquals(1, limited.size());
            List<ChunkBuildScheduler.BuildResult> none = scheduler.poll(0, 0L);
            assertTrue(none.isEmpty());
            List<ChunkBuildScheduler.BuildResult> smallBudget = scheduler.poll(10, 1L);
            assertTrue(smallBudget.size() >= 1 && smallBudget.size() < 10,
                    "tiny time budget should stop after at least one ready result");
            int remaining = 12 - limited.size() - smallBudget.size();
            List<ChunkBuildScheduler.BuildResult> rest = collect(scheduler, remaining);
            assertEquals(remaining, rest.size());
        }
    }

    private void snapshotCaptureIsIsolatedFromLaterLiveEdits() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        world.setBlockState(1, 2, 1, fixture.stone.defaultState());
        world.setBlockState(17, 2, 1, fixture.stone.defaultState());
        ChunkSnapshot snapshot = ChunkSnapshot.capture(world, 0, 0);
        world.setBlockState(1, 2, 1, fixture.air.defaultState());
        world.setBlockState(17, 2, 1, fixture.air.defaultState());
        assertEquals(fixture.stone.defaultState(), snapshot.blockAt(1, 2, 1));
        assertEquals(fixture.stone.defaultState(), snapshot.blockAt(17, 2, 1),
                "snapshot must include the one-block neighbor-chunk border");
        assertNotNull(snapshot.blockAt(1, 2, 1));
        assertNull(snapshot.blockAt(1, 200, 1));
    }

    private static List<ChunkBuildScheduler.BuildResult> collect(
            ChunkBuildScheduler scheduler, int expected) throws Exception {
        List<ChunkBuildScheduler.BuildResult> results = new ArrayList<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (results.size() < expected && System.nanoTime() < deadline) {
            ChunkBuildScheduler.BuildResult result = scheduler.pollNext();
            if (result != null) {
                results.add(result);
            } else {
                Thread.sleep(2L);
            }
        }
        return results;
    }
}
