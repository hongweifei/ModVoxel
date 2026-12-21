package dev.modvoxel.engine;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.ItemPickupEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDropsTest {

    @Test
    void itemPickupAndPartialCollectionStayDeterministic() {
        itemEntityFallsHasPickupDelayAndPicksUpWithEvents();
        pickupCanPartiallyCollectAndLeaveRemainder();
    }

    @Test
    void dropMergingDespawnAndSpawnHelpersRespectStackLimits() {
        dropsMergeUpToStackSizeAndDespawnAfterAgeCap();
        blockBreakAsItemsSpawnsEntitiesAndDeathDropsHelperWorks();
    }

    void itemEntityFallsHasPickupDelayAndPicksUpWithEvents() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(10L);
        world.setBlockState(2, 40, 2, fixture.stone.defaultState());
        ItemStack stack = ItemStack.of(fixture.stoneItem, 5);
        ItemEntity item = ItemDrops.spawn(world, fixture.itemType, new Vec3(2.5, 41.2, 2.5), stack, 2)
                .orElseThrow();
        assertEquals(5, item.stack().count());
        assertEquals(2, item.pickupDelay());

        world.tick(1);
        assertEquals(1, item.pickupDelay());
        assertEquals(1, item.age());
        assertTrue(item.velocity().y() < 0.0);

        world.tick(2);
        for (int tick = 3; tick <= 20; tick++) {
            world.tick(tick);
        }
        assertEquals(0, item.pickupDelay());
        assertTrue(item.isOnGround(), "item entity should land on the solid block");
        assertEquals(41.0, item.position().y(), 1.0e-6);
        world.removeEntity(item.id());

        // 拾取延迟方块收集，直到达到零。
        ItemEntity delayed = ItemDrops.spawn(
                world, fixture.itemType, new Vec3(2.5, 41.0, 2.5), ItemStack.of(fixture.stoneItem, 1), 3)
                .orElseThrow();
        Entity picker = new Entity(100, fixture.walker, new Vec3(2.5, 41.0, 2.5));
        world.addEntity(picker);
        Inventory inventory = new Inventory(2);
        assertTrue(ItemDrops.pickup(world, picker, inventory).isEmpty());
        world.tick(21);
        world.tick(22);
        world.tick(23);
        assertEquals(0, delayed.pickupDelay());

        AtomicInteger pickupEvents = new AtomicInteger();
        Subscription cancel = fixture.events.subscribe(ItemPickupEvent.class, event -> {
            pickupEvents.incrementAndGet();
            assertEquals(picker.id(), event.picker().id());
            event.cancel();
        });
        assertTrue(ItemDrops.pickup(world, picker, inventory).isEmpty());
        assertEquals(1, pickupEvents.get());
        assertTrue(world.entity(delayed.id()).isPresent());
        cancel.unsubscribe();

        List<ItemStack> picked = ItemDrops.pickup(world, picker, inventory);
        assertEquals(1, picked.size());
        assertEquals(1, picked.get(0).count());
        assertTrue(inventory.getStack(0).item() == fixture.stoneItem);
        assertEquals(1, inventory.getStack(0).count());
        assertTrue(world.entity(delayed.id()).isEmpty());
    }

    void pickupCanPartiallyCollectAndLeaveRemainder() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(11L);
        ItemEntity item = ItemDrops.spawn(
                world, fixture.itemType, new Vec3(2.5, 50.0, 2.5), ItemStack.of(fixture.stoneItem, 5), 0)
                .orElseThrow();
        Entity picker = new Entity(2, fixture.walker, new Vec3(2.5, 50.0, 2.5));
        world.addEntity(picker);
        Inventory inventory = new Inventory(1);
        inventory.setStack(0, ItemStack.of(fixture.stoneItem, 62));

        List<ItemStack> picked = ItemDrops.pickup(world, picker, inventory, 1.5);
        assertEquals(1, picked.size());
        assertEquals(2, picked.get(0).count());
        assertEquals(64, inventory.getStack(0).count());
        assertTrue(world.entity(item.id()).isPresent(), "partial pickup keeps the item entity");
        assertEquals(3, item.stack().count());

        inventory.clear();
        List<ItemStack> rest = ItemDrops.pickup(world, picker, inventory);
        assertEquals(1, rest.size());
        assertEquals(3, rest.get(0).count());
        assertEquals(3, inventory.getStack(0).count());
        assertTrue(world.entity(item.id()).isEmpty());
    }

    void dropsMergeUpToStackSizeAndDespawnAfterAgeCap() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(12L);
        ItemEntity first = ItemDrops.spawn(
                world, fixture.itemType, new Vec3(2.5, 50.0, 2.5), ItemStack.of(fixture.stoneItem, 40), 0)
                .orElseThrow();
        ItemEntity second = ItemDrops.spawn(
                world, fixture.itemType, new Vec3(2.5, 50.0, 2.5), ItemStack.of(fixture.stoneItem, 40), 0)
                .orElseThrow();
        assertEquals(64, first.stack().count());
        assertEquals(16, second.stack().count());
        assertEquals(2, world.entityCount());

        assertTrue(ItemDrops.spawn(
                world, fixture.itemType, new Vec3(3.1, 50.0, 2.5), ItemStack.of(fixture.stoneItem, 10), 0)
                .isEmpty());
        assertEquals(26, second.stack().count());
        assertEquals(2, world.entityCount());

        ItemEntity far = ItemDrops.spawn(
                world, fixture.itemType, new Vec3(6.0, 50.0, 2.5), ItemStack.of(fixture.stoneItem, 1), 0)
                .orElseThrow();
        assertEquals(3, world.entityCount());

        first.setAge(ItemDrops.DESPAWN_AGE_TICKS);
        world.tick(1);
        assertTrue(world.entity(first.id()).isEmpty(), "age beyond despawn cap removes the item entity");
        assertTrue(world.entity(second.id()).isPresent());
        assertTrue(world.entity(far.id()).isPresent());
    }

    void blockBreakAsItemsSpawnsEntitiesAndDeathDropsHelperWorks() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(13L);
        BlockPos position = new BlockPos(4, 50, 4);
        world.setBlockState(new BlockPos(4, 49, 4), fixture.stone.defaultState());
        world.setBlockState(position, fixture.stone.defaultState());
        Inventory toolInventory = new Inventory(1);

        BreakResult result = BlockActions.breakBlockAsItems(
                world, fixture.events, toolInventory, -1, position, fixture.itemType);
        assertTrue(result.broken());
        assertEquals(1, result.drops().size());
        assertEquals(fixture.stoneItem, result.drops().get(0).item());
        assertEquals(world.emptyState(), world.getBlockState(position));
        assertTrue(result.overflow().isEmpty());

        List<ItemEntity> entities = new ArrayList<>();
        for (Entity entity : world.entities()) {
            if (entity instanceof ItemEntity itemEntity) {
                entities.add(itemEntity);
            }
        }
        assertEquals(1, entities.size());
        ItemEntity drop = entities.get(0);
        assertEquals(ItemDrops.DEFAULT_PICKUP_DELAY_TICKS, drop.pickupDelay());
        assertEquals(1, drop.stack().count());
        assertEquals(50.5, drop.position().y(), 1.0e-9);

        Entity picker = new Entity(2, fixture.walker, new Vec3(4.5, 50.5, 4.5));
        world.addEntity(picker);
        Inventory inventory = new Inventory(2);
        for (int tick = 1; tick <= ItemDrops.DEFAULT_PICKUP_DELAY_TICKS; tick++) {
            world.tick(tick);
        }
        List<ItemStack> picked = ItemDrops.pickup(world, picker, inventory);
        assertEquals(1, picked.size());
        assertEquals(1, inventory.getStack(0).count());
        assertTrue(world.entities().stream().noneMatch(entity -> entity instanceof ItemEntity));

        List<ItemEntity> deathDrops = ItemDrops.spawnDeathDrops(
                world, fixture.itemType, new Vec3(8.5, 50.0, 8.5),
                List.of(ItemStack.of(fixture.stoneItem, 2), ItemStack.of(fixture.dirtItem, 3)));
        assertEquals(2, deathDrops.size());
        assertTrue(deathDrops.stream().allMatch(item -> item.pickupDelay() == ItemDrops.DEFAULT_PICKUP_DELAY_TICKS));
        assertTrue(deathDrops.stream().allMatch(item -> item.position().equals(new Vec3(8.5, 50.0, 8.5))));
    }
}
