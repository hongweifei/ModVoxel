package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.StructureGenerator;
import dev.modvoxel.engine.worldgen.StructurePlacement;
import dev.modvoxel.engine.worldgen.StructureTemplate;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 结构生成、跨区块一致性、战利品箱与自然特征确定性测试。 */
class WorldgenStructuresAndFeaturesTest {

    private record PlacedStructure(
            StructureTemplate template,
            StructurePlacement placement,
            int originX,
            int groundY,
            int originZ,
            int rotation,
            List<BlockPos> containers) {
    }

    @Test
    void structuresGenerateAcrossChunkBoundariesDeterministicallyWithContainersAndEntities() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Registry<StructureTemplate> templates = harness.registries.registry(StructureTemplate.REGISTRY_TYPE);
        Registry<StructurePlacement> placements = harness.registries.registry(StructurePlacement.REGISTRY_TYPE);
        assertTrue(templates.locations().stream().anyMatch(id -> id.path().equals("village_house")));
        assertTrue(templates.locations().stream().anyMatch(id -> id.path().equals("temple")));
        assertTrue(templates.locations().stream().anyMatch(id -> id.path().equals("ruin")));
        assertTrue(templates.locations().stream().anyMatch(id -> id.path().equals("camp")));
        assertTrue(templates.locations().stream().anyMatch(id -> id.path().equals("trial_entrance")));
        assertEquals(13, placements.size());

        long seed = 4242L;
        World first = harness.newWorld(seed);
        PlacedStructure found = findStructure(first, harness, seed, 6);
        assertNotNull(found, "应能找到至少一个生成的结构");
        verifyCompleteTemplate(first, harness, found);
        verifyContainers(first, found);
        verifyEntities(first, found);

        // 跨区块结构：模板包围盒必须覆盖至少两个区块，且全部方块都已正确写入。
        int minChunkX = Integer.MAX_VALUE;
        int maxChunkX = Integer.MIN_VALUE;
        int minChunkZ = Integer.MAX_VALUE;
        int maxChunkZ = Integer.MIN_VALUE;
        for (StructureTemplate.BlockPlacement placement : found.template().blocks()) {
            int[] rotated = rotate(placement.x(), placement.z(), found.template(), found.rotation());
            int worldX = found.originX() + rotated[0];
            int worldZ = found.originZ() + rotated[1];
            minChunkX = Math.min(minChunkX, Math.floorDiv(worldX, 16));
            maxChunkX = Math.max(maxChunkX, Math.floorDiv(worldX, 16));
            minChunkZ = Math.min(minChunkZ, Math.floorDiv(worldZ, 16));
            maxChunkZ = Math.max(maxChunkZ, Math.floorDiv(worldZ, 16));
        }
        assertTrue(minChunkX != maxChunkX || minChunkZ != maxChunkZ,
                "结构模板应能跨区块边界放置");

