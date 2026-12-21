package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.spawn.NaturalSpawner;
import dev.modvoxel.engine.spawn.SpawnGroup;
import dev.modvoxel.engine.spawn.SpawnRule;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalSpawnAndEntityDataTest {

    @Test
    void naturalSpawnerIsDeterministicBoundedAndNeverGeneratesChunks() {
        spawnsDeterministicallyWithCapacityAndNoChunkGeneration();
        aquaticRulesRequireWaterColumns();
    }

    private void spawnsDeterministicallyWithCapacityAndNoChunkGeneration() {
        List<String> first = spawnSnapshot(101L);
        List<String> second = spawnSnapshot(101L);
        assertEquals(first, second, "same seed and rules must produce identical spawns");
        assertTrue(first.size() >= 2, "configured land rule should spawn a group");

        TestContent content = TestContent.create();
        World empty = content.newWorld(303L);
        NaturalSpawner spawner = new NaturalSpawner(content.events);
        spawner.setInitialAttemptsPerChunk(4).setAttemptsPerChunk(4).setSpawnChance(1.0);
        spawner.addRule(SpawnRule.builder(TestContent.id("walker"))
                .group(SpawnGroup.MONSTER).weight(1).groupSize(1, 2)
                .light(0, 15).height(1, 1).medium(SpawnRule.Medium.LAND).build());
        empty.tick(1);
        assertEquals(0, empty.loadedChunkCount(), "spawner must not force generation of chunks");
        assertEquals(0, empty.entityCount());
    }

    private static List<String> spawnSnapshot(long seed) {
        TestContent content = TestContent.create();
        World world = content.newWorld(seed);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                world.setBlockState(x, 0, z, content.stone.defaultState());
            }
        }
        NaturalSpawner spawner = new NaturalSpawner(content.events);
        spawner.setInitialAttemptsPerChunk(8)
                .setAttemptsPerChunk(8)
                .setSpawnChance(1.0)
                .setGroupCap(SpawnGroup.MONSTER, 5);
        spawner.addRule(SpawnRule.builder(TestContent.id("walker"))
                .group(SpawnGroup.MONSTER).weight(1).groupSize(1, 2)
                .light(0, 15).height(1, 1).medium(SpawnRule.Medium.LAND).build());
        world.tick(1);
        assertTrue(world.entityCount() <= 5, "spawn group cap must bound population");
        List<String> snapshot = new ArrayList<>();
        for (Entity entity : world.entities()) {
            snapshot.add(entity.type().settings().category() + ":"
                    + entity.position().x() + "," + entity.position().y() + "," + entity.position().z());
        }
        snapshot.sort(Comparator.naturalOrder());
        return snapshot;
    }

    private void aquaticRulesRequireWaterColumns() {
        TestContent content = TestContent.create();
        World world = content.newWorld(404L);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                world.setBlockState(x, 0, z, content.water.defaultState());
            }
        }
        NaturalSpawner spawner = new NaturalSpawner(content.events);
        spawner.setInitialAttemptsPerChunk(8).setAttemptsPerChunk(8).setSpawnChance(1.0);
        spawner.addRule(SpawnRule.builder(TestContent.id("walker"))
                .group(SpawnGroup.WATER_CREATURE).weight(1).groupSize(1, 1)
                .medium(SpawnRule.Medium.WATER).build());
        world.tick(1);
        assertTrue(world.entityCount() > 0, "water rule should spawn in water column");
        assertTrue(world.entities().stream().allMatch(entity -> entity.position().y() == 0.0));
    }

    @Test
    void naturalSpawnerHonorsBiomeAndTemperatureFilter() {
        GameplayFixture fixture = new GameplayFixture((world, worldX, worldZ) ->
                world.registries().registry(dev.modvoxel.api.registry.Registries.BIOME)
                        .getOrThrow(worldX < 8 ? GameplayFixture.BIOME_A : GameplayFixture.BIOME_B));
        World world = fixture.newWorld(606L);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                world.setBlockState(x, 0, z, fixture.stone.defaultState());
            }
        }
        NaturalSpawner spawner = new NaturalSpawner(fixture.events);
        spawner.setInitialAttemptsPerChunk(16)
                .setAttemptsPerChunk(16)
                .setSpawnChance(1.0);
        spawner.addRule(SpawnRule.builder(GameplayFixture.id("walker"))
                .group(SpawnGroup.MONSTER).weight(1).groupSize(1, 1).light(0, 15)
                .height(1, 1).medium(SpawnRule.Medium.LAND)
                .biome(GameplayFixture.BIOME_A).build());
        world.tick(1);
        assertTrue(world.entityCount() > 0, "rule matching biome A should spawn");
        assertTrue(world.entities().stream().allMatch(entity -> entity.position().x() < 8.5),
                "spawns must stay inside the matching biome");

        TestContent otherContent = TestContent.create();
        World filtered = otherContent.newWorld(607L);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                filtered.setBlockState(x, 0, z, otherContent.stone.defaultState());
            }
        }
        NaturalSpawner dimensionSpawner = new NaturalSpawner(otherContent.events);
        dimensionSpawner.setInitialAttemptsPerChunk(4).setAttemptsPerChunk(4).setSpawnChance(1.0);
        dimensionSpawner.addRule(SpawnRule.builder(TestContent.id("walker"))
                .group(SpawnGroup.MONSTER).weight(1).light(0, 15).height(1, 1)
                .dimension(ResourceLocation.of("test", "other_dimension"))
                .medium(SpawnRule.Medium.LAND).build());
        filtered.tick(1);
        assertEquals(0, filtered.entityCount(), "rules for other dimensions must not spawn");
    }

    @Test
    void animalBreedingCreatesHalfHealthBabyWithCooldownAndGrowth() {
        TestContent content = TestContent.create();
        World world = content.newWorld(707L);
        Entity parentA = world.spawnEntity(content.walker, new Vec3(2.5, 10.0, 2.5)).orElseThrow();
        Entity parentB = world.spawnEntity(content.walker, new Vec3(4.5, 10.0, 2.5)).orElseThrow();
        Entity baby = dev.modvoxel.engine.spawn.AnimalBreeding.breed(world, parentA, parentB, 3).orElseThrow();
        assertTrue(dev.modvoxel.engine.spawn.AnimalBreeding.isBaby(baby));
        assertEquals(10.0, baby.health(), 1.0e-9);
        assertTrue(parentA.getLong(dev.modvoxel.engine.spawn.AnimalBreeding.KEY_BREED_COOLDOWN, 0L) > 0L);
        assertTrue(dev.modvoxel.engine.spawn.AnimalBreeding.breed(world, parentA, parentB, 3).isEmpty());
        for (int index = 0; index < 3; index++) {
            dev.modvoxel.engine.spawn.AnimalBreeding.tick(world);
        }
        assertTrue(!dev.modvoxel.engine.spawn.AnimalBreeding.isBaby(baby));
    }

    @Test
    void entityTargetAndTypedDataSurviveMvxwRoundTrip() throws Exception {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            GameplayFixture fixture = new GameplayFixture();
            World world = fixture.newWorld(55L);
            world.getOrCreateChunk(0, 0);
            Entity actor = new Entity(1, fixture.walker, new Vec3(1.5, 60.0, 2.5));
            Entity target = new Entity(2, fixture.walker, new Vec3(4.5, 60.0, 2.5));
            world.addEntity(actor);
            world.addEntity(target);
            actor.setTargetEntityId(target.id());
            actor.putInt("variant", 7);
            actor.putString("name", "mob");
            actor.putDouble("growth", 1.25);
            actor.putBoolean("baby", true);
            actor.putData("bytes", DataTag.ofByteArray(new byte[] {1, 2, 3}));
            actor.setEquipment(dev.modvoxel.api.content.EquipmentSlot.MAIN_HAND,
                    ItemStack.of(fixture.stoneItem, 3));

            Path file = workspace.path("mob-data.mvxw");
            BinaryWorldStorage storage = new BinaryWorldStorage();
            storage.save(world, file);
            World loaded = storage.load(file, fixture.registries, fixture.events, fixture.newPipeline());
            Entity restored = loaded.entity(1).orElseThrow();
            assertEquals(2, restored.targetEntityId());
            assertEquals(7, restored.getInt("variant", -1));
            assertEquals("mob", restored.getString("name", ""));
            assertEquals(1.25, restored.getDouble("growth", 0.0), 1.0e-9);
            assertTrue(restored.getBoolean("baby", false));
            assertNotNull(restored.data("bytes").orElse(null));
            assertEquals(3, restored.equipment(dev.modvoxel.api.content.EquipmentSlot.MAIN_HAND).count());
        }
    }
}
