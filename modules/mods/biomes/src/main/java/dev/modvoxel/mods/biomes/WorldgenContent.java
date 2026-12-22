package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.portal.PortalLink;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;
import dev.modvoxel.engine.worldgen.DimensionTerrainGenerator;
import dev.modvoxel.engine.worldgen.NaturalFeatureGenerator;
import dev.modvoxel.engine.worldgen.StructureGenerator;
import dev.modvoxel.engine.worldgen.StructurePlacement;
import dev.modvoxel.engine.worldgen.StructureTemplate;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 主世界、下界、末地的维度、传送门链接、自然特征和结构内容注册。
 *
 * <p>所有内容均通过 {@link ModContext} 注册，方块/物品/实体路径通过 {@link ContentIds} 解析，
 * 因而引擎保持内容无关。维度使用 {@code modvoxel.base:starter} 之外的两个独立
 * {@code modvoxel.base:nether} 与 {@code modvoxel.base:the_end} 维度 id。</p>
 */
final class WorldgenContent {

    static final ResourceLocation STARTER = ResourceLocation.of("modvoxel.base", "starter");
    static final ResourceLocation NETHER = ResourceLocation.of("modvoxel.base", "nether");
    static final ResourceLocation THE_END = ResourceLocation.of("modvoxel.base", "the_end");

    private static final String NS = "modvoxel.biomes";

    // ------------------------------------------------------------------ 初始化

    private WorldgenContent() {
    }

    static void register(ModContext context) {
        registerDimensions(context);
        registerDimensionSources(context);
        registerPortalLinks(context);
        registerTerrainFeatures(context);
        registerLootTables(context);
        registerStructures(context);
        NetherEndStructures.register(context);
    }

    private static void registerDimensionSources(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<BiomeSource> sources = registries.registry(BiomeSource.REGISTRY_TYPE);
        if (!sources.contains(NETHER)) {
            registries.register(BiomeSource.REGISTRY_TYPE, NETHER, new NetherBiomeSource());
        }
        if (!sources.contains(THE_END)) {
            registries.register(BiomeSource.REGISTRY_TYPE, THE_END, new EndBiomeSource());
        }
        Registry<DimensionTerrainGenerator> generators =
                registries.registry(DimensionTerrainGenerator.REGISTRY_TYPE);
        if (!generators.contains(NETHER)) {
            registries.register(DimensionTerrainGenerator.REGISTRY_TYPE, NETHER, new NetherTerrainGenerator());
        }
        if (!generators.contains(THE_END)) {
            registries.register(DimensionTerrainGenerator.REGISTRY_TYPE, THE_END, new EndTerrainGenerator());
        }
    }

    // ------------------------------------------------------------------ 维度与群系

    private static void registerDimensions(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        ResourceLocation air = requireBlock(blocks, "air");
        ResourceLocation water = requireBlock(blocks, "water");
        ResourceLocation lava = requireBlock(blocks, "lava");
        ResourceLocation stone = requireBlock(blocks, "stone");
        ResourceLocation netherrack = requireBlock(blocks, "netherrack");
        ResourceLocation endStone = requireBlock(blocks, "end_stone");

        ResourceLocation netherBiome = registerBiome(registries, "nether_wastes",
                netherrack, stone, 3, 2.0, 0.15, 0x8A7A6A, 0x4A1818);
        ResourceLocation endBiome = registerBiome(registries, "the_end",
                endStone, endStone, 3, 0.5, 0.15, 0x8A7A6A, 0x100A18);

        if (!registries.registry(Registries.DIMENSION).contains(NETHER)) {
            registries.register(Registries.DIMENSION, NETHER, new Dimension(DimensionSettings.builder()
                    .emptyBlock(air)
                    .baseBlock(netherrack)
                    .fluidBlock(lava)
                    .defaultBiome(netherBiome)
                    .minY(0)
                    .height(256)
                    .seaLevel(32)
                    .build()));
        }
        if (!registries.registry(Registries.DIMENSION).contains(THE_END)) {
            registries.register(Registries.DIMENSION, THE_END, new Dimension(DimensionSettings.builder()
                    .emptyBlock(air)
                    .baseBlock(endStone)
                    .defaultBiome(endBiome)
                    .minY(0)
                    .height(256)
                    .seaLevel(0)
                    .build()));
        }
        // 让默认单维度环境仍引用正确的水方块，显式保留启动维度未设置时由基模组负责。
        if (water == null) {
            throw new IllegalStateException("Water block is required for overworld dimensions");
        }
    }