        // 同种子、不同区块请求顺序生成相同内容。
        World second = harness.newWorld(seed);
        PlacedStructure again = findStructure(second, harness, seed, 6);
        assertNotNull(again);
        assertEquals(found.originX(), again.originX());
        assertEquals(found.originZ(), again.originZ());
        assertEquals(found.rotation(), again.rotation());
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                ChunkColumn a = first.getOrCreateChunk(chunkX, chunkZ);
                ChunkColumn b = second.getOrCreateChunk(chunkX, chunkZ);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < a.height(); y++) {
                            assertEquals(a.getBlock(x, y, z), b.getBlock(x, y, z),
                                    "结构区域方块应在同种子下确定");
                        }
                    }
                }
            }
        }
        verifyContainers(second, again);
        assertEquals(first.entities().size(), second.entities().size(),
                "结构实体生成应随世界种子确定");
    }

    @Test
    void naturalFeaturesCarveCavesLakesRiversAndPlaceFloraAndIceSpikes() {
        BaseTestHarness harness = BaseTestHarness.boot();
        long seed = 4242L;
        World world = harness.newWorld(seed);
        BlockState empty = world.emptyState();
        BlockState water = harness.block("water").defaultState();

        // 洞穴：地表以下存在空方块口袋。
        ChunkColumn origin = world.getOrCreateChunk(0, 0);
        boolean caveAir = false;
        for (int x = 0; x < 16 && !caveAir; x++) {
            for (int y = 0; y < origin.height() && !caveAir; y++) {
                int worldY = world.minY() + y;
                if (worldY < 15 || worldY > 45) {
                    continue;
                }
                for (int z = 0; z < 16; z++) {
                    if (origin.getBlock(x, y, z).equals(empty)) {
                        caveAir = true;
                        break;
                    }
                }
            }
        }
        assertTrue(caveAir, "地下应生成洞穴空气");

        // 湖泊：按确定性湖盆公式找到中心，验证水面和湖底表面方块。
        boolean lakeFound = false;
        for (int cellX = -2; cellX <= 2 && !lakeFound; cellX++) {
            for (int cellZ = -2; cellZ <= 2 && !lakeFound; cellZ++) {
                long hash = DeterministicRandom.mix(
                        seed
                                ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                                ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL)
                                ^ 0x1A4E5F6D7C8B9A01L);
                DeterministicRandom random = new DeterministicRandom(hash);
                int radius = 4 + random.nextInt(4);
                int centerX = cellX * 128 + 12 + random.nextInt(104);
                int centerZ = cellZ * 128 + 12 + random.nextInt(104);
                int chunkX = Math.floorDiv(centerX, 16);
                int chunkZ = Math.floorDiv(centerZ, 16);
                world.getOrCreateChunk(chunkX, chunkZ);
                if (world.getBlockState(centerX, 62, centerZ).equals(water)) {
                    int floorY = 62 - 3 - radius;
                    BlockState floor = world.getBlockState(centerX, floorY, centerZ);
                    ResourceLocation biomeId = harness.registries.registry(Registries.BIOME)
                            .keyOfOrThrow(world.biomeAt(centerX, centerZ)).location();
                    ResourceLocation surfaceId = harness.registries.registry(Registries.BIOME)
                            .getOrThrow(biomeId).settings().surfaceBlock();
                    assertEquals(harness.registries.registry(Registries.BLOCK).getOrThrow(surfaceId).defaultState(),
                            floor, "湖底应使用所在地群系的表面方块");
                    lakeFound = true;
                }
            }
        }
        assertTrue(lakeFound, "应在确定性湖盆候选位置生成水体和表面湖底");

        // 河流：全局曲线路径上的河流水面和河床。
        boolean riverFound = false;
        double phase = (Math.floorMod(seed, 100_003L)) * 0.0001;
        for (int worldZ = -1200; worldZ <= 1200 && !riverFound; worldZ += 16) {
            double center = 120.0 * Math.sin(worldZ * 0.008 + phase)
                    + 28.0 * Math.sin(worldZ * 0.021 + phase * 2.3);
            if (Math.abs(center) > 1.5) {
                continue;
            }
            int worldX = (int) Math.round(center);
            int chunkX = Math.floorDiv(worldX, 16);
            int chunkZ = Math.floorDiv(worldZ, 16);
            world.getOrCreateChunk(chunkX, chunkZ);
            if (world.getBlockState(worldX, 62, worldZ).equals(water)
                    && world.getBlockState(worldX, 59, worldZ).block().settings().solid()) {
                riverFound = true;
            }
        }
        assertTrue(riverFound, "应在河流曲线路径上生成水体");

        // 植被：允许的花卉/草群系表层出现植物方块。
        boolean floraFound = false;
        for (int chunkX = -24; chunkX <= 24 && !floraFound; chunkX++) {
            for (int chunkZ = -24; chunkZ <= 24 && !floraFound; chunkZ++) {
                ResourceLocation biomeId = ClimateBiomeSource.biomeIdAt(seed, chunkX * 16 + 8, chunkZ * 16 + 8);
                if (!biomeId.equals(ResourceLocation.of("modvoxel.biomes", "plains"))
                        && !biomeId.equals(ResourceLocation.of("modvoxel.biomes", "meadow"))
                        && !biomeId.equals(ResourceLocation.of("modvoxel.biomes", "sunflower_plains"))
                        && !biomeId.equals(ResourceLocation.of("modvoxel.biomes", "savanna"))
                        && !biomeId.equals(ResourceLocation.of("modvoxel.biomes", "cherry_grove"))) {
                    continue;
                }
                ChunkColumn chunk = world.getOrCreateChunk(chunkX, chunkZ);
                for (int x = 0; x < 16 && !floraFound; x++) {
                    for (int z = 0; z < 16 && !floraFound; z++) {
                        for (int y = 1; y < chunk.height() - 1; y++) {
                            BlockState state = chunk.getBlock(x, y, z);
                            if (isFlora(world, state.block())) {
                                assertTrue(chunk.getBlock(x, y - 1, z).block().settings().solid(),
                                        "植物必须生长在固体表面上方");
                                floraFound = true;
                                break;
                            }
                        }
                    }
                }
            }
        }
        assertTrue(floraFound, "应在温暖花草原群系生成植被");

        // 冰刺：允许的寒冷群系中生成竖直冰/浮冰柱。
        boolean iceSpikeFound = false;
        for (int chunkX = -48; chunkX <= 48 && !iceSpikeFound; chunkX++) {
            for (int chunkZ = -48; chunkZ <= 48 && !iceSpikeFound; chunkZ++) {
                ResourceLocation biomeId = ClimateBiomeSource.biomeIdAt(seed, chunkX * 16 + 8, chunkZ * 16 + 8);
                if (!biomeId.equals(ResourceLocation.of("modvoxel.biomes", "ice_spikes"))
                        && !biomeId.equals(ResourceLocation.of("modvoxel.biomes", "snowy_plains"))) {
                    continue;
                }
                ChunkColumn chunk = world.getOrCreateChunk(chunkX, chunkZ);
                Block packedIce = harness.block("packed_ice");
                for (int x = 0; x < 16 && !iceSpikeFound; x++) {
                    for (int z = 0; z < 16 && !iceSpikeFound; z++) {
                        int consecutive = 0;
                        for (int y = chunk.height() - 1; y >= 0; y--) {
                            if (chunk.getBlock(x, y, z).block() == packedIce) {
                                consecutive++;
                            } else {
                                if (consecutive >= 3) {
                                    iceSpikeFound = true;
                                    break;
                                }
                                consecutive = 0;
                            }
                        }
                    }
                }
            }
        }
        assertTrue(iceSpikeFound, "应在寒冷群系生成冰刺柱");

        // 同种子同区块确定性，不同种子不同。
        World other = harness.newWorld(seed + 1);
        ChunkColumn otherOrigin = other.getOrCreateChunk(0, 0);
        boolean differs = false;
        for (int x = 0; x < 16 && !differs; x++) {
            for (int y = 0; y < origin.height() && !differs; y++) {
                for (int z = 0; z < 16; z++) {
                    if (!origin.getBlock(x, y, z).equals(otherOrigin.getBlock(x, y, z))) {
                        differs = true;
                        break;
                    }
                }
            }
        }
        assertTrue(differs, "不同种子应生成不同自然特征");
        assertTrue(world.loadedChunkCount() > 2);
    }

    @Test
    void singleChunkGenerationDoesNotLoadNeighborChunks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(31415L);
        world.getOrCreateChunk(0, 0);
        assertEquals(1, world.loadedChunkCount(), "生成单个区块不得隐式生成相邻区块");
    }

    private static boolean isFlora(World world, Block block) {
        ResourceLocation id = world.registries().registry(Registries.BLOCK)
                .keyOf(block).map(key -> key.location()).orElse(null);
        String path = id == null ? "" : id.path();
        return path.equals("short_grass") || path.equals("dandelion") || path.equals("poppy") || path.equals("fern");
    }

    @Test
    void structurePlacementOrderingIsIndependentOfRequestOrder() {
        BaseTestHarness harness = BaseTestHarness.boot();
        long seed = 2718L;
        World forward = harness.newWorld(seed);
        World reverse = harness.newWorld(seed);
        for (int chunkX = 2; chunkX <= 5; chunkX++) {
            for (int chunkZ = 2; chunkZ <= 5; chunkZ++) {
                forward.getOrCreateChunk(chunkX, chunkZ);
            }
        }
        for (int chunkX = 5; chunkX >= 2; chunkX--) {
            for (int chunkZ = 5; chunkZ >= 2; chunkZ--) {
                reverse.getOrCreateChunk(chunkX, chunkZ);
            }
        }
        for (int chunkX = 2; chunkX <= 5; chunkX++) {
            for (int chunkZ = 2; chunkZ <= 5; chunkZ++) {
                ChunkColumn a = forward.getOrCreateChunk(chunkX, chunkZ);
                ChunkColumn b = reverse.getOrCreateChunk(chunkX, chunkZ);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < a.height(); y++) {
                            assertEquals(a.getBlock(x, y, z), b.getBlock(x, y, z),
                                    "区块请求顺序不得影响结构或特征生成");
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 结构定位辅助

    private record Entry(ResourceLocation id, StructurePlacement placement, StructureTemplate template) {
    }

    private static PlacedStructure findStructure(
            World world, BaseTestHarness harness, long seed, int maxCells) {
        Registry<StructurePlacement> placements = harness.registries.registry(StructurePlacement.REGISTRY_TYPE);
        Registry<StructureTemplate> templates = harness.registries.registry(StructureTemplate.REGISTRY_TYPE);
        List<Entry> entries = new ArrayList<>();
        for (var key : placements.keys()) {
            StructurePlacement placement = placements.getOrThrow(key);
            StructureTemplate template = templates.get(placement.template()).orElse(null);
            if (template != null) {
                entries.add(new Entry(key.location(), placement, template));
            }
        }
        entries.sort(Comparator.comparing(entry -> entry.id().toString()));
        int attempts = 0;
        for (int cellX = -2; cellX <= 2 && attempts < maxCells; cellX++) {
            for (int cellZ = -2; cellZ <= 2 && attempts < maxCells; cellZ++) {
                attempts++;
                long cellHash = DeterministicRandom.mix(
                        seed
                                ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                                ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL)
                                ^ 0x51A7E5EEDL);
                int chosen = Math.floorMod((int) (cellHash ^ (cellHash >>> 32)), entries.size());
                for (int index = 0; index < entries.size(); index++) {
                    Entry entry = entries.get((chosen + index) % entries.size());
                    StructurePlacement placement = entry.placement();
                    if (!placement.allowsDimension(world.settings().dimensionId())) {
                        continue;
                    }
                    long saltHash = DeterministicRandom.mix(cellHash ^ placement.salt());
                    int range = placement.spacing() - placement.separation() * 2;
                    int originChunkX = cellX * placement.spacing() + placement.separation()
                            + Math.floorMod((int) (saltHash ^ (saltHash >>> 32)), range);
                    int originChunkZ = cellZ * placement.spacing() + placement.separation()
                            + Math.floorMod((int) ((saltHash >>> 16) ^ (saltHash >>> 43)), range);
                    int originX = originChunkX * 16 + (int) (saltHash & 15L);
                    int originZ = originChunkZ * 16 + (int) ((saltHash >>> 8) & 15L);
                    ResourceLocation biomeId = harness.registries.registry(Registries.BIOME)
                            .keyOf(world.biomeAt(originX, originZ)).map(key -> key.location()).orElse(null);
                    if (biomeId == null || !placement.allowsBiome(biomeId)) {
                        continue;
                    }
                    int rotation = Math.floorMod((int) (saltHash >>> 24), 4);
                    // 先生成包围盒涉及的区块，再检查容器标记是否真实落地。
                    int[] bounds = rotatedBounds(entry.template(), rotation);
                    int minChunkX = Math.floorDiv(originX + bounds[0], 16);
                    int maxChunkX = Math.floorDiv(originX + bounds[1], 16);
                    int minChunkZ = Math.floorDiv(originZ + bounds[2], 16);
                    int maxChunkZ = Math.floorDiv(originZ + bounds[3], 16);
                    if (minChunkX == maxChunkX && minChunkZ == maxChunkZ) {
                        break;
                    }
                    for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                        for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                            world.getOrCreateChunk(chunkX, chunkZ);
                        }
                    }
                    List<BlockPos> containers = new ArrayList<>();
                    boolean placed = true;
                    for (StructureTemplate.ContainerPlacement container : entry.template().containers()) {
                        int[] rotated = rotate(container.x(), container.z(), entry.template(), rotation);
                        BlockPos pos = new BlockPos(originX + rotated[0], 0, originZ + rotated[1]);
                        // 通过容器方块找到地面 Y（模板 anchorY 为 0，ground 由容器上方/下方方块确定）。
                        BlockPos foundChest = findContainerInColumns(world, pos.x(), pos.z(),
                                harness.block("chest"), 80, -10);
                        if (foundChest == null) {
                            placed = false;
                            break;
                        }
                        containers.add(foundChest);
                    }
                    if (!placed) {
                        continue;
                    }
                    int groundY = containers.isEmpty() ? 0
                            : containers.get(0).y() - entry.template().containers().get(0).y();
                    PlacedStructure result = new PlacedStructure(
                            entry.template(), placement, originX, groundY, originZ, rotation, containers);
                    if (allBlocksMatch(world, entry.template(), originX, groundY, originZ, rotation)) {
                        return result;
                    }
                }
            }
        }
        return null;
    }

    private static BlockPos findContainerInColumns(
            World world, int x, int z, Block chest, int minY, int maxY) {
        for (int y = Math.min(world.maxYExclusive() - 1, maxY);
             y >= Math.max(world.minY(), minY + world.minY());
             y--) {
            if (world.getBlockState(x, y, z).block() == chest) {
                return new BlockPos(x, y, z);
            }
        }
        // 兜底：扫描整个列范围（容器可能在模板任意 y）。
        for (int y = world.maxYExclusive() - 1; y >= world.minY(); y--) {
            if (world.getBlockState(x, y, z).block() == chest) {
                return new BlockPos(x, y, z);
            }
        }
        return null;
    }

    private static boolean allBlocksMatch(
            World world, StructureTemplate template, int originX, int groundY, int originZ, int rotation) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        for (StructureTemplate.BlockPlacement placement : template.blocks()) {
            int[] rotated = rotate(placement.x(), placement.z(), template, rotation);
            int worldX = originX + rotated[0];
            int worldY = groundY + (placement.y() - template.anchorY());
            int worldZ = originZ + rotated[1];
            if (!world.containsY(worldY)) {
                continue;
            }
            BlockState expected;
            if (StructureGenerator.AIR.equals(placement.block())) {
                expected = world.emptyState();
            } else {
                Block block = blocks.get(placement.block()).orElse(null);
                if (block == null) {
                    continue;
                }
                expected = block.defaultState();
            }
            if (!world.getBlockState(worldX, worldY, worldZ).equals(expected)) {
                return false;
            }
        }
        return true;
    }

    private static void verifyCompleteTemplate(World world, BaseTestHarness harness, PlacedStructure found) {
        assertTrue(allBlocksMatch(world, found.template(), found.originX(), found.groundY(),
                found.originZ(), found.rotation()), "结构模板全部方块必须正确放置");
    }

    private static void verifyContainers(World world, PlacedStructure found) {
        assertFalse(found.containers().isEmpty(), "结构应包含战利品容器");
        for (BlockPos pos : found.containers()) {
            BlockEntity entity = world.getBlockEntity(pos).orElseThrow(
                    () -> new AssertionError("结构容器缺少方块实体: " + pos));
            assertTrue(entity.hasInventory());
            assertFalse(entity.inventoryOrThrow().isEmpty(), "战利品箱应已由战利品表填充");
            ItemStack removed = entity.inventoryOrThrow().remove(0, 1);
            assertFalse(removed.isEmpty());
            entity.inventoryOrThrow().setStack(0, removed);
        }
    }

    private static void verifyEntities(World world, PlacedStructure found) {
        if (found.template().entities().isEmpty()) {
            return;
        }
        for (StructureTemplate.EntityPlacement marker : found.template().entities()) {
            int[] rotated = rotate(marker.x(), marker.z(), found.template(), found.rotation());
            int worldX = found.originX() + rotated[0];
            int worldY = found.groundY() + (marker.y() - found.template().anchorY());
            int worldZ = found.originZ() + rotated[1];
            EntityType expected = world.registries().registry(Registries.ENTITY_TYPE)
                    .getOrThrow(marker.entityType());
            boolean matched = world.entities().stream().anyMatch(entity ->
                    entity.type() == expected
                            && Math.floor(entity.position().x()) == worldX
                            && Math.floor(entity.position().y()) == worldY
                            && Math.floor(entity.position().z()) == worldZ);
            assertTrue(matched, "结构实体标记应生成对应实体: " + marker);
        }
    }

    private static int[] rotate(int x, int z, StructureTemplate template, int rotation) {
        int dx = x - template.anchorX();
        int dz = z - template.anchorZ();
        return switch (rotation & 3) {
            case 0 -> new int[] {dx, dz};
            case 1 -> new int[] {-dz, dx};
            case 2 -> new int[] {-dx, -dz};
            default -> new int[] {dz, -dx};
        };
    }

    private static int[] rotatedBounds(StructureTemplate template, int rotation) {
        int minDx = Integer.MAX_VALUE;
        int maxDx = Integer.MIN_VALUE;
        int minDz = Integer.MAX_VALUE;
        int maxDz = Integer.MIN_VALUE;
        int[] xs = {0, template.sizeX() - 1};
        int[] zs = {0, template.sizeZ() - 1};
        for (int x : xs) {
            for (int z : zs) {
                int[] rotated = rotate(x, z, template, rotation);
                minDx = Math.min(minDx, rotated[0]);
                maxDx = Math.max(maxDx, rotated[0]);
                minDz = Math.min(minDz, rotated[1]);
                maxDz = Math.max(maxDz, rotated[1]);
            }
        }
        return new int[] {minDx, maxDx, minDz, maxDz};
    }
}
