package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.storage.WorldGroupStorage;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldGroup;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.engine.worldgen.DimensionTerrainGenerator;
import dev.modvoxel.engine.worldgen.StructureGenerator;
import dev.modvoxel.engine.worldgen.StructurePlacement;
import dev.modvoxel.engine.worldgen.StructureTemplate;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 下界/末地专用地形、关键结构与存档往返测试。 */
class NetherEndWorldgenTest {

    private static final ResourceLocation NETHER = ResourceLocation.of("modvoxel.base", "nether");
    private static final ResourceLocation THE_END = ResourceLocation.of("modvoxel.base", "the_end");
    private static final long SEED = 4242L;

    private static World world(BaseTestHarness harness, ResourceLocation dimension, long seed) {
        return new World(new WorldSettings(dimension, seed), harness.registries, harness.events,
                new DefaultWorldPipeline(harness.events));
    }

    @Test
    void netherGeneratorProducesLavaSeaCeilingBiomesOresAndDeterministicChunks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World first = world(harness, NETHER, SEED);
        World second = world(harness, NETHER, SEED);
        World different = world(harness, NETHER, SEED + 1);
        ChunkColumn a = first.getOrCreateChunk(0, 0);
        ChunkColumn b = second.getOrCreateChunk(0, 0);
        ChunkColumn c = different.getOrCreateChunk(0, 0);
        assertChunksEqual(a, b);
        boolean differs = false;
        for (int x = 0; x < 16 && !differs; x++) {
            for (int y = 0; y < a.height() && !differs; y++) {
                for (int z = 0; z < 16; z++) {
                    if (!a.getBlock(x, y, z).equals(c.getBlock(x, y, z))) {
                        differs = true;
                        break;
                    }
                }
            }
        }
        assertTrue(differs, "不同种子应生成不同下界地形");

        Block netherrack = harness.block("netherrack");
        Block lava = harness.block("lava");
        Block bedrock = harness.block("bedrock");
        assertTrue(a.getBlock(8, 255, 8).block() == bedrock, "下界顶岩层应为基岩");
        assertTrue(a.getBlock(8, 80, 8).equals(first.emptyState()), "地板与顶棚之间应为开放洞穴空气");
        assertTrue(hasBlock(a, lava), "下界应包含熔岩海或熔岩池");
        assertTrue(hasBlock(a, netherrack), "下界应包含下界岩");

        DimensionTerrainGenerator generator = DimensionTerrainGenerator.find(first).orElseThrow();
        assertTrue(generator instanceof NetherTerrainGenerator);
        NetherBiomeSource source = new NetherBiomeSource();
        Set<String> wanted = new LinkedHashSet<>(List.of(
                "soul_sand_valley", "basalt_deltas", "crimson_forest", "warped_forest", "nether_wastes"));
        for (int cx = -16; cx <= 16 && !wanted.isEmpty(); cx++) {
            for (int cz = -16; cz <= 16 && !wanted.isEmpty(); cz++) {
                int x = cx * 16 + 8;
                int z = cz * 16 + 8;
                ResourceLocation biomeId = harness.registries.registry(Registries.BIOME)
                        .keyOfOrThrow(source.biomeAt(first, x, z)).location();
                String path = biomeId.path();
                if (!wanted.contains(path)) {
                    continue;
                }
                ChunkColumn chunk = first.getOrCreateChunk(cx, cz);
                switch (path) {
                    case "soul_sand_valley" -> assertTrue(hasBlock(chunk, harness.block("soul_sand")),
                            "灵魂沙峡谷应铺设灵魂沙");
                    case "basalt_deltas" -> assertTrue(hasBlock(chunk, harness.block("basalt"))
                            || hasBlock(chunk, harness.block("blackstone")), "玄武岩三角洲应包含玄武岩或黑石");
                    case "crimson_forest" -> assertTrue(hasBlock(chunk, harness.block("crimson_nylium"))
                            || hasBlock(chunk, harness.block("crimson_stem")), "绯红森林应包含绯红菌岩或菌木");
                    case "warped_forest" -> assertTrue(hasBlock(chunk, harness.block("warped_nylium"))
                            || hasBlock(chunk, harness.block("warped_stem")), "诡异森林应包含诡异菌岩或菌木");
                    case "nether_wastes" -> assertTrue(hasBlock(chunk, netherrack), "下界荒地应包含下界岩");
                    default -> {
                    }
                }
                wanted.remove(path);
            }
        }
        assertTrue(wanted.isEmpty(), "应能在有限区块范围内找到全部下界群系: 缺少 " + wanted);

