package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityMeshBuilderTest {

    private static final int FLOATS = VoxelMesher.LAYOUT.floatsPerVertex();

    private TestWorld fixture;
    private ProceduralAtlas fullAtlas;
    private ProceduralAtlas blocksOnlyAtlas;
    private EntityMeshBuilder builder;

    @BeforeEach
    void setUp() {
        fixture = TestWorld.create();
        fullAtlas = ProceduralAtlas.generate(
                fixture.registries.registry(Registries.BLOCK),
                fixture.registries.registry(Registries.ENTITY_TYPE),
                fixture.registries.registry(Registries.ITEM));
        blocksOnlyAtlas = ProceduralAtlas.generate(fixture.registries.registry(Registries.BLOCK));
        builder = new EntityMeshBuilder();
    }

    private static Entity spawn(World world, EntityType type, Vec3 position) {
        Entity entity = new Entity(world.allocateEntityId(), type, position);
        assertTrue(world.addEntity(entity));
        return entity;
    }

    private static void assertBounds(MeshData data, Vec3 feet, double width, double height, double tolerance) {
        float[] vertices = data.vertexData();
        for (int index = 0; index < data.vertexCount(); index++) {
            int base = index * FLOATS;
            float x = vertices[base];
            float y = vertices[base + 1];
            float z = vertices[base + 2];
            assertTrue(x >= feet.x() - width * 0.5 - tolerance && x <= feet.x() + width * 0.5 + tolerance,
                    "x out of bounds: " + x + " for " + feet);
            assertTrue(y >= feet.y() - tolerance && y <= feet.y() + height + tolerance,
                    "y out of bounds: " + y + " for " + feet);
            assertTrue(z >= feet.z() - width * 0.5 - tolerance && z <= feet.z() + width * 0.5 + tolerance,
                    "z out of bounds: " + z + " for " + feet);
        }
    }

    private static void assertUvsInSprite(MeshData data, AtlasSprite sprite) {
        float[] vertices = data.vertexData();
        for (int index = 0; index < data.vertexCount(); index++) {
            int base = index * FLOATS;
            float u = vertices[base + 6];
            float v = vertices[base + 7];
            assertTrue(u >= sprite.u0() - 1.0e-5f && u <= sprite.u1() + 1.0e-5f, "u outside sprite: " + u);
            assertTrue(v >= sprite.v0() - 1.0e-5f && v <= sprite.v1() + 1.0e-5f, "v outside sprite: " + v);
        }
    }

    @Test
    void entityMeshesAreDeterministicAndRespectBoundsUvsYawAndAnimation() {
        buildsDeterministicMeshesForAllEntityKinds();
        frostbiteHumanoidMatchesBoundsUvsAndYawRotation();
        movingAndFreezingEntitiesAnimateWithinBounds();
    }

    @Test
    void entityStatesAndItemEntitiesSelectSpritesEmissionAndFallbacks() {
        deadAndHurtStatesAlterEmissionAndTranslucency();
        itemEntityUsesItemSpriteAndBlockItemEntitiesFallBackGracefully();
        itemEntitiesRenderTheHeldStackItemSprite();
        oldBlockOnlyAtlasSkipsEntitiesWithoutSprites();
    }

    private void buildsDeterministicMeshesForAllEntityKinds() {
        World world = fixture.newWorld();
        assertTrue(builder.build(world, fullAtlas).opaque().indexCount() == 0);
        spawn(world, fixture.frostbiteType, new Vec3(2.5, 1.0, 2.5));
        spawn(world, fixture.iceBallType, new Vec3(4.5, 2.0, 2.5));
        spawn(world, fixture.driftCubeType, new Vec3(6.5, 1.0, 2.5));
        spawn(world, fixture.itemStoneType, new Vec3(8.5, 1.0, 2.5));

        ChunkMesh first = builder.build(world, fullAtlas);
        ChunkMesh second = new EntityMeshBuilder().build(world, fullAtlas);
        // 人形（6 盒）+冰球（1 盒）+四足动物（6 盒）+物品（1 盒）= 14 盒。
        assertEquals(14 * 6 * 4, first.opaque().vertexCount());
        assertEquals(14 * 6 * 6, first.opaque().indexCount());
        assertEquals(14 * 6 * 2, first.opaque().triangleCount());
        assertEquals(0, first.translucent().indexCount());
        assertEquals(first.opaque(), second.opaque());
        assertEquals(first.translucent(), second.translucent());
        assertEquals(VoxelMesher.LAYOUT, first.opaque().layout());
    }

    private void frostbiteHumanoidMatchesBoundsUvsAndYawRotation() {
        World world = fixture.newWorld();
        Vec3 feet = new Vec3(2.5, 1.0, 2.5);
        Entity frostbite = spawn(world, fixture.frostbiteType, feet);
        AtlasSprite sprite = fullAtlas.spriteForEntity(ResourceLocation.of("test", "frostbite"));

        ChunkMesh baseMesh = builder.build(world, fullAtlas);
        assertEquals(6 * 6 * 4, baseMesh.opaque().vertexCount());
        assertBounds(baseMesh.opaque(), feet, 0.6, 1.95, 1.0e-4);
        assertUvsInSprite(baseMesh.opaque(), sprite);
        float[] baseVertices = baseMesh.opaque().vertexData();
        for (int index = 0; index < baseMesh.opaque().vertexCount(); index++) {
            int base = index * FLOATS;
            float nx = baseVertices[base + 3];
            float ny = baseVertices[base + 4];
            float nz = baseVertices[base + 5];
            assertEquals(1.0f, nx * nx + ny * ny + nz * nz, 1.0e-4f);
            assertEquals(1.0f, baseVertices[base + 9], 1.0e-5f);
            assertEquals(1.0f, baseVertices[base + 11], 1.0e-5f);
            assertTrue(baseVertices[base + 8] > 0.0f);
        }

        frostbite.setYaw(90.0f);
        MeshData rotated = builder.build(world, fullAtlas).opaque();
        assertNotEquals(baseMesh.opaque(), rotated);
        assertBounds(rotated, feet, 0.6, 1.95, 1.0e-4);
        float[] rotatedVertices = rotated.vertexData();
        for (int index = 0; index < rotated.vertexCount(); index++) {
            int base = index * FLOATS;
            double relativeX = baseVertices[base] - feet.x();
            double relativeZ = baseVertices[base + 2] - feet.z();
            // 实体偏航 90 将本地 +Z 旋转到世界 +X，将本地 +X 旋转到世界 -Z。
            assertEquals(relativeZ, rotatedVertices[base] - feet.x(), 1.0e-4, "rotated x");
            assertEquals(-relativeX, rotatedVertices[base + 2] - feet.z(), 1.0e-4, "rotated z");
            assertEquals(baseVertices[base + 1], rotatedVertices[base + 1], 1.0e-4);
        }

        frostbite.setYaw(0.0f);
        frostbite.setPitch(20.0f);
        MeshData pitched = builder.build(world, fullAtlas).opaque();
        assertNotEquals(baseMesh.opaque(), pitched);
        assertBounds(pitched, feet, 0.6, 1.95, 1.0e-4);
    }

    private void deadAndHurtStatesAlterEmissionAndTranslucency() {
        World world = fixture.newWorld();
        Entity iceBall = spawn(world, fixture.iceBallType, new Vec3(2.5, 3.0, 2.5));
        ChunkMesh normal = builder.build(world, fullAtlas);
        assertEquals(24, normal.opaque().vertexCount());
        assertEquals(0, normal.translucent().indexCount());
        float baseEmission = normal.opaque().vertexData()[10];

        iceBall.setInvulnerabilityTicks(5);
        ChunkMesh hurt = builder.build(world, fullAtlas);
        assertNotEquals(normal.opaque(), hurt.opaque());
        assertTrue(hurt.opaque().vertexData()[10] > baseEmission);
        iceBall.setInvulnerabilityTicks(0);

        iceBall.markDead();
        ChunkMesh dead = builder.build(world, fullAtlas);
        assertEquals(0, dead.opaque().vertexCount());
        assertEquals(24, dead.translucent().vertexCount());
        assertEquals(0.35f, dead.translucent().vertexData()[11], 1.0e-6f);
        assertTrue(dead.translucent().vertexData()[10] > baseEmission);
    }

    private void movingAndFreezingEntitiesAnimateWithinBounds() {
        World world = fixture.newWorld();
        Vec3 feet = new Vec3(3.5, 1.0, 3.5);
        Entity frostbite = spawn(world, fixture.frostbiteType, feet);
        MeshData idle = builder.build(world, fullAtlas).opaque();
        assertBounds(idle, feet, 0.6, 1.95, 1.0e-4);

        frostbite.setVelocity(new Vec3(0.3, 0.0, 0.2));
        MeshData walking = builder.build(world, fullAtlas).opaque();
        assertNotEquals(idle, walking);
        assertBounds(walking, feet, 0.6, 1.95, 1.0e-4);

        frostbite.setVelocity(Vec3.ZERO);
        frostbite.setVisualFlag(ResourceLocation.of("modvoxel.base", "freezing_shaking"), true);
        MeshData shaking = builder.build(world, fullAtlas).opaque();
        assertNotEquals(idle, shaking);
        assertBounds(shaking, feet, 0.6, 1.95, 0.02);
    }

    private void itemEntityUsesItemSpriteAndBlockItemEntitiesFallBackGracefully() {
        World world = fixture.newWorld();
        Vec3 feet = new Vec3(2.5, 1.0, 2.5);
        spawn(world, fixture.itemStoneType, feet);
        ResourceLocation typeId = ResourceLocation.of("test", "item_stone");
        AtlasSprite itemSprite = fullAtlas.spriteForItem(typeId);
        AtlasSprite entitySprite = fullAtlas.spriteForEntity(typeId);
        MeshData mesh = builder.build(world, fullAtlas).opaque();
        assertEquals(24, mesh.vertexCount());
        assertUvsInSprite(mesh, itemSprite);
        assertBounds(mesh, feet, 0.3, 0.3, 1.0e-4);
        // 物品和实体精灵占据不同的图集矩形。
        assertNotEquals(itemSprite.u0(), entitySprite.u0());
    }

    private void itemEntitiesRenderTheHeldStackItemSprite() {
        World world = fixture.newWorld();
        Item stoneItem = fixture.registries.registry(Registries.ITEM)
                .getOrThrow(ResourceLocation.of("test", "stone"));
        Item genericItem = fixture.registries.registry(Registries.ITEM)
                .getOrThrow(ResourceLocation.of("test", "item_stone"));
        ItemEntity itemEntity = new ItemEntity(
                world.allocateEntityId(),
                fixture.itemEntityType,
                new Vec3(2.5, 1.0, 2.5),
                ItemStack.of(stoneItem, 3));
        assertTrue(world.addEntity(itemEntity));

        MeshData stoneMesh = builder.build(world, fullAtlas).opaque();
        assertEquals(24, stoneMesh.vertexCount());
        assertUvsInSprite(stoneMesh, fullAtlas.spriteForItem(ResourceLocation.of("test", "stone")));
        assertBounds(stoneMesh, new Vec3(2.5, 1.0, 2.5), 0.25, 0.25, 1.0e-4);

        itemEntity.setStack(ItemStack.of(genericItem, 1));
        MeshData genericMesh = builder.build(world, fullAtlas).opaque();
        assertEquals(24, genericMesh.vertexCount());
        assertUvsInSprite(genericMesh, fullAtlas.spriteForItem(ResourceLocation.of("test", "item_stone")));
        assertNotEquals(stoneMesh, genericMesh);
        assertNotEquals(
                fullAtlas.spriteForEntity(ResourceLocation.of("test", "item")),
                fullAtlas.spriteForItem(ResourceLocation.of("test", "item_stone")));
    }

    private void oldBlockOnlyAtlasSkipsEntitiesWithoutSprites() {
        World world = fixture.newWorld();
        spawn(world, fixture.frostbiteType, new Vec3(2.5, 1.0, 2.5));
        spawn(world, fixture.iceBallType, new Vec3(4.5, 1.0, 2.5));
        ChunkMesh mesh = builder.build(world, blocksOnlyAtlas);
        assertEquals(0, mesh.opaque().indexCount());
        assertEquals(0, mesh.translucent().indexCount());
        assertFalse(fullAtlas.findEntitySprite(ResourceLocation.of("test", "frostbite")).isEmpty());
    }
}
