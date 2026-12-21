package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.engine.block.BlockNeighborUpdateEvent;
import dev.modvoxel.engine.block.BlockNeighborUpdateFastEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.block.BlockStateChangedEvent;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FastBlockDispatchTest {

    @Test
    void nestedFastDispatchAndChunkCacheResolutionStayCorrect() {
        fastEventsMirrorSnapshotEventsAndSurviveNestedDispatch();
        chunkCacheResolvesManyLoadedChunksCorrectly();
    }

    void fastEventsMirrorSnapshotEventsAndSurviveNestedDispatch() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(31L);
        List<BlockStateChangeFastEvent> fastStates = new ArrayList<>();
        List<BlockStateChangedEvent> snapshotStates = new ArrayList<>();
        List<BlockNeighborUpdateFastEvent> fastNeighbors = new ArrayList<>();
        List<BlockNeighborUpdateEvent> snapshotNeighbors = new ArrayList<>();

        fixture.events.subscribe(BlockStateChangeFastEvent.class, event -> {
            int x = event.x();
            int y = event.y();
            int z = event.z();
            BlockState previous = event.previousState();
            BlockState current = event.newState();
            fastStates.add(new BlockStateChangeFastEvent(world, x, y, z, previous, current));
            if (x == 1 && y == 10 && z == 1) {
                // 嵌套调度不得覆盖后面代码看到的外部快速事件。
                world.setBlockState(2, 10, 1, fixture.stone.defaultState());
                assertEquals(1, x);
                assertEquals(10, y);
                assertEquals(1, z);
                assertEquals(fixture.stone.defaultState(), current);
            }
        });
        fixture.events.subscribe(BlockStateChangedEvent.class, snapshotStates::add);
        fixture.events.subscribe(BlockNeighborUpdateFastEvent.class, event ->
                fastNeighbors.add(new BlockNeighborUpdateFastEvent(
                        world,
                        event.x(), event.y(), event.z(), event.state(),
                        event.neighborX(), event.neighborY(), event.neighborZ(), event.neighborState())));
        fixture.events.subscribe(BlockNeighborUpdateEvent.class, snapshotNeighbors::add);

        world.setBlockState(1, 10, 1, fixture.stone.defaultState());

        assertEquals(2, fastStates.size(), "outer and nested state changes are both dispatched");
        assertEquals(2, snapshotStates.size(), "snapshot state events remain compatible");
        assertEquals(fixture.stone.defaultState(), snapshotStates.get(0).newState());
        assertTrue(fastNeighbors.size() >= 12, "both changes notify loaded neighbors");
        assertEquals(snapshotNeighbors.size(), fastNeighbors.size(),
                "fast and snapshot neighbor dispatch cover the same loaded neighbors");
        assertTrue(snapshotNeighbors.stream().anyMatch(event ->
                event.position().x() == 1 && event.position().y() == 10 && event.position().z() == 1
                        && event.neighborPosition().x() == 2 && event.neighborState().equals(fixture.stone.defaultState())));
    }

    void chunkCacheResolvesManyLoadedChunksCorrectly() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(32L);
        for (int chunkX = -6; chunkX <= 6; chunkX++) {
            for (int chunkZ = -6; chunkZ <= 6; chunkZ++) {
                world.getOrCreateChunk(chunkX, chunkZ);
            }
        }
        assertEquals(169, world.loadedChunkCount());
        for (int chunkX = -6; chunkX <= 6; chunkX++) {
            for (int chunkZ = -6; chunkZ <= 6; chunkZ++) {
                int x = chunkX * 16 + 8;
                int z = chunkZ * 16 + 8;
                assertEquals(fixture.air.defaultState(), world.getLoadedBlockStateOrNull(x, 0, z));
                assertEquals(1L, world.chunkVersion(chunkX, chunkZ));
            }
        }
        assertEquals(-1L, world.chunkVersion(99, 99));
    }
}
