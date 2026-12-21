package dev.modvoxel.client.audio.data;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.SoundArchetype;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 内置程序声音目录与预热集合资源模型。
 *
 * <p>资源 {@code modvoxel:audio/synth/catalog.json} 声明程序合成目录中的动作、类别 ID、
 * 代表性实体原型、额外方块条目以及短提示预热集合，去除代码内并行维护的字符串数组。</p>
 */
public final class CatalogData {

    public static final String RESOURCE_ID = "modvoxel:audio/synth/catalog.json";

    private static final String RES = RESOURCE_ID;
    private static volatile CatalogData instance;

    private final ProceduralCatalog procedural;
    private final PrewarmCatalog prewarm;

    private CatalogData(ProceduralCatalog procedural, PrewarmCatalog prewarm) {
        this.procedural = procedural;
        this.prewarm = prewarm;
    }

    public static CatalogData get() {
        CatalogData current = instance;
        if (current == null) {
            synchronized (CatalogData.class) {
                current = instance;
                if (current == null) {
                    instance = current = parse(AudioJson.read(RESOURCE_ID));
                }
            }
        }
        return current;
    }

    public static CatalogData parseText(String json) {
        return parse(AudioJson.parse(RESOURCE_ID, json));
    }

    public static CatalogData parse(AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, RES);
        AudioJson.allowOnly(root, "root", RES, "procedural", "prewarm");
        ProceduralCatalog procedural = parseProcedural(
                AudioJson.objectField(root, "procedural", "root", RES), "procedural");
        PrewarmCatalog prewarm = parsePrewarm(
                AudioJson.objectField(root, "prewarm", "root", RES), "prewarm");
        return new CatalogData(procedural, prewarm);
    }

    public ProceduralCatalog procedural() {
        return procedural;
    }

    public PrewarmCatalog prewarm() {
        return prewarm;
    }

    public enum SynthRoute {
        BLOCK, ENTITY, UI, PLAYER, ITEM, COMBAT, WEATHER, AMBIENT, MUSIC, MUSIC_DISC, EVENT, FIXED
    }

    public record FixedRoute(String prefix, String family, List<String> parts) {
    }

    public record EntityDefaults(String defaultSubject, String defaultFamily, String playerSubject) {
    }

    public record ProceduralCatalog(List<String> materialActions, List<String> interactiveActions,
                                    Map<String, SynthRoute> prefixRoutes, Map<String, FixedRoute> fixedRoutes,
                                    EntityDefaults entityDefaults, List<ResourceLocation> ui,
                                    List<ResourceLocation> player, List<ResourceLocation> item,
                                    List<ResourceLocation> combat, List<ResourceLocation> weather,
                                    List<ResourceLocation> ambient, List<ResourceLocation> music,
                                    List<ResourceLocation> events, List<String> archetypeFamilies,
                                    List<SoundArchetype> representativeArchetypes,
                                    List<ResourceLocation> blockExtras) {
    }

    public record PrewarmCatalog(List<ResourceLocation> cues, List<MaterialKind> materials,
                                 List<String> actions, List<String> pretouchActions) {
    }

    private static ProceduralCatalog parseProcedural(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "prefixRoutes", "fixedRoutes", "entityDefaults",
                "materialActions", "interactiveActions", "ui", "player", "item", "combat", "weather",
                "ambient", "music", "events", "archetypeFamilies", "representativeArchetypes",
                "blockExtras");
        Map<String, SynthRoute> prefixRoutes = new java.util.LinkedHashMap<>();
        AudioJson.Obj prefixObj = AudioJson.objectField(obj, "prefixRoutes", path, RES);
        for (Map.Entry<String, AudioJson.Value> entry : prefixObj.fields().entrySet()) {
            String routePath = path + ".prefixRoutes." + entry.getKey();
            if (entry.getKey().isBlank() || !(entry.getValue() instanceof AudioJson.Str text)) {
                throw fail(routePath + ": expected route name");
            }
            SynthRoute route;
            try {
                route = SynthRoute.valueOf(text.value());
            } catch (IllegalArgumentException invalid) {
                throw fail(routePath + ": unknown synth route '" + text.value() + "'");
            }
            if (prefixRoutes.put(entry.getKey(), route) != null) {
                throw fail(routePath + ": duplicate route");
            }
        }
        if (prefixRoutes.isEmpty()) {
            throw fail(path + ".prefixRoutes: must not be empty");
        }
        Map<String, FixedRoute> fixedRoutes = new java.util.LinkedHashMap<>();
        AudioJson.Obj fixedObj = AudioJson.objectField(obj, "fixedRoutes", path, RES);
        for (Map.Entry<String, AudioJson.Value> entry : fixedObj.fields().entrySet()) {
            String routePath = path + ".fixedRoutes." + entry.getKey();
            if (!(entry.getValue() instanceof AudioJson.Obj fixedObjEntry)) {
                throw fail(routePath + ": expected an object");
            }
            AudioJson.allowOnly(fixedObjEntry, routePath, RES, "family", "parts");
            List<String> fixedParts = AudioJson.stringList(fixedObjEntry, "parts", routePath, RES);
            if (fixedParts.isEmpty() || fixedParts.stream().anyMatch(String::isBlank)) {
                throw fail(routePath + ".parts: must contain non-blank entries");
            }
            fixedRoutes.put(entry.getKey(), new FixedRoute(entry.getKey(),
                    nonEmpty(AudioJson.stringField(fixedObjEntry, "family", routePath, RES),
                            RES, routePath + ".family"),
                    List.copyOf(fixedParts)));
        }
        for (Map.Entry<String, SynthRoute> entry : prefixRoutes.entrySet()) {
            if (entry.getValue() == SynthRoute.FIXED && !fixedRoutes.containsKey(entry.getKey())) {
                throw fail(path + ".prefixRoutes." + entry.getKey()
                        + ": FIXED route requires matching fixedRoutes entry");
            }
        }
        AudioJson.Obj entityObj = AudioJson.objectField(obj, "entityDefaults", path, RES);
        AudioJson.allowOnly(entityObj, path + ".entityDefaults", RES, "defaultSubject", "defaultFamily",
                "playerSubject");
        EntityDefaults entityDefaults = new EntityDefaults(
                nonEmpty(AudioJson.stringField(entityObj, "defaultSubject", path + ".entityDefaults", RES),
                        RES, path + ".entityDefaults.defaultSubject"),
                nonEmpty(AudioJson.stringField(entityObj, "defaultFamily", path + ".entityDefaults", RES),
                        RES, path + ".entityDefaults.defaultFamily"),
                nonEmpty(AudioJson.stringField(entityObj, "playerSubject", path + ".entityDefaults", RES),
                        RES, path + ".entityDefaults.playerSubject"));
        List<SoundArchetype> archetypes = new ArrayList<>();
        AudioJson.Arr archetypeArray = AudioJson.arrayField(obj, "representativeArchetypes", path, RES);
        for (int index = 0; index < archetypeArray.items().size(); index++) {
            String itemPath = path + ".representativeArchetypes[" + index + "]";
            if (!(archetypeArray.items().get(index) instanceof AudioJson.Str text)) {
                throw fail(itemPath + ": expected archetype name");
            }
            SoundArchetype archetype;
            try {
                archetype = SoundArchetype.valueOf(text.value());
            } catch (IllegalArgumentException invalid) {
                throw fail(itemPath + ": unknown sound archetype '" + text.value() + "'");
            }
            if (archetypes.contains(archetype)) {
                throw fail(itemPath + ": duplicate archetype " + archetype);
            }
            archetypes.add(archetype);
        }
        if (archetypes.isEmpty()) {
            throw fail(path + ".representativeArchetypes: must not be empty");
        }
        return new ProceduralCatalog(
                nonEmptyStrings(obj, "materialActions", path),
                nonEmptyStrings(obj, "interactiveActions", path),
                Map.copyOf(prefixRoutes),
                Map.copyOf(fixedRoutes),
                entityDefaults,
                locations(obj, "ui", path),
                locations(obj, "player", path),
                locations(obj, "item", path),
                locations(obj, "combat", path),
                locations(obj, "weather", path),
                locations(obj, "ambient", path),
                locations(obj, "music", path),
                locations(obj, "events", path),
                nonEmptyStrings(obj, "archetypeFamilies", path),
                List.copyOf(archetypes),
                locations(obj, "blockExtras", path));
    }

    private static PrewarmCatalog parsePrewarm(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "cues", "materials", "actions", "pretouchActions");
        AudioJson.Arr materialArray = AudioJson.arrayField(obj, "materials", path, RES);
        List<MaterialKind> materials = new ArrayList<>();
        for (int index = 0; index < materialArray.items().size(); index++) {
            String itemPath = path + ".materials[" + index + "]";
            if (!(materialArray.items().get(index) instanceof AudioJson.Str text)) {
                throw fail(itemPath + ": expected material name");
            }
            MaterialKind kind;
            try {
                kind = MaterialKind.valueOf(text.value());
            } catch (IllegalArgumentException invalid) {
                throw fail(itemPath + ": unknown material kind '" + text.value() + "'");
            }
            if (materials.contains(kind)) {
                throw fail(itemPath + ": duplicate material " + kind);
            }
            materials.add(kind);
        }
        if (materials.isEmpty()) {
            throw fail(path + ".materials: must not be empty");
        }
        return new PrewarmCatalog(
                locations(obj, "cues", path),
                List.copyOf(materials),
                nonEmptyStrings(obj, "actions", path),
                nonEmptyStrings(obj, "pretouchActions", path));
    }

    private static List<ResourceLocation> locations(AudioJson.Obj obj, String field, String path) {
        List<String> values = AudioJson.stringList(obj, field, path, RES);
        if (values.isEmpty()) {
            throw fail(path + "." + field + ": must not be empty");
        }
        Set<ResourceLocation> unique = new HashSet<>();
        List<ResourceLocation> result = new ArrayList<>(values.size());
        for (int index = 0; index < values.size(); index++) {
            ResourceLocation location = AudioJson.location(values.get(index), RES,
                    path + "." + field + "[" + index + "]");
            if (!unique.add(location)) {
                throw fail(path + "." + field + "[" + index + "]: duplicate sound id " + location);
            }
            result.add(location);
        }
        return List.copyOf(result);
    }

    private static List<String> nonEmptyStrings(AudioJson.Obj obj, String field, String path) {
        List<String> values = AudioJson.stringList(obj, field, path, RES);
        if (values.isEmpty()) {
            throw fail(path + "." + field + ": must not be empty");
        }
        if (new HashSet<>(values).size() != values.size()) {
            throw fail(path + "." + field + ": contains duplicate entries");
        }
        for (String value : values) {
            if (value.isBlank()) {
                throw fail(path + "." + field + ": entry must not be blank");
            }
        }
        return values;
    }

    private static String nonEmpty(String value, String resourceId, String path) {
        if (value.isBlank()) {
            throw AudioJson.failure(resourceId, path + ": must not be blank");
        }
        return value;
    }

    private static RuntimeException fail(String detail) {
        return AudioJson.failure(RES, detail);
    }
}
