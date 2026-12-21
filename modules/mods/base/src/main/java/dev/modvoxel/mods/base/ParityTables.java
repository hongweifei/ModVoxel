package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.ParticleSettings;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 从 {@code modvoxel.base:data/parity/*.tsv} 严格加载并缓存基础模组的奇偶校验数据表。
 *
 * <p>所有表在模组初始化时一次性读取到不可变记录中；缺失资源、重复路径、非法路径、错误列数或非法
 * 数值都会立即抛出 {@link ResourceException}；默认值和路径均由资源提供，缺失时快速失败。行顺序
 * 与资源文件顺序一致。</p>
 */
final class ParityTables {

    record BiomeRow(
            String path,
            String surface,
            String subsurface,
            int depth,
            double temperature,
            double humidity,
            int grassColor,
            int fogColor,
            String treeLog,
            String treeLeaves,
            double treeDensity) {

        boolean hasTrees() {
            return treeLog != null;
        }
    }

    record EntityRow(String path, EntitySettings settings) {
    }

    record EffectRow(String path, MobEffectSettings settings) {
    }

    record EnchantmentRow(String path, EnchantmentSettings settings) {
    }

    record BlockEntityRow(String path, boolean ticking, int inventorySlots, String factory) {
    }

    record MenuRow(String path, int slots, boolean includesPlayerInventory) {
    }

    record ParticleRow(String path, ParticleSettings settings) {
    }

    record SoundRow(String path, float range) {
    }

    record CookingRow(String path, String ingredient, String result, int ticks, CookingMethod method) {
    }

    private final List<String> blocks;
    private final List<String> items;
    private final List<BiomeRow> biomes;
    private final List<EntityRow> entities;
    private final List<EffectRow> effects;
    private final List<EnchantmentRow> enchantments;
    private final List<BlockEntityRow> blockEntities;
    private final List<MenuRow> menus;
    private final List<ParticleRow> particles;
    private final List<SoundRow> sounds;
    private final List<CookingRow> cooking;

    private ParityTables(
            List<String> blocks,
            List<String> items,
            List<BiomeRow> biomes,
            List<EntityRow> entities,
            List<EffectRow> effects,
            List<EnchantmentRow> enchantments,
            List<BlockEntityRow> blockEntities,
            List<MenuRow> menus,
            List<ParticleRow> particles,
            List<SoundRow> sounds,
            List<CookingRow> cooking) {
        this.blocks = List.copyOf(blocks);
        this.items = List.copyOf(items);
        this.biomes = List.copyOf(biomes);
        this.entities = List.copyOf(entities);
        this.effects = List.copyOf(effects);
        this.enchantments = List.copyOf(enchantments);
        this.blockEntities = List.copyOf(blockEntities);
        this.menus = List.copyOf(menus);
        this.particles = List.copyOf(particles);
        this.sounds = List.copyOf(sounds);
        this.cooking = List.copyOf(cooking);
    }

    static ParityTables load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return new ParityTables(
                loadPathList(resources, "blocks.tsv"),
                loadPathList(resources, "items.tsv"),
                loadBiomes(resources),
                loadEntities(resources),
                loadEffects(resources),
                loadEnchantments(resources),
                loadBlockEntities(resources),
                loadMenus(resources),
                loadParticles(resources),
                loadSounds(resources),
                loadCooking(resources));
    }

    List<String> blocks() {
        return blocks;
    }

    List<String> items() {
        return items;
    }

    List<BiomeRow> biomes() {
        return biomes;
    }

    List<EntityRow> entities() {
        return entities;
    }

    List<EffectRow> effects() {
        return effects;
    }

    List<EnchantmentRow> enchantments() {
        return enchantments;
    }

    List<BlockEntityRow> blockEntities() {
        return blockEntities;
    }

    List<MenuRow> menus() {
        return menus;
    }

    List<ParticleRow> particles() {
        return particles;
    }

    List<SoundRow> sounds() {
        return sounds;
    }

    List<CookingRow> cooking() {
        return cooking;
    }

    private static List<String> loadPathList(ResourceManager resources, String file) {
        ResourceLocation location = resource(file);
        List<ResourceTsv.Row> rows = ResourceTsv.load(resources, location, 2);
        List<String> paths = new ArrayList<>(rows.size());
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < rows.size(); index++) {
            ResourceTsv.Row row = rows.get(index);
            int declaredIndex = parseInt(location, row, row.key(), "ordinal");
            if (declaredIndex != index) {
                throw invalid(location, row, "expected ordinal " + index + ", got " + declaredIndex);
            }
            String path = validatePath(location, row, row.column(1));
            if (!seen.add(path)) {
                throw invalid(location, row, "duplicate path '" + path + "'");
            }
            paths.add(path);
        }
        return paths;
    }

    private static List<BiomeRow> loadBiomes(ResourceManager resources) {
        ResourceLocation location = resource("biomes.tsv");
        List<BiomeRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 11)) {
            String path = uniquePath(location, row, seen);
            String surface = validatePath(location, row, row.column(1));
            String subsurface = validatePath(location, row, row.column(2));
            int depth = parseInt(location, row, row.column(3), "surface_depth");
            double temperature = parseDouble(location, row, row.column(4), "temperature");
            double humidity = parseDouble(location, row, row.column(5), "humidity");
            int grassColor = parseHex(location, row, row.column(6), "grass_color");
            int fogColor = parseHex(location, row, row.column(7), "fog_color");
            String treeLog = row.column(8);
            String treeLeaves = row.column(9);
            double treeDensity = parseDouble(location, row, row.column(10), "tree_density");
            boolean noTrees = "-".equals(treeLog);
            if (noTrees != "-".equals(treeLeaves)) {
                throw invalid(location, row, "tree_log and tree_leaves must both be '-' or both be paths");
            }
            if (!noTrees) {
                validatePath(location, row, treeLog);
                validatePath(location, row, treeLeaves);
            }
            requireRange(location, row, "surface_depth", depth, 1, 16);
            requireRange(location, row, "temperature", temperature, -2.0, 2.0);
            requireRange(location, row, "humidity", humidity, 0.0, 1.0);
            requireRange(location, row, "tree_density", treeDensity, 0.0, 1.0);
            rows.add(new BiomeRow(path, surface, subsurface, depth, temperature, humidity,
                    grassColor, fogColor, noTrees ? null : treeLog, noTrees ? null : treeLeaves, treeDensity));
        }
        return rows;
    }

    private static List<EntityRow> loadEntities(ResourceManager resources) {
        ResourceLocation location = resource("entities.tsv");
        List<EntityRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 9)) {
            String path = uniquePath(location, row, seen);
            EntityCategory category = parseEnum(location, row, row.column(1), EntityCategory.class);
            double maxHealth = parseDouble(location, row, row.column(2), "max_health");
            double width = parseDouble(location, row, row.column(3), "width");
            double height = parseDouble(location, row, row.column(4), "height");
            double movementSpeed = parseDouble(location, row, row.column(5), "movement_speed");
            double attackDamage = parseDouble(location, row, row.column(6), "attack_damage");
            double rangedDamage = parseDouble(location, row, row.column(7), "ranged_damage");
            int rangedIntervalTicks = parseInt(location, row, row.column(8), "ranged_interval_ticks");
            EntitySettings settings;
            try {
                settings = new EntitySettings(maxHealth, width, height, movementSpeed, category,
                        attackDamage, rangedDamage, rangedIntervalTicks);
            } catch (IllegalArgumentException failure) {
                throw invalid(location, row, failure.getMessage());
            }
            rows.add(new EntityRow(path, settings));
        }
        return rows;
    }

    private static List<EffectRow> loadEffects(ResourceManager resources) {
        ResourceLocation location = resource("effects.tsv");
        List<EffectRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = uniquePath(location, row, seen);
            int color = parseHex(location, row, row.column(1), "color");
            int maxAmplifier = parseInt(location, row, row.column(2), "max_amplifier");
            boolean beneficial = parseBoolean(location, row, row.column(3), "beneficial");
            MobEffectSettings settings;
            try {
                settings = new MobEffectSettings(color, maxAmplifier, beneficial);
            } catch (IllegalArgumentException failure) {
                throw invalid(location, row, failure.getMessage());
            }
            rows.add(new EffectRow(path, settings));
        }
        return rows;
    }

    private static List<EnchantmentRow> loadEnchantments(ResourceManager resources) {
        ResourceLocation location = resource("enchantments.tsv");
        List<EnchantmentRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 6)) {
            String path = uniquePath(location, row, seen);
            int maxLevel = parseInt(location, row, row.column(1), "max_level");
            EnchantmentRarity rarity = parseEnum(location, row, row.column(2), EnchantmentRarity.class);
            int minCost = parseInt(location, row, row.column(3), "min_cost");
            int maxCost = parseInt(location, row, row.column(4), "max_cost");
            boolean treasureOnly = parseBoolean(location, row, row.column(5), "treasure_only");
            EnchantmentSettings settings;
            try {
                settings = new EnchantmentSettings(maxLevel, rarity, minCost, maxCost, treasureOnly);
            } catch (IllegalArgumentException failure) {
                throw invalid(location, row, failure.getMessage());
            }
            rows.add(new EnchantmentRow(path, settings));
        }
        return rows;
    }

    private static List<BlockEntityRow> loadBlockEntities(ResourceManager resources) {
        ResourceLocation location = resource("block_entities.tsv");
        List<BlockEntityRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = uniquePath(location, row, seen);
            boolean ticking = parseBoolean(location, row, row.column(1), "ticking");
            int slots = parseInt(location, row, row.column(2), "inventory_slots");
            requireRange(location, row, "inventory_slots", slots, 0, 256);
            String factory = row.column(3);
            if (!factory.equals("chest") && !factory.equals("furnace")
                    && !factory.equals("sign") && !factory.equals("none")) {
                throw invalid(location, row, "unknown block entity factory '" + factory + "'");
            }
            rows.add(new BlockEntityRow(path, ticking, slots, factory));
        }
        return rows;
    }

    private static List<MenuRow> loadMenus(ResourceManager resources) {
        ResourceLocation location = resource("menus.tsv");
        List<MenuRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 3)) {
            String path = uniquePath(location, row, seen);
            int slots = parseInt(location, row, row.column(1), "slots");
            requireRange(location, row, "slots", slots, 1, 256);
            boolean includesPlayerInventory = parseBoolean(location, row, row.column(2),
                    "includes_player_inventory");
            rows.add(new MenuRow(path, slots, includesPlayerInventory));
        }
        return rows;
    }

    private static List<ParticleRow> loadParticles(ResourceManager resources) {
        ResourceLocation location = resource("particles.tsv");
        List<ParticleRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 5)) {
            String path = uniquePath(location, row, seen);
            int maxAge = parseInt(location, row, row.column(1), "max_age");
            double speed = parseDouble(location, row, row.column(2), "speed");
            double gravity = parseDouble(location, row, row.column(3), "gravity");
            boolean fullBright = parseBoolean(location, row, row.column(4), "full_bright");
            ParticleSettings settings;
            try {
                settings = new ParticleSettings(maxAge, speed, gravity, fullBright);
            } catch (IllegalArgumentException failure) {
                throw invalid(location, row, failure.getMessage());
            }
            rows.add(new ParticleRow(path, settings));
        }
        return rows;
    }

    private static List<CookingRow> loadCooking(ResourceManager resources) {
        ResourceLocation location = resource("cooking.tsv");
        List<CookingRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 5)) {
            String path = uniquePath(location, row, seen);
            String ingredient = validatePath(location, row, row.column(1));
            String result = validatePath(location, row, row.column(2));
            int ticks = parseInt(location, row, row.column(3), "ticks");
            requireRange(location, row, "ticks", ticks, 1, 72_000);
            CookingMethod method = parseEnum(location, row, row.column(4), CookingMethod.class);
            rows.add(new CookingRow(path, ingredient, result, ticks, method));
        }
        return rows;
    }

    private static List<SoundRow> loadSounds(ResourceManager resources) {
        ResourceLocation location = resource("sounds.tsv");
        List<SoundRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 2)) {
            String path = uniquePath(location, row, seen);
            float range = parseFloat(location, row, row.column(1), "range");
            requireRange(location, row, "range", range, 0.0, Float.MAX_VALUE);
            rows.add(new SoundRow(path, range));
        }
        return rows;
    }

    private static ResourceLocation resource(String file) {
        return ResourceLocation.of(BaseMod.NAMESPACE, "data/parity/" + file);
    }

    private static String uniquePath(ResourceLocation location, ResourceTsv.Row row, Set<String> seen) {
        String path = validatePath(location, row, row.key());
        if (!seen.add(path)) {
            throw invalid(location, row, "duplicate path '" + path + "'");
        }
        return path;
    }

    private static String validatePath(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of(BaseMod.NAMESPACE, value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static int parseInt(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static double parseDouble(
            ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static float parseFloat(
            ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static boolean parseBoolean(
            ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        if (value.equals("true")) {
            return true;
        }
        if (value.equals("false")) {
            return false;
        }
        throw invalid(location, row, "invalid boolean column '" + column + "': '" + value + "'");
    }

    private static int parseHex(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        if (!value.startsWith("0x") || value.length() != 8) {
            throw invalid(location, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
        }
        try {
            return Integer.parseInt(value.substring(2), 16);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
        }
    }

    private static <E extends Enum<E>> E parseEnum(
            ResourceLocation location, ResourceTsv.Row row, String value, Class<E> type) {
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "unknown " + type.getSimpleName() + " value '" + value + "'");
        }
    }

    private static void requireRange(
            ResourceLocation location, ResourceTsv.Row row, String column, double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw invalid(location, row, "column '" + column + "' must be finite and in ["
                    + min + ", " + max + "], got " + value);
        }
    }

    private static ResourceException invalid(ResourceLocation location, ResourceTsv.Row row, String detail) {
        return ResourceTsv.invalid(location, row.lineNumber(), detail);
    }
}
