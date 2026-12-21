package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.version.SemanticVersion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * 当前构建生成的内容目标 profile，描述该目标下全部内容包及其运行期约束。
 *
 * <p>profile 资源由构建任务从 {@code content/targets/<target>.json} 与
 * {@code content/packs/*.json} 生成到 {@code modvoxel:content/profile.json}。解析严格拒绝
 * 重复字段、未知字段、字段类型错误、无效语义版本、重复包 id、未解析引用及依赖环；运行期
 * 加载通过 {@link #validateLoadedMods(Collection)} 校验已加载模组集合与 profile 的可加载包
 * （CORE 与 THEME）完全一致，库包不参与模组加载。</p>
 */
public final class ContentProfile {

    /** 生成的运行期 profile 资源位置。 */
    public static final ResourceLocation RESOURCE = ResourceLocation.of("modvoxel", "content/profile.json");

    private static final Set<String> ROOT_FIELDS = Set.of(
            "schema", "target", "displayName", "productVersion", "status", "packages");
    private static final Set<String> PACKAGE_FIELDS = Set.of(
            "id", "kind", "status", "version", "requires", "libraries", "contentScopes", "originUpdates");
    private static final java.util.regex.Pattern PACKAGE_ID = java.util.regex.Pattern.compile(
            "[a-z0-9][a-z0-9_.-]*");
    private static final java.util.regex.Pattern GAME_VERSION = java.util.regex.Pattern.compile(
            "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:\\.(0|[1-9][0-9]*))?");
    private static final ContentProfile LOADED = load(ClasspathResourceManager.core(), RESOURCE);

    /** 内容包种类。 */
    public enum Kind {
        CORE,
        LIBRARY,
        THEME,
    }

    /** 目标 profile 的选择模式。 */
    public enum TargetStatus {
        COMPLETE("complete"),
        MIGRATION("migration");

        private final String jsonName;

        TargetStatus(String jsonName) {
            this.jsonName = jsonName;
        }

        public String jsonName() {
            return jsonName;
        }

        static TargetStatus fromJson(String text) {
            for (TargetStatus value : values()) {
                if (value.jsonName.equals(text)) {
                    return value;
                }
            }
            return null;
        }
    }

    /** 内容包完整性状态。 */
    public enum PackageStatus {
        COMPLETE("complete"),
        PARTIAL("partial"),
        PLACEHOLDER("placeholder");

        private final String jsonName;

        PackageStatus(String jsonName) {
            this.jsonName = jsonName;
        }

        public String jsonName() {
            return jsonName;
        }

        static PackageStatus fromJson(String text) {
            for (PackageStatus value : values()) {
                if (value.jsonName.equals(text)) {
                    return value;
                }
            }
            return null;
        }
    }

    /**
     * profile 中单个内容包的可变无关描述。
     *
     * @param id 包标识，例如 {@code modvoxel.base}
     * @param kind 包种类
     * @param status 包完整性状态
     * @param version 独立语义版本
     * @param requires 直接依赖的内容包 id
     * @param libraries 共享库包 id
     * @param contentScopes 主题内容范围
     * @param originUpdates 内容来源更新版本
     */
    public record ContentPackage(
            String id,
            Kind kind,
            PackageStatus status,
            SemanticVersion version,
            List<String> requires,
            List<String> libraries,
            List<String> contentScopes,
            List<String> originUpdates) {

        public ContentPackage {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(version, "version");
            requires = List.copyOf(Objects.requireNonNull(requires, "requires"));
            libraries = List.copyOf(Objects.requireNonNull(libraries, "libraries"));
            contentScopes = List.copyOf(Objects.requireNonNull(contentScopes, "contentScopes"));
            originUpdates = List.copyOf(Objects.requireNonNull(originUpdates, "originUpdates"));
        }

        /** 返回该包是否作为模组在运行期加载。 */
        public boolean loadable() {
            return kind != Kind.LIBRARY;
        }
    }

    private final int schema;
    private final String target;
    private final String displayName;
    private final SemanticVersion productVersion;
    private final TargetStatus status;
    private final List<ContentPackage> packages;
    private final Map<String, ContentPackage> packagesById;

    private ContentProfile(
            int schema,
            String target,
            String displayName,
            SemanticVersion productVersion,
            TargetStatus status,
            List<ContentPackage> packages,
            Map<String, ContentPackage> packagesById) {
        this.schema = schema;
        this.target = target;
        this.displayName = displayName;
        this.productVersion = productVersion;
        this.status = status;
        this.packages = List.copyOf(packages);
        this.packagesById = Map.copyOf(packagesById);
    }

    /** 返回随运行时生成的当前 profile；资源缺失或非法时快速失败。 */
    public static ContentProfile load() {
        return LOADED;
    }

    /**
     * 从资源管理器加载并严格解析 profile。
     *
     * @throws ResourceException 资源缺失、非法 UTF-8 或 profile 内容非法
     */
    public static ContentProfile load(ResourceManager resources, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(location, "location");
        String json = resources.readUtf8(location);
        try {
            return parse(json, location.toString());
        } catch (RuntimeException failure) {
            throw new ResourceException(location, "content-profile", failure.getMessage(), failure);
        }
    }

    /**
     * 严格解析 profile JSON。错误信息包含来源和字段路径。
     *
     * @throws IllegalStateException JSON 或 schema 非法
     */
    public static ContentProfile parse(String json, String origin) {
        Objects.requireNonNull(origin, "origin");
        if (json == null) {
            throw new IllegalStateException("Missing content profile resource: " + origin);
        }
        Object parsed = StrictJsonReader.parse(json, origin);
        if (!(parsed instanceof Map<?, ?> rawRoot)) {
            throw fail(origin, "/", "expected JSON object");
        }
        Map<String, Object> root = stringKeyMap(rawRoot, origin, "/");
        requireFields(root, ROOT_FIELDS, origin, "");
        int schema = requireInt(root, "schema", origin, "");
        if (schema != 1) {
            throw fail(origin, "/schema", "unsupported schema '" + schema + "' (expected 1)");
        }
        String target = requireNonBlankString(root, "target", origin, "");
        if (!GAME_VERSION.matcher(target).matches()) {
            throw fail(origin, "/target", "invalid target version '" + target + "'");
        }
        String displayName = requireNonBlankString(root, "displayName", origin, "");
        SemanticVersion productVersion = parseVersion(
                requireNonBlankString(root, "productVersion", origin, ""), origin, "/productVersion");
        String statusText = requireNonBlankString(root, "status", origin, "");
        TargetStatus status = TargetStatus.fromJson(statusText);
        if (status == null) {
            throw fail(origin, "/status", "unknown target status '" + statusText + "'");
        }
        List<Object> rawPackages = requireList(root, "packages", origin, "");
        List<ContentPackage> packages = new ArrayList<>(rawPackages.size());
        Map<String, ContentPackage> byId = new LinkedHashMap<>();
        Map<String, Integer> indexById = new LinkedHashMap<>();
        for (int index = 0; index < rawPackages.size(); index++) {
            String path = "/packages/" + index;
            Object value = rawPackages.get(index);
            if (!(value instanceof Map<?, ?> rawPackage)) {
                throw fail(origin, path, "expected object");
            }
            Map<String, Object> packageObject = stringKeyMap(rawPackage, origin, path);
            requireFields(packageObject, PACKAGE_FIELDS, origin, path);
            String id = requireNonBlankString(packageObject, "id", origin, path);
            if (!PACKAGE_ID.matcher(id).matches()) {
                throw fail(origin, path + "/id", "invalid package id '" + id + "'");
            }
            if (byId.containsKey(id)) {
                throw fail(origin, path + "/id", "duplicate package id '" + id + "'");
            }
            Kind kind;
            String kindText = requireNonBlankString(packageObject, "kind", origin, path);
            try {
                kind = Kind.valueOf(kindText);
            } catch (IllegalArgumentException invalid) {
                throw fail(origin, path + "/kind", "unknown pack kind '" + kindText + "'");
            }
            String packageStatusText = requireNonBlankString(packageObject, "status", origin, path);
            PackageStatus packageStatus = PackageStatus.fromJson(packageStatusText);
            if (packageStatus == null) {
                throw fail(origin, path + "/status", "unknown pack status '" + packageStatusText + "'");
            }
            SemanticVersion version = parseVersion(
                    requireNonBlankString(packageObject, "version", origin, path),
                    origin,
                    path + "/version");
            List<String> requires = requireStringList(packageObject, "requires", origin, path);
            List<String> libraries = requireStringList(packageObject, "libraries", origin, path);
            List<String> contentScopes = requireStringList(packageObject, "contentScopes", origin, path);
            List<String> originUpdates = requireStringList(packageObject, "originUpdates", origin, path);
            ContentPackage contentPackage = new ContentPackage(
                    id, kind, packageStatus, version, requires, libraries, contentScopes, originUpdates);
            packages.add(contentPackage);
            byId.put(id, contentPackage);
            indexById.put(id, index);
        }
        if (packages.isEmpty()) {
            throw fail(origin, "/packages", "profile must contain at least one package");
        }
        validatePackageGraph(packages, byId, indexById, status, origin);
        return new ContentProfile(schema, target, displayName, productVersion, status, packages, byId);
    }

    public int schema() {
        return schema;
    }

    public String target() {
        return target;
    }

    public String displayName() {
        return displayName;
    }

    public SemanticVersion productVersion() {
        return productVersion;
    }

    public TargetStatus status() {
        return status;
    }

    /** 按当前活动 profile 校验运行期注册表的逐路径归属（blocks/items）。 */
    public void validateOwnership(RegistryAccess registries) {
        ContentOwnership.load().validate(this, registries);
    }

    /** 返回全部包（含库包），顺序与 profile 一致。 */
    public List<ContentPackage> packages() {
        return packages;
    }

    public Optional<ContentPackage> findPackage(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(packagesById.get(id));
    }

    /** 返回需要在运行期作为模组加载的 CORE 与 THEME 包。 */
    public List<ContentPackage> loadablePackages() {
        return packages.stream().filter(ContentPackage::loadable).toList();
    }

    /** 返回不参与模组加载的共享库包。 */
    public List<ContentPackage> libraryPackages() {
        return packages.stream().filter(pkg -> !pkg.loadable()).toList();
    }

    /** 校验已加载模组描述符与 profile 可加载包的 id 与版本完全一致。 */
    public void validateLoadedMods(Collection<ModDescriptor> loadedMods) {
        Objects.requireNonNull(loadedMods, "loadedMods");
        Map<String, SemanticVersion> loaded = new LinkedHashMap<>();
        for (ModDescriptor descriptor : loadedMods) {
            Objects.requireNonNull(descriptor, "loadedMods must not contain null");
            SemanticVersion previous = loaded.put(descriptor.id(), descriptor.version());
            if (previous != null) {
                throw new IllegalStateException(
                        "Content profile validation failed for target '" + target
                                + "': duplicate loaded mod id '" + descriptor.id() + "'");
            }
        }
        validateLoadedPackages(loaded);
    }

    /** 校验已加载可加载包的 id 到版本映射与 profile 完全一致。 */
    public void validateLoadedPackages(Map<String, SemanticVersion> loadedPackages) {
        Objects.requireNonNull(loadedPackages, "loadedPackages");
        Map<String, ContentPackage> expected = new LinkedHashMap<>();
        for (ContentPackage contentPackage : loadablePackages()) {
            expected.put(contentPackage.id(), contentPackage);
        }
        Set<String> missing = new TreeSet<>();
        Set<String> extra = new TreeSet<>();
        List<String> mismatches = new ArrayList<>();
        for (String id : expected.keySet()) {
            if (!loadedPackages.containsKey(id)) {
                missing.add(id);
            }
        }
        for (String id : loadedPackages.keySet()) {
            if (!expected.containsKey(id)) {
                extra.add(id);
            }
        }
        for (Map.Entry<String, ContentPackage> entry : expected.entrySet()) {
            SemanticVersion loaded = loadedPackages.get(entry.getKey());
            if (loaded != null && !loaded.equals(entry.getValue().version())) {
                mismatches.add(entry.getKey() + " (loaded " + loaded
                        + ", expected " + entry.getValue().version() + ")");
            }
        }
        mismatches.sort(String::compareTo);
        if (!missing.isEmpty() || !extra.isEmpty() || !mismatches.isEmpty()) {
            List<String> details = new ArrayList<>();
            if (!missing.isEmpty()) {
                details.add("missing packages=" + missing);
            }
            if (!extra.isEmpty()) {
                details.add("unexpected packages=" + extra);
            }
            if (!mismatches.isEmpty()) {
                details.add("version mismatches=" + mismatches);
            }
            throw new IllegalStateException(
                    "Content profile validation failed for target '" + target + "': "
                            + String.join("; ", details));
        }
    }

    private static void validatePackageGraph(
            List<ContentPackage> packages,
            Map<String, ContentPackage> byId,
            Map<String, Integer> indexById,
            TargetStatus targetStatus,
            String origin) {
        long coreCount = packages.stream().filter(pkg -> pkg.kind() == Kind.CORE).count();
        if (coreCount != 1) {
            throw fail(origin, "/packages", "profile must contain exactly one CORE package, found " + coreCount);
        }
        for (ContentPackage contentPackage : packages) {
            int index = indexById.get(contentPackage.id());
            String path = "/packages/" + index;
            if (contentPackage.kind() == Kind.CORE && !contentPackage.requires().isEmpty()) {
                throw fail(origin, path + "/requires", "CORE package must not declare requires");
            }
            if (contentPackage.kind() == Kind.LIBRARY && !contentPackage.requires().isEmpty()) {
                throw fail(origin, path + "/requires", "LIBRARY package must not declare requires");
            }
            if (contentPackage.kind() == Kind.CORE && contentPackage.status() == PackageStatus.PLACEHOLDER) {
                throw fail(origin, path + "/status", "CORE package must not be placeholder");
            }
            if (contentPackage.kind() == Kind.LIBRARY && contentPackage.status() != PackageStatus.COMPLETE) {
                throw fail(origin, path + "/status", "LIBRARY package must be complete");
            }
            if (contentPackage.kind() == Kind.THEME) {
                if (targetStatus == TargetStatus.COMPLETE && contentPackage.status() != PackageStatus.COMPLETE) {
                    throw fail(origin, path + "/status",
                            "complete target cannot select non-complete THEME package '" + contentPackage.id() + "'");
                }
                if (targetStatus == TargetStatus.MIGRATION
                        && contentPackage.status() == PackageStatus.PLACEHOLDER) {
                    throw fail(origin, path + "/status",
                            "migration target must not select placeholder THEME package '" + contentPackage.id() + "'");
                }
            }
            for (int dependencyIndex = 0;
                 dependencyIndex < contentPackage.requires().size();
                 dependencyIndex++) {
                String dependencyId = contentPackage.requires().get(dependencyIndex);
                if (dependencyId.equals(contentPackage.id())) {
                    throw fail(origin, path + "/requires/" + dependencyIndex,
                            "package cannot require itself");
                }
                ContentPackage dependency = byId.get(dependencyId);
                if (dependency == null) {
                    throw fail(origin, path + "/requires/" + dependencyIndex,
                            "unknown package '" + dependencyId + "'");
                }
                if (dependency.kind() == Kind.LIBRARY) {
                    throw fail(origin, path + "/requires/" + dependencyIndex,
                            "library '" + dependencyId + "' must be listed in libraries");
                }
            }
            for (int libraryIndex = 0;
                 libraryIndex < contentPackage.libraries().size();
                 libraryIndex++) {
                String libraryId = contentPackage.libraries().get(libraryIndex);
                if (libraryId.equals(contentPackage.id())) {
                    throw fail(origin, path + "/libraries/" + libraryIndex,
                            "package cannot list itself as library");
                }
                ContentPackage library = byId.get(libraryId);
                if (library == null) {
                    throw fail(origin, path + "/libraries/" + libraryIndex,
                            "unknown library package '" + libraryId + "'");
                }
                if (library.kind() != Kind.LIBRARY) {
                    throw fail(origin, path + "/libraries/" + libraryIndex,
                            "package '" + libraryId + "' is not a LIBRARY package");
                }
            }
        }
        Map<String, Integer> state = new LinkedHashMap<>();
        List<String> stack = new ArrayList<>();
        for (ContentPackage contentPackage : packages) {
            detectCycle(contentPackage.id(), byId, indexById, state, stack, origin);
        }
    }

    private static void detectCycle(
            String id,
            Map<String, ContentPackage> byId,
            Map<String, Integer> indexById,
            Map<String, Integer> state,
            List<String> stack,
            String origin) {
        int current = state.getOrDefault(id, 0);
        if (current == 2) {
            return;
        }
        if (current == 1) {
            List<String> cycle = new ArrayList<>(stack.subList(stack.indexOf(id), stack.size()));
            cycle.add(id);
            int index = indexById.get(id);
            throw fail(origin, "/packages/" + index + "/requires",
                    "dependency cycle: " + String.join(" -> ", cycle));
        }
        state.put(id, 1);
        stack.add(id);
        ContentPackage contentPackage = byId.get(id);
        List<String> dependencies = new ArrayList<>(contentPackage.requires());
        dependencies.addAll(contentPackage.libraries());
        for (String dependency : dependencies) {
            detectCycle(dependency, byId, indexById, state, stack, origin);
        }
        stack.remove(stack.size() - 1);
        state.put(id, 2);
    }

    private static Map<String, Object> stringKeyMap(Map<?, ?> map, String origin, String path) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw fail(origin, path, "object key must be a string");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    private static void requireFields(
            Map<String, Object> object,
            Set<String> expected,
            String origin,
            String path) {
        Set<String> missing = new TreeSet<>();
        for (String field : expected) {
            if (!object.containsKey(field)) {
                missing.add(field);
            }
        }
        Set<String> unknown = new TreeSet<>();
        for (String field : object.keySet()) {
            if (!expected.contains(field)) {
                unknown.add(field);
            }
        }
        if (!missing.isEmpty()) {
            throw fail(origin, emptyRoot(path), "missing field(s): " + missing);
        }
        if (!unknown.isEmpty()) {
            throw fail(origin, emptyRoot(path), "unknown field(s): " + unknown);
        }
    }

    private static int requireInt(Map<String, Object> object, String field, String origin, String path) {
        String fieldPath = childPath(path, field);
        Object value = object.get(field);
        if (!(value instanceof StrictJsonReader.NumberValue number)) {
            throw fail(origin, fieldPath, "expected integer");
        }
        if (!number.text().matches("-?(0|[1-9][0-9]*)")) {
            throw fail(origin, fieldPath, "expected integer, got '" + number.text() + "'");
        }
        try {
            return Integer.parseInt(number.text());
        } catch (NumberFormatException overflow) {
            throw fail(origin, fieldPath, "integer out of range: '" + number.text() + "'");
        }
    }

    private static String requireNonBlankString(
            Map<String, Object> object,
            String field,
            String origin,
            String path) {
        String fieldPath = childPath(path, field);
        Object value = object.get(field);
        if (!(value instanceof String text)) {
            throw fail(origin, fieldPath, "expected string");
        }
        if (text.isBlank()) {
            throw fail(origin, fieldPath, "must not be blank");
        }
        return text;
    }

    private static List<Object> requireList(
            Map<String, Object> object,
            String field,
            String origin,
            String path) {
        String fieldPath = childPath(path, field);
        Object value = object.get(field);
        if (!(value instanceof List<?> list)) {
            throw fail(origin, fieldPath, "expected array");
        }
        return new ArrayList<>(list);
    }

    private static List<String> requireStringList(
            Map<String, Object> object,
            String field,
            String origin,
            String path) {
        String fieldPath = childPath(path, field);
        List<Object> values = requireList(object, field, origin, path);
        Set<String> seen = new HashSet<>();
        List<String> result = new ArrayList<>(values.size());
        for (int index = 0; index < values.size(); index++) {
            String elementPath = fieldPath + "/" + index;
            Object value = values.get(index);
            if (!(value instanceof String text)) {
                throw fail(origin, elementPath, "expected string");
            }
            if (text.isBlank()) {
                throw fail(origin, elementPath, "must not be blank");
            }
            if (!seen.add(text)) {
                throw fail(origin, elementPath, "duplicate value '" + text + "'");
            }
            result.add(text);
        }
        return List.copyOf(result);
    }

    private static SemanticVersion parseVersion(String text, String origin, String path) {
        try {
            return SemanticVersion.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw fail(origin, path, "invalid semantic version '" + text + "': " + invalid.getMessage());
        }
    }

    private static String childPath(String path, String field) {
        return path + "/" + field;
    }

    private static String emptyRoot(String path) {
        return path.isEmpty() ? "/" : path;
    }

    private static IllegalStateException fail(String origin, String path, String detail) {
        return new IllegalStateException(origin + ": " + emptyRoot(path) + ": " + detail);
    }
}
