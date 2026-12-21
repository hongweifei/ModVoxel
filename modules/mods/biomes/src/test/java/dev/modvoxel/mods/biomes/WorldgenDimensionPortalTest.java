package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.portal.PortalBuilder;
import dev.modvoxel.engine.portal.PortalLink;
import dev.modvoxel.engine.portal.PortalService;
import dev.modvoxel.engine.storage.WorldGroupStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldGroup;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.mods.base.BaseTestHarness;
import dev.modvoxel.mods.kit.ContentIds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 多维度、传送门、传送冷却、安全落点与多维度存档往返测试。 */
class WorldgenDimensionPortalTest {

    private static final ResourceLocation NETHR = ResourceLocation.of("modvoxel.base", "nether");
    private static final ResourceLocation END = ResourceLocation.of("modvoxel.base", "the_end");

    @Test
    void dimensionsPortalsTravelCooldownSafeLandingAndStorageRoundTrip(@TempDir Path tempDir) throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        WorldGroup group = new WorldGroup(
                harness.registries, harness.events, new DefaultWorldPipeline(harness.events), 909L);
        World starter = group.createWorld(BaseTestHarness.STARTER_DIMENSION);
        World nether = group.createWorld(NETHR);
        World end = group.createWorld(END);

        assertNotNull(starter.getOrCreateChunk(0, 0));
        assertNotNull(nether.getOrCreateChunk(0, 0));
        assertNotNull(end.getOrCreateChunk(0, 0));
        assertTrue(harness.registries.registry(Registries.DIMENSION).contains(NETHR));
        assertTrue(harness.registries.registry(Registries.DIMENSION).contains(END));

        Block obsidian = harness.block("obsidian");
        Block netherPortal = harness.block("nether_portal");
        Block endPortal = harness.block("end_portal");
        Block endFrame = harness.block("end_portal_frame");
        ResourceLocation netherPortalId = ContentIds.locateBlock(harness.registries, "nether_portal");
        ResourceLocation obsidianId = ContentIds.locateBlock(harness.registries, "obsidian");
        ResourceLocation endPortalId = ContentIds.locateBlock(harness.registries, "end_portal");
        ResourceLocation endFrameId = ContentIds.locateBlock(harness.registries, "end_portal_frame");
        assertNotNull(netherPortalId);
        assertNotNull(obsidianId);
        assertNotNull(endPortalId);
        assertNotNull(endFrameId);

        PortalService portals = group.portals();
        PortalLink toNether = portals.findLink(BaseTestHarness.STARTER_DIMENSION, netherPortalId).orElseThrow();
        PortalLink toEnd = portals.findLink(BaseTestHarness.STARTER_DIMENSION, endPortalId).orElseThrow();
        assertEquals(0.125, toNether.coordinateMultiplier());
        assertEquals(NETHR, toNether.targetDimension());
        assertEquals(END, toEnd.targetDimension());

        // 手工搭建带空气内部的框架，然后由点燃 API 识别并填充传送门方块。
        BlockPos bottom = new BlockPos(240, 80, 200);
        clearPortalArea(starter, bottom, obsidian);
        assertTrue(PortalBuilder.tryIgnite(starter, bottom, toNether));
        assertEquals(netherPortal, starter.getBlockState(bottom).block());
        assertEquals(netherPortal, starter.getBlockState(bottom.offset(1, 2, 0)).block());
        assertEquals(obsidian, starter.getBlockState(bottom.offset(-1, -1, 0)).block());

