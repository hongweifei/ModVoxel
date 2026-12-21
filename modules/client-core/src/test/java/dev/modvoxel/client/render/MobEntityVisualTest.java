package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.TerrainVertexSink;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobEntityVisualTest {

    private static final int STRIDE = VoxelMesher.LAYOUT.floatsPerVertex();

    @Test
    void coreMobsUseDistinctDeterministicMeshesAndBabyFuseStates() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        Entity entity = new Entity(world.allocateEntityId(), fixture.driftCubeType, new Vec3(2.5, 10.0, 2.5));
        AtlasSprite sprite = ProceduralAtlas.generate(
                        fixture.registries.registry(Registries.BLOCK),
                        fixture.registries.registry(Registries.ENTITY_TYPE),
                        fixture.registries.registry(Registries.ITEM))
                .findEntitySprite(ResourceLocation.of("test", "drift_cube"))
                .orElseThrow(() -> new IllegalStateException("missing fixture entity sprite"));
        EntityMeshGeometry geometry = new EntityMeshGeometry();

        TerrainVertexSink codSink = new TerrainVertexSink();
        geometry.emitEntity(codSink, new TerrainVertexSink(), entity, "cod", sprite, false, 1L);
        assertTrue(codSink.vertexCount() >= 24 * 2, "fish uses compact aquatic mesh");
        assertTrue(codSink.vertexCount() < 24 * 6, "fish must not render as a quadruped");

        TerrainVertexSink spiderSink = new TerrainVertexSink();
        geometry.emitEntity(spiderSink, new TerrainVertexSink(), entity, "spider", sprite, false, 1L);
        assertTrue(spiderSink.vertexCount() >= 24 * 6, "spider has low body plus legs");

        TerrainVertexSink adultSink = new TerrainVertexSink();
        geometry.emitEntity(adultSink, new TerrainVertexSink(), entity, "cow", sprite, false, 1L);
        entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "baby"), true);
        TerrainVertexSink babySink = new TerrainVertexSink();
        geometry.emitEntity(babySink, new TerrainVertexSink(), entity, "cow", sprite, false, 2L);
        assertTrue(maxY(babySink) < maxY(adultSink), "baby flag scales rendered geometry down");
        assertNotEquals(adultSink.vertexCount(), 0);

        TerrainVertexSink idleCreeper = new TerrainVertexSink();
        geometry.emitEntity(idleCreeper, new TerrainVertexSink(), entity, "creeper", sprite, false, 3L);
        assertTrue(maxEmission(idleCreeper) == 0.0f);
        entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "creeper_fuse"), true);
        TerrainVertexSink fusingCreeper = new TerrainVertexSink();
        geometry.emitEntity(fusingCreeper, new TerrainVertexSink(), entity, "creeper", sprite, false, 4L);
        assertTrue(maxEmission(fusingCreeper) > 0.2f, "creeper fuse flag drives emissive animation");
    }

    private static float maxY(TerrainVertexSink sink) {
        float[] vertices = sink.vertexDataUnsafe();
        float max = Float.NEGATIVE_INFINITY;
        for (int vertex = 0; vertex < sink.vertexCount(); vertex++) {
            max = Math.max(max, vertices[vertex * STRIDE + 1]);
        }
        return max;
    }

    private static float maxEmission(TerrainVertexSink sink) {
        float[] vertices = sink.vertexDataUnsafe();
        float best = 0.0f;
        for (int vertex = 0; vertex < sink.vertexCount(); vertex++) {
            best = Math.max(best, vertices[vertex * STRIDE + 10]);
        }
        return best;
    }
}
