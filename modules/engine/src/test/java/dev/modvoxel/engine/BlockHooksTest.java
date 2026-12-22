package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockEntityTickEvent;
import dev.modvoxel.engine.block.BlockNeighborUpdateEvent;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.storage.WorldStorageException;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockHooksTest {

    private static final String NS = "hooks";

    private static final class Fixture {
        final GameRegistry registries = new GameRegistry();
        final SimpleEventBus events = new SimpleEventBus();
        final Block air;
        final Block stone;
        final Block ticking;
        final Block crate;
        final Block brokenCrate;
        final Item stoneItem;
        final Item crateItem;
        final Item brokenCrateItem;
        final EntityType walker;
        final ResourceLocation dimensionId = id("world");

        Fixture() {
            RegistryKey<BlockEntityType> crateType = registries.register(
                    Registries.BLOCK_ENTITY_TYPE, id("crate"),
                    new BlockEntityType(new BlockEntitySettings(true, 2)));
            RegistryKey<Block> airKey = registries.register(Registries.BLOCK, id("air"), new Block(
                    BlockSettings.builder().solid(false).fullCube(false).opaque(false)
                            .replaceable(true).breakable(false).hardness(0.0f).build()));
            RegistryKey<Block> stoneKey = registries.register(Registries.BLOCK, id("stone"),
                    new Block(BlockSettings.builder().hardness(1.5f)
                            .property(BlockProperty.enumOf("axis", Axis.class, Axis.Y)).build()));
            RegistryKey<Block> crateKey = registries.register(Registries.BLOCK, id("crate"),
                    new Block(BlockSettings.builder().hardness(2.0f)
                            .blockEntityType(crateType.location()).build()));
            RegistryKey<Block> tickingKey = registries.register(Registries.BLOCK, id("ticking"),
                    new Block(BlockSettings.builder().hardness(0.5f).randomTickable(true).build()));
            RegistryKey<Block> brokenCrateKey = registries.register(Registries.BLOCK, id("broken_crate"),
                    new Block(BlockSettings.builder().hardness(2.0f)
                            .blockEntityType(id("missing_type")).build()));
            RegistryKey<Item> stoneItemKey = registries.register(Registries.ITEM, id("stone"),
                    new Item(ItemSettings.builder().placeableBlock(stoneKey.location()).build()));
            RegistryKey<Item> crateItemKey = registries.register(Registries.ITEM, id("crate"),
                    new Item(ItemSettings.builder().placeableBlock(crateKey.location()).build()));
            RegistryKey<Item> brokenCrateItemKey = registries.register(Registries.ITEM, id("broken_crate"),
                    new Item(ItemSettings.builder().placeableBlock(brokenCrateKey.location()).build()));
            RegistryKey<EntityType> walkerKey = registries.register(Registries.ENTITY_TYPE, id("walker"),
                    new EntityType(new EntitySettings(20.0, 0.8, 1.8, 0.1, EntityCategory.MISC)));
            registries.register(Registries.BIOME, id("plains"), new Biome(BiomeSettings.builder()
                    .surfaceBlock(stoneKey.location()).subsurfaceBlock(stoneKey.location())
                    .surfaceDepth(1).build()));
            registries.register(Registries.DIMENSION, dimensionId, new Dimension(DimensionSettings.builder()
                    .emptyBlock(airKey.location()).baseBlock(stoneKey.location())
                    .defaultBiome(id("plains")).minY(-64).height(128).seaLevel(-40).build()));
            registries.freeze();
            air = registries.registry(Registries.BLOCK).getOrThrow(airKey);
            stone = registries.registry(Registries.BLOCK).getOrThrow(stoneKey);
            ticking = registries.registry(Registries.BLOCK).getOrThrow(tickingKey);
            crate = registries.registry(Registries.BLOCK).getOrThrow(crateKey);
            brokenCrate = registries.registry(Registries.BLOCK).getOrThrow(brokenCrateKey);
            stoneItem = registries.registry(Registries.ITEM).getOrThrow(stoneItemKey);
            crateItem = registries.registry(Registries.ITEM).getOrThrow(crateItemKey);
            brokenCrateItem = registries.registry(Registries.ITEM).getOrThrow(brokenCrateItemKey);
            walker = registries.registry(Registries.ENTITY_TYPE).getOrThrow(walkerKey);
        }

        DefaultWorldPipeline newPipeline() {
            return new DefaultWorldPipeline(events);
        }

        World newWorld(long seed) {
            return new World(new WorldSettings(dimensionId, seed), registries, events, newPipeline());
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    @Test
    void blockEntityLifecycleAndWorldHooksExecute() throws IOException {
        blockEntityTypedDataInventoryTickAndSaveRoundtrip();
        blockEntityIsRemovedWhenBlockChangesAndPlacementFailsForMissingType();
        blockUseNeighborScheduledRandomAndStepHooksFire();
    }

    void blockEntityTypedDataInventoryTickAndSaveRoundtrip() throws IOException {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            Fixture fixture = new Fixture();
            World world = fixture.newWorld(11L);
            BlockPos position = new BlockPos(2, 20, 2);
            Inventory inventory = new Inventory(2);
            inventory.setStack(0, ItemStack.of(fixture.crateItem, 1));
            assertTrue(BlockActions.tryPlace(world, fixture.events, inventory, 0, position));
            assertEquals(fixture.crate, world.getBlockState(position).block());
            BlockEntity placed = world.getBlockEntity(position).orElseThrow();
            assertEquals(2, placed.inventoryOrThrow().size());

            placed.putData("byte", DataTag.ofByte((byte) 7));
            placed.putData("short", DataTag.ofShort((short) -300));
            placed.putData("long", DataTag.ofLong(1234567890123L));
            placed.putData("float", DataTag.ofFloat(1.5f));
            placed.putData("double", DataTag.ofDouble(-2.25));
            placed.putData("string", DataTag.ofString("frozen"));
            placed.putData("flag", DataTag.ofBoolean(true));
            placed.putData("bytes", DataTag.ofByteArray(new byte[] {1, 2, 3}));
            placed.putData("ints", DataTag.ofIntArray(new int[] {4, 5}));
            placed.putData("longs", DataTag.ofLongArray(new long[] {6L}));
            placed.putInt("counter", 41);
            assertEquals(41, placed.getInt("counter", 0));
            assertEquals("fallback", placed.getString("missing", "fallback"));
            assertThrows(IllegalArgumentException.class, () -> placed.putInt("bad key!", 1));
            placed.inventoryOrThrow().setStack(0, ItemStack.of(fixture.stoneItem, 5));
            placed.inventoryOrThrow().setStack(1, ItemStack.of(fixture.crateItem, 1));

            AtomicInteger customTicks = new AtomicInteger();
            world.removeBlockEntity(position);
            BlockEntity custom = new BlockEntity(world.registries().registry(Registries.BLOCK_ENTITY_TYPE)
                    .getOrThrow(id("crate")), position) {
                @Override
                public void tick(World tickWorld, long currentTick) {
                    customTicks.incrementAndGet();
                    putLong("last_tick", currentTick);
                }
            };
            custom.putData("byte", DataTag.ofByte((byte) 7));
            custom.putData("short", DataTag.ofShort((short) -300));
            custom.putData("long", DataTag.ofLong(1234567890123L));
            custom.putData("float", DataTag.ofFloat(1.5f));
            custom.putData("double", DataTag.ofDouble(-2.25));
            custom.putData("string", DataTag.ofString("frozen"));
            custom.putData("flag", DataTag.ofBoolean(true));
            custom.putData("bytes", DataTag.ofByteArray(new byte[] {1, 2, 3}));
            custom.putData("ints", DataTag.ofIntArray(new int[] {4, 5}));
            custom.putData("longs", DataTag.ofLongArray(new long[] {6L}));
            custom.inventoryOrThrow().setStack(0, ItemStack.of(fixture.stoneItem, 5));
            custom.inventoryOrThrow().setStack(1, ItemStack.of(fixture.crateItem, 1));
            world.setBlockEntity(custom);

            AtomicInteger tickEvents = new AtomicInteger();
            fixture.events.subscribe(BlockEntityTickEvent.class, event -> tickEvents.incrementAndGet());
            world.tick(1);
            world.tick(2);
            assertEquals(2, customTicks.get());
            assertEquals(2L, custom.getLong("last_tick", -1L));
            assertEquals(2, tickEvents.get());
            assertThrows(IllegalStateException.class,
                    () -> world.setBlockEntity(new BlockEntity(custom.type(), position)));
            assertThrows(IllegalStateException.class,
                    () -> world.createBlockEntity(id("crate"), position));

            Path saveFile = workspace.path("block-entities.mvxw");
            BinaryWorldStorage storage = new BinaryWorldStorage();
            storage.save(world, saveFile);
            World loaded = storage.load(saveFile, fixture.registries, fixture.events, fixture.newPipeline());

            BlockEntity restored = loaded.getBlockEntity(position).orElseThrow();
            assertEquals(fixture.crate, loaded.getBlockState(position).block());
            assertEquals(2, restored.inventoryOrThrow().size());
            assertEquals(ItemStack.of(fixture.stoneItem, 5), restored.inventoryOrThrow().getStack(0));
            assertEquals(ItemStack.of(fixture.crateItem, 1), restored.inventoryOrThrow().getStack(1));
            assertEquals(custom.dataSnapshot(), restored.dataSnapshot());
            assertEquals(DataTag.ofByteArray(new byte[] {1, 2, 3}), restored.data("bytes").orElseThrow());
            assertEquals(DataTag.ofIntArray(new int[] {4, 5}), restored.data("ints").orElseThrow());
            assertEquals(DataTag.ofLongArray(new long[] {6L}), restored.data("longs").orElseThrow());
            assertFalse(restored.data("absent").isPresent());
        }
    }

    void blockEntityIsRemovedWhenBlockChangesAndPlacementFailsForMissingType() {
        Fixture fixture = new Fixture();
        World world = fixture.newWorld(12L);
        BlockPos position = new BlockPos(1, 10, 1);
        world.setBlockState(position, fixture.crate.defaultState());
        world.createBlockEntity(id("crate"), position);
        assertTrue(world.getBlockEntity(position).isPresent());
        world.setBlockState(position, fixture.stone.defaultState());
        assertTrue(world.getBlockEntity(position).isEmpty(),
                "changing the block removes its block entity");
        assertThrows(IndexOutOfBoundsException.class,
                () -> world.createBlockEntity(id("crate"), new BlockPos(1, 9999, 1)));

        BlockPos brokenPosition = new BlockPos(2, 10, 2);
        Inventory inventory = new Inventory(1);
        inventory.setStack(0, ItemStack.of(fixture.brokenCrateItem, 1));
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> BlockActions.tryPlace(world, fixture.events, inventory, 0, brokenPosition));
        assertTrue(failure.getMessage().contains("unregistered block entity type"));
        assertEquals(fixture.air.defaultState(), world.getBlockState(brokenPosition));
        assertEquals(1, inventory.getStack(0).count());
    }

    void blockUseNeighborScheduledRandomAndStepHooksFire() {
        Fixture fixture = new Fixture();
        World world = fixture.newWorld(13L);
        ChunkColumn column = world.getOrCreateChunk(0, 0);

        List<BlockNeighborUpdateEvent> neighborEvents = new ArrayList<>();
        fixture.events.subscribe(BlockNeighborUpdateEvent.class, neighborEvents::add);
        world.setBlockState(1, 10, 1, fixture.stone.defaultState());
        world.setBlockState(2, 10, 1, fixture.stone.defaultState());
        assertTrue(neighborEvents.stream().anyMatch(event ->
                event.position().equals(new BlockPos(1, 10, 1))
                        && event.neighborPosition().equals(new BlockPos(2, 10, 1))
                        && event.neighborState().equals(fixture.stone.defaultState())));

        List<BlockScheduledTickEvent> scheduledEvents = new ArrayList<>();
        fixture.events.subscribe(BlockScheduledTickEvent.class, scheduledEvents::add);
        BlockPos duePosition = new BlockPos(3, 10, 3);
        world.setBlockState(duePosition, fixture.stone.defaultState());
        world.scheduleBlockTick(duePosition, fixture.stone, 2);
        BlockPos canceledPosition = new BlockPos(4, 10, 3);
        world.setBlockState(canceledPosition, fixture.stone.defaultState());
        world.scheduleBlockTick(canceledPosition, fixture.stone, 1);
        world.setBlockState(canceledPosition, fixture.air.defaultState());
        world.tick(1);
        assertTrue(scheduledEvents.stream().noneMatch(event -> event.position().equals(duePosition)));
        assertTrue(scheduledEvents.stream().noneMatch(event -> event.position().equals(canceledPosition)),
                "changed block type cancels scheduled tick");
        world.tick(2);
        assertTrue(scheduledEvents.stream().anyMatch(event ->
                event.position().equals(duePosition) && event.currentTick() == 2L));

        for (int sectionIndex = 0; sectionIndex < world.sectionCount(); sectionIndex++) {
            column.section(sectionIndex).fill(fixture.ticking.defaultState());
        }
        List<BlockPos> randomPositions = new ArrayList<>();
        List<Long> randomTicks = new ArrayList<>();
        Set<BlockRandomTickEvent> randomEventInstances =
                Collections.newSetFromMap(new IdentityHashMap<>());
        fixture.events.subscribe(BlockRandomTickEvent.class, event -> {
            assertEquals(event.x(), event.position().x());
            assertEquals(event.y(), event.position().y());
            assertEquals(event.z(), event.position().z());
            randomPositions.add(event.position());
            randomTicks.add(event.currentTick());
            randomEventInstances.add(event);
        });
        world.tick(3);
        assertEquals(world.sectionCount() * 3, randomPositions.size());
        assertTrue(randomTicks.stream().allMatch(tick -> tick == 3L));
        assertEquals(1, randomEventInstances.size(), "world reuses one random tick event per tick");
        for (int sectionIndex = 0; sectionIndex < world.sectionCount(); sectionIndex++) {
            column.section(sectionIndex).fill(fixture.air.defaultState());
        }

        Inventory hand = new Inventory(1);
        hand.setStack(0, ItemStack.of(fixture.stoneItem, 3));
        BlockPos usePosition = new BlockPos(5, 10, 5);
        world.setBlockState(usePosition, fixture.stone.defaultState());
        assertFalse(BlockActions.useBlock(world, fixture.events, hand, 0, usePosition));
        fixture.events.subscribe(BlockUseEvent.class, event -> {
            assertEquals(fixture.stone, event.state().block());
            event.container().setStack(event.slot(), event.held().shrink(1));
            event.cancel();
        });
        assertTrue(BlockActions.useBlock(world, fixture.events, hand, 0, usePosition));
        assertEquals(2, hand.getStack(0).count());

        List<EntityStepEvent> stepEvents = new ArrayList<>();
        fixture.events.subscribe(EntityStepEvent.class, stepEvents::add);
        world.setBlockState(5, 10, 5, fixture.stone.defaultState());
        world.setBlockState(6, 10, 5, fixture.stone.defaultState());
        Entity entity = new Entity(1, fixture.walker, new Vec3(5.5, 12.0, 5.5));
        world.addEntity(entity);
        EntityPhysics.move(world, entity, new Vec3(0.0, -5.0, 0.0));
        assertTrue(entity.isOnGround());
        assertTrue(stepEvents.stream().anyMatch(event ->
                event.position().equals(new BlockPos(5, 10, 5)) && event.entity() == entity));
        stepEvents.clear();
        EntityPhysics.move(world, entity, new Vec3(1.0, -0.1, 0.0));
        assertTrue(stepEvents.stream().anyMatch(event ->
                event.position().equals(new BlockPos(6, 10, 5))),
                "moving onto a new ground block emits a step event");
    }

    @Test
    void storageLoadsCurrentFormatWorldsAndRejectsMalformedOrFutureData() throws IOException {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            Fixture fixture = new Fixture();
            BinaryWorldStorage storage = new BinaryWorldStorage();
            Path currentFile = workspace.path("current.mvxw");
            World probe = fixture.newWorld(31L);
            ChunkColumn column = probe.getOrCreateChunk(0, 0);
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(currentFile))) {
                output.writeInt(BinaryWorldStorage.MAGIC);
                output.writeInt(BinaryWorldStorage.FORMAT_VERSION);
                output.writeUTF(fixture.dimensionId.toString());
                output.writeLong(31L);
                output.writeLong(0L);
                output.writeByte(0);
                output.writeInt(0);
                java.util.Map<String, String> defaults = new java.util.TreeMap<>();
                for (dev.modvoxel.engine.world.GameRules.Definition definition
                        : dev.modvoxel.engine.world.GameRules.definitions()) {
                    defaults.put(definition.name(), definition.defaultValue());
                }
                output.writeInt(defaults.size());
                for (java.util.Map.Entry<String, String> entry : defaults.entrySet()) {
                    output.writeUTF(entry.getKey());
                    output.writeUTF(entry.getValue());
                }
                output.writeInt(1);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(column.sectionCount());
                for (int sectionIndex = 0; sectionIndex < column.sectionCount(); sectionIndex++) {
                    output.writeByte(1);
                    output.writeInt(1);
                    output.writeUTF(id("air").toString());
                    output.writeInt(0);
                    output.writeInt(64);
                    for (int word = 0; word < 64; word++) {
                        output.writeLong(0L);
                    }
                }
                output.writeInt(0); // 实体
                output.writeInt(0); // 方块实体
                output.writeInt(0); // 持久世界数据
            }
            World loaded = storage.load(currentFile, fixture.registries, fixture.events, fixture.newPipeline());
            assertEquals(new WorldSettings(fixture.dimensionId, 31L), loaded.settings());
            assertTrue(loaded.isChunkLoaded(0, 0));
            assertEquals(fixture.air.defaultState(), loaded.getBlockState(0, 0, 0));
            assertEquals(0, loaded.entityCount());
            assertEquals(0, loaded.blockEntityCount());

            // 有效的空当前格式世界之后的尾随字节。
            Path trailing = workspace.path("trailing.mvxw");
            ByteArrayOutputStream trailingBytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(trailingBytes)) {
                output.writeInt(BinaryWorldStorage.MAGIC);
                output.writeInt(BinaryWorldStorage.FORMAT_VERSION);
                output.writeUTF(fixture.dimensionId.toString());
                output.writeLong(5L);
                writeDefaultWorldState(output);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(0x7FFFFFFF);
            }
            Files.write(trailing, trailingBytes.toByteArray());
            WorldStorageException trailingFailure = assertThrows(WorldStorageException.class,
                    () -> storage.load(trailing, fixture.registries, fixture.events, fixture.newPipeline()));
            assertTrue(trailingFailure.getMessage().contains("trailing data"));

            // 未注册当前格式的实体类型。
            Path badEntity = workspace.path("bad-entity.mvxw");
            ByteArrayOutputStream entityBytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(entityBytes)) {
                output.writeInt(BinaryWorldStorage.MAGIC);
                output.writeInt(BinaryWorldStorage.FORMAT_VERSION);
                output.writeUTF(fixture.dimensionId.toString());
                output.writeLong(5L);
                writeDefaultWorldState(output);
                output.writeInt(0);
                output.writeInt(1);
                output.writeInt(1);
                output.writeUTF(id("ghost").toString());
                output.writeDouble(0.0);
                output.writeDouble(0.0);
                output.writeDouble(0.0);
                output.writeDouble(0.0);
                output.writeDouble(0.0);
                output.writeDouble(0.0);
                output.writeFloat(0.0f);
                output.writeFloat(0.0f);
                output.writeBoolean(false);
                output.writeDouble(1.0);
                output.writeInt(0);
                output.writeInt(0);
                output.writeByte(0);
                output.writeInt(20);
                output.writeFloat(5.0f);
                output.writeFloat(0.0f);
                output.writeInt(300);
                output.writeInt(0);
                output.writeInt(0);
            }
            Files.write(badEntity, entityBytes.toByteArray());
            WorldStorageException missingType = assertThrows(WorldStorageException.class,
                    () -> storage.load(badEntity, fixture.registries, fixture.events, fixture.newPipeline()));
            assertTrue(missingType.getMessage().contains("Unregistered entity type"));

            // 以当前格式重复实体 id。
            ByteArrayOutputStream duplicateBytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(duplicateBytes)) {
                output.writeInt(BinaryWorldStorage.MAGIC);
                output.writeInt(BinaryWorldStorage.FORMAT_VERSION);
                output.writeUTF(fixture.dimensionId.toString());
                output.writeLong(5L);
                writeDefaultWorldState(output);
                output.writeInt(0);
                output.writeInt(2);
                for (int repeat = 0; repeat < 2; repeat++) {
                    output.writeInt(4);
                    output.writeUTF(id("walker").toString());
                    output.writeDouble(0.0);
                    output.writeDouble(0.0);
                    output.writeDouble(0.0);
                    output.writeDouble(0.0);
                    output.writeDouble(0.0);
                    output.writeDouble(0.0);
                    output.writeFloat(0.0f);
                    output.writeFloat(0.0f);
                    output.writeBoolean(false);
                    output.writeDouble(20.0);
                    output.writeInt(0);
                    output.writeInt(0);
                    output.writeByte(0);
                    output.writeInt(20);
                    output.writeFloat(5.0f);
                    output.writeFloat(0.0f);
                    output.writeInt(300);
                    output.writeInt(0);
                    output.writeInt(-1);
                    output.writeInt(0);
                }
                output.writeInt(0);
            }
            Path duplicateFile = workspace.path("duplicate-entity.mvxw");
            Files.write(duplicateFile, duplicateBytes.toByteArray());
            WorldStorageException duplicateFailure = assertThrows(WorldStorageException.class,
                    () -> storage.load(duplicateFile, fixture.registries, fixture.events, fixture.newPipeline()));
            assertTrue(duplicateFailure.getMessage().contains("Duplicate entity id"));

            // 方块实体引用已卸载的区块失败。
            Path orphanBlockEntity = workspace.path("orphan-block-entity.mvxw");
            ByteArrayOutputStream orphanBytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(orphanBytes)) {
                output.writeInt(BinaryWorldStorage.MAGIC);
                output.writeInt(BinaryWorldStorage.FORMAT_VERSION);
                output.writeUTF(fixture.dimensionId.toString());
                output.writeLong(5L);
                writeDefaultWorldState(output);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(1);
                output.writeInt(0);
                output.writeInt(0);
                output.writeInt(0);
                output.writeUTF(id("crate").toString());
                output.writeByte(0);
                output.writeInt(0);
                output.writeInt(2);
            }
            Files.write(orphanBlockEntity, orphanBytes.toByteArray());
            WorldStorageException orphanFailure = assertThrows(WorldStorageException.class,
                    () -> storage.load(orphanBlockEntity, fixture.registries, fixture.events, fixture.newPipeline()));
            assertTrue(orphanFailure.getMessage().contains("Chunk is not loaded"));
        }
    }

    private static void writeDefaultWorldState(DataOutputStream output) throws IOException {
        output.writeLong(0L);
        output.writeByte(0);
        output.writeInt(0);
        java.util.Map<String, String> defaults = new java.util.TreeMap<>();
        for (dev.modvoxel.engine.world.GameRules.Definition definition
                : dev.modvoxel.engine.world.GameRules.definitions()) {
            defaults.put(definition.name(), definition.defaultValue());
        }
        output.writeInt(defaults.size());
        for (java.util.Map.Entry<String, String> entry : defaults.entrySet()) {
            output.writeUTF(entry.getKey());
            output.writeUTF(entry.getValue());
        }
    }
}
