package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.mods.kit.ContentIds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseMobSystemTest {

    private static final Set<String> CORE_HOSTILES = Set.of("zombie", "skeleton", "creeper", "spider");

    @Test
    void spawnEggsCreateConfiguredMobsAndConsumeItems() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8201L);
        Block stone = harness.block("stone");
        BlockPos ground = new BlockPos(5, 100, 5);
        world.setBlockState(ground, stone.defaultState());
        EntityType zombieType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(harness.id("zombie"));
        assertTrue(harness.item("zombie_spawn_egg").settings().spawnEntity().isPresent());
        assertTrue(harness.item("cow_spawn_egg").settings().spawnEntity().isPresent());
        assertTrue(harness.item("warden_spawn_egg").settings().spawnEntity().isEmpty(),
                "unimplemented species must not fake spawn eggs");

        var inventory = new dev.modvoxel.engine.inventory.Inventory(1);
        inventory.setStack(0, ItemStack.of(harness.item("zombie_spawn_egg"), 1));
        assertTrue(BlockActions.useBlock(world, harness.events, inventory, 0, ground));
        assertTrue(inventory.getStack(0).isEmpty());
        Entity zombie = world.entities().stream()
                .filter(entity -> entity.type() == zombieType)
                .findFirst().orElseThrow();
        assertEquals(101.0, zombie.position().y(), 1.0e-9);
        assertTrue(zombie.goals().goals().size() >= 2);
        VillagerRaidScenarios.run(harness);
    }

    @Test
    void skeletonShootsCreeperExplodesAndDropsAppearAsItems() {
        skeletonArrowsDamageDistantTargetAndConsumeAmmo();
        creeperFusesExplodesAndDropsGunpowder();
    }

    private void skeletonArrowsDamageDistantTargetAndConsumeAmmo() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8202L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        Registry<EntityType> types = harness.registries.registry(Registries.ENTITY_TYPE);
        EntityType skeletonType = types.getOrThrow(harness.id("skeleton"));
        EntityType cowType = types.getOrThrow(harness.id("cow"));
        Entity skeleton = world.spawnEntity(skeletonType, new Vec3(5.5, 101.0, 5.5)).orElseThrow();
        Entity cow = world.spawnEntity(cowType, new Vec3(12.5, 101.0, 5.5)).orElseThrow();
        int initialAmmo = skeleton.getInt("ammo", 0);
        assertTrue(initialAmmo > 0);
        double initialHealth = cow.health();
        for (int tick = 0; tick < 120 && cow.health() >= initialHealth; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(cow.health() < initialHealth, "skeleton arrow should damage target");
        assertTrue(skeleton.getInt("ammo", 0) < initialAmmo, "ranged shot must consume ammo");
    }

    private void creeperFusesExplodesAndDropsGunpowder() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8203L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        Registry<EntityType> types = harness.registries.registry(Registries.ENTITY_TYPE);
        EntityType creeperType = types.getOrThrow(harness.id("creeper"));
        EntityType cowType = types.getOrThrow(harness.id("cow"));
        Entity creeper = world.spawnEntity(creeperType, new Vec3(5.5, 101.0, 5.5)).orElseThrow();
        Entity cow = world.spawnEntity(cowType, new Vec3(6.5, 101.0, 5.5)).orElseThrow();
        double initialHealth = cow.health();
        for (int tick = 0; tick < 140 && world.entity(creeper.id()).isPresent(); tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(world.entity(creeper.id()).isEmpty(), "creeper should explode after fuse");
        assertTrue(cow.health() < initialHealth, "explosion should damage nearby cow");
        ResourceLocation gunpowder = ContentIds.locateItem(world.registries(), "gunpowder");
        if (gunpowder != null) {
            assertTrue(world.entities().stream().anyMatch(entity -> entity instanceof ItemEntity item
                            && item.stack().item() == world.registries().registry(Registries.ITEM)
                                    .getOrThrow(gunpowder)),
                    "creeper death drops should spawn as item entities");
        }
    }

    @Test
    void passiveAnimalsPanicGrowAndPersistMobDataAndAi() throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8204L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        Registry<EntityType> types = harness.registries.registry(Registries.ENTITY_TYPE);
        EntityType sheepType = types.getOrThrow(harness.id("sheep"));
        EntityType cowType = types.getOrThrow(harness.id("cow"));
        EntityType skeletonType = types.getOrThrow(harness.id("skeleton"));
        Entity sheep = world.spawnEntity(sheepType, new Vec3(3.5, 101.0, 3.5)).orElseThrow();
        assertTrue(sheep.getInt("variant", -1) >= 0 && sheep.getInt("variant", -1) <= 15);
        Combat.damage(world, sheep, DamageSource.fromEntity(DamageKind.GENERIC, 0), 1.0);
        assertTrue(sheep.getLong("panic_until", 0L) > world.currentTick());
        Vec3 before = sheep.position();
        for (int tick = 0; tick < 15; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(sheep.position().distanceTo(before) > 0.05, "damaged passive should flee");

        Entity cow = world.spawnEntity(cowType, new Vec3(8.5, 101.0, 8.5)).orElseThrow();
        cow.putBoolean("baby", true);
        cow.putInt("growth_ticks", 5);
        cow.setVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "baby"), true);
        for (int tick = 0; tick < 5; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertFalse(cow.getBoolean("baby", true));
        assertFalse(cow.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "baby")));

        sheep.putInt("variant", 9);
        cow.putBoolean("baby", true);
        cow.putInt("growth_ticks", 50);
        Entity skeleton = world.spawnEntity(skeletonType, new Vec3(12.5, 101.0, 12.5)).orElseThrow();
        skeleton.putInt("ammo", 7);
        skeleton.setTargetEntityId(sheep.id());
        Path dir = Files.createDirectories(Path.of(".work", "base-mob-test"));
        Path file = dir.resolve("mobs.mvxw");
        BinaryWorldStorage storage = new BinaryWorldStorage();
        try {
            storage.save(world, file);
            World loaded = storage.load(file, harness.registries, harness.events,
                    new DefaultWorldPipeline(harness.events));
            Entity restoredSheep = loaded.entity(sheep.id()).orElseThrow();
            Entity restoredCow = loaded.entity(cow.id()).orElseThrow();
            Entity restoredSkeleton = loaded.entity(skeleton.id()).orElseThrow();
            assertEquals(9, restoredSheep.getInt("variant", -1));
            assertTrue(restoredCow.getBoolean("baby", false));
            assertEquals(50, restoredCow.getInt("growth_ticks", 0));
            assertEquals(7, restoredSkeleton.getInt("ammo", 0));
            assertEquals(sheep.id(), restoredSkeleton.targetEntityId());
            assertTrue(restoredCow.goals().goals().size() >= 2, "loaded mob AI must be reattached");
            assertTrue(restoredSkeleton.goals().goals().size() >= 2);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 尽力清理 .work 测试数据。
                    }
                });
            }
        }
    }

    @Test
    void aquaticMobsMoveAndBaseNaturalSpawningPopulatesLoadedChunks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World waterWorld = harness.newWorld(8205L);
        Block stone = harness.block("stone");
        Block water = harness.block("water");
        fillPlatform(waterWorld, stone, 0, 15, 0, 15, 100);
        for (int x = 1; x < 10; x++) {
            for (int z = 1; z < 10; z++) {
                waterWorld.setBlockState(x, 101, z, water.defaultState());
                waterWorld.setBlockState(x, 102, z, water.defaultState());
            }
        }
        EntityType codType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of(BaseMod.NAMESPACE, "cod"));
        Entity cod = waterWorld.spawnEntity(codType, new Vec3(4.5, 101.2, 4.5)).orElseThrow();
        assertTrue(cod.getBoolean("aquatic", false));
        assertTrue(cod.getBoolean("no_fall", false));
        Vec3 before = cod.position();
        for (int tick = 0; tick < 25; tick++) {
            waterWorld.tick(waterWorld.currentTick() + 1);
        }
        assertTrue(cod.position().distanceTo(before) > 0.02, "aquatic goal should move fish");
        assertEquals(10.0, cod.health(), 1.0e-9, "aquatic mobs must not drown");

        World spawnWorld = harness.newWorld(8206L);
        fillPlatform(spawnWorld, stone, 0, 15, 0, 15, 100);
        BaseTestHarness.tick(spawnWorld, 260);
        boolean spawnedHostile = spawnWorld.entities().stream().anyMatch(entity -> {
            ResourceLocation id = harness.registries.registry(Registries.ENTITY_TYPE)
                    .keyOf(entity.type()).map(key -> key.location()).orElse(null);
            return id != null && CORE_HOSTILES.contains(id.path());
        });
        assertTrue(spawnedHostile, "base natural spawner should populate dark loaded chunks after initial delay");

        World dayWorld = harness.newWorld(8207L);
        fillPlatform(dayWorld, stone, 0, 15, 0, 15, 100);
        dayWorld.tick(6000);
        assertTrue(dayWorld.entities().stream().anyMatch(entity -> {
            ResourceLocation id = harness.registries.registry(Registries.ENTITY_TYPE)
                    .keyOf(entity.type()).map(key -> key.location()).orElse(null);
            return id != null && Set.of("cow", "pig", "sheep", "chicken", "rabbit").contains(id.path());
        }), "daylight loaded chunks should spawn passive creatures");
        assertTrue(dayWorld.entities().stream().noneMatch(entity -> {
            ResourceLocation id = harness.registries.registry(Registries.ENTITY_TYPE)
                    .keyOf(entity.type()).map(key -> key.location()).orElse(null);
            return id != null && CORE_HOSTILES.contains(id.path());
        }), "hostile rules must respect maximum light");
    }

    private static void fillPlatform(
            World world, Block block, int minX, int maxX, int minZ, int maxZ, int y) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlockState(x, y, z, block.defaultState());
            }
        }
    }
}