        // 直接玩家/实体进入下界传送门并触发跨维度迁移与坐标 1:8 缩放。
        BlockPos starterPortalBottom = new BlockPos(200, 80, 200);
        PortalBuilder.buildPortal(starter, starterPortalBottom, true, obsidianId, netherPortalId);
        EntityType walkerType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of("modvoxel.base", "drift_cube"));
        Entity traveler = new Entity(starter.allocateEntityId(), walkerType,
                new Vec3(starterPortalBottom.x() + 0.5, starterPortalBottom.y(), starterPortalBottom.z() + 0.5));
        traveler.setHealth(17.5);
        traveler.setFoodLevel(13);
        traveler.setSaturation(3.25f);
        traveler.setYaw(42.0f);
        traveler.setPitch(-9.0f);
        assertTrue(starter.addEntity(traveler));

        PortalService.TravelResult result = portals.checkPortal(starter, traveler).orElseThrow();
        assertEquals(NETHR, result.targetDimension());
        assertTrue(starter.entity(traveler.id()).isEmpty());
        assertTrue(nether.entity(traveler.id()).isPresent());
        assertEquals(17.5, traveler.health(), 1.0e-9);
        assertEquals(13, traveler.foodLevel());
        assertEquals(3.25f, traveler.saturation(), 1.0e-6f);
        assertEquals(42.0f, traveler.yaw());
        assertEquals(-9.0f, traveler.pitch());
        assertTrue(Math.abs(traveler.position().x() - 200.5 * 0.125) <= 16.0,
                "下界 X 应按 1/8 缩放并在安全落点搜索范围内，实际 " + traveler.position().x());
        assertTrue(Math.abs(traveler.position().z() - 200.5 * 0.125) <= 16.0,
                "下界 Z 应按 1/8 缩放并在安全落点搜索范围内，实际 " + traveler.position().z());
        assertTrue(traveler.portalCooldownTicks() > 0);
        BlockPos returnPortal = findNearbyBlock(nether, traveler.position(), netherPortal, 4);
        assertNotNull(returnPortal, "目标维度必须生成返回传送门");

        // 冷却期间再次进入传送门被拒绝。
        assertTrue(portals.checkPortal(nether, traveler).isEmpty());

        // 冷却结束后从下界返回主世界，坐标按 8 倍返回并复用已有主世界传送门。
        traveler.setPortalCooldownTicks(0);
        PortalService.TravelResult back = portals.checkPortal(nether, traveler).orElseThrow();
        assertEquals(BaseTestHarness.STARTER_DIMENSION, back.targetDimension());
        assertTrue(starter.entity(traveler.id()).isPresent());
        assertTrue(nether.entity(traveler.id()).isEmpty());
        assertEquals(netherPortal, starter.getBlockState(starterPortalBottom).block());
        assertTrue(Math.abs(traveler.position().x() - starterPortalBottom.x()) < 17.0);
        assertTrue(Math.abs(traveler.position().z() - starterPortalBottom.z()) < 17.0);

        // 远处没有现成传送门时，安全落点必须在固体地面上方且身体空间可通行。
        Entity endTraveler = new Entity(starter.allocateEntityId(), walkerType,
                new Vec3(900.5, 120.0, 900.5));
        assertTrue(starter.addEntity(endTraveler));
        PortalService.TravelResult endResult = portals.travel(endTraveler, toEnd).orElseThrow();
        assertEquals(END, endResult.targetDimension());
        BlockPos landing = endResult.landing();
        assertNotNull(end.getBlockState(landing.below()));
        assertTrue(end.getBlockState(landing.below()).block().settings().solid());
        assertFalse(end.getBlockState(landing.below()).block().settings().liquid());
        assertFalse(end.getBlockState(landing).block().settings().solid());
        assertFalse(end.getBlockState(landing.above()).block().settings().solid());

        // 多维度存档往返：区块、实体、方块实体和容器库存全部保留。
        BlockPos chestPos = new BlockPos(4, 100, 4);
        starter.setBlockState(chestPos, harness.block("chest").defaultState());
        BlockEntity chest = starter.createBlockEntity(
                ResourceLocation.of("modvoxel.base", "chest"), chestPos);
        chest.inventoryOrThrow().setStack(0, ItemStack.of(harness.item("stick"), 7));
        starter.setBlockState(5, 100, 4, harness.block("stone").defaultState());
        nether.setBlockState(7, 100, 7, harness.block("netherrack").defaultState());
        end.setBlockState(7, 100, 7, harness.block("end_stone").defaultState());

        Path groupDir = tempDir.resolve("group");
        WorldGroupStorage storage = new WorldGroupStorage();
        storage.save(group, groupDir);
        WorldGroup loaded = storage.load(groupDir, harness.registries, harness.events,
                new DefaultWorldPipeline(harness.events));
        assertEquals(group.seed(), loaded.seed());
        assertEquals(3, loaded.worlds().size());
        World loadedStarter = loaded.world(BaseTestHarness.STARTER_DIMENSION);
        World loadedNether = loaded.world(NETHR);
        World loadedEnd = loaded.world(END);
        assertEquals(harness.block("stone").defaultState(), loadedStarter.getBlockState(5, 100, 4));
        assertEquals(harness.block("netherrack").defaultState(), loadedNether.getBlockState(7, 100, 7));
        assertEquals(harness.block("end_stone").defaultState(), loadedEnd.getBlockState(7, 100, 7));
        assertTrue(loadedStarter.entity(traveler.id()).isPresent());
        assertTrue(loadedEnd.entity(endTraveler.id()).isPresent());
        BlockEntity loadedChest = loadedStarter.getBlockEntity(chestPos).orElseThrow();
        assertEquals(7, loadedChest.inventoryOrThrow().getStack(0).count());

        // 严格版本检查：世界组清单只接受当前版本。
        Path invalid = tempDir.resolve("invalid-group");
        Files.createDirectories(invalid);
        try (DataOutputStream output = new DataOutputStream(
                Files.newOutputStream(invalid.resolve(WorldGroupStorage.MANIFEST_FILE)))) {
            output.writeInt(WorldGroupStorage.GROUP_MAGIC);
            output.writeInt(WorldGroupStorage.GROUP_FORMAT_VERSION + 1);
            output.writeLong(1L);
            output.writeInt(0);
        }
        var failure = assertThrows(RuntimeException.class,
                () -> storage.load(invalid, harness.registries, harness.events,
                        new DefaultWorldPipeline(harness.events)));
        assertTrue(failure.getMessage().contains("Unsupported world group manifest version"));
    }

    private static void clearPortalArea(World world, BlockPos bottom, Block frame) {
        for (int along = -1; along <= 2; along++) {
            for (int y = -1; y <= 3; y++) {
                boolean boundary = y == -1 || y == 3 || along == -1 || along == 2;
                BlockPos pos = new BlockPos(bottom.x() + along, bottom.y() + y, bottom.z());
                world.setBlockState(pos, boundary ? frame.defaultState() : world.emptyState());
            }
        }
    }

    private static BlockPos findNearbyBlock(World world, Vec3 center, Block expected, int radius) {
        int cx = (int) Math.floor(center.x());
        int cy = (int) Math.floor(center.y());
        int cz = (int) Math.floor(center.z());
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int x = cx + dx;
                    int y = cy + dy;
                    int z = cz + dz;
                    if (!world.containsY(y)) {
                        continue;
                    }
                    if (world.getBlockState(x, y, z).block() == expected) {
                        return new BlockPos(x, y, z);
                    }
                }
            }
        }
        return null;
    }
}