    private static ResourceLocation registerBiome(
            RegistryAccess registries,
            String path,
            ResourceLocation surface,
            ResourceLocation subsurface,
            int depth,
            double temperature,
            double humidity,
            int grassColor,
            int fogColor) {
        ResourceLocation location = ResourceLocation.of(NS, path);
        Registry<Biome> biomes = registries.registry(Registries.BIOME);
        if (!biomes.contains(location)) {
            biomesRegister(registries, location, BiomeSettings.builder()
                    .surfaceBlock(surface)
                    .subsurfaceBlock(subsurface)
                    .surfaceDepth(depth)
                    .temperature(temperature)
                    .humidity(humidity)
                    .grassColor(grassColor)
                    .fogColor(fogColor)
                    .build());
        }
        return location;
    }

    private static void biomesRegister(RegistryAccess registries, ResourceLocation location, BiomeSettings settings) {
        registries.register(Registries.BIOME, location, new Biome(settings));
    }

    // ------------------------------------------------------------------ 传送门

    private static void registerPortalLinks(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        ResourceLocation netherPortal = requireBlock(blocks, "nether_portal");
        ResourceLocation obsidian = requireBlock(blocks, "obsidian");
        ResourceLocation endPortal = requireBlock(blocks, "end_portal");
        ResourceLocation endFrame = requireBlock(blocks, "end_portal_frame");
        Registry<PortalLink> links = registries.registry(PortalLink.REGISTRY_TYPE);
        registerLink(registries, links, "starter_to_nether", new PortalLink(
                STARTER, NETHER, netherPortal, obsidian, 0.125, 300, 32, true));
        registerLink(registries, links, "nether_to_starter", new PortalLink(
                NETHER, STARTER, netherPortal, obsidian, 8.0, 300, 32, true));
        registerLink(registries, links, "starter_to_end", new PortalLink(
                STARTER, THE_END, endPortal, endFrame, 1.0, 200, 16, true));
        registerLink(registries, links, "end_to_starter", new PortalLink(
                THE_END, STARTER, endPortal, endFrame, 1.0, 200, 16, true));
    }

    private static void registerLink(
            RegistryAccess registries, Registry<PortalLink> links, String path, PortalLink link) {
        ResourceLocation id = ResourceLocation.of(NS, path);
        if (!links.contains(id)) {
            registries.register(PortalLink.REGISTRY_TYPE, id, link);
        }
    }

    // ------------------------------------------------------------------ 自然特征

    private static void registerTerrainFeatures(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        ResourceLocation ice = ContentIds.locateBlock(registries, "ice");
        ResourceLocation packedIce = ContentIds.locateBlock(registries, "packed_ice");
        List<ResourceLocation> plants = List.of(
                ResourceLocation.of("modvoxel.flora", "short_grass"),
                ResourceLocation.of("modvoxel.flora", "dandelion"),
                ResourceLocation.of("modvoxel.flora", "poppy"),
                ResourceLocation.of("modvoxel.flora", "fern"));
        NaturalFeatureGenerator.Config config = new NaturalFeatureGenerator.Config(
                List.of(STARTER),
                true,
                true,
                true,
                true,
                List.of(
                        ResourceLocation.of(NS, "plains"),
                        ResourceLocation.of(NS, "meadow"),
                        ResourceLocation.of(NS, "sunflower_plains"),
                        ResourceLocation.of(NS, "savanna"),
                        ResourceLocation.of(NS, "cherry_grove")),
                plants,
                List.of(
                        ResourceLocation.of(NS, "snowy_plains"),
                        ResourceLocation.of(NS, "ice_spikes")),
                ice,
                packedIce);
        context.events().subscribe(ChunkGeneratedEvent.class, EventPriority.HIGH,
                event -> NaturalFeatureGenerator.generate(event.world(), event.chunk(), config));
    }

    // ------------------------------------------------------------------ 战利品

    private static void registerLootTables(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<LootTable> lootTables = registries.registry(Registries.LOOT_TABLE);
        registerLoot(registries, lootTables, "chests/village_house", 2, 3,
                List.of("iron_ingot", "coal", "stick", "paper", "book", "leather", "string", "feather"));
        registerLoot(registries, lootTables, "chests/temple", 2, 4,
                List.of("gold_ingot", "diamond", "emerald", "iron_ingot", "book", "paper", "feather"));
        registerLoot(registries, lootTables, "chests/ruin", 1, 3,
                List.of("coal", "iron_ingot", "leather", "string", "stick", "flint"));
        registerLoot(registries, lootTables, "chests/camp", 2, 3,
                List.of("stick", "leather", "paper", "string", "feather", "flint", "iron_ingot"));
        registerLoot(registries, lootTables, "chests/trial_entrance", 2, 4,
                List.of("diamond", "emerald", "gold_ingot", "iron_ingot", "book", "leather"));
    }

