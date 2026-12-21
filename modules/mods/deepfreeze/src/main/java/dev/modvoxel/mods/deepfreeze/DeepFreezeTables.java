package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Deep Freeze 模组的严格资源表。 */
final class DeepFreezeTables {

    record BiomeRow(String path, ResourceLocation surface, ResourceLocation subsurface, int depth,
                    double temperature, double humidity, int grassColor, int fogColor) {
    }

    record StonecuttingRow(String path, String ingredient, String result, int count) {
    }

    record RecipeRow(String path, String kind, String ingredient, String result, int count) {
    }

    record JukeboxSongRow(String path, int lengthTicks, int comparatorOutput) {
    }

    record SulfurArchetypeRow(String path, double movementFriction,
                              boolean replacesWaterWithFrostedIce, ResourceLocation absorbableItems) {
    }

    record EntityRow(String path, EntitySettings settings) {
    }

    record PotionRow(String path, ResourceLocation effect, int durationTicks, int amplifier) {
    }

    record ProgressRow(String path, String criterion, boolean requiresFreezing) {
    }

    private final List<BiomeRow> biomes;
    private final List<StonecuttingRow> stonecutting;
    private final List<RecipeRow> recipes;
    private final List<JukeboxSongRow> jukeboxSongs;
    private final List<SulfurArchetypeRow> sulfurArchetypes;
    private final List<EntityRow> entities;
    private final List<PotionRow> potions;
    private final List<ProgressRow> progress;

    private DeepFreezeTables(List<BiomeRow> biomes, List<StonecuttingRow> stonecutting,
                            List<RecipeRow> recipes, List<JukeboxSongRow> jukeboxSongs,
                            List<SulfurArchetypeRow> sulfurArchetypes, List<EntityRow> entities,
                            List<PotionRow> potions, List<ProgressRow> progress) {
        this.biomes = List.copyOf(biomes);
        this.stonecutting = List.copyOf(stonecutting);
        this.recipes = List.copyOf(recipes);
        this.jukeboxSongs = List.copyOf(jukeboxSongs);
        this.sulfurArchetypes = List.copyOf(sulfurArchetypes);
        this.entities = List.copyOf(entities);
        this.potions = List.copyOf(potions);
        this.progress = List.copyOf(progress);
    }

