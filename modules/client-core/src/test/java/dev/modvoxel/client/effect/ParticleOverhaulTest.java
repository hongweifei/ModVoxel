package dev.modvoxel.client.effect;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.render.ParticleMeshBuilder;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticleOverhaulTest {

    private TestWorld fixture;
    private ProceduralAtlas atlas;
    private AtlasSprite stoneSprite;

    @BeforeEach
    void setUp() {
        fixture = TestWorld.create();
        atlas = ProceduralAtlas.generate(fixture.registries.registry(dev.modvoxel.api.registry.Registries.BLOCK));
        stoneSprite = atlas.spriteForBlock(ResourceLocation.of("test", "stone"));
    }

    @Test
    void storageTypesFadeAndLifetimeAreDeterministicAndBounded() {
        supportsAtLeast2048ParticlesAndUsesPrimitiveSoaStorage();
        particleTypesCarryDistinctAtlasUvsAndFallbackTextures();
        fadeInOutAndLifetimeAreDeterministic();
    }

    @Test
    void collisionAndBatchSortingRespectSimulationOrderAndSpriteUvs() {
        collisionStopsOrBouncesCollidingParticles();
        particleBatchIsSortedBackToFrontAndUsesSpriteUvs();
    }

    private void supportsAtLeast2048ParticlesAndUsesPrimitiveSoaStorage() {
        ParticleSystem system = new ParticleSystem(11L);
        int accepted = 0;
        for (int index = 0; index < ParticleSystem.MAX_PARTICLES + 50; index++) {
            if (system.spawnTyped(
                    new Vec3(index % 8, 1, 0), new Vec3(0, 0.1, 0), 1.0f, 0.05f, 0xFFFFFF, 1.0f, 0.2f,
                    ParticleSystem.ParticleType.DUST, null, false, 1.0f, 1.0f)) {
                accepted++;
            }
        }
        assertTrue(ParticleSystem.MAX_PARTICLES >= 2048);
        assertEquals(ParticleSystem.MAX_PARTICLES, accepted);
        assertEquals(ParticleSystem.MAX_PARTICLES, system.count());
        assertEquals(0.0f, system.age(0), 1.0e-6f);
    }

    private void fadeInOutAndLifetimeAreDeterministic() {
        ParticleSystem first = new ParticleSystem(123L);
        ParticleSystem second = new ParticleSystem(123L);
        for (ParticleSystem system : new ParticleSystem[] {first, second}) {
            system.spawnTyped(
                    new Vec3(0, 1, 0), new Vec3(0, 0, -1), 1.0f, 0.1f, 0xFFFFFF, 2.0f, 0.5f,
                    ParticleSystem.ParticleType.FLAME, atlas.particleSprite("flame"), false, 1.5f, 1.0f);
            system.spawnBlockDebris(new Vec3(1, 1, 1), stoneSprite, 1.5f);
            system.spawnFlameSmoke(new Vec3(2, 2, 2), atlas.particleSprite("flame"), atlas.particleSprite("smoke"));
            system.spawnWaterSplash(new Vec3(3, 2, 3), atlas.particleSprite("splash"), atlas.particleSprite("bubble"));
            system.spawnAmbientSnow(new Vec3(4, 3, 4), atlas.particleSprite("snow"), 4);
        }
        assertEquals(first.count(), second.count());
        assertEquals(0.0f, first.alpha(0), 1.0e-6f);
        first.update(0.2f, null);
        second.update(0.2f, null);
        assertTrue(first.alpha(0) > 0.9f);
        assertEquals(first.count(), second.count());
        for (int index = 0; index < first.count(); index++) {
            assertEquals(first.x(index), second.x(index));
            assertEquals(first.y(index), second.y(index));
            assertEquals(first.z(index), second.z(index));
            assertEquals(first.type(index), second.type(index));
            assertEquals(first.uv0U(index), second.uv0U(index));
        }
        ParticleSystem fade = new ParticleSystem(3L);
        fade.spawnTyped(new Vec3(0, 0, 0), Vec3.ZERO, 1.0f, 0.1f, 0xFFFFFF, 0.0f, 0.0f,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f);
        fade.update(0.85f, null);
        float nearEnd = fade.alpha(0);
        assertTrue(nearEnd > 0.0f && nearEnd < 0.6f, "alpha should fade out near end of life");
        assertEquals(0, fade.update(0.2f, null));
        assertTrue(fade.isEmpty());
    }

    private void particleTypesCarryDistinctAtlasUvsAndFallbackTextures() {
        ParticleSystem system = new ParticleSystem(21L);
        system.spawnBlockDebris(new Vec3(0, 1, 0), stoneSprite, 1.0f);
        int debrisIndex = system.count() - 1;
        assertEquals(ParticleSystem.ParticleType.BLOCK_DEBRIS, system.type(debrisIndex));
        assertTrue(system.hasSprite(debrisIndex));
        assertEquals(stoneSprite.u0(), system.uv0U(debrisIndex), 1.0e-7f);
        assertEquals(stoneSprite.v1(), system.uv1V(debrisIndex), 1.0e-7f);

        system.spawnWaterSplash(new Vec3(0, 1, 0), atlas.particleSprite("splash"), atlas.particleSprite("bubble"));
        boolean sawSplash = false;
        boolean sawDroplet = false;
        for (int index = 0; index < system.count(); index++) {
            if (system.type(index) == ParticleSystem.ParticleType.SPLASH) {
                sawSplash = true;
            }
            if (system.type(index) == ParticleSystem.ParticleType.DROPLET) {
                sawDroplet = true;
            }
        }
        assertTrue(sawSplash && sawDroplet, "water entry should emit splash and droplet types");
        assertTrue(system.spawnWaterBubble(new Vec3(0, 1, 0), atlas.particleSprite("bubble")) == 1);
        assertTrue(system.spawnAmbientSnow(new Vec3(0, 2, 0), atlas.particleSprite("snow"), 4) == 4);
        assertTrue(system.spawnFlameSmoke(new Vec3(0, 2, 0), atlas.particleSprite("flame"),
                atlas.particleSprite("smoke")) >= 1);

        // 没有显式精灵通过类型的回退纹理渲染的类型化粒子。
        ParticleSystem typed = new ParticleSystem(5L);
        assertTrue(typed.spawnTyped(new Vec3(0, 1, -2), Vec3.ZERO, 1.0f, 0.1f, 0xAA8844, 0.0f, 0.0f,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f));
        typed.update(0.1f, null);
        ParticleMeshBuilder builder = new ParticleMeshBuilder();
        Camera camera = new Camera(new Vec3(0, 1, 0), 0.0f, 0.0f, 70.0f, 0.05f, 100.0f);
        MeshData mesh = builder.build(camera, typed, atlas);
        assertEquals(VoxelMesher.LAYOUT, mesh.layout());
        assertEquals(4, mesh.vertexCount());
        float[] vertices = mesh.vertexData();
        AtlasSprite dust = atlas.particleSprite("dust");
        for (int vertex = 0; vertex < 4; vertex++) {
            float u = vertices[vertex * 12 + 6];
            float v = vertices[vertex * 12 + 7];
            assertTrue(u >= dust.u0() - 1.0e-6f && u <= dust.u1() + 1.0e-6f);
            assertTrue(v >= dust.v0() - 1.0e-6f && v <= dust.v1() + 1.0e-6f);
            assertEquals(0.0f, vertices[vertex * 12 + 5], "particle billboards must not use greedy marker");
        }
    }

    private void collisionStopsOrBouncesCollidingParticles() {
        ParticleSystem system = new ParticleSystem(9L);
        system.spawnTyped(
                new Vec3(0, 1.5, 0), new Vec3(0, -4, 0), 1.0f, 0.1f, 0xFFFFFF, 10.0f, 0.0f,
                ParticleSystem.ParticleType.BLOCK_DEBRIS, stoneSprite, true, 2.0f, 1.0f);
        ParticleSystem.Collider floor = (x, y, z) -> y < 1.0;
        system.update(0.2f, floor);
        assertTrue(system.y(0) >= 1.0, "colliding particle must not sink through solid ground");
        assertTrue(system.velocityY(0) >= 0.0, "falling particle should bounce or stop on floor");
        assertNotEquals(0.0f, system.rotation(0), "spin integrates per particle");

        ParticleSystem nonColliding = new ParticleSystem(9L);
        nonColliding.spawnTyped(
                new Vec3(0, 1.5, 0), new Vec3(0, -4, 0), 1.0f, 0.1f, 0xFFFFFF, 10.0f, 0.0f,
                ParticleSystem.ParticleType.SMOKE, null, false, 2.0f, 1.0f);
        nonColliding.update(0.2f, floor);
        assertTrue(nonColliding.y(0) < 1.0, "non-colliding smoke passes through blocks");
    }

    private void particleBatchIsSortedBackToFrontAndUsesSpriteUvs() {
        ParticleSystem particles = new ParticleSystem(1L);
        particles.spawnTyped(new Vec3(0, 0, -2), Vec3.ZERO, 1.0f, 0.1f, 0xFFFFFF, 0, 0,
                ParticleSystem.ParticleType.BLOCK_DEBRIS, stoneSprite, false, 0.0f, 1.0f);
        particles.spawnTyped(new Vec3(0, 0, -6), Vec3.ZERO, 1.0f, 0.1f, 0xFFFFFF, 0, 0,
                ParticleSystem.ParticleType.BLOCK_DEBRIS, stoneSprite, false, 0.0f, 1.0f);
        particles.update(0.25f, null);
        assertEquals(2, particles.count());
        Camera camera = new Camera(new Vec3(0, 0, 0), 0.0f, 0.0f, 70.0f, 0.05f, 100.0f);
        MeshData mesh = new ParticleMeshBuilder().build(camera, particles, atlas);
        assertEquals(8, mesh.vertexCount());
        assertEquals(12, mesh.indexCount());
        float[] vertices = mesh.vertexData();
        float firstQuadZ = (vertices[2] + vertices[14] + vertices[26] + vertices[38]) / 4.0f;
        float secondQuadZ = (vertices[50] + vertices[62] + vertices[74] + vertices[86]) / 4.0f;
        assertTrue(firstQuadZ < secondQuadZ, "farther particles must be emitted first");
        for (int vertex = 0; vertex < 8; vertex++) {
            int offset = vertex * 12;
            assertTrue(vertices[offset + 6] >= stoneSprite.u0() - 1.0e-6f);
            assertTrue(vertices[offset + 6] <= stoneSprite.u1() + 1.0e-6f);
            assertTrue(vertices[offset + 7] >= stoneSprite.v0() - 1.0e-6f);
            assertTrue(vertices[offset + 7] <= stoneSprite.v1() + 1.0e-6f);
            assertEquals(1.0f, vertices[offset + 9], 1.0e-6f);
            assertTrue(vertices[offset + 11] > 0.0f && vertices[offset + 11] <= 0.95f);
        }
        assertFalse(mesh.indexCount() == 0);
    }
}