    private static void registerLoot(
            RegistryAccess registries,
            Registry<LootTable> lootTables,
            String path,
            int minRolls,
            int maxRolls,
            List<String> itemPaths) {
        ResourceLocation id = ResourceLocation.of(NS, path);
        if (lootTables.contains(id)) {
            return;
        }
        List<LootTable.LootEntry> entries = new ArrayList<>();
        for (String itemPath : itemPaths) {
            ResourceLocation item = lootItem(registries, itemPath);
            if (item != null) {
                entries.add(new LootTable.LootEntry(item, 1, 3, 1));
            }
        }
        if (entries.isEmpty()) {
            ResourceLocation fallback = ContentIds.locateItem(registries, "stick");
            if (fallback == null) {
                throw new IllegalStateException("No item available for structure loot table " + id);
            }
            entries.add(new LootTable.LootEntry(fallback, 1, 2, 1));
        }
        LootTable table = new LootTable(List.of(new LootTable.LootPool(minRolls, maxRolls, entries)));
        registries.register(Registries.LOOT_TABLE, id, table);
    }

    private static ResourceLocation lootItem(RegistryAccess registries, String path) {
        ResourceLocation located = ContentIds.locateItem(registries, path);
        if (located != null) {
            return located;
        }
        return switch (path) {
            case "iron_ingot", "gold_ingot", "diamond", "emerald", "coal" ->
                    ResourceLocation.of("modvoxel.minerals", path);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ 结构

    private static void registerStructures(ModContext context) {
        RegistryAccess registries = context.registries();
        Registry<StructureTemplate> templates = registries.registry(StructureTemplate.REGISTRY_TYPE);
        Registry<StructurePlacement> placements = registries.registry(StructurePlacement.REGISTRY_TYPE);
        if (!templates.isEmpty() || !placements.isEmpty()) {
            return;
        }
        BlockIds ids = BlockIds.resolve(registries);
        List<TemplateEntry> entries = List.of(
                new TemplateEntry("village_house", buildVillageHouse(ids), 16, 2, 0x11A5F00DL,
                        List.of(
                                ResourceLocation.of(NS, "plains"),
                                ResourceLocation.of(NS, "meadow"),
                                ResourceLocation.of(NS, "sunflower_plains"),
                                ResourceLocation.of(NS, "savanna"),
                                ResourceLocation.of(NS, "forest"))),
                new TemplateEntry("temple", buildTemple(ids), 16, 2, 0x22B6E11EL,
                        List.of(
                                ResourceLocation.of(NS, "desert"),
                                ResourceLocation.of(NS, "badlands"),
                                ResourceLocation.of(NS, "eroded_badlands"))),
                new TemplateEntry("ruin", buildRuin(ids), 16, 2, 0x33C7D22FL, List.of()),
                new TemplateEntry("camp", buildCamp(ids), 16, 2, 0x44D8E340L,
                        List.of(
                                ResourceLocation.of(NS, "plains"),
                                ResourceLocation.of(NS, "taiga"),
                                ResourceLocation.of(NS, "meadow"),
                                ResourceLocation.of(NS, "forest"))),
                new TemplateEntry("trial_entrance", buildTrialEntrance(ids), 16, 2, 0x55E9F451L, List.of()));
        for (TemplateEntry entry : entries) {
            ResourceLocation templateId = ResourceLocation.of(NS, entry.name());
            templatesRegister(registries, templateId, entry.template());
            ResourceLocation placementId = ResourceLocation.of(NS, entry.name() + "_placement");
            if (!placements.contains(placementId)) {
                registries.register(StructurePlacement.REGISTRY_TYPE, placementId,
                        new StructurePlacement(templateId, entry.spacing(), entry.separation(), entry.salt(),
                                entry.biomes(), List.of(STARTER)));
            }
        }
        context.events().subscribe(ChunkGeneratedEvent.class, EventPriority.LOWEST,
                event -> StructureGenerator.generate(event.world(), event.chunk()));
    }

    private static void templatesRegister(
            RegistryAccess registries, ResourceLocation id, StructureTemplate template) {
        if (!registries.registry(StructureTemplate.REGISTRY_TYPE).contains(id)) {
            registries.register(StructureTemplate.REGISTRY_TYPE, id, template);
        }
    }

    private record TemplateEntry(
            String name, StructureTemplate template, int spacing, int separation, long salt,
            List<ResourceLocation> biomes) {
    }

    private record BlockIds(
            ResourceLocation air,
            ResourceLocation oakPlanks,
            ResourceLocation oakLog,
            ResourceLocation cobblestone,
            ResourceLocation mossyCobblestone,
            ResourceLocation stoneBricks,
            ResourceLocation mossyStoneBricks,
            ResourceLocation crackedStoneBricks,
            ResourceLocation chiseledStoneBricks,
            ResourceLocation glassPane,
            ResourceLocation sandstone,
            ResourceLocation smoothSandstone,
            ResourceLocation chiseledSandstone,
            ResourceLocation cutSandstone,
            ResourceLocation tuffBricks,
            ResourceLocation polishedTuff,
            ResourceLocation chiseledTuffBricks,
            ResourceLocation chest,
            ResourceLocation torch,
            ResourceLocation glowstone,
            ResourceLocation campfire,
            ResourceLocation trialSpawner,
            ResourceLocation vault,
            ResourceLocation villagerEntity,
            ResourceLocation armorStandEntity) {

        static BlockIds resolve(RegistryAccess registries) {
            return new BlockIds(
                    requireBlock(registries.registry(Registries.BLOCK), "air"),
                    requireBlock(registries.registry(Registries.BLOCK), "oak_planks"),
                    requireBlock(registries.registry(Registries.BLOCK), "oak_log"),
                    requireBlock(registries.registry(Registries.BLOCK), "cobblestone"),
                    optionalBlock(registries, "mossy_cobblestone", "cobblestone"),
                    requireBlock(registries.registry(Registries.BLOCK), "stone_bricks"),
                    optionalBlock(registries, "mossy_stone_bricks", "stone_bricks"),
                    optionalBlock(registries, "cracked_stone_bricks", "stone_bricks"),
                    optionalBlock(registries, "chiseled_stone_bricks", "stone_bricks"),
                    optionalBlock(registries, "glass_pane", "oak_planks"),
                    requireBlock(registries.registry(Registries.BLOCK), "sandstone"),
                    optionalBlock(registries, "smooth_sandstone", "sandstone"),
                    optionalBlock(registries, "chiseled_sandstone", "sandstone"),
                    optionalBlock(registries, "cut_sandstone", "sandstone"),
                    optionalBlock(registries, "tuff_bricks", "stone_bricks"),
                    optionalBlock(registries, "polished_tuff", "stone_bricks"),
                    optionalBlock(registries, "chiseled_tuff_bricks", "stone_bricks"),
                    workstationBlock(registries, "chest"),
                    optionalBlock(registries, "torch", "glowstone"),
                    optionalBlock(registries, "glowstone", "stone"),
                    optionalBlock(registries, "campfire", "torch"),
                    optionalBlock(registries, "trial_spawner", "glowstone"),
                    optionalBlock(registries, "vault", "chest"),
                    entity(registries, "villager"),
                    entity(registries, "armor_stand"));
        }
    }

    /**
     * 工作台方块在完整运行时由工作台模组注册；当模组初始化顺序不同但仍会注册时，
     * 使用其稳定命名空间 id，使结构模板注册不因初始化先后顺序失败。
     */
    private static ResourceLocation workstationBlock(RegistryAccess registries, String path) {
        ResourceLocation located = ContentIds.locateBlock(registries, path);
        return located != null ? located : ResourceLocation.of("modvoxel.workstations", path);
    }

    private static ResourceLocation requireBlock(Registry<Block> blocks, String path) {
        ResourceLocation location = ContentIds.locateIn(blocks, path);
        if (location == null) {
            throw new IllegalStateException("Required block '" + path + "' is not registered for worldgen content");
        }
        return location;
    }

    private static ResourceLocation optionalBlock(RegistryAccess registries, String path, String fallback) {
        ResourceLocation located = ContentIds.locateBlock(registries, path);
        if (located != null) {
            return located;
        }
        return requireBlock(registries.registry(Registries.BLOCK), fallback);
    }

    private static ResourceLocation entity(RegistryAccess registries, String... paths) {
        Registry<dev.modvoxel.api.content.EntityType> entities = registries.registry(Registries.ENTITY_TYPE);
        for (String path : paths) {
            ResourceLocation location = ContentIds.locateIn(entities, path);
            if (location != null) {
                return location;
            }
        }
        ResourceLocation fallback = ContentIds.locateIn(entities, "armor_stand");
        if (fallback != null) {
            return fallback;
        }
        throw new IllegalStateException("No entity type available for structure marker");
    }

    private static ResourceLocation loot(String path) {
        return ResourceLocation.of(NS, "chests/" + path);
    }

    // ------------------------------------------------------------------ 结构模板构造

    private static StructureTemplate buildVillageHouse(BlockIds ids) {
        StructureTemplate.Builder builder = StructureTemplate.builder(7, 6, 7);
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                builder.block(x, 0, z, ids.oakPlanks());
                for (int y = 1; y <= 3; y++) {
                    builder.air(x, y, z);
                }
            }
        }
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
                if (!edge) {
                    continue;
                }
                boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
                builder.block(x, 1, z, corner ? ids.oakLog() : ids.cobblestone());
                builder.block(x, 2, z, corner ? ids.oakLog() : ids.oakPlanks());
                builder.block(x, 3, z, corner ? ids.oakLog() : ids.oakPlanks());
            }
        }
        for (int x = 1; x < 6; x++) {
            builder.block(x, 4, 1, ids.oakPlanks());
            builder.block(x, 4, 5, ids.oakPlanks());
        }
        for (int z = 1; z < 6; z++) {
            builder.block(1, 4, z, ids.oakPlanks());
            builder.block(5, 4, z, ids.oakPlanks());
        }
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                builder.block(x, 4, z, ids.oakPlanks());
                builder.block(x, 5, z, ids.oakPlanks());
            }
        }
        builder.air(3, 1, 0).air(3, 2, 0);
        builder.block(1, 2, 0, ids.glassPane());
        builder.block(5, 2, 0, ids.glassPane());
        builder.block(0, 2, 3, ids.glassPane());
        builder.block(6, 2, 3, ids.glassPane());
        builder.block(1, 1, 1, ids.chest());
        builder.container(1, 1, 1, loot("village_house"));
        builder.block(4, 1, 1, ids.oakLog());
        builder.block(5, 1, 1, ids.oakPlanks());
        builder.block(5, 2, 1, ids.torch());
        builder.entity(3, 1, 2, ids.villagerEntity());
        return builder.build();
    }

    private static StructureTemplate buildTemple(BlockIds ids) {
        StructureTemplate.Builder builder = StructureTemplate.builder(11, 8, 11);
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                builder.block(x, 0, z, ((x + z) & 1) == 0 ? ids.chiseledSandstone() : ids.cutSandstone());
                for (int y = 1; y <= 4; y++) {
                    builder.air(x, y, z);
                }
            }
        }
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                boolean edge = x == 0 || x == 10 || z == 0 || z == 10;
                if (!edge) {
                    continue;
                }
                for (int y = 1; y <= 4; y++) {
                    boolean corner = (x == 0 || x == 10) && (z == 0 || z == 10);
                    builder.block(x, y, z, corner ? ids.chiseledSandstone()
                            : (y == 4 ? ids.sandstone() : ids.smoothSandstone()));
                }
            }
        }
        builder.air(5, 1, 0).air(5, 2, 0);
        builder.block(2, 2, 0, ids.air());
        builder.block(8, 2, 0, ids.air());
        builder.block(5, 1, 5, ids.chest());
        builder.container(5, 1, 5, loot("temple"));
        builder.block(1, 1, 9, ids.chiseledSandstone());
        builder.block(9, 1, 9, ids.chiseledSandstone());
        builder.block(9, 1, 1, ids.chiseledSandstone());
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                builder.block(x, 5, z, ids.sandstone());
            }
        }
        for (int x = 1; x < 10; x++) {
            for (int z = 1; z < 10; z++) {
                builder.block(x, 6, z, ids.smoothSandstone());
            }
        }
        for (int x = 2; x < 9; x++) {
            for (int z = 2; z < 9; z++) {
                builder.block(x, 7, z, ids.chiseledSandstone());
            }
        }
        return builder.build();
    }

    private static StructureTemplate buildRuin(BlockIds ids) {
        StructureTemplate.Builder builder = StructureTemplate.builder(9, 5, 9);
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                int pattern = Math.floorMod(x * 7 + z * 11, 4);
                ResourceLocation floor = pattern == 0 ? ids.mossyCobblestone()
                        : pattern == 1 ? ids.cobblestone() : ids.stoneBricks();
                builder.block(x, 0, z, floor);
                for (int y = 1; y <= 3; y++) {
                    builder.air(x, y, z);
                }
            }
        }
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                boolean edge = x == 0 || x == 8 || z == 0 || z == 8;
                if (!edge) {
                    continue;
                }
                int hash = Math.floorMod(x * 31 + z * 17, 7);
                int height = hash == 0 ? 0 : hash <= 2 ? 1 : hash <= 4 ? 2 : 3;
                for (int y = 1; y <= height; y++) {
                    ResourceLocation wall = (x + z + y) % 3 == 0 ? ids.mossyStoneBricks()
                            : (x + z + y) % 3 == 1 ? ids.crackedStoneBricks() : ids.stoneBricks();
                    builder.block(x, y, z, wall);
                }
            }
        }
        builder.air(4, 1, 0).air(4, 2, 0);
        builder.block(4, 1, 4, ids.chest());
        builder.container(4, 1, 4, loot("ruin"));
        builder.block(1, 1, 7, ids.mossyCobblestone());
        builder.block(7, 1, 1, ids.crackedStoneBricks());
        return builder.build();
    }

    private static StructureTemplate buildCamp(BlockIds ids) {
        StructureTemplate.Builder builder = StructureTemplate.builder(9, 4, 9);
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                boolean border = x == 1 || x == 7 || z == 1 || z == 7;
                builder.block(x, 0, z, border ? ids.cobblestone() : ids.oakPlanks());
                for (int y = 1; y <= 3; y++) {
                    builder.air(x, y, z);
                }
            }
        }
        builder.block(1, 1, 1, ids.oakLog());
        builder.block(1, 2, 1, ids.oakLog());
        builder.block(7, 1, 1, ids.oakLog());
        builder.block(7, 2, 1, ids.oakLog());
        builder.block(1, 1, 7, ids.oakLog());
        builder.block(1, 2, 7, ids.oakLog());
        builder.block(7, 1, 7, ids.oakLog());
        builder.block(7, 2, 7, ids.oakLog());
        builder.block(4, 1, 4, ids.campfire());
        builder.block(2, 1, 2, ids.chest());
        builder.container(2, 1, 2, loot("camp"));
        builder.block(6, 1, 6, ids.torch());
        builder.block(3, 1, 4, ids.oakLog());
        builder.block(5, 1, 4, ids.oakLog());
        builder.entity(6, 1, 4, ids.villagerEntity());
        return builder.build();
    }

    private static StructureTemplate buildTrialEntrance(BlockIds ids) {
        StructureTemplate.Builder builder = StructureTemplate.builder(11, 6, 11);
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                builder.block(x, 0, z, ((x + z) & 1) == 0 ? ids.tuffBricks() : ids.polishedTuff());
                for (int y = 1; y <= 3; y++) {
                    builder.air(x, y, z);
                }
            }
        }
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                boolean edge = x == 0 || x == 10 || z == 0 || z == 10;
                if (!edge) {
                    continue;
                }
                boolean corner = (x == 0 || x == 10) && (z == 0 || z == 10);
                for (int y = 1; y <= 3; y++) {
                    builder.block(x, y, z, corner ? ids.chiseledTuffBricks() : ids.tuffBricks());
                }
            }
        }
        builder.air(5, 1, 0).air(5, 2, 0);
        builder.block(3, 2, 0, ids.air());
        builder.block(7, 2, 0, ids.air());
        builder.block(5, 1, 5, ids.trialSpawner());
        builder.block(5, 1, 8, ids.vault());
        builder.block(2, 1, 2, ids.chest());
        builder.container(2, 1, 2, loot("trial_entrance"));
        builder.block(2, 2, 8, ids.glowstone());
        builder.block(8, 2, 2, ids.glowstone());
        for (int x = 1; x < 10; x++) {
            for (int z = 1; z < 10; z++) {
                builder.block(x, 4, z, ids.tuffBricks());
            }
        }
        for (int x = 2; x < 9; x++) {
            for (int z = 2; z < 9; z++) {
                builder.block(x, 5, z, ids.polishedTuff());
            }
        }
        builder.entity(8, 1, 5, ids.armorStandEntity());
        return builder.build();
    }
}
