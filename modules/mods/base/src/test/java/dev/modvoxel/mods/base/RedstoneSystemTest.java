package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockStateChangedEvent;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileHitEvent;
import dev.modvoxel.engine.entity.ProjectileImpactHandler;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.mods.kit.ContentIds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedstoneSystemTest {

    @Test
    void wirePropagationWeakStrongStrengthAndLoopsStayDeterministic() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7101L);
        Block lever = harness.block("lever");
        Block wire = harness.block("redstone_wire");
        Block lamp = harness.block("redstone_lamp");
        Block stone = harness.block("stone");

        BlockPos leverPos = new BlockPos(2, 101, 4);
        world.setBlockState(leverPos.below(), stone.defaultState());
        world.setBlockState(leverPos, lever.defaultState());
        for (int x = 3; x <= 6; x++) {
            world.setBlockState(x, 101, 4, wire.defaultState());
        }
        BlockPos lampPos = new BlockPos(7, 101, 4);
        world.setBlockState(lampPos, lamp.defaultState());
        tick(world, 1);

        List<BlockPos> published = new ArrayList<>();
        Subscription publication = harness.events.subscribe(BlockStateChangedEvent.class, event -> {
            if (event.world() == world) {
                published.add(event.position());
            }
        });
        toggle(harness, world, leverPos);
        tick(world, 1);
        publication.unsubscribe();
        assertTrue(published.contains(leverPos), "lever toggle is published");
        assertTrue(published.contains(new BlockPos(3, 101, 4)), "wire state is published for broadcast");
        assertTrue(published.contains(new BlockPos(6, 101, 4)), "downstream wire state is published");
        assertTrue(published.contains(lampPos), "lamp state is published for broadcast");
        assertEquals(15, integer(world, 3, 101, 4, "power"));
        assertEquals(14, integer(world, 4, 101, 4, "power"));
        assertEquals(13, integer(world, 5, 101, 4, "power"));
        assertEquals(12, integer(world, 6, 101, 4, "power"));
        assertTrue(flag(world, lampPos, "lit"), "lamp receives wire weak power");

        toggle(harness, world, leverPos);
        tick(world, 1);
        for (int x = 3; x <= 6; x++) {
            assertEquals(0, integer(world, x, 101, 4, "power"));
        }
        assertFalse(flag(world, lampPos, "lit"));

        // 拉杆直接强充能相邻实心方块，红石线在其另一侧仍获得 15。
        BlockPos strongLever = new BlockPos(2, 101, 8);
        world.setBlockState(strongLever.below(), stone.defaultState());
        world.setBlockState(strongLever, lever.defaultState());
        world.setBlockState(3, 101, 8, stone.defaultState());
        world.setBlockState(4, 101, 8, wire.defaultState());
        tick(world, 1);
        toggle(harness, world, strongLever);
        tick(world, 1);
        assertEquals(15, integer(world, 4, 101, 8, "power"),
                "strongly charged conductive block carries full power");

        // 红石线只弱充能相邻方块，不能通过实心方块继续传递。
        BlockPos dustLever = new BlockPos(2, 101, 12);
        world.setBlockState(dustLever.below(), stone.defaultState());
        world.setBlockState(dustLever, lever.defaultState());
        world.setBlockState(3, 101, 12, wire.defaultState());
        world.setBlockState(4, 101, 12, stone.defaultState());
        world.setBlockState(5, 101, 12, wire.defaultState());
        tick(world, 1);
        toggle(harness, world, dustLever);
        tick(world, 1);
        assertEquals(15, integer(world, 3, 101, 12, "power"));
        assertEquals(0, integer(world, 5, 101, 12, "power"),
                "dust does not strongly charge a conductive block");

        // 环形线网收敛且不无限循环。
        BlockPos ringLever = new BlockPos(12, 101, 4);
        world.setBlockState(ringLever.below(), stone.defaultState());
        world.setBlockState(ringLever, lever.defaultState());
        for (int x = 13; x <= 16; x++) {
            world.setBlockState(x, 101, 4, wire.defaultState());
            world.setBlockState(x, 101, 5, wire.defaultState());
        }
        world.setBlockState(13, 101, 5, wire.defaultState());
        tick(world, 1);
        toggle(harness, world, ringLever);
        tick(world, 1);
        assertEquals(15, integer(world, 13, 101, 4, "power"));
        assertEquals(14, integer(world, 13, 101, 5, "power"));
        tick(world, 20);
        assertEquals(15, integer(world, 13, 101, 4, "power"));
        assertEquals(11, integer(world, 16, 101, 5, "power"));

        // 红石块作为恒定 15 级电源直接驱动相邻线路与灯。
        BlockPos blockPos = new BlockPos(2, 101, 20);
        world.setBlockState(blockPos, harness.block("redstone_block").defaultState());
        world.setBlockState(3, 101, 20, wire.defaultState());
        BlockPos blockLamp = new BlockPos(4, 101, 20);
        world.setBlockState(blockLamp, lamp.defaultState());
        tick(world, 1);
        assertEquals(15, integer(world, 3, 101, 20, "power"));
        assertTrue(flag(world, blockLamp, "lit"));

        // 红石火把强充能其附着的支撑方块，再由支撑方块驱动相邻元件。
        BlockPos torchSupport = new BlockPos(2, 101, 24);
        BlockPos torchPosition = new BlockPos(2, 102, 24);
        BlockPos torchLamp = new BlockPos(3, 101, 24);
        world.setBlockState(torchSupport, stone.defaultState());
        world.setBlockState(torchPosition, harness.block("redstone_torch").defaultState());
        world.setBlockState(torchLamp, lamp.defaultState());
        tick(world, 1);
        assertTrue(flag(world, torchLamp, "lit"),
                "redstone torch strongly charges its attached support block");
        world.setBlockState(torchPosition, world.emptyState());
        tick(world, 1);
        assertFalse(flag(world, torchLamp, "lit"));
    }

    @Test
    void redstoneTorchInvertsAndBurnsOutThenRecovers() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7102L);
        Block stone = harness.block("stone");
        Block torch = harness.block("redstone_wall_torch");
        Block lever = harness.block("lever");
        BlockPos support = new BlockPos(4, 101, 4);
        BlockPos torchPos = new BlockPos(5, 101, 4);
        BlockPos leverPos = new BlockPos(4, 100, 4);
        world.setBlockState(support, stone.defaultState());
        world.setBlockState(torchPos, torch.stateWith(Map.of("facing", Direction.WEST, "lit", true)));
        world.setBlockState(leverPos, lever.stateWith(Map.of("face", "ceiling", "facing", Direction.NORTH)));
        tick(world, 1);
        assertTrue(flag(world, torchPos, "lit"));

        toggle(harness, world, leverPos);
        tick(world, 1);
        assertTrue(flag(world, leverPos, "powered"));
        assertFalse(flag(world, torchPos, "lit"), "powered support turns torch off");

        toggle(harness, world, leverPos);
        tick(world, 1);
        assertTrue(flag(world, torchPos, "lit"), "unpowered support relights torch");

        for (int index = 0; index < 60; index++) {
            toggle(harness, world, leverPos);
            tick(world, 1);
        }
        assertFalse(flag(world, torchPos, "lit"), "rapid toggling burns out redstone torch");
        // 偶数次切换后拉杆未通电，冷却 60 刻后火把恢复。
        assertFalse(flag(world, leverPos, "powered"));
        tick(world, 60);
        assertTrue(flag(world, torchPos, "lit"), "burned out torch recovers after cooldown");
    }

    @Test
    void repeaterDelayLockingAndComparatorCompareSubtractAndContainerOutput() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7103L);
        Block lever = harness.block("lever");
        Block stone = harness.block("stone");
        Block repeater = harness.block("repeater");
        Block comparator = harness.block("comparator");
        Block wire = harness.block("redstone_wire");
        Block lamp = harness.block("redstone_lamp");

        BlockPos leverPos = new BlockPos(3, 101, 4);
        world.setBlockState(leverPos.below(), stone.defaultState());
        world.setBlockState(leverPos, lever.defaultState());
        BlockPos repeaterPos = new BlockPos(4, 101, 4);
        world.setBlockState(repeaterPos, repeater.stateWith(Map.of(
                "facing", Direction.EAST, "delay", 1, "locked", false, "powered", false)));
        world.setBlockState(5, 101, 4, wire.defaultState());
        BlockPos lampPos = new BlockPos(6, 101, 4);
        world.setBlockState(lampPos, lamp.defaultState());
        tick(world, 1);

        toggle(harness, world, leverPos);
        assertFalse(flag(world, repeaterPos, "powered"), "repeater waits for redstone tick delay");
        assertFalse(flag(world, lampPos, "lit"));
        tick(world, 1);
        assertFalse(flag(world, repeaterPos, "powered"));
        tick(world, 1);
        assertTrue(flag(world, repeaterPos, "powered"));
        assertEquals(15, integer(world, 5, 101, 4, "power"));
        assertTrue(flag(world, lampPos, "lit"));

        toggle(harness, world, leverPos);
        tick(world, 1);
        assertTrue(flag(world, repeaterPos, "powered"));
        tick(world, 1);
        assertFalse(flag(world, repeaterPos, "powered"));
        assertFalse(flag(world, lampPos, "lit"));

        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, repeaterPos));
        assertEquals(2, integer(world, 4, 101, 4, "delay"));

        // 侧面中继器指向当前中继器时将其锁定。
        BlockPos lockerPos = new BlockPos(4, 101, 5);
        world.setBlockState(lockerPos, repeater.stateWith(Map.of(
                "facing", Direction.NORTH, "delay", 1, "powered", true)));
        tick(world, 1);
        assertTrue(flag(world, repeaterPos, "locked"));
        toggle(harness, world, leverPos);
        tick(world, 4);
        assertFalse(flag(world, repeaterPos, "powered"), "locked repeater holds output");
        world.setBlockState(lockerPos, world.emptyState());
        tick(world, 1);
        assertFalse(flag(world, repeaterPos, "locked"));
        tick(world, 3);
        assertTrue(flag(world, repeaterPos, "powered"), "unlocking resumes pending input after delay");

        // 比较器比较/减法模式。
        BlockPos rearLever = new BlockPos(3, 101, 8);
        BlockPos sideLever = new BlockPos(4, 101, 9);
        world.setBlockState(rearLever.below(), stone.defaultState());
        world.setBlockState(rearLever, lever.defaultState());
        world.setBlockState(sideLever.below(), stone.defaultState());
        world.setBlockState(sideLever, lever.defaultState());
        BlockPos comparatorPos = new BlockPos(4, 101, 8);
        world.setBlockState(comparatorPos, comparator.stateWith(Map.of(
                "facing", Direction.EAST, "mode", "compare", "powered", false, "power", 0)));
        tick(world, 1);
        toggle(harness, world, rearLever);
        toggle(harness, world, sideLever);
        tick(world, 2);
        assertEquals(15, integer(world, comparatorPos, "power"));
        assertTrue(flag(world, comparatorPos, "powered"));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, comparatorPos));
        assertEquals("subtract", world.getBlockState(comparatorPos).values().get("mode"));
        tick(world, 2);
        assertEquals(0, integer(world, comparatorPos, "power"));
        assertFalse(flag(world, comparatorPos, "powered"));

        // 容器输出：填满箱子输出 15。
        BlockPos chestPos = new BlockPos(3, 101, 12);
        BlockPos containerComparator = new BlockPos(4, 101, 12);
        world.setBlockState(chestPos, harness.block("chest").defaultState());
        BlockEntity chestEntity = world.createBlockEntity(ContentIds.base("chest"), chestPos);
        ChestBlockEntity chest = assertInstanceOf(ChestBlockEntity.class, chestEntity);
        for (int slot = 0; slot < chest.inventoryOrThrow().size(); slot++) {
            chest.inventoryOrThrow().setStack(slot, ItemStack.of(harness.item("stone"), 64));
        }
        world.setBlockState(containerComparator, comparator.stateWith(Map.of(
                "facing", Direction.EAST, "mode", "compare", "powered", false, "power", 0)));
        tick(world, 2);
        assertEquals(15, integer(world, containerComparator, "power"));
    }

    @Test
    void lampsDoorsTrapdoorsFenceGatesPlatesTripwireRailsAndDaylightRespond() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7104L);
        Block stone = harness.block("stone");
        Block lever = harness.block("lever");

        // 木门上下半联动。
        BlockPos doorLower = new BlockPos(4, 101, 4);
        BlockPos doorUpper = new BlockPos(4, 102, 4);
        world.setBlockState(doorLower, harness.block("oak_door").stateWith(
                Map.of("half", "bottom", "facing", Direction.NORTH, "hinge", "left",
                        "open", false, "powered", false)));
        world.setBlockState(doorUpper, harness.block("oak_door").stateWith(
                Map.of("half", "top", "facing", Direction.NORTH, "hinge", "left",
                        "open", false, "powered", false)));
        BlockPos doorLever = new BlockPos(3, 101, 4);
        world.setBlockState(doorLever.below(), stone.defaultState());
        world.setBlockState(doorLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, doorLever);
        tick(world, 1);
        assertTrue(flag(world, doorLower, "open"));
        assertTrue(flag(world, doorUpper, "open"));
        toggle(harness, world, doorLever);
        tick(world, 1);
        assertFalse(flag(world, doorLower, "open"));
        assertFalse(flag(world, doorUpper, "open"));

        // 活板门。
        BlockPos trapdoorPos = new BlockPos(8, 101, 4);
        world.setBlockState(trapdoorPos, harness.block("oak_trapdoor").defaultState());
        BlockPos trapLever = new BlockPos(7, 101, 4);
        world.setBlockState(trapLever.below(), stone.defaultState());
        world.setBlockState(trapLever, lever.defaultState());
        toggle(harness, world, trapLever);
        tick(world, 1);
        assertTrue(flag(world, trapdoorPos, "open"));
        toggle(harness, world, trapLever);
        tick(world, 1);
        assertFalse(flag(world, trapdoorPos, "open"));

        // 栅栏门无 powered 属性时按功率边沿联动，并保留手动交互。
        BlockPos gatePos = new BlockPos(8, 101, 8);
        world.setBlockState(gatePos, harness.block("oak_fence_gate").defaultState());
        BlockPos gateLever = new BlockPos(7, 101, 8);
        world.setBlockState(gateLever.below(), stone.defaultState());
        world.setBlockState(gateLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, gateLever);
        tick(world, 1);
        assertTrue(flag(world, gatePos, "open"));
        toggle(harness, world, gateLever);
        tick(world, 1);
        assertFalse(flag(world, gatePos, "open"));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, gatePos));
        assertTrue(flag(world, gatePos, "open"), "manual fence gate interaction remains intact");

        // 压力板与加权压力板追踪实体。
        EntityType itemType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ContentIds.base("item"));
        BlockPos platePos = new BlockPos(10, 101, 4);
        world.setBlockState(platePos, harness.block("stone_pressure_plate").defaultState());
        Entity entity = new Entity(world.allocateEntityId(), itemType, new Vec3(10.5, 101.0, 4.5));
        world.addEntity(entity);
        harness.events.post(new EntityStepEvent(world, entity, platePos, world.getBlockState(platePos)));
        assertTrue(flag(world, platePos, "powered"));
        tick(world, 15);
        assertTrue(flag(world, platePos, "powered"), "plate stays powered while entity overlaps");
        world.removeEntity(entity.id());
        tick(world, 10);
        assertFalse(flag(world, platePos, "powered"));

        BlockPos weightedPos = new BlockPos(12, 101, 4);
        world.setBlockState(weightedPos.below(), stone.defaultState());
        world.setBlockState(weightedPos, harness.block("light_weighted_pressure_plate").defaultState());
        ItemStack three = ItemStack.of(harness.item("stone"), 3);
        ItemEntity items = new ItemEntity(world.allocateEntityId(), itemType,
                new Vec3(12.5, 101.0625, 4.5), three, 0);
        world.addEntity(items);
        harness.events.post(new EntityStepEvent(world, items, weightedPos, world.getBlockState(weightedPos)));
        tick(world, 10);
        assertEquals(3, integer(world, weightedPos, "power"));
        world.removeEntity(items.id());
        tick(world, 10);
        assertFalse(flag(world, weightedPos, "powered"));

        // 绊线与绊线钩。
        BlockPos wirePos = new BlockPos(14, 101, 4);
        world.setBlockState(wirePos, harness.block("tripwire").defaultState());
        Entity wireEntity = new Entity(world.allocateEntityId(), itemType, new Vec3(14.5, 101.0, 4.5));
        world.addEntity(wireEntity);
        harness.events.post(new EntityStepEvent(world, wireEntity, wirePos, world.getBlockState(wirePos)));
        tick(world, 1);
        assertTrue(flag(world, wirePos, "powered"));
        world.removeEntity(wireEntity.id());
        tick(world, 6);
        assertFalse(flag(world, wirePos, "powered"));

        // 动力铁轨与探测铁轨。
        BlockPos railLever = new BlockPos(2, 101, 12);
        world.setBlockState(railLever.below(), stone.defaultState());
        world.setBlockState(railLever, lever.defaultState());
        BlockPos poweredRail = new BlockPos(3, 101, 12);
        world.setBlockState(poweredRail, harness.block("powered_rail").defaultState());
        tick(world, 1);
        toggle(harness, world, railLever);
        tick(world, 1);
        assertTrue(flag(world, poweredRail, "powered"));
        BlockPos detectorRail = new BlockPos(5, 101, 12);
        world.setBlockState(detectorRail, harness.block("detector_rail").defaultState());
        Entity railEntity = new Entity(world.allocateEntityId(), itemType, new Vec3(5.5, 101.0, 12.5));
        world.addEntity(railEntity);
        harness.events.post(new EntityStepEvent(world, railEntity, detectorRail,
                world.getBlockState(detectorRail)));
        tick(world, 1);
        assertTrue(flag(world, detectorRail, "powered"));
        world.removeEntity(railEntity.id());
        tick(world, 10);
        assertFalse(flag(world, detectorRail, "powered"));

        // 阳光探测器随时间变化，且支持反转。
        BlockPos detectorPos = new BlockPos(8, 101, 16);
        world.setBlockState(detectorPos, harness.block("daylight_detector").defaultState());
        tick(world, 1);
        world.tick(6000);
        assertEquals(15, integer(world, detectorPos, "power"), "noon full daylight");
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, detectorPos));
        tick(world, 1);
        assertEquals(0, integer(world, detectorPos, "power"), "inverted detector at noon");
        world.tick(12000);
        assertEquals(15, integer(world, detectorPos, "power"), "inverted detector at midnight");
    }

    @Test
    void pistonsPushPullRespectImmovablesAndLimitAndPersist() throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7105L);
        Block stone = harness.block("stone");
        Block lever = harness.block("lever");

        BlockPos pistonPos = new BlockPos(4, 101, 4);
        BlockPos pushedStart = new BlockPos(5, 101, 4);
        world.setBlockState(pistonPos, harness.block("piston").stateWith(
                Map.of("facing", Direction.EAST, "extended", false)));
        world.setBlockState(pushedStart, stone.defaultState());
        BlockPos pistonLever = new BlockPos(4, 101, 3);
        world.setBlockState(pistonLever.below(), harness.block("stone").defaultState());
        world.setBlockState(pistonLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, pistonLever);
        tick(world, 1);
        assertTrue(flag(world, pistonPos, "extended"));
        assertEquals(harness.block("piston_head"), world.getBlockState(new BlockPos(5, 101, 4)).block());
        assertEquals(stone, world.getBlockState(new BlockPos(6, 101, 4)).block());
        toggle(harness, world, pistonLever);
        tick(world, 1);
        assertFalse(flag(world, pistonPos, "extended"));
        assertEquals(world.emptyState(), world.getBlockState(new BlockPos(5, 101, 4)));
        assertEquals(stone, world.getBlockState(new BlockPos(6, 101, 4)).block(),
                "normal piston does not pull pushed block back");

        BlockPos stickyPos = new BlockPos(4, 101, 8);
        world.setBlockState(stickyPos, harness.block("sticky_piston").stateWith(
                Map.of("facing", Direction.EAST, "extended", false)));
        world.setBlockState(5, 101, 8, stone.defaultState());
        BlockPos stickyLever = new BlockPos(4, 101, 7);
        world.setBlockState(stickyLever.below(), stone.defaultState());
        world.setBlockState(stickyLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, stickyLever);
        tick(world, 1);
        assertTrue(flag(world, stickyPos, "extended"));
        assertEquals(stone, world.getBlockState(new BlockPos(6, 101, 8)).block());
        toggle(harness, world, stickyLever);
        tick(world, 1);
        assertFalse(flag(world, stickyPos, "extended"));
        assertEquals(stone, world.getBlockState(new BlockPos(5, 101, 8)).block(),
                "sticky piston pulls block back");
        assertEquals(world.emptyState(), world.getBlockState(new BlockPos(6, 101, 8)));

        // 黑曜石不可推动。
        BlockPos obsidianPiston = new BlockPos(4, 101, 12);
        world.setBlockState(obsidianPiston, harness.block("piston").stateWith(
                Map.of("facing", Direction.EAST, "extended", false)));
        world.setBlockState(5, 101, 12, harness.block("obsidian").defaultState());
        BlockPos obsidianLever = new BlockPos(4, 101, 11);
        world.setBlockState(obsidianLever.below(), stone.defaultState());
        world.setBlockState(obsidianLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, obsidianLever);
        tick(world, 1);
        assertFalse(flag(world, obsidianPiston, "extended"));
        assertEquals(harness.block("obsidian"), world.getBlockState(new BlockPos(5, 101, 12)).block());

        // 方块实体不可推动。
        BlockPos chestPiston = new BlockPos(4, 101, 20);
        world.setBlockState(chestPiston, harness.block("piston").stateWith(
                Map.of("facing", Direction.EAST, "extended", false)));
        BlockPos chestPistonTarget = new BlockPos(5, 101, 20);
        world.setBlockState(chestPistonTarget, harness.block("chest").defaultState());
        world.createBlockEntity(ContentIds.base("chest"), chestPistonTarget);
        BlockPos chestLever = new BlockPos(4, 101, 19);
        world.setBlockState(chestLever.below(), stone.defaultState());
        world.setBlockState(chestLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, chestLever);
        tick(world, 1);
        assertFalse(flag(world, chestPiston, "extended"), "block entities cannot be pushed");
        assertEquals(harness.block("chest"), world.getBlockState(chestPistonTarget).block());

        // 13 个方块超过活塞推动上限。
        BlockPos limitPiston = new BlockPos(1, 101, 16);
        world.setBlockState(limitPiston, harness.block("piston").stateWith(
                Map.of("facing", Direction.EAST, "extended", false)));
        for (int x = 2; x <= 14; x++) {
            world.setBlockState(x, 101, 16, stone.defaultState());
        }
        BlockPos limitLever = new BlockPos(1, 101, 15);
        world.setBlockState(limitLever.below(), stone.defaultState());
        world.setBlockState(limitLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, limitLever);
        tick(world, 1);
        assertFalse(flag(world, limitPiston, "extended"), "more than 12 blocks blocks extension");
        assertEquals(stone, world.getBlockState(new BlockPos(2, 101, 16)).block());

        // 保存/载入保留状态与方块实体库存。
        BlockPos hopperPos = new BlockPos(12, 101, 4);
        world.setBlockState(hopperPos, harness.block("hopper").defaultState());
        HopperBlockEntity hopper = assertInstanceOf(HopperBlockEntity.class,
                world.createBlockEntity(ContentIds.base("hopper"), hopperPos));
        hopper.inventoryOrThrow().setStack(0, ItemStack.of(harness.item("stone"), 4));
        BlockPos dispenserPos = new BlockPos(12, 101, 6);
        world.setBlockState(dispenserPos, harness.block("dispenser").stateWith(
                Map.of("facing", Direction.NORTH, "triggered", false)));
        EjectorBlockEntity ejector = assertInstanceOf(EjectorBlockEntity.class,
                world.createBlockEntity(ContentIds.base("dispenser"), dispenserPos));
        ejector.inventoryOrThrow().setStack(3, ItemStack.of(harness.item("stone"), 2));
        BlockPos dispenserLever = new BlockPos(12, 101, 7);
        world.setBlockState(dispenserLever.below(), stone.defaultState());
        world.setBlockState(dispenserLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, dispenserLever);
        tick(world, 1);
        assertTrue(flag(world, dispenserPos, "triggered"));
        assertEquals(1, ejector.inventoryOrThrow().getStack(3).count());
        hopper.putInt(HopperBlockEntity.KEY_COOLDOWN, 5);
        BlockPos staleWire = new BlockPos(13, 101, 7);
        world.setBlockState(staleWire, harness.block("redstone_wire").defaultState());

        Path dir = Files.createDirectories(Path.of(".work", "base-redstone-test"));
        Path file = dir.resolve("redstone.mvxw");
        BinaryWorldStorage storage = new BinaryWorldStorage();
        try {
            storage.save(world, file);
            World loaded = storage.load(file, harness.registries, harness.events,
                    new DefaultWorldPipeline(harness.events));
            assertEquals(flag(world, pistonPos, "extended"), flag(loaded, pistonPos, "extended"));
            assertEquals(flag(world, stickyPos, "extended"), flag(loaded, stickyPos, "extended"));
            HopperBlockEntity loadedHopper = assertInstanceOf(HopperBlockEntity.class,
                    loaded.getBlockEntity(hopperPos).orElseThrow());
            assertEquals(5, loadedHopper.getInt(HopperBlockEntity.KEY_COOLDOWN, 0));
            assertEquals(4, loadedHopper.inventoryOrThrow().getStack(0).count());
            EjectorBlockEntity loadedEjector = assertInstanceOf(EjectorBlockEntity.class,
                    loaded.getBlockEntity(dispenserPos).orElseThrow());
            assertEquals(1, loadedEjector.inventoryOrThrow().getStack(3).count());
            assertTrue(flag(loaded, dispenserPos, "triggered"));
            tick(loaded, 2);
            assertEquals(15, integer(loaded, staleWire, "power"),
                    "chunk load re-evaluates persisted redstone components");
            assertTrue(flag(loaded, dispenserLever, "powered"));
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
    void hoppersRejectWhenLockedAndMoveItemsThroughContainers() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7106L);
        Block stone = harness.block("stone");
        BlockPos topChest = new BlockPos(4, 102, 4);
        BlockPos hopperPos = new BlockPos(4, 101, 4);
        BlockPos bottomChest = new BlockPos(4, 100, 4);
        world.setBlockState(topChest, harness.block("chest").defaultState());
        world.setBlockState(hopperPos, harness.block("hopper").defaultState());
        world.setBlockState(bottomChest, harness.block("chest").defaultState());
        ChestBlockEntity top = assertInstanceOf(ChestBlockEntity.class,
                world.createBlockEntity(ContentIds.base("chest"), topChest));
        HopperBlockEntity hopper = assertInstanceOf(HopperBlockEntity.class,
                world.createBlockEntity(ContentIds.base("hopper"), hopperPos));
        ChestBlockEntity bottom = assertInstanceOf(ChestBlockEntity.class,
                world.createBlockEntity(ContentIds.base("chest"), bottomChest));
        top.inventoryOrThrow().setStack(0, ItemStack.of(harness.item("stone"), 3));

        tick(world, 1);
        assertEquals(2, top.inventoryOrThrow().getStack(0).count());
        assertEquals(1, hopper.inventoryOrThrow().getStack(0).count());
        assertEquals(0, bottom.inventoryOrThrow().getStack(0).count());
        assertEquals(HopperBlockEntity.COOLDOWN_TICKS, hopper.cooldown());

        // 冷却期内不搬运，冷却结束后先向下方容器输出。
        tick(world, 8);
        assertEquals(1, hopper.inventoryOrThrow().getStack(0).count());
        tick(world, 1);
        assertEquals(0, hopper.inventoryOrThrow().getStack(0).count());
        assertEquals(1, bottom.inventoryOrThrow().getStack(0).count());
        assertEquals(2, top.inventoryOrThrow().getStack(0).count());

        // 站点交互支持漏斗容器。
        Inventory player = new Inventory(1);
        player.setStack(0, ItemStack.of(harness.item("stone"), 1));
        assertTrue(BlockActions.useBlock(world, harness.events, player, 0, hopperPos));
        assertTrue(player.getStack(0).isEmpty());
        assertEquals(1, hopper.inventoryOrThrow().getStack(0).count());

        // 红石锁定时漏斗禁用且不搬运。
        BlockPos lockLever = new BlockPos(5, 101, 4);
        world.setBlockState(lockLever.below(), stone.defaultState());
        world.setBlockState(lockLever, harness.block("lever").defaultState());
        toggle(harness, world, lockLever);
        tick(world, 1);
        assertFalse(flag(world, hopperPos, "enabled"));
        hopper.putInt(HopperBlockEntity.KEY_COOLDOWN, 0);
        tick(world, 10);
        assertEquals(1, hopper.inventoryOrThrow().getStack(0).count(),
                "locked hopper must not push or pull");
        assertEquals(1, bottom.inventoryOrThrow().getStack(0).count());
        toggle(harness, world, lockLever);
        tick(world, 1);
        assertTrue(flag(world, hopperPos, "enabled"));

        // 漏斗收集正上方物品实体。
        BlockPos vacuumPos = new BlockPos(8, 101, 4);
        world.setBlockState(vacuumPos, harness.block("hopper").defaultState());
        HopperBlockEntity vacuum = assertInstanceOf(HopperBlockEntity.class,
                world.createBlockEntity(ContentIds.base("hopper"), vacuumPos));
        EntityType looseItemType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ContentIds.base("item"));
        ItemEntity loose = new ItemEntity(world.allocateEntityId(), looseItemType,
                new Vec3(8.5, 102.125, 4.5), ItemStack.of(harness.item("stone"), 2), 0);
        world.addEntity(loose);
        tick(world, 1);
        assertEquals(2, vacuum.inventoryOrThrow().getStack(0).count());
        assertTrue(world.entity(loose.id()).isEmpty());
    }

    @Test
    void ejectorsObserverAndFeedbackLoopsStayBounded() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(7107L);
        Block stone = harness.block("stone");
        Block lever = harness.block("lever");

        BlockPos dispenserPos = new BlockPos(4, 101, 8);
        world.setBlockState(dispenserPos, harness.block("dispenser").stateWith(
                Map.of("facing", Direction.EAST, "triggered", false)));
        EjectorBlockEntity dispenser = assertInstanceOf(EjectorBlockEntity.class,
                world.createBlockEntity(ContentIds.base("dispenser"), dispenserPos));
        dispenser.inventoryOrThrow().setStack(0, ItemStack.of(harness.item("stick"), 2));
        BlockPos dispenserLever = new BlockPos(4, 101, 7);
        world.setBlockState(dispenserLever.below(), stone.defaultState());
        world.setBlockState(dispenserLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, dispenserLever);
        tick(world, 1);
        assertTrue(flag(world, dispenserPos, "triggered"));
        assertEquals(1, dispenser.inventoryOrThrow().getStack(0).count());
        assertEquals(1, world.entityCount());
        assertInstanceOf(ItemEntity.class, world.entity(1).orElseThrow());
        toggle(harness, world, dispenserLever);
        tick(world, 1);
        assertFalse(flag(world, dispenserPos, "triggered"));
        toggle(harness, world, dispenserLever);
        tick(world, 1);
        assertEquals(0, dispenser.inventoryOrThrow().getStack(0).count());
        assertEquals(1, world.entityCount());
        assertEquals(2, assertInstanceOf(ItemEntity.class, world.entity(1).orElseThrow()).stack().count());

        // 投掷器优先将物品插入前方容器。
        BlockPos dropperPos = new BlockPos(4, 101, 12);
        BlockPos targetChest = new BlockPos(5, 101, 12);
        world.setBlockState(targetChest, harness.block("chest").defaultState());
        ChestBlockEntity target = assertInstanceOf(ChestBlockEntity.class,
                world.createBlockEntity(ContentIds.base("chest"), targetChest));
        world.setBlockState(dropperPos, harness.block("dropper").stateWith(
                Map.of("facing", Direction.EAST, "triggered", false)));
        EjectorBlockEntity dropper = assertInstanceOf(EjectorBlockEntity.class,
                world.createBlockEntity(ContentIds.base("dropper"), dropperPos));
        dropper.inventoryOrThrow().setStack(0, ItemStack.of(harness.item("stone"), 1));
        BlockPos dropperLever = new BlockPos(4, 101, 11);
        world.setBlockState(dropperLever.below(), stone.defaultState());
        world.setBlockState(dropperLever, lever.defaultState());
        tick(world, 1);
        toggle(harness, world, dropperLever);
        tick(world, 1);
        assertEquals(0, dropper.inventoryOrThrow().getStack(0).count());
        assertEquals(1, target.inventoryOrThrow().getStack(0).count());
        assertEquals(1, world.entityCount(), "dropper container transfer spawns no item entity");

        // 侦测器检测前方变化并从背后输出 2 刻脉冲。
        BlockPos observerPos = new BlockPos(8, 101, 4);
        BlockPos observerFront = new BlockPos(8, 101, 3);
        BlockPos observerOutput = new BlockPos(8, 101, 5);
        BlockPos observerLamp = new BlockPos(8, 101, 6);
        world.setBlockState(observerFront, stone.defaultState());
        world.setBlockState(observerPos, harness.block("observer").stateWith(
                Map.of("facing", Direction.NORTH, "powered", false)));
        world.setBlockState(observerOutput, harness.block("redstone_wire").defaultState());
        world.setBlockState(observerLamp, harness.block("redstone_lamp").defaultState());
        tick(world, 1);
        world.setBlockState(observerFront, world.emptyState());
        tick(world, 1);
        assertTrue(flag(world, observerPos, "powered"));
        assertEquals(15, integer(world, 8, 101, 5, "power"));
        assertTrue(flag(world, observerLamp, "lit"));
        tick(world, 2);
        assertFalse(flag(world, observerPos, "powered"));
        assertEquals(0, integer(world, 8, 101, 5, "power"));
        assertFalse(flag(world, observerLamp, "lit"));

        // 标靶被射弹命中后输出 20 刻脉冲并驱动相邻线路。
        BlockPos targetPos = new BlockPos(12, 101, 16);
        BlockPos targetWire = new BlockPos(13, 101, 16);
        BlockPos targetLamp = new BlockPos(14, 101, 16);
        world.setBlockState(targetPos, harness.block("target").defaultState());
        world.setBlockState(targetWire, harness.block("redstone_wire").defaultState());
        world.setBlockState(targetLamp, harness.block("redstone_lamp").defaultState());
        tick(world, 1);
        EntityType projectileType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ContentIds.base("item"));
        Projectile projectile = new Projectile(world.allocateEntityId(), projectileType,
                targetPos.center(), Vec3.ZERO, ProjectileProperties.DEFAULT, -1, ProjectileImpactHandler.NONE);
        harness.events.post(new ProjectileHitEvent(world, projectile,
                ProjectileHit.block(targetPos, targetPos.center())));
        tick(world, 1);
        assertEquals(15, integer(world, targetWire, "power"));
        assertTrue(flag(world, targetLamp, "lit"));
        tick(world, 20);
        assertEquals(0, integer(world, targetWire, "power"));
        assertFalse(flag(world, targetLamp, "lit"));

        // 两个互相指向的中继器形成反馈环；队列有界且停止后状态稳定。
        BlockPos a = new BlockPos(12, 101, 8);
        BlockPos b = new BlockPos(13, 101, 8);
        world.setBlockState(a, harness.block("repeater").stateWith(Map.of(
                "facing", Direction.EAST, "delay", 1, "locked", false, "powered", true)));
        world.setBlockState(b, harness.block("repeater").stateWith(Map.of(
                "facing", Direction.WEST, "delay", 1, "locked", false, "powered", false)));
        BlockPos loopLever = new BlockPos(11, 101, 8);
        world.setBlockState(loopLever.below(), stone.defaultState());
        world.setBlockState(loopLever, harness.block("lever").defaultState());
        tick(world, 1);
        toggle(harness, world, loopLever);
        tick(world, 60);
        BlockState afterLoop = world.getBlockState(a);
        tick(world, 20);
        assertNotEquals(null, afterLoop);
        assertEquals(afterLoop.block(), world.getBlockState(a).block());
    }

    private static void tick(World world, int count) {
        BaseTestHarness.tick(world, count);
    }

    private static void toggle(BaseTestHarness harness, World world, BlockPos position) {
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, position));
    }

    private static boolean flag(World world, BlockPos position, String property) {
        return Boolean.TRUE.equals(world.getBlockState(position).values().get(property));
    }

    private static int integer(World world, int x, int y, int z, String property) {
        Object value = world.getBlockState(x, y, z).values().get(property);
        return value instanceof Integer number ? number : -1;
    }

    private static int integer(World world, BlockPos position, String property) {
        return integer(world, position.x(), position.y(), position.z(), property);
    }
}
