package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.storage.WorldStorageException;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPersistenceTest {

    @Test
    void roundTripPersistsEquipmentSurvivalItemEntitiesChestAndFurnace() {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            GameplayFixture fixture = new GameplayFixture();
            World world = fixture.newWorld(41L);
            world.getOrCreateChunk(0, 0);

            Entity actor = new Entity(1, fixture.walker, new Vec3(1.25, 55.5, -2.75));
            world.addEntity(actor);
            actor.setHealth(12.5);
            actor.setVelocity(new Vec3(0.1, 0.2, 0.3));
            actor.setYaw(30.0f);
            actor.setPitch(-10.0f);
            actor.setOnGround(true);
            actor.setFoodLevel(7);
            actor.setSaturation(3.5f);
            actor.setExhaustion(2.25f);
            actor.setAirSupply(120);
            actor.setVisualFlag(ResourceLocation.of("game", "glow"), true);
            assertTrue(Equipment.equip(world, actor, EquipmentSlot.HEAD,
                    ItemStack.of(fixture.helmet, 1, 2)));
            assertTrue(Equipment.equip(world, actor, EquipmentSlot.CHEST,
                    ItemStack.of(fixture.chestplate, 1, 4)));
            assertTrue(Equipment.equip(world, actor, EquipmentSlot.MAIN_HAND,
                    ItemStack.of(fixture.stoneItem, 7)));
            assertTrue(Equipment.equip(world, actor, EquipmentSlot.OFF_HAND,
                    ItemStack.of(fixture.dirtItem, 3)));

            ItemEntity itemEntity = ItemDrops.spawn(
                    world, fixture.itemType, new Vec3(2.5, 56.0, 2.5),
                    ItemStack.of(fixture.stoneItem, 9), 15).orElseThrow();
            itemEntity.setAge(42);
            itemEntity.setVelocity(new Vec3(-0.05, 0.1, 0.02));

            BlockPos chestPos = new BlockPos(4, 60, 4);
            world.setBlockState(chestPos, fixture.chest.defaultState());
            ChestBlockEntity chest = assertInstanceOf(
                    ChestBlockEntity.class, world.createBlockEntity(GameplayFixture.id("chest"), chestPos));
            chest.inventoryOrThrow().setStack(0, ItemStack.of(fixture.stoneItem, 5));
            chest.inventoryOrThrow().setStack(26, ItemStack.of(fixture.dirtItem, 64));
            chest.putString("label", "loot");

            BlockPos furnacePos = new BlockPos(6, 60, 6);
            world.setBlockState(furnacePos, fixture.furnace.defaultState());
            FurnaceBlockEntity furnace = assertInstanceOf(
                    FurnaceBlockEntity.class, world.createBlockEntity(GameplayFixture.id("furnace"), furnacePos));
            furnace.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_INPUT, ItemStack.of(fixture.rawItem, 2));
            furnace.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_FUEL, ItemStack.of(fixture.fuelItem, 3));
            furnace.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_OUTPUT, ItemStack.of(fixture.cookedItem, 1));
            furnace.putInt(FurnaceBlockEntity.KEY_BURN_TIME, 80);
            furnace.putInt(FurnaceBlockEntity.KEY_BURN_TOTAL, 100);
            furnace.putInt(FurnaceBlockEntity.KEY_COOK_PROGRESS, 3);

            Path file = workspace.path("current-full.mvxw");
            BinaryWorldStorage storage = new BinaryWorldStorage();
            storage.save(world, file);
            World loaded = storage.load(file, fixture.registries, fixture.events, fixture.newPipeline());

            Entity restoredActor = loaded.entity(1).orElseThrow();
            assertInstanceOf(Entity.class, restoredActor);
            assertEquals(new Vec3(1.25, 55.5, -2.75), restoredActor.position());
            assertEquals(new Vec3(0.1, 0.2, 0.3), restoredActor.velocity());
            assertEquals(30.0f, restoredActor.yaw());
            assertEquals(-10.0f, restoredActor.pitch());
            assertTrue(restoredActor.isOnGround());
            assertEquals(12.5, restoredActor.health(), 1.0e-9);
            assertEquals(7, restoredActor.foodLevel());
            assertEquals(3.5f, restoredActor.saturation(), 1.0e-6f);
            assertEquals(2.25f, restoredActor.exhaustion(), 1.0e-6f);
            assertEquals(120, restoredActor.airSupply());
            assertTrue(restoredActor.hasVisualFlag(ResourceLocation.of("game", "glow")));
            assertEquals(2, restoredActor.equipment(EquipmentSlot.HEAD).damage());
            assertSame(fixture.helmet, restoredActor.equipment(EquipmentSlot.HEAD).item());
            assertEquals(4, restoredActor.equipment(EquipmentSlot.CHEST).damage());
            assertEquals(7, restoredActor.equipment(EquipmentSlot.MAIN_HAND).count());
            assertEquals(3, restoredActor.equipment(EquipmentSlot.OFF_HAND).count());
            assertTrue(restoredActor.equipment(EquipmentSlot.LEGS).isEmpty());

            ItemEntity restoredItem = assertInstanceOf(
                    ItemEntity.class, loaded.entity(itemEntity.id()).orElseThrow());
            assertEquals(9, restoredItem.stack().count());
            assertSame(fixture.stoneItem, restoredItem.stack().item());
            assertEquals(42, restoredItem.age());
            assertEquals(15, restoredItem.pickupDelay());
            assertEquals(new Vec3(-0.05, 0.1, 0.02), restoredItem.velocity());

            ChestBlockEntity restoredChest = assertInstanceOf(
                    ChestBlockEntity.class, loaded.getBlockEntity(chestPos).orElseThrow());
            assertEquals(5, restoredChest.inventoryOrThrow().getStack(0).count());
            assertEquals(64, restoredChest.inventoryOrThrow().getStack(26).count());
            assertEquals("loot", restoredChest.getString("label", ""));

            FurnaceBlockEntity restoredFurnace = assertInstanceOf(
                    FurnaceBlockEntity.class, loaded.getBlockEntity(furnacePos).orElseThrow());
            assertEquals(80, restoredFurnace.burnTimeRemaining());
            assertEquals(100, restoredFurnace.burnTimeTotal());
            assertEquals(3, restoredFurnace.cookProgress());
            assertEquals(2, restoredFurnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_INPUT).count());
            assertEquals(3, restoredFurnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_FUEL).count());
            assertEquals(1, restoredFurnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
        }
    }

    @Test
    void malformedCurrentFormatFilesFailWithStrictDiagnostics() throws IOException {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            GameplayFixture fixture = new GameplayFixture();
            BinaryWorldStorage storage = new BinaryWorldStorage();

            Path invalidKind = workspace.path("invalid-kind.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(invalidKind))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                output.writeInt(0);
                output.writeInt(1);
                writeEntityHeader(output, 1, "walker", 20.0);
                output.writeByte(2); // 无效种类
            }
            WorldStorageException kindFailure = loadFailure(storage, invalidKind, fixture);
            assertTrue(kindFailure.getMessage().contains("Invalid entity kind"));

            Path invalidItem = workspace.path("invalid-item.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(invalidItem))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                output.writeInt(0);
                output.writeInt(1);
                writeEntityHeader(output, 1, "walker", 20.0);
                output.writeByte(1);
                output.writeUTF(GameplayFixture.id("stone").toString());
                output.writeInt(0); // 无效计数
                output.writeInt(0);
                output.writeInt(1);
                output.writeInt(0);
            }
            WorldStorageException itemFailure = loadFailure(storage, invalidItem, fixture);
            assertTrue(itemFailure.getMessage().contains("Invalid item entity stack"));

            Path invalidFood = workspace.path("invalid-food.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(invalidFood))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                output.writeInt(0);
                output.writeInt(1);
                writeEntityHeader(output, 1, "walker", 20.0);
                writeDefaultEntityTail(output, 21, 5.0f, 0.0f, 300);
            }
            WorldStorageException foodFailure = loadFailure(storage, invalidFood, fixture);
            assertTrue(foodFailure.getMessage().contains("Invalid food level"));

            Path invalidEquipment = workspace.path("invalid-equipment.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(invalidEquipment))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                output.writeInt(0);
                output.writeInt(1);
                writeEntityHeader(output, 1, "walker", 20.0);
                output.writeByte(0);
                output.writeInt(20);
                output.writeFloat(5.0f);
                output.writeFloat(0.0f);
                output.writeInt(300);
                output.writeInt(1);
                output.writeUTF(EquipmentSlot.CHEST.name());
                output.writeUTF(GameplayFixture.id("helmet").toString());
                output.writeInt(1);
                output.writeInt(0);
            }
            WorldStorageException equipmentFailure = loadFailure(storage, invalidEquipment, fixture);
            assertTrue(equipmentFailure.getMessage().contains("not allowed in equipment slot"));

            Path invalidBlockKind = workspace.path("invalid-be-kind.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(invalidBlockKind))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                writeEmptyChunk(output, fixture);
                output.writeInt(0); // 实体
                output.writeInt(1); // 方块实体
                output.writeInt(0);
                output.writeInt(60);
                output.writeInt(0);
                output.writeUTF(GameplayFixture.id("chest").toString());
                output.writeByte(3); // 无效的持久性类型
            }
            WorldStorageException blockKindFailure = loadFailure(storage, invalidBlockKind, fixture);
            assertTrue(blockKindFailure.getMessage().contains("Invalid block entity kind"));

            Path mismatchedKind = workspace.path("mismatched-be-kind.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(mismatchedKind))) {
                writeHeader(output, BinaryWorldStorage.FORMAT_VERSION, fixture);
                writeEmptyChunk(output, fixture);
                output.writeInt(0);
                output.writeInt(1);
                output.writeInt(0);
                output.writeInt(60);
                output.writeInt(0);
                output.writeUTF(GameplayFixture.id("furnace").toString());
                output.writeByte(1); // 胸部类型为 3-槽位类型
            }
            WorldStorageException mismatchFailure = loadFailure(storage, mismatchedKind, fixture);
            assertTrue(mismatchFailure.getMessage().contains("Invalid block entity"));

            Path unsupported = workspace.path("future-version.mvxw");
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(unsupported))) {
                writeHeader(output, 2, fixture);
            }
            WorldStorageException versionFailure = loadFailure(storage, unsupported, fixture);
            assertTrue(versionFailure.getMessage().contains("Unsupported world save format version 2"));
            assertTrue(versionFailure.getMessage().contains("supported version is 1"));
        }
    }

    private static WorldStorageException loadFailure(
            BinaryWorldStorage storage, Path file, GameplayFixture fixture) {
        return assertThrows(WorldStorageException.class,
                () -> storage.load(file, fixture.registries, fixture.events, fixture.newPipeline()));
    }

    private static void writeHeader(DataOutputStream output, int version, GameplayFixture fixture)
            throws IOException {
        output.writeInt(BinaryWorldStorage.MAGIC);
        output.writeInt(version);
        output.writeUTF(GameplayFixture.DIMENSION.toString());
        output.writeLong(55L);
    }

    private static void writeEntityHeader(
            DataOutputStream output, int id, String typePath, double health) throws IOException {
        output.writeInt(id);
        output.writeUTF(GameplayFixture.id(typePath).toString());
        for (int index = 0; index < 6; index++) {
            output.writeDouble(0.0);
        }
        output.writeFloat(0.0f);
        output.writeFloat(0.0f);
        output.writeBoolean(false);
        output.writeDouble(health);
        output.writeInt(0); // 效果
        output.writeInt(0); // 视觉标志
    }

    private static void writeDefaultEntityTail(
            DataOutputStream output,
            int foodLevel,
            float saturation,
            float exhaustion,
            int airSupply) throws IOException {
        output.writeByte(0);
        output.writeInt(foodLevel);
        output.writeFloat(saturation);
        output.writeFloat(exhaustion);
        output.writeInt(airSupply);
        output.writeInt(0); // 设备
    }

    private static void writeEmptyChunk(DataOutputStream output, GameplayFixture fixture) throws IOException {
        output.writeInt(1); // 区块数
        output.writeInt(0);
        output.writeInt(0);
        output.writeInt(8); // 高度为 128 的部分
        for (int section = 0; section < 8; section++) {
            output.writeByte(1);
            output.writeInt(1);
            output.writeUTF(GameplayFixture.id("air").toString());
            output.writeInt(0);
            output.writeInt(64);
            for (int word = 0; word < 64; word++) {
                output.writeLong(0L);
            }
        }
    }
}