    static DeepFreezeTables load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return new DeepFreezeTables(
                loadBiomes(resources),
                loadStonecutting(resources),
                loadRecipes(resources),
                loadJukeboxSongs(resources),
                loadSulfurArchetypes(resources),
                loadEntities(resources),
                loadPotions(resources),
                loadProgress(resources));
    }

    List<BiomeRow> biomes() {
        return biomes;
    }

    List<StonecuttingRow> stonecutting() {
        return stonecutting;
    }

    List<RecipeRow> recipes() {
        return recipes;
    }

    List<JukeboxSongRow> jukeboxSongs() {
        return jukeboxSongs;
    }

    List<SulfurArchetypeRow> sulfurArchetypes() {
        return sulfurArchetypes;
    }

    List<EntityRow> entities() {
        return entities;
    }

    List<PotionRow> potions() {
        return potions;
    }

    List<ProgressRow> progress() {
        return progress;
    }

    private static List<BiomeRow> loadBiomes(ResourceManager resources) {
        ResourceLocation location = resource("biomes.tsv");
        List<BiomeRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 8)) {
            String path = validatePath(location, row, row.column(0));
            ResourceLocation surface = parseLocation(location, row, row.column(1));
            ResourceLocation subsurface = parseLocation(location, row, row.column(2));
            int depth = parseInt(location, row, row.column(3), "surface_depth");
            double temperature = parseDouble(location, row, row.column(4), "temperature");
            double humidity = parseDouble(location, row, row.column(5), "humidity");
            int grass = parseHex(location, row, row.column(6), "grass_color");
            int fog = parseHex(location, row, row.column(7), "fog_color");
            requireRange(location, row, "surface_depth", depth, 1, 16);
            requireRange(location, row, "temperature", temperature, -2.0, 2.0);
            requireRange(location, row, "humidity", humidity, 0.0, 1.0);
            rows.add(new BiomeRow(path, surface, subsurface, depth, temperature, humidity, grass, fog));
        }
        return rows;
    }

    private static List<StonecuttingRow> loadStonecutting(ResourceManager resources) {
        ResourceLocation location = resource("stonecutting.tsv");
        List<StonecuttingRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = validatePath(location, row, row.column(0));
            String ingredient = validatePath(location, row, row.column(1));
            String result = validatePath(location, row, row.column(2));
            int count = parseInt(location, row, row.column(3), "count");
            requireRange(location, row, "count", count, 1, 99);
            rows.add(new StonecuttingRow(path, ingredient, result, count));
        }
        return rows;
    }

    private static List<RecipeRow> loadRecipes(ResourceManager resources) {
        ResourceLocation location = resource("recipes.tsv");
        List<RecipeRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 5)) {
            String path = validatePath(location, row, row.column(0));
            String kind = row.column(1);
            if (!kind.equals("shapeless_2x2") && !kind.equals("slab") && !kind.equals("stairs")
                    && !kind.equals("wall") && !kind.equals("vertical_2")) {
                throw invalid(location, row, "unknown recipe template '" + kind + "'");
            }
            String ingredient = validatePath(location, row, row.column(2));
            String result = validatePath(location, row, row.column(3));
            int count = parseInt(location, row, row.column(4), "count");
            requireRange(location, row, "count", count, 1, 99);
            rows.add(new RecipeRow(path, kind, ingredient, result, count));
        }
        return rows;
    }

    private static List<JukeboxSongRow> loadJukeboxSongs(ResourceManager resources) {
        ResourceLocation location = resource("jukebox_songs.tsv");
        List<JukeboxSongRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 3)) {
            String path = validatePath(location, row, row.column(0));
            int length = parseInt(location, row, row.column(1), "length_ticks");
            int comparator = parseInt(location, row, row.column(2), "comparator_output");
            requireRange(location, row, "length_ticks", length, 1, 24_000);
            requireRange(location, row, "comparator_output", comparator, 0, 15);
            rows.add(new JukeboxSongRow(path, length, comparator));
        }
        return rows;
    }

    private static List<SulfurArchetypeRow> loadSulfurArchetypes(ResourceManager resources) {
        ResourceLocation location = resource("sulfur_archetypes.tsv");
        List<SulfurArchetypeRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = validatePath(location, row, row.column(0));
            double friction = parseDouble(location, row, row.column(1), "movement_friction");
            boolean replaces = parseBoolean(location, row, row.column(2), "replaces_water_with_frosted_ice");
            ResourceLocation tag = parseLocation(location, row, row.column(3));
            requireRange(location, row, "movement_friction", friction, 0.0, 1.0);
            rows.add(new SulfurArchetypeRow(path, friction, replaces, tag));
        }
        return rows;
    }

    private static List<EntityRow> loadEntities(ResourceManager resources) {
        ResourceLocation location = resource("entities.tsv");
        List<EntityRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 9)) {
            String path = validatePath(location, row, row.column(0));
            EntityCategory category = parseEnum(location, row, row.column(1), EntityCategory.class);
            double maxHealth = parseDouble(location, row, row.column(2), "max_health");
            double width = parseDouble(location, row, row.column(3), "width");
            double height = parseDouble(location, row, row.column(4), "height");
            double speed = parseDouble(location, row, row.column(5), "movement_speed");
            double attack = parseDouble(location, row, row.column(6), "attack_damage");
            double ranged = parseDouble(location, row, row.column(7), "ranged_damage");
            int interval = parseInt(location, row, row.column(8), "ranged_interval_ticks");
            EntitySettings settings;
            try {
                settings = new EntitySettings(maxHealth, width, height, speed, category,
                        attack, ranged, interval);
            } catch (IllegalArgumentException failure) {
                throw invalid(location, row, failure.getMessage());
            }
            rows.add(new EntityRow(path, settings));
        }
        return rows;
    }

    private static List<PotionRow> loadPotions(ResourceManager resources) {
        ResourceLocation location = resource("potions.tsv");
        List<PotionRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = validatePath(location, row, row.column(0));
            ResourceLocation effect = parseLocation(location, row, row.column(1));
            int duration = parseInt(location, row, row.column(2), "duration_ticks");
            int amplifier = parseInt(location, row, row.column(3), "amplifier");
            requireRange(location, row, "duration_ticks", duration, 1, 72_000);
            requireRange(location, row, "amplifier", amplifier, 0, 255);
            rows.add(new PotionRow(path, effect, duration, amplifier));
        }
        return rows;
    }

    private static List<ProgressRow> loadProgress(ResourceManager resources) {
        ResourceLocation location = resource("progress.tsv");
        List<ProgressRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 3)) {
            String path = validatePath(location, row, row.column(0));
            String criterion = row.column(1);
            boolean requiresFreezing = parseBoolean(location, row, row.column(2), "requires_freezing");
            rows.add(new ProgressRow(path, criterion, requiresFreezing));
        }
        return rows;
    }

    private static ResourceLocation resource(String file) {
        return ResourceLocation.of(ContentIds.DEEP_FREEZE, "data/" + file);
    }

    private static String validatePath(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of(ContentIds.DEEP_FREEZE, value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static ResourceLocation parseLocation(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            return ResourceLocation.parse(value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid resource location '" + value + "': " + failure.getMessage());
        }
    }

    private static int parseInt(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static double parseDouble(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static boolean parseBoolean(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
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

    private static void requireRange(ResourceLocation location, ResourceTsv.Row row, String column,
                                     double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw invalid(location, row, "column '" + column + "' must be finite and in ["
                    + min + ", " + max + "], got " + value);
        }
    }

    private static ResourceException invalid(ResourceLocation location, ResourceTsv.Row row, String detail) {
        return ResourceTsv.invalid(location, row.lineNumber(), detail);
    }
}
