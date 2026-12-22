package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.worldgen.StructurePlacement;
import dev.modvoxel.engine.worldgen.StructureTemplate;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 下界、末地与主世界扩展结构模板、放置规则与战利品表。
 *
 * <p>所有模板均声明实际方块、容器与实体标记；放置规则按维度、群系、水下标志与网格间距隔离。</p>
 */
final class NetherEndStructures {

    private static final String NS = "modvoxel.biomes";
    private static final ResourceLocation NETHER = WorldgenContent.NETHER;
    private static final ResourceLocation END = WorldgenContent.THE_END;
    private static final ResourceLocation STARTER = WorldgenContent.STARTER;

    private NetherEndStructures() {
    }

    static void register(ModContext context) {
        RegistryAccess registries = context.registries();
        registerLootTables(registries);
        Palette palette = new Palette(registries);
        registerTemplateAndPlacement(registries, "nether_fortress",
                buildNetherFortress(palette), 18, 2, 0x6E6574686572464CL,
                List.of(), List.of(NETHER), false);
        registerTemplateAndPlacement(registries, "bastion_remnant",
                buildBastionRemnant(palette), 24, 3, 0x62617374696F6E31L,
                List.of(), List.of(NETHER), false);
        registerTemplateAndPlacement(registries, "end_city",
                buildEndCity(palette), 30, 4, 0x656E646369747931L,
                List.of(), List.of(END), false);
        registerTemplateAndPlacement(registries, "end_ship",
                buildEndShip(palette), 44, 7, 0x656E647368697031L,
                List.of(), List.of(END), false);
        registerTemplateAndPlacement(registries, "ocean_monument",
                buildOceanMonument(palette), 32, 4, 0x6F6365616E6D6F6EL,
                List.of(), List.of(STARTER), true);
        registerTemplateAndPlacement(registries, "desert_temple",
                buildDesertTemple(palette), 20, 3, 0x646573657274656DL,
                List.of(id("desert"), id("badlands"), id("eroded_badlands")), List.of(STARTER), false);
        registerTemplateAndPlacement(registries, "jungle_temple",
                buildJungleTemple(palette), 24, 4, 0x6A756E676C657465L,
                List.of(id("jungle"), id("bamboo_jungle"), id("sparse_jungle")), List.of(STARTER), false);
        registerTemplateAndPlacement(registries, "ruined_portal",
                buildRuinedPortal(palette), 18, 3, 0x7275696E65647031L,
                List.of(), List.of(STARTER), false);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    private static void registerTemplateAndPlacement(
            RegistryAccess registries,
            String name,
            StructureTemplate template,
            int spacing,
            int separation,
            long salt,
            List<ResourceLocation> biomes,
            List<ResourceLocation> dimensions,
            boolean underwater) {
        Registry<StructureTemplate> templates = registries.registry(StructureTemplate.REGISTRY_TYPE);
        ResourceLocation templateId = id(name);
        if (!templates.contains(templateId)) {
            registries.register(StructureTemplate.REGISTRY_TYPE, templateId, template);
        }
        Registry<StructurePlacement> placements = registries.registry(StructurePlacement.REGISTRY_TYPE);
        ResourceLocation placementId = id(name + "_placement");
        if (!placements.contains(placementId)) {
            registries.register(StructurePlacement.REGISTRY_TYPE, placementId,
                    new StructurePlacement(templateId, spacing, separation, salt,
                            biomes, dimensions, underwater));
        }
    }

    // ------------------------------------------------------------------ 战利品表

    private static void registerLootTables(RegistryAccess registries) {
        registerLoot(registries, "chests/nether_bridge", 2, 4, List.of(
                "gold_ingot", "iron_ingot", "diamond", "quartz", "glowstone_dust",
                "blaze_rod", "obsidian", "ancient_debris", "netherite_scrap", "string", "stick", "leather"));
        registerLoot(registries, "chests/bastion_bridge", 2, 4, List.of(
                "gold_ingot", "gold_nugget", "iron_ingot", "quartz", "glowstone_dust",
                "crying_obsidian", "ancient_debris", "netherite_scrap", "leather", "string"));
        registerLoot(registries, "chests/bastion_treasure", 3, 5, List.of(
                "netherite_scrap", "ancient_debris", "diamond", "gold_ingot", "gold_nugget",
                "emerald", "quartz", "glowstone_dust", "obsidian"));
        registerLoot(registries, "chests/bastion_hoglin_stable", 2, 4, List.of(
                "gold_nugget", "gold_ingot", "leather", "string", "stick", "quartz", "iron_ingot"));
        registerLoot(registries, "chests/end_city_treasure", 2, 4, List.of(
                "diamond", "emerald", "iron_ingot", "gold_ingot", "ender_pearl",
                "chorus_fruit", "popped_chorus_fruit", "paper", "book", "feather", "string"));
        registerLoot(registries, "chests/end_ship_treasure", 2, 4, List.of(
                "diamond", "emerald", "gold_ingot", "iron_ingot", "chorus_fruit",
                "ender_pearl", "book", "paper"));
        registerLoot(registries, "chests/monument", 2, 4, List.of(
                "prismarine_shard", "prismarine_crystals", "emerald", "diamond",
                "gold_ingot", "iron_ingot", "sponge", "wet_sponge"));
        registerLoot(registries, "chests/desert_temple", 2, 4, List.of(
                "gold_ingot", "iron_ingot", "diamond", "emerald", "string", "stick", "quartz", "book"));
        registerLoot(registries, "chests/jungle_temple", 2, 4, List.of(
                "gold_ingot", "iron_ingot", "diamond", "emerald", "paper", "string", "stick", "book"));
        registerLoot(registries, "chests/ruined_portal", 1, 3, List.of(
                "gold_ingot", "iron_ingot", "obsidian", "glowstone_dust", "quartz",
                "leather", "stick", "feather"));
    }

    private static void registerLoot(
            RegistryAccess registries,
            String path,
            int minRolls,
            int maxRolls,
            List<String> itemPaths) {
        Registry<LootTable> lootTables = registries.registry(Registries.LOOT_TABLE);
        ResourceLocation location = ResourceLocation.of(NS, path);
        if (lootTables.contains(location)) {
            return;
        }
        Registry<dev.modvoxel.api.content.Item> items = registries.registry(Registries.ITEM);
        Set<ResourceLocation> seen = new LinkedHashSet<>();
        List<LootTable.LootEntry> entries = new ArrayList<>();
        for (String itemPath : itemPaths) {
            ResourceLocation item = itemId(registries, items, itemPath);
            if (item != null && seen.add(item)) {
                entries.add(new LootTable.LootEntry(item, 1, 3, 1));
            }
        }
        if (entries.isEmpty()) {
            ResourceLocation fallback = itemId(registries, items, "stick");
            if (fallback == null) {
                throw new IllegalStateException("No item available for loot table " + location);
            }
            entries.add(new LootTable.LootEntry(fallback, 1, 2, 1));
        }
        registries.register(Registries.LOOT_TABLE, location,
                new LootTable(List.of(new LootTable.LootPool(minRolls, maxRolls, entries))));
    }

    private static ResourceLocation itemId(
            RegistryAccess registries,
            Registry<dev.modvoxel.api.content.Item> items,
            String path) {
        ResourceLocation located = ContentIds.locateItem(registries, path);
        if (located != null && items.contains(located)) {
            return located;
        }
        String namespace = switch (path) {
            case "gold_ingot", "iron_ingot", "diamond", "emerald", "coal", "quartz",
                    "ancient_debris", "netherite_scrap", "gold_nugget" -> "modvoxel.minerals";
            case "glowstone_dust", "ender_pearl", "blaze_rod", "bone" -> "modvoxel.base";
            case "leather", "book", "paper", "feather", "flint" -> "modvoxel.farming";
            case "prismarine_shard", "prismarine_crystals", "sponge", "wet_sponge" ->
                    "modvoxel.ocean_blocks";
            case "chorus_fruit", "popped_chorus_fruit" -> "modvoxel.end_blocks";
            case "crying_obsidian", "obsidian" -> "modvoxel.nether_stone";
            default -> "modvoxel.base";
        };
        ResourceLocation fallback = ResourceLocation.of(namespace, path);
        if (items.contains(fallback)) {
            return fallback;
        }
        ResourceLocation base = ResourceLocation.of("modvoxel.base", path);
        return items.contains(base) ? base : null;
    }

    // ------------------------------------------------------------------ 方块调色板

    private static final class Palette {
        private final RegistryAccess registries;
        private final Registry<Block> blocks;

        Palette(RegistryAccess registries) {
            this.registries = registries;
            this.blocks = registries.registry(Registries.BLOCK);
        }

        ResourceLocation get(String path, String fallback) {
            ResourceLocation located = ContentIds.locateBlock(registries, path);
            if (located != null && blocks.contains(located)) {
                return located;
            }
            // 结构注册早于部分主题模组初始化时，仍返回稳定的目标命名空间 id；
            // 实际放置阶段这些方块已经注册，缺失内容会在 StructureGenerator 中跳过。
            String namespace = namespaceFor(path);
            if (namespace == null) {
                namespace = namespaceFor(fallback);
            }
            if (namespace == null) {
                ResourceLocation backup = ContentIds.locateBlock(registries, fallback);
                namespace = backup == null ? "modvoxel.base" : backup.namespace();
                if (backup != null) {
                    return backup;
                }
            }
            return ResourceLocation.of(namespace, path);
        }

        private static String namespaceFor(String path) {
            if (path == null) {
                return null;
            }
            if (List.of("prismarine", "prismarine_bricks", "dark_prismarine",
                    "sea_lantern", "sponge", "wet_sponge").contains(path)) {
                return "modvoxel.ocean_blocks";
            }
            if (List.of("chest", "iron_bars").contains(path)) {
                return "modvoxel.workstations";
            }
            if (path.equals("nether_wart")) {
                return "modvoxel.farming";
            }
            if (List.of("crimson_stem", "warped_stem", "nether_wart_block", "shroomlight",
                    "warped_wart_block", "jungle_log", "jungle_planks").contains(path)) {
                return "modvoxel.wood";
            }
            if (List.of("sandstone", "smooth_sandstone", "chiseled_sandstone", "cut_sandstone")
                    .contains(path)) {
                return "modvoxel.sandstone";
            }
            if (List.of("cobblestone", "mossy_cobblestone", "stone_bricks",
                    "cracked_stone_bricks").contains(path)) {
                return "modvoxel.stone";
            }
            if (path.equals("end_stone") || path.startsWith("purpur_")
                    || path.startsWith("end_stone_") || path.equals("end_rod")
                    || path.equals("end_portal") || path.equals("end_portal_frame")
                    || path.equals("dragon_egg") || path.startsWith("chorus_")) {
                return "modvoxel.end_blocks";
            }
            if (List.of("netherrack", "soul_sand", "soul_soil", "magma_block",
                    "crying_obsidian", "blackstone", "polished_blackstone",
                    "polished_blackstone_bricks", "chiseled_polished_blackstone",
                    "cracked_polished_blackstone_bricks", "gilded_blackstone", "basalt",
                    "polished_basalt", "smooth_basalt", "nether_bricks", "red_nether_bricks",
                    "chiseled_nether_bricks", "cracked_nether_bricks", "nether_brick_fence",
                    "nether_brick_stairs", "nether_brick_slab", "nether_brick_wall").contains(path)) {
                return "modvoxel.nether_stone";
            }
            return null;
        }

        ResourceLocation entity(String path, String fallback) {
            ResourceLocation located = ContentIds.locateIn(
                    registries.registry(Registries.ENTITY_TYPE), path);
            if (located != null) {
                return located;
            }
            ResourceLocation backup = ContentIds.locateIn(
                    registries.registry(Registries.ENTITY_TYPE), fallback);
            return backup != null ? backup : ResourceLocation.of("modvoxel.base", path);
        }
    }

    // ------------------------------------------------------------------ 模板构建工具

    private static void airBox(StructureTemplate.Builder b, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    b.air(x, y, z);
                }
            }
        }
    }

    private static void box(StructureTemplate.Builder b, int x1, int y1, int z1, int x2, int y2, int z2,
            ResourceLocation block) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    b.block(x, y, z, block);
                }
            }
        }
    }

    private static void floor(StructureTemplate.Builder b, int sizeX, int sizeZ, int y,
            ResourceLocation primary, ResourceLocation accent) {
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                b.block(x, y, z, ((x + z) & 1) == 0 ? primary : accent);
            }
        }
    }

    // ------------------------------------------------------------------ 下界要塞

    private static StructureTemplate buildNetherFortress(Palette p) {
        ResourceLocation bricks = p.get("nether_bricks", "netherrack");
        ResourceLocation chiseled = p.get("chiseled_nether_bricks", "netherrack");
        ResourceLocation cracked = p.get("cracked_nether_bricks", "netherrack");
        ResourceLocation red = p.get("red_nether_bricks", "netherrack");
        ResourceLocation fence = p.get("nether_brick_fence", "netherrack");
        ResourceLocation stairs = p.get("nether_brick_stairs", "netherrack");
        ResourceLocation glowstone = p.get("glowstone", "netherrack");
        ResourceLocation soulSand = p.get("soul_sand", "netherrack");
        ResourceLocation netherWart = p.get("nether_wart", "netherrack");
        ResourceLocation chest = p.get("chest", "netherrack");
        StructureTemplate.Builder b = StructureTemplate.builder(27, 12, 17);
        floor(b, 27, 17, 0, bricks, red);
        airBox(b, 0, 1, 0, 26, 9, 16);
        // 四角高塔、城墙与箭孔。
        for (int x : new int[] {0, 26}) {
            for (int z : new int[] {0, 16}) {
                for (int y = 1; y <= 8; y++) {
                    b.block(x, y, z, y % 2 == 0 ? chiseled : bricks);
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        int bx = Math.max(0, Math.min(26, x + dx));
                        int bz = Math.max(0, Math.min(16, z + dz));
                        if ((dx + dz) % 2 == 0) {
                            b.block(bx, 1, bz, cracked);
                            b.block(bx, 2, bz, bricks);
                        }
                    }
                }
                b.block(x, 9, z, glowstone);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int bx = Math.max(0, Math.min(26, x + dx));
                        int bz = Math.max(0, Math.min(16, z + dz));
                        if (!(dx == 0 && dz == 0)) {
                            b.block(bx, 8, bz, fence);
                        }
                    }
                }
            }
        }
        for (int x = 0; x < 27; x++) {
            for (int z = 0; z < 17; z++) {
                boolean edge = x == 0 || x == 26 || z == 0 || z == 16;
                if (!edge) {
                    continue;
                }
                boolean corner = (x == 0 || x == 26) && (z == 0 || z == 16);
                if (corner) {
                    continue;
                }
                boolean gate = (x >= 12 && x <= 14 && (z == 0 || z == 16))
                        || (z >= 7 && z <= 9 && (x == 0 || x == 26));
                if (gate) {
                    // 门洞保留通道，顶部用门楣。
                    b.block(x, 4, z, chiseled);
                    continue;
                }
                b.block(x, 1, z, bricks);
                b.block(x, 2, z, (x + z) % 3 == 0 ? cracked : bricks);
                b.block(x, 3, z, (x + z) % 2 == 0 ? bricks : red);
                if (((x + z) & 1) == 0) {
                    b.block(x, 4, z, fence);
                } else if ((x + z) % 4 == 1) {
                    b.block(x, 4, z, chiseled);
                }
            }
        }
        // 上层回廊与桥面。
        for (int x = 3; x <= 23; x++) {
            for (int z = 5; z <= 11; z++) {
                if (z == 5 || z == 11) {
                    b.block(x, 5, z, bricks);
                    if ((x & 1) == 0) {
                        b.block(x, 6, z, fence);
                    }
                } else {
                    b.block(x, 4, z, bricks);
                }
            }
        }
        for (int x = 3; x <= 23; x++) {
            b.block(x, 5, 5, stairs);
        }
        // 装饰与战利品。
        b.block(3, 1, 3, soulSand);
        b.block(3, 2, 3, netherWart);
        b.block(23, 1, 13, soulSand);
        b.block(23, 2, 13, netherWart);
        b.block(5, 1, 8, chest);
        b.container(5, 1, 8, loot("nether_bridge"));
        b.block(21, 1, 8, chest);
        b.container(21, 1, 8, loot("nether_bridge"));
        b.block(13, 1, 3, glowstone);
        b.block(13, 1, 13, glowstone);
        b.block(1, 3, 8, chiseled);
        b.block(25, 3, 8, chiseled);
        b.entity(8, 1, 8, p.entity("blaze", "armor_stand"));
        b.entity(17, 1, 8, p.entity("wither_skeleton", "armor_stand"));
        b.entity(13, 1, 4, p.entity("magma_cube", "armor_stand"));
        b.entity(13, 5, 8, p.entity("wither_skeleton", "armor_stand"));
        return b.build();
    }

    // ------------------------------------------------------------------ 堡垒残骸

    private static StructureTemplate buildBastionRemnant(Palette p) {
        ResourceLocation blackstone = p.get("blackstone", "netherrack");
        ResourceLocation polished = p.get("polished_blackstone", "netherrack");
        ResourceLocation bricks = p.get("polished_blackstone_bricks", "netherrack");
        ResourceLocation chiseled = p.get("chiseled_polished_blackstone", "netherrack");
        ResourceLocation cracked = p.get("cracked_polished_blackstone_bricks", "netherrack");
        ResourceLocation gilded = p.get("gilded_blackstone", "netherrack");
        ResourceLocation gold = p.get("gold_block", "netherrack");
        ResourceLocation magma = p.get("magma_block", "netherrack");
        ResourceLocation chest = p.get("chest", "netherrack");
        ResourceLocation stair = p.get("polished_blackstone_brick_stairs", "netherrack");
        StructureTemplate.Builder b = StructureTemplate.builder(23, 14, 21);
        floor(b, 23, 21, 0, polished, blackstone);
        airBox(b, 0, 1, 0, 22, 11, 20);
        // 外墙与城垛。
        for (int x = 0; x < 23; x++) {
            for (int z = 0; z < 21; z++) {
                boolean edge = x == 0 || x == 22 || z == 0 || z == 20;
                if (!edge) {
                    continue;
                }
                boolean gate = (x >= 10 && x <= 12 && (z == 0 || z == 20))
                        || (z >= 9 && z <= 11 && (x == 0 || x == 22));
                if (gate) {
                    b.block(x, 5, z, chiseled);
                    continue;
                }
                int height = 4 + ((x + z) % 3);
                for (int y = 1; y <= height; y++) {
                    ResourceLocation block = y == height ? blackstone
                            : (x + z + y) % 5 == 0 ? gilded
                            : (x + z + y) % 4 == 0 ? cracked : bricks;
                    b.block(x, y, z, block);
                }
                if (((x + z) & 1) == 0) {
                    b.block(x, height + 1, z, bricks);
                }
            }
        }
        // 中央主堡。
        for (int y = 1; y <= 8; y++) {
            for (int x = 5; x <= 17; x++) {
                for (int z = 4; z <= 15; z++) {
                    boolean wall = x == 5 || x == 17 || z == 4 || z == 15;
                    if (!wall) {
                        continue;
                    }
                    boolean corner = (x == 5 || x == 17) && (z == 4 || z == 15);
                    boolean door = z == 4 && x >= 10 && x <= 12 && y <= 3;
                    if (door) {
                        continue;
                    }
                    ResourceLocation block = corner ? chiseled
                            : (x + y + z) % 7 == 0 ? gilded
                            : (x + y + z) % 5 == 0 ? cracked : bricks;
                    b.block(x, y, z, block);
                }
            }
        }
        for (int x = 5; x <= 17; x++) {
            for (int z = 4; z <= 15; z++) {
                b.block(x, 9, z, (x + z) % 2 == 0 ? polished : bricks);
                if (x == 5 || x == 17 || z == 4 || z == 15) {
                    b.block(x, 10, z, blackstone);
                }
            }
        }
        b.block(10, 1, 4, stair);
        b.block(11, 1, 4, stair);
        b.block(12, 1, 4, stair);
        // 珍宝室与战利品。
        b.block(11, 2, 9, gold);
        b.block(11, 1, 9, gilded);
        b.block(8, 1, 7, chest);
        b.container(8, 1, 7, loot("bastion_treasure"));
        b.block(14, 1, 12, chest);
        b.container(14, 1, 12, loot("bastion_bridge"));
        b.block(2, 1, 2, chest);
        b.container(2, 1, 2, loot("bastion_hoglin_stable"));
        b.block(1, 1, 19, magma);
        b.block(21, 1, 19, magma);
        b.entity(3, 1, 4, p.entity("piglin", "armor_stand"));
        b.entity(19, 1, 16, p.entity("piglin_brute", "armor_stand"));
        b.entity(2, 1, 17, p.entity("hoglin", "armor_stand"));
        b.entity(11, 5, 10, p.entity("piglin", "armor_stand"));
        return b.build();
    }

    // ------------------------------------------------------------------ 末地城（含船）

    private static StructureTemplate buildEndCity(Palette p) {
        ResourceLocation purpur = p.get("purpur_block", "end_stone");
        ResourceLocation pillar = p.get("purpur_pillar", "end_stone");
        ResourceLocation stairs = p.get("purpur_stairs", "end_stone");
        ResourceLocation endStone = p.get("end_stone", "end_stone");
        ResourceLocation endBricks = p.get("end_stone_bricks", "end_stone");
        ResourceLocation endRod = p.get("end_rod", "end_stone");
        ResourceLocation chest = p.get("chest", "end_stone");
        StructureTemplate.Builder b = StructureTemplate.builder(31, 22, 17);
        // 主塔：三层紫珀与末地石砖塔。
        for (int x = 7; x <= 17; x++) {
            for (int z = 4; z <= 12; z++) {
                b.block(x, 0, z, ((x + z) & 1) == 0 ? purpur : endBricks);
                b.air(x, 1, z);
                b.air(x, 2, z);
                b.air(x, 3, z);
            }
        }
        for (int y = 1; y <= 12; y++) {
            for (int x = 7; x <= 17; x++) {
                for (int z = 4; z <= 12; z++) {
                    boolean edge = x == 7 || x == 17 || z == 4 || z == 12;
                    if (!edge) {
                        continue;
                    }
                    boolean corner = (x == 7 || x == 17) && (z == 4 || z == 12);
                    boolean window = (y == 2 || y == 6 || y == 10)
                            && ((z == 8 && (x == 7 || x == 17)) || (x == 12 && (z == 4 || z == 12)));
                    if (window) {
                        continue;
                    }
                    ResourceLocation block = corner ? pillar
                            : y == 4 || y == 8 ? endBricks : purpur;
                    b.block(x, y, z, block);
                }
            }
        }
        // 塔内楼板与入口。
        for (int x = 8; x <= 16; x++) {
            for (int z = 5; z <= 11; z++) {
                b.block(x, 4, z, purpur);
                b.block(x, 8, z, endBricks);
            }
        }
        b.air(12, 1, 4);
        b.air(12, 2, 4);
        b.air(12, 3, 4);
        // 塔顶与装饰。
        for (int x = 7; x <= 17; x++) {
            for (int z = 4; z <= 12; z++) {
                b.block(x, 12, z, ((x + z) & 1) == 0 ? purpur : endBricks);
            }
        }
        for (int x = 9; x <= 15; x++) {
            for (int z = 6; z <= 10; z++) {
                b.block(x, 13, z, purpur);
            }
        }
        b.block(12, 14, 8, endRod);
        for (int[] corner : new int[][] {{7, 4}, {17, 4}, {7, 12}, {17, 12}}) {
            b.block(corner[0], 13, corner[1], pillar);
            b.block(corner[0], 14, corner[1], endRod);
        }
        b.block(12, 1, 8, chest);
        b.container(12, 1, 8, loot("end_city_treasure"));
        b.block(12, 5, 8, chest);
        b.container(12, 5, 8, loot("end_city_treasure"));
        b.block(12, 9, 8, chest);
        b.container(12, 9, 8, loot("end_city_treasure"));
        b.entity(10, 1, 6, p.entity("shulker", "armor_stand"));
        b.entity(14, 5, 10, p.entity("shulker", "armor_stand"));
        b.entity(10, 9, 6, p.entity("enderman", "armor_stand"));
        // 从塔身伸出的紫珀桥与末地船。
        for (int x = 18; x <= 22; x++) {
            for (int z = 7; z <= 9; z++) {
                b.block(x, 4, z, (z & 1) == 0 ? purpur : endBricks);
                b.block(x, 5, z, z == 8 ? purpur : stairs);
            }
        }
        buildShipBody(b, 21, 6, 3, 9, purpur, endBricks, pillar, endRod, chest, p);
        b.entity(25, 8, 8, p.entity("shulker", "armor_stand"));
        return b.build();
    }

    private static StructureTemplate buildEndShip(Palette p) {
        ResourceLocation purpur = p.get("purpur_block", "end_stone");
        ResourceLocation endBricks = p.get("end_stone_bricks", "end_stone");
        ResourceLocation pillar = p.get("purpur_pillar", "end_stone");
        ResourceLocation endRod = p.get("end_rod", "end_stone");
        ResourceLocation chest = p.get("chest", "end_stone");
        StructureTemplate.Builder b = StructureTemplate.builder(21, 16, 11);
        buildShipBody(b, 1, 3, 1, 9, purpur, endBricks, pillar, endRod, chest, p);
        b.entity(6, 5, 5, p.entity("shulker", "armor_stand"));
        b.entity(14, 5, 5, p.entity("enderman", "armor_stand"));
        return b.build();
    }

    private static void buildShipBody(
            StructureTemplate.Builder b,
            int originX,
            int originY,
            int originZ,
            int lengthZ,
            ResourceLocation purpur,
            ResourceLocation endBricks,
            ResourceLocation pillar,
            ResourceLocation endRod,
            ResourceLocation chest,
            Palette p) {
        int sizeX = 10;
        int sizeZ = lengthZ;
        // 船底与甲板；保留中间船舱。
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                int wx = originX + x;
                int wz = originZ + z;
                boolean hullEdge = x == 0 || x == sizeX - 1 || z == 0 || z == sizeZ - 1;
                if (hullEdge) {
                    b.block(wx, originY, wz, purpur);
                    b.block(wx, originY + 1, wz, endBricks);
                } else {
                    b.air(wx, originY, wz);
                    b.air(wx, originY + 1, wz);
                    b.air(wx, originY + 2, wz);
                }
            }
        }
        for (int z = 1; z < sizeZ - 1; z++) {
            for (int x = 1; x < sizeX - 1; x++) {
                b.block(originX + x, originY + 2, originZ + z,
                        ((x + z) & 1) == 0 ? purpur : endBricks);
            }
        }
        // 船首与尾的收窄外壳。
        for (int y = 0; y <= 1; y++) {
            b.block(originX, originY + y, originZ, pillar);
            b.block(originX + sizeX - 1, originY + y, originZ + sizeZ - 1, pillar);
            b.block(originX, originY + y, originZ + sizeZ - 1, endBricks);
            b.block(originX + sizeX - 1, originY + y, originZ, endBricks);
        }
        int mastX = originX + sizeX / 2;
        int mastZ = originZ + sizeZ / 2;
        for (int y = 3; y <= 10; y++) {
            b.block(mastX, originY + y, mastZ, pillar);
        }
        for (int x = -2; x <= 2; x++) {
            b.block(mastX + x, originY + 8, mastZ, endBricks);
        }
        b.block(mastX, originY + 11, mastZ, endRod);
        b.block(originX + 3, originY + 2, originZ + 2, chest);
        b.container(originX + 3, originY + 2, originZ + 2, loot("end_ship_treasure"));
        // 船首灯与船体装饰。
        b.block(originX + 1, originY + 3, originZ + 1, endRod);
        b.block(originX + sizeX - 2, originY + 3, originZ + sizeZ - 2, endRod);
        b.block(originX + 7, originY + 1, originZ + 4, purpur);
        b.block(originX + 2, originY + 1, originZ + sizeZ / 2, endBricks);
    }

    // ------------------------------------------------------------------ 海底神殿

    private static StructureTemplate buildOceanMonument(Palette p) {
        ResourceLocation prismarine = p.get("prismarine", "prismarine");
        ResourceLocation bricks = p.get("prismarine_bricks", "prismarine");
        ResourceLocation dark = p.get("dark_prismarine", "prismarine");
        ResourceLocation lantern = p.get("sea_lantern", "prismarine");
        ResourceLocation sponge = p.get("sponge", "prismarine");
        ResourceLocation wet = p.get("wet_sponge", "prismarine");
        ResourceLocation chest = p.get("chest", "prismarine");
        ResourceLocation water = p.get("water", "water");
        StructureTemplate.Builder b = StructureTemplate.builder(23, 11, 23);
        // 底层台基与外围阶梯。
        for (int x = 0; x < 23; x++) {
            for (int z = 0; z < 23; z++) {
                boolean edge = x == 0 || x == 22 || z == 0 || z == 22;
                b.block(x, 0, z, edge ? dark : (((x + z) & 1) == 0 ? prismarine : bricks));
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = 1; x <= 21; x++) {
                for (int z = 1; z <= 21; z++) {
                    boolean edge = x == 1 || x == 21 || z == 1 || z == 21;
                    if (edge) {
                        b.block(x, y, z, (x + z + y) % 4 == 0 ? lantern : prismarine);
                    } else {
                        b.block(x, y, z, water);
                    }
                }
            }
        }
        // 中央塔与上层神殿。
        for (int y = 1; y <= 8; y++) {
            for (int x = 6; x <= 16; x++) {
                for (int z = 6; z <= 16; z++) {
                    boolean edge = x == 6 || x == 16 || z == 6 || z == 16;
                    if (edge) {
                        ResourceLocation block = (y == 4 && (x == 11 || z == 11)) ? lantern
                                : (x + z + y) % 5 == 0 ? dark : bricks;
                        b.block(x, y, z, block);
                    } else if (y >= 1 && y <= 3) {
                        b.block(x, y, z, water);
                    } else if (y == 7 || y == 8) {
                        b.block(x, y, z, prismarine);
                    }
                }
            }
        }
        for (int x = 8; x <= 14; x++) {
            for (int z = 8; z <= 14; z++) {
                b.block(x, 9, z, ((x + z) & 1) == 0 ? bricks : prismarine);
            }
        }
        b.block(11, 10, 11, lantern);
        // 四角塔楼与宝藏室。
        for (int[] corner : new int[][] {{3, 3}, {19, 3}, {3, 19}, {19, 19}}) {
            for (int y = 1; y <= 5; y++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) == 1 && Math.abs(dz) == 1 && y < 5) {
                            continue;
                        }
                        b.block(corner[0] + dx, y, corner[1] + dz,
                                y == 5 ? lantern : (y % 2 == 0 ? dark : prismarine));
                    }
                }
            }
        }
        b.block(3, 1, 11, sponge);
        b.block(4, 1, 11, wet);
        b.block(11, 1, 3, chest);
        b.container(11, 1, 3, loot("monument"));
        b.block(11, 1, 19, chest);
        b.container(11, 1, 19, loot("monument"));
        b.block(19, 1, 11, chest);
        b.container(19, 1, 11, loot("monument"));
        b.entity(5, 2, 5, p.entity("guardian", "armor_stand"));
        b.entity(17, 2, 17, p.entity("guardian", "armor_stand"));
        b.entity(11, 5, 11, p.entity("elder_guardian", "armor_stand"));
        b.entity(17, 2, 5, p.entity("guardian", "armor_stand"));
        return b.build();
    }

    // ------------------------------------------------------------------ 沙漠神殿

    private static StructureTemplate buildDesertTemple(Palette p) {
        ResourceLocation sandstone = p.get("sandstone", "sandstone");
        ResourceLocation smooth = p.get("smooth_sandstone", "sandstone");
        ResourceLocation chiseled = p.get("chiseled_sandstone", "sandstone");
        ResourceLocation cut = p.get("cut_sandstone", "sandstone");
        ResourceLocation gold = p.get("gold_block", "sandstone");
        ResourceLocation chest = p.get("chest", "sandstone");
        StructureTemplate.Builder b = StructureTemplate.builder(13, 11, 13);
        for (int x = 0; x < 13; x++) {
            for (int z = 0; z < 13; z++) {
                b.block(x, 0, z, ((x + z) & 1) == 0 ? cut : chiseled);
                for (int y = 1; y <= 3; y++) {
                    b.air(x, y, z);
                }
            }
        }
        // 金字塔外层与内部大厅。
        for (int tier = 0; tier < 4; tier++) {
            int min = tier * 2;
            int max = 12 - tier * 2;
            int y = 4 + tier;
            for (int x = min; x <= max; x++) {
                for (int z = min; z <= max; z++) {
                    ResourceLocation block = tier == 0 ? smooth
                            : tier == 3 ? chiseled
                            : ((x == min || x == max || z == min || z == max)
                            ? ((x + z) % 2 == 0 ? cut : sandstone) : sandstone);
                    b.block(x, y, z, block);
                }
            }
        }
        for (int y = 1; y <= 3; y++) {
            b.block(6, y, 0, chiseled);
        }
        b.air(6, 1, 0);
        b.air(6, 2, 0);
        b.air(6, 3, 0);
        // 内室柱子、陷阱与宝箱。
        for (int[] pillar : new int[][] {{2, 2}, {10, 2}, {2, 10}, {10, 10}}) {
            b.block(pillar[0], 1, pillar[1], chiseled);
            b.block(pillar[0], 2, pillar[1], smooth);
            b.block(pillar[0], 3, pillar[1], cut);
        }
        b.block(4, 1, 6, gold);
        b.block(8, 1, 6, gold);
        b.block(6, 1, 9, chest);
        b.container(6, 1, 9, loot("desert_temple"));
        b.block(3, 1, 9, chest);
        b.container(3, 1, 9, loot("desert_temple"));
        b.block(9, 1, 9, chest);
        b.container(9, 1, 9, loot("desert_temple"));
        b.block(6, 3, 6, gold);
        b.entity(6, 1, 5, p.entity("skeleton", "armor_stand"));
        b.entity(4, 1, 4, p.entity("zombie", "armor_stand"));
        return b.build();
    }

    // ------------------------------------------------------------------ 丛林神庙

    private static StructureTemplate buildJungleTemple(Palette p) {
        ResourceLocation cobble = p.get("cobblestone", "cobblestone");
        ResourceLocation mossy = p.get("mossy_cobblestone", "cobblestone");
        ResourceLocation stoneBricks = p.get("stone_bricks", "cobblestone");
        ResourceLocation cracked = p.get("cracked_stone_bricks", "cobblestone");
        ResourceLocation planks = p.get("jungle_planks", "cobblestone");
        ResourceLocation log = p.get("jungle_log", "cobblestone");
        ResourceLocation chest = p.get("chest", "cobblestone");
        StructureTemplate.Builder b = StructureTemplate.builder(15, 12, 15);
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 15; z++) {
                b.block(x, 0, z, ((x + z) & 1) == 0 ? cobble : mossy);
                for (int y = 1; y <= 7; y++) {
                    b.air(x, y, z);
                }
            }
        }
        // 双层石砖神庙与丛林木装饰。
        for (int y = 1; y <= 6; y++) {
            for (int x = 0; x < 15; x++) {
                for (int z = 0; z < 15; z++) {
                    boolean edge = x == 0 || x == 14 || z == 0 || z == 14;
                    if (!edge) {
                        continue;
                    }
                    boolean corner = (x == 0 || x == 14) && (z == 0 || z == 14);
                    boolean door = z == 0 && x >= 6 && x <= 8 && y <= 3;
                    if (door) {
                        continue;
                    }
                    ResourceLocation block = corner ? log
                            : (x + z + y) % 5 == 0 ? mossy
                            : (x + z + y) % 4 == 0 ? cracked : stoneBricks;
                    b.block(x, y, z, block);
                }
            }
        }
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 15; z++) {
                b.block(x, 7, z, (x + z) % 3 == 0 ? mossy : planks);
            }
        }
        for (int x = 4; x <= 10; x++) {
            for (int z = 4; z <= 10; z++) {
                b.block(x, 8, z, ((x + z) & 1) == 0 ? cobble : stoneBricks);
            }
        }
        b.block(7, 9, 7, mossy);
        b.block(7, 10, 7, mossy);
        // 内部神像、机关与宝箱。
        b.block(7, 1, 7, mossy);
        b.block(7, 2, 7, mossy);
        b.block(7, 3, 7, planks);
        b.block(2, 1, 2, chest);
        b.container(2, 1, 2, loot("jungle_temple"));
        b.block(12, 1, 12, chest);
        b.container(12, 1, 12, loot("jungle_temple"));
        b.block(5, 1, 11, chest);
        b.container(5, 1, 11, loot("jungle_temple"));
        b.block(3, 1, 7, log);
        b.block(11, 1, 7, log);
        b.entity(7, 1, 5, p.entity("skeleton", "armor_stand"));
        b.entity(7, 1, 9, p.entity("zombie", "armor_stand"));
        return b.build();
    }

    // ------------------------------------------------------------------ 废弃传送门

    private static StructureTemplate buildRuinedPortal(Palette p) {
        ResourceLocation obsidian = p.get("obsidian", "stone");
        ResourceLocation crying = p.get("crying_obsidian", "obsidian");
        ResourceLocation netherrack = p.get("netherrack", "cobblestone");
        ResourceLocation magma = p.get("magma_block", "cobblestone");
        ResourceLocation gold = p.get("gold_block", "cobblestone");
        ResourceLocation portal = p.get("nether_portal", "obsidian");
        ResourceLocation chest = p.get("chest", "cobblestone");
        ResourceLocation stone = p.get("cobblestone", "stone");
        StructureTemplate.Builder b = StructureTemplate.builder(11, 14, 11);
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                if ((x + z) % 3 == 0) {
                    b.block(x, 0, z, netherrack);
                } else if (x < 8 && z < 8) {
                    b.block(x, 0, z, ((x + z) & 1) == 0 ? stone : magma);
                }
                for (int y = 1; y <= 7; y++) {
                    b.air(x, y, z);
                }
            }
        }
        // 破损的传送门框架。
        for (int y = 1; y <= 4; y++) {
            b.block(4, y, 5, y == 3 ? crying : obsidian);
            b.block(7, y, 5, obsidian);
        }
        b.block(5, 1, 5, obsidian);
        b.block(6, 1, 5, obsidian);
        b.block(5, 5, 5, obsidian);
        b.block(6, 5, 5, crying);
        b.block(4, 6, 5, gold);
        b.block(7, 6, 5, obsidian);
        for (int y = 2; y <= 4; y++) {
            b.block(5, y, 5, portal);
            b.block(6, y, 5, portal);
        }
        b.block(2, 1, 2, chest);
        b.container(2, 1, 2, loot("ruined_portal"));
        b.block(3, 1, 2, gold);
        b.block(8, 1, 8, magma);
        b.block(8, 2, 8, netherrack);
        b.block(1, 1, 8, obsidian);
        b.entity(8, 1, 2, p.entity("zombie", "armor_stand"));
        return b.build();
    }

    private static ResourceLocation loot(String path) {
        return ResourceLocation.of(NS, "chests/" + path);
    }
}