        ChunkColumn origin = first.getOrCreateChunk(0, 0);
        assertTrue(hasBlock(origin, harness.block("glowstone")), "下界顶棚应悬挂萤石簇");
        assertTrue(hasBlock(origin, harness.block("nether_quartz_ore"))
                || hasBlock(origin, harness.block("nether_gold_ore"))
                || hasBlock(origin, harness.block("ancient_debris")), "下界岩层应包含下界矿石");
    }

    @Test
    void netherFortressAndBastionGenerateWithLootAndEntities() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = world(harness, NETHER, SEED);
        PlacedStructure fortress = findAndGenerate(world, harness, "nether_fortress_placement", 0);
        assertNotNull(fortress, "应能找到并生成下界要塞");
        assertTrue(hasNearbyBlockEntityLoot(world, fortress), "下界要塞箱子应生成非空战利品");
        assertTrue(hasEntityNear(world, fortress, "blaze") || hasEntityNear(world, fortress, "wither_skeleton"),
                "下界要塞应生成烈焰人或凋灵骷髅标记实体");

        PlacedStructure bastion = findAndGenerate(world, harness, "bastion_remnant_placement", 0);
        assertNotNull(bastion, "应能找到并生成堡垒残骸");
        assertTrue(hasNearbyBlockEntityLoot(world, bastion), "堡垒残骸宝箱应生成非空战利品");
        assertTrue(hasNearbyBlock(world, bastion, "blackstone")
                || hasNearbyBlock(world, bastion, "polished_blackstone_bricks"), "堡垒残骸应包含黑石建筑方块");
        assertTrue(hasEntityNear(world, bastion, "piglin") || hasEntityNear(world, bastion, "piglin_brute")
                || hasEntityNear(world, bastion, "hoglin"), "堡垒残骸应生成猪灵类标记实体");
    }

    @Test
    void endGeneratorProducesMainIslandVoidOuterIslandsPillarsPortalAndChorus() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World first = world(harness, THE_END, SEED);
        World second = world(harness, THE_END, SEED);
        DimensionTerrainGenerator generator = DimensionTerrainGenerator.find(first).orElseThrow();
        assertTrue(generator instanceof EndTerrainGenerator);

        // 主岛与返回传送门跨区块裁剪生成。
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                first.getOrCreateChunk(x, z);
                second.getOrCreateChunk(x, z);
            }
        }
        assertChunksEqual(first.getOrCreateChunk(0, 0), second.getOrCreateChunk(0, 0));
        int platformY = generator.surfaceY(first, 0, 0) + 1;
        assertEquals(harness.block("end_portal").defaultState(),
                first.getBlockState(0, platformY + 1, 0), "原点应生成末地返回传送门");
        assertEquals(harness.block("dragon_egg").defaultState(),
                first.getBlockState(0, platformY + 2, 0), "返回传送门上方应生成龙蛋");
        assertTrue(generator.surfaceY(first, 0, 0) > 40);
        assertEquals(Integer.MIN_VALUE, generator.surfaceY(first, 128, 0), "主岛与外岛之间应保留虚空隔离带");
        ChunkColumn gap = first.getOrCreateChunk(8, 0);
        assertEquals(harness.registries.registry(Registries.BLOCK).getOrThrow(ResourceLocation.of("modvoxel.base", "air")).defaultState(),
                gap.getBlock(0, 100, 0), "虚空隔离带应为空气");
        assertTrue(hasBlock(first.getOrCreateChunk(0, 0), harness.block("end_stone")), "主岛应由末地石构成");

        // 黑曜石柱与末影水晶。
        assertTrue(hasBlock(first.getOrCreateChunk(1, 0), harness.block("obsidian"))
                || hasBlock(first.getOrCreateChunk(0, 1), harness.block("obsidian"))
                || hasBlock(first.getOrCreateChunk(1, 1), harness.block("obsidian")), "主岛应生成黑曜石柱");
        assertTrue(first.entities().stream().anyMatch(entity -> harness.registries.registry(Registries.ENTITY_TYPE)
                .keyOf(entity.type()).map(key -> key.location().path().equals("end_crystal")).orElse(false)),
                "黑曜石柱顶应生成末影水晶实体");

        // 外岛、紫颂植物与确定性。
        int outerChunkX = Integer.MIN_VALUE;
        int outerChunkZ = Integer.MIN_VALUE;
        boolean chorusFound = false;
        for (int cx = 8; cx <= 30 && outerChunkX == Integer.MIN_VALUE; cx++) {
            for (int cz = -8; cz <= 8; cz++) {
                int ox = cx * 16 + 8;
                int oz = cz * 16 + 8;
                if (generator.surfaceY(first, ox, oz) == Integer.MIN_VALUE) {
                    continue;
                }
                outerChunkX = cx;
                outerChunkZ = cz;
                break;
            }
        }
        assertTrue(outerChunkX != Integer.MIN_VALUE, "应能在外围找到外岛");
        assertTrue(hasBlock(first.getOrCreateChunk(outerChunkX, outerChunkZ), harness.block("end_stone")));
        for (int cx = outerChunkX - 2; cx <= outerChunkX + 2 && !chorusFound; cx++) {
            for (int cz = outerChunkZ - 2; cz <= outerChunkZ + 2 && !chorusFound; cz++) {
                ChunkColumn chunk = first.getOrCreateChunk(cx, cz);
                chorusFound = hasBlock(chunk, harness.block("chorus_plant"))
                        || hasBlock(chunk, harness.block("chorus_flower"));
            }
        }
        assertTrue(chorusFound, "外岛或主岛边缘应生成紫颂植物");
    }

    @Test
    void endCityAndShipGenerateWithChestsShulkersAndComponentsSurviveRoundTrip(@TempDir Path tempDir)
            throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        World end = world(harness, THE_END, SEED);
        PlacedStructure city = findAndGenerate(end, harness, "end_city_placement", 0);
        assertNotNull(city, "应能找到并生成末地城");
        assertTrue(hasNearbyBlock(end, city, "purpur_block")
                || hasNearbyBlock(end, city, "end_stone_bricks"), "末地城应包含紫珀或末地石砖");
        assertTrue(hasNearbyBlockEntityLoot(end, city), "末地城与末地船宝箱应生成非空战利品");
        assertTrue(hasEntityNear(end, city, "shulker") || hasEntityNear(end, city, "enderman"),
                "末地城应生成潜影贝或末影人标记实体");
        PlacedStructure ship = findAndGenerate(end, harness, "end_ship_placement", 0);
        assertNotNull(ship, "应能找到并生成末地船");
        assertTrue(hasNearbyBlockEntityLoot(end, ship), "末地船宝箱应生成非空战利品");
        assertTrue(hasEntityNear(end, ship, "shulker") || hasEntityNear(end, ship, "enderman"),
                "末地船应生成实体标记");

        WorldGroup group = new WorldGroup(harness.registries, harness.events,
                new DefaultWorldPipeline(harness.events), SEED);
        World starter = group.createWorld(BaseTestHarness.STARTER_DIMENSION);
        World nether = group.createWorld(NETHER);
        World endWorld = group.createWorld(THE_END);
        PlacedStructure netherFortress = findAndGenerate(nether, harness, "nether_fortress_placement", 0);
        assertNotNull(netherFortress);
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                starter.getOrCreateChunk(cx, cz);
                endWorld.getOrCreateChunk(cx, cz);
            }
        }
        BlockPos chestPos = findContainerPosition(nether, netherFortress);
        assertNotNull(chestPos);
        ChunkColumn savedChunk = nether.getOrCreateChunk(
                Math.floorDiv(chestPos.x(), 16), Math.floorDiv(chestPos.z(), 16));
        BlockStateProbe probe = new BlockStateProbe(chestPos, savedChunk.getBlock(
                Math.floorMod(chestPos.x(), 16), chestPos.y() - nether.minY(),
                Math.floorMod(chestPos.z(), 16)));

        WorldGroupStorage storage = new WorldGroupStorage();
        Path directory = tempDir.resolve("nether-end-group");
        storage.save(group, directory);
        WorldGroup loaded = storage.load(directory, harness.registries, harness.events,
                new DefaultWorldPipeline(harness.events));
        assertEquals(3, loaded.worlds().size());
        World loadedNether = loaded.world(NETHER);
        World loadedEnd = loaded.world(THE_END);
        BlockEntity restoredChest = loadedNether.getBlockEntity(chestPos).orElseThrow();
        assertTrue(restoredChest.inventory().isPresent());
        assertFalse(restoredChest.inventoryOrThrow().snapshot().stream().allMatch(ItemStack::isEmpty),
                "下界要塞箱子内容应随存档保留");
        assertEquals(probe.state(), loadedNether.getBlockState(chestPos));
        assertTrue(loadedEnd.getBlockState(0, platformY(loadedEnd, harness) + 1, 0)
                .block() == harness.block("end_portal"), "末地返回传送门应随存档保留");
    }

    @Test
    void extraStarterTemplatesAndLootTablesAreComplete() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Registry<StructureTemplate> templates = harness.registries.registry(StructureTemplate.REGISTRY_TYPE);
        Registry<StructurePlacement> placements = harness.registries.registry(StructurePlacement.REGISTRY_TYPE);
        for (String name : List.of("nether_fortress", "bastion_remnant", "end_city", "end_ship",
                "ocean_monument", "desert_temple", "jungle_temple", "ruined_portal")) {
            ResourceLocation id = ResourceLocation.of("modvoxel.biomes", name);
            assertTrue(templates.contains(id), "缺少结构模板 " + name);
            assertTrue(placements.contains(ResourceLocation.of("modvoxel.biomes", name + "_placement")),
                    "缺少结构放置规则 " + name);
            StructureTemplate template = templates.getOrThrow(id);
            assertFalse(template.blocks().isEmpty(), name + " 模板必须有实际方块");
            assertFalse(template.containers().isEmpty(), name + " 模板必须包含战利品容器");
            assertFalse(template.entities().isEmpty(), name + " 模板必须包含实体标记");
            for (StructureTemplate.BlockPlacement block : template.blocks()) {
                assertTrue(StructureGenerator.AIR.equals(block.block())
                                || harness.registries.registry(Registries.BLOCK).contains(block.block()),
                        name + " 引用了未注册方块 " + block.block());
            }
            for (StructureTemplate.EntityPlacement entity : template.entities()) {
                assertTrue(harness.registries.registry(Registries.ENTITY_TYPE).contains(entity.entityType()),
                        name + " 引用了未注册实体 " + entity.entityType());
            }
            for (StructureTemplate.ContainerPlacement container : template.containers()) {
                assertNotNull(harness.registries.registry(Registries.LOOT_TABLE).get(container.lootTable()),
                        name + " 缺少战利品表 " + container.lootTable());
            }
        }
        for (String loot : List.of("chests/nether_bridge", "chests/bastion_treasure",
                "chests/bastion_bridge", "chests/end_city_treasure", "chests/end_ship_treasure",
                "chests/monument", "chests/desert_temple", "chests/jungle_temple", "chests/ruined_portal")) {
            assertTrue(harness.registries.registry(Registries.LOOT_TABLE)
                    .contains(ResourceLocation.of("modvoxel.biomes", loot)), "缺少战利品表 " + loot);
        }
    }

    @Test
    void extraStarterStructuresGenerateWithExpectedContent() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World starter = world(harness, BaseTestHarness.STARTER_DIMENSION, SEED);
        PlacedStructure ocean = findAndGenerate(starter, harness, "ocean_monument_placement", 0);
        assertNotNull(ocean, "应能找到并生成海底神殿");
        assertTrue(hasNearbyBlock(starter, ocean, "prismarine")
                || hasNearbyBlock(starter, ocean, "prismarine_bricks"), "海底神殿应包含海晶石");
        assertTrue(hasNearbyBlockEntityLoot(starter, ocean), "海底神殿宝箱应生成战利品");
        assertTrue(hasEntityNear(starter, ocean, "guardian") || hasEntityNear(starter, ocean, "elder_guardian"),
                "海底神殿应生成守卫者标记实体");

        World temples = world(harness, BaseTestHarness.STARTER_DIMENSION, SEED + 7);
        PlacedStructure desert = findAndGenerate(temples, harness, "desert_temple_placement", 0);
        assertNotNull(desert, "应能找到并生成沙漠神殿");
        assertTrue(hasNearbyBlock(temples, desert, "sandstone")
                || hasNearbyBlock(temples, desert, "smooth_sandstone"), "沙漠神殿应包含砂岩");
        assertTrue(hasNearbyBlockEntityLoot(temples, desert), "沙漠神殿宝箱应生成战利品");
        assertTrue(hasEntityNear(temples, desert, "skeleton") || hasEntityNear(temples, desert, "zombie"),
                "沙漠神殿应生成怪物标记实体");

        PlacedStructure jungle = findAndGenerate(temples, harness, "jungle_temple_placement", 0);
        assertNotNull(jungle, "应能找到并生成丛林神庙");
        assertTrue(hasNearbyBlock(temples, jungle, "cobblestone")
                || hasNearbyBlock(temples, jungle, "mossy_cobblestone"), "丛林神庙应包含圆石");
        assertTrue(hasNearbyBlockEntityLoot(temples, jungle), "丛林神庙宝箱应生成战利品");

        PlacedStructure portal = findAndGenerate(temples, harness, "ruined_portal_placement", 0);
        assertNotNull(portal, "应能找到并生成废弃传送门");
        assertTrue(hasNearbyBlock(temples, portal, "obsidian")
                || hasNearbyBlock(temples, portal, "netherrack"), "废弃传送门应包含黑曜石或下界岩");
        assertTrue(hasNearbyBlock(temples, portal, "nether_portal"), "废弃传送门应包含传送门方块");
        assertTrue(hasNearbyBlockEntityLoot(temples, portal), "废弃传送门宝箱应生成战利品");
    }

    // ------------------------------------------------------------------ 辅助

    private record BlockStateProbe(BlockPos position, dev.modvoxel.api.content.BlockState state) {
    }

    private record PlacedStructure(StructureTemplate template, int originX, int groundY, int originZ,
                                   int rotation, int sizeX, int sizeZ) {
        boolean contains(int x, int z) {
            return x >= originX - sizeX && x <= originX + sizeX
                    && z >= originZ - sizeZ && z <= originZ + sizeZ;
        }
    }

    private static int platformY(World world, BaseTestHarness harness) {
        return DimensionTerrainGenerator.find(world).orElseThrow().surfaceY(world, 0, 0) + 1;
    }

    private static PlacedStructure findAndGenerate(World world, BaseTestHarness harness, String placementName,
            int startCell) {
        StructurePlacement placement = harness.registries.registry(StructurePlacement.REGISTRY_TYPE)
                .get(ResourceLocation.of("modvoxel.biomes", placementName)).orElseThrow();
        Registry<dev.modvoxel.api.content.Biome> biomes = harness.registries.registry(Registries.BIOME);
        StructureTemplate template = harness.registries.registry(StructureTemplate.REGISTRY_TYPE)
                .getOrThrow(placement.template());
        int range = placement.spacing() - placement.separation() * 2;
        for (int cellX = -12; cellX <= 12; cellX++) {
            for (int cellZ = -12; cellZ <= 12; cellZ++) {
                long cellHash = DeterministicRandom.mix(
                        world.seed()
                                ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                                ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL)
                                ^ 0x51A7E5EEDL);
                long saltHash = DeterministicRandom.mix(cellHash ^ placement.salt());
                int originChunkX = cellX * placement.spacing() + placement.separation()
                        + Math.floorMod((int) (saltHash ^ (saltHash >>> 32)), range);
                int originChunkZ = cellZ * placement.spacing() + placement.separation()
                        + Math.floorMod((int) ((saltHash >>> 16) ^ (saltHash >>> 43)), range);
                int originX = originChunkX * 16 + (int) (saltHash & 15L);
                int originZ = originChunkZ * 16 + (int) ((saltHash >>> 8) & 15L);
                int rotation = Math.floorMod((int) (saltHash >>> 24), 4);
                ResourceLocation biomeId = biomes.keyOf(world.biomeAt(originX, originZ))
                        .map(key -> key.location()).orElse(null);
                if (biomeId == null || !placement.allowsBiome(biomeId)) {
                    continue;
                }
                int[] bounds = rotatedBounds(template, rotation);
                int minChunkX = Math.floorDiv(originX + bounds[0], 16);
                int maxChunkX = Math.floorDiv(originX + bounds[1], 16);
                int minChunkZ = Math.floorDiv(originZ + bounds[2], 16);
                int maxChunkZ = Math.floorDiv(originZ + bounds[3], 16);
                for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                    for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                        world.getOrCreateChunk(cx, cz);
                    }
                }
                for (StructureTemplate.ContainerPlacement container : template.containers()) {
                    int[] rotated = rotate(container.x(), container.z(), template, rotation);
                    int chestX = originX + rotated[0];
                    int chestZ = originZ + rotated[1];
                    for (BlockEntity blockEntity : world.blockEntities()) {
                        if (blockEntity.position().x() == chestX && blockEntity.position().z() == chestZ
                                && blockEntity.inventory().isPresent()) {
                            int groundY = blockEntity.position().y()
                                    - (container.y() - template.anchorY());
                            int size = Math.max(template.sizeX(), template.sizeZ());
                            return new PlacedStructure(template, originX, groundY, originZ, rotation, size, size);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static int[] rotatedBounds(StructureTemplate template, int rotation) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (int x : new int[] {0, template.sizeX() - 1}) {
            for (int z : new int[] {0, template.sizeZ() - 1}) {
                int[] r = rotate(x, z, template, rotation);
                minX = Math.min(minX, r[0]);
                maxX = Math.max(maxX, r[0]);
                minZ = Math.min(minZ, r[1]);
                maxZ = Math.max(maxZ, r[1]);
            }
        }
        return new int[] {minX, maxX, minZ, maxZ};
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

    private static boolean hasNearbyBlock(World world, PlacedStructure structure, String path) {
        Block block = locateBlock(world, path);
        if (block == null) {
            return false;
        }
        for (int x = structure.originX() - structure.sizeX(); x <= structure.originX() + structure.sizeX(); x++) {
            for (int z = structure.originZ() - structure.sizeZ(); z <= structure.originZ() + structure.sizeZ(); z++) {
                for (int y = Math.max(world.minY(), structure.groundY() - 2);
                     y < Math.min(world.maxYExclusive(), structure.groundY() + structure.template().sizeY() + 2); y++) {
                    if (world.getBlockState(x, y, z).block() == block) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasNearbyBlockEntityLoot(World world, PlacedStructure structure) {
        for (var blockEntity : world.blockEntities()) {
            BlockPos position = blockEntity.position();
            if (!structure.contains(position.x(), position.z())) {
                continue;
            }
            if (blockEntity.inventory().isPresent()
                    && blockEntity.inventoryOrThrow().snapshot().stream().anyMatch(stack -> !stack.isEmpty())) {
                return true;
            }
        }
        return false;
    }

    private static BlockPos findContainerPosition(World world, PlacedStructure structure) {
        for (var blockEntity : world.blockEntities()) {
            BlockPos position = blockEntity.position();
            if (structure.contains(position.x(), position.z())
                    && blockEntity.inventory().isPresent()
                    && blockEntity.inventoryOrThrow().snapshot().stream().anyMatch(stack -> !stack.isEmpty())) {
                return position;
            }
        }
        return null;
    }

    private static boolean hasEntityNear(World world, PlacedStructure structure, String entityPath) {
        ResourceLocation id = dev.modvoxel.mods.kit.ContentIds.locateIn(
                world.registries().registry(Registries.ENTITY_TYPE), entityPath);
        if (id == null) {
            return false;
        }
        var type = world.registries().registry(Registries.ENTITY_TYPE).getOrThrow(id);
        for (var entity : world.entities()) {
            var position = entity.position();
            if (entity.type() == type
                    && structure.contains((int) Math.floor(position.x()), (int) Math.floor(position.z()))) {
                return true;
            }
        }
        return false;
    }

    private static Block locateBlock(World world, String path) {
        ResourceLocation id = dev.modvoxel.mods.kit.ContentIds.locateBlock(world.registries(), path);
        return id == null ? null : world.registries().registry(Registries.BLOCK).get(id).orElse(null);
    }

    private static boolean hasBlock(ChunkColumn chunk, Block block) {
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < chunk.height(); y++) {
                for (int z = 0; z < 16; z++) {
                    if (chunk.getBlock(x, y, z).block() == block) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void assertChunksEqual(ChunkColumn a, ChunkColumn b) {
        assertEquals(a.height(), b.height());
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < a.height(); y++) {
                for (int z = 0; z < 16; z++) {
                    assertEquals(a.getBlock(x, y, z), b.getBlock(x, y, z),
                            "同种子区块方块必须一致 (" + x + "," + y + "," + z + ")");
                }
            }
        }
    }
}
