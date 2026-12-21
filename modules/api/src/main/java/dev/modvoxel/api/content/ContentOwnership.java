package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 官方方块与物品 canonical path 的唯一归属表及运行期校验器。
 *
 * <p>归属表由构建任务从 {@code content/ownership/<target>.tsv} 生成到
 * {@code modvoxel:content/ownership.tsv}。每行包含 registry、path、owner、status 四列；
 * {@code theme} 行表示该路径由对应主题包的命名空间注册，{@code placeholder} 行表示该路径仍由
 * 核心 {@code modvoxel.base} 占位。运行期校验要求每条官方路径恰好由一个声明的命名空间持有，
 * 禁止缺失、跨命名空间重复、base 冒用主题路径或主题使用错误命名空间。</p>
 */
public final class ContentOwnership {

    /** 生成到 API 资源的归属表位置。 */
    public static final ResourceLocation RESOURCE =
            ResourceLocation.of("modvoxel", "content/ownership.tsv");

    private static final int EXPECTED_BLOCK_COUNT = 1311;
    private static final int EXPECTED_ITEM_COUNT = 1686;
    private static final Pattern OWNER = Pattern.compile("modvoxel\\.[a-z][a-z0-9_]*");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    private static final ContentOwnership LOADED = load(ClasspathResourceManager.core(), RESOURCE);

    /** 归属状态。 */
    public enum Status {
        THEME("theme"),
        PLACEHOLDER("placeholder");

        private final String jsonName;

        Status(String jsonName) {
            this.jsonName = jsonName;
        }

        public String jsonName() {
            return jsonName;
        }

        static Status fromJson(String text) {
            for (Status value : values()) {
                if (value.jsonName.equals(text)) {
                    return value;
                }
            }
            return null;
        }
    }

    /** 单条官方 canonical path 归属。 */
    public record Entry(String registry, String path, String owner, Status status) {
        public Entry {
            Objects.requireNonNull(registry, "registry");
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(status, "status");
        }
    }

    private final List<Entry> entries;
    private final Map<String, Entry> entriesByKey;
    private final int blockCount;
    private final int itemCount;

    private ContentOwnership(List<Entry> entries) {
        this.entries = List.copyOf(entries);
        Map<String, Entry> byKey = new LinkedHashMap<>();
        int blocks = 0;
        int items = 0;
        for (Entry entry : this.entries) {
            byKey.put(entry.registry() + "\t" + entry.path(), entry);
            if (entry.registry().equals("block")) {
                blocks++;
            } else {
                items++;
            }
        }
        this.entriesByKey = Map.copyOf(byKey);
        this.blockCount = blocks;
        this.itemCount = items;
    }

    /** 返回随当前目标生成的归属表；资源缺失或非法时快速失败。 */
    public static ContentOwnership load() {
        return LOADED;
    }

    /** 从资源管理器加载并严格解析归属表。 */
    public static ContentOwnership load(ResourceManager resources, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(location, "location");
        String text = resources.readUtf8(location);
        try {
            return parse(text, location.toString());
        } catch (RuntimeException failure) {
            throw new ResourceException(location, "content-ownership", failure.getMessage(), failure);
        }
    }

    /** 严格解析正式归属表（必须包含 1311 方块与 1686 物品）。 */
    public static ContentOwnership parse(String text, String origin) {
        return parse(text, origin, EXPECTED_BLOCK_COUNT, EXPECTED_ITEM_COUNT);
    }

    static ContentOwnership parse(String text, String origin, int expectedBlocks, int expectedItems) {
        Objects.requireNonNull(origin, "origin");
        if (text == null) {
            throw new IllegalStateException("Missing content ownership resource: " + origin);
        }
        if (text.startsWith("\uFEFF")) {
            throw fail(origin, "/", "unexpected byte-order mark");
        }
        if (expectedBlocks < 0 || expectedItems < 0) {
            throw new IllegalArgumentException("expected counts must be non-negative");
        }
        List<Entry> entries = new ArrayList<>();
        Map<String, Integer> seen = new LinkedHashMap<>();
        int blockCount = 0;
        int itemCount = 0;
        String[] lines = text.split("\n", -1);
        for (int index = 0; index < lines.length; index++) {
            int lineNumber = index + 1;
            String line = lines[index].endsWith("\r")
                    ? lines[index].substring(0, lines[index].length() - 1)
                    : lines[index];
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String linePath = "/" + lineNumber;
            String[] columns = line.split("\t", -1);
            if (columns.length != 4) {
                throw fail(origin, linePath,
                        "expected 4 tab-separated columns (registry, path, owner, status), got "
                                + columns.length);
            }
            for (int column = 0; column < columns.length; column++) {
                String value = columns[column];
                if (value.isEmpty()) {
                    throw fail(origin, linePath + "/" + (column + 1), "column must not be blank");
                }
                if (!value.equals(value.trim())) {
                    throw fail(origin, linePath + "/" + (column + 1),
                            "column must not have leading or trailing whitespace");
                }
            }
            String registry = columns[0];
            String path = columns[1];
            String owner = columns[2];
            String statusText = columns[3];
            if (!registry.equals("block") && !registry.equals("item")) {
                throw fail(origin, linePath + "/1",
                        "registry must be 'block' or 'item', got '" + registry + "'");
            }
            if (!PATH.matcher(path).matches() || path.startsWith("/") || path.endsWith("/")) {
                throw fail(origin, linePath + "/2", "invalid canonical path '" + path + "'");
            }
            if (!OWNER.matcher(owner).matches()) {
                throw fail(origin, linePath + "/3", "invalid owner package id '" + owner + "'");
            }
            Status status = Status.fromJson(statusText);
            if (status == null) {
                throw fail(origin, linePath + "/4",
                        "status must be 'theme' or 'placeholder', got '" + statusText + "'");
            }
            if (status == Status.PLACEHOLDER && !owner.equals("modvoxel.base")) {
                throw fail(origin, linePath + "/3",
                        "placeholder owner must be 'modvoxel.base', got '" + owner + "'");
            }
            if (status == Status.THEME && owner.equals("modvoxel.base")) {
                throw fail(origin, linePath + "/3",
                        "theme status must not use CORE owner 'modvoxel.base'");
            }
            String key = registry + "\t" + path;
            Integer previousLine = seen.putIfAbsent(key, lineNumber);
            if (previousLine != null) {
                throw fail(origin, linePath,
                        "duplicate ownership entry for " + registry + " '" + path
                                + "' (first defined at line " + previousLine + ")");
            }
            entries.add(new Entry(registry, path, owner, status));
            if (registry.equals("block")) {
                blockCount++;
            } else {
                itemCount++;
            }
        }
        if (blockCount != expectedBlocks) {
            throw fail(origin, "/", "expected " + expectedBlocks + " official block paths, found " + blockCount);
        }
        if (itemCount != expectedItems) {
            throw fail(origin, "/", "expected " + expectedItems + " official item paths, found " + itemCount);
        }
        return new ContentOwnership(entries);
    }

    /** 返回全部归属条目（按文件顺序）。 */
    public List<Entry> entries() {
        return entries;
    }

    public int blockCount() {
        return blockCount;
    }

    public int itemCount() {
        return itemCount;
    }

    public Optional<Entry> find(String registry, String path) {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(path, "path");
        return Optional.ofNullable(entriesByKey.get(registry + "\t" + path));
    }

    /**
     * 校验实际注册表与当前 profile/归属表一致。
     *
     * <p>每个官方 path 必须在声明 owner 的命名空间中注册，并且同一 canonical path 不得出现
     * 在其他命名空间（包括 base 占位与主题双注册）。</p>
     */
    public void validate(ContentProfile profile, RegistryAccess registries) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(registries, "registries");
        List<ContentProfile.ContentPackage> corePackages = profile.packages().stream()
                .filter(pkg -> pkg.kind() == ContentProfile.Kind.CORE)
                .toList();
        if (corePackages.size() != 1) {
            throw new IllegalStateException(
                    "Content ownership validation requires exactly one CORE package, found "
                            + corePackages.size());
        }
        String coreId = corePackages.get(0).id();
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        Registry<Item> items = registries.registry(Registries.ITEM);
        List<String> failures = new ArrayList<>();
        for (Entry entry : entries) {
            String expectedOwner = entry.owner();
            if (entry.status() == Status.PLACEHOLDER) {
                if (!expectedOwner.equals(coreId)) {
                    failures.add(entry.registry() + " " + entry.path() + ": placeholder owner '"
                            + expectedOwner + "' is not CORE '" + coreId + "'");
                    continue;
                }
            } else {
                Optional<ContentProfile.ContentPackage> ownerPack = profile.findPackage(expectedOwner);
                if (ownerPack.isEmpty()) {
                    failures.add(entry.registry() + " " + entry.path() + ": theme owner '"
                            + expectedOwner + "' is not selected by profile target '" + profile.target() + "'");
                    continue;
                }
                if (ownerPack.get().kind() != ContentProfile.Kind.THEME) {
                    failures.add(entry.registry() + " " + entry.path() + ": theme owner '"
                            + expectedOwner + "' is not a THEME package");
                    continue;
                }
            }
            ResourceLocation expected = ResourceLocation.of(expectedOwner, entry.path());
            Set<ResourceLocation> actual = new LinkedHashSet<>();
            Set<ResourceLocation> registryLocations = entry.registry().equals("block")
                    ? blocks.locations()
                    : items.locations();
            for (ResourceLocation location : registryLocations) {
                if (location.path().equals(entry.path())) {
                    actual.add(location);
                }
            }
            if (actual.isEmpty()) {
                failures.add(entry.registry() + " " + entry.path() + ": missing registration for owner '"
                        + expectedOwner + "' (expected " + expected + ")");
                continue;
            }
            if (!actual.contains(expected)) {
                failures.add(entry.registry() + " " + entry.path() + ": expected " + expected
                        + " but registered " + actual);
            }
            if (actual.size() > 1 || (actual.size() == 1 && !actual.contains(expected))) {
                failures.add(entry.registry() + " " + entry.path() + ": duplicate/foreign namespace registrations "
                        + actual + " (expected only " + expected + ")");
            }
        }
        if (!failures.isEmpty()) {
            throw new IllegalStateException(
                    "Content ownership validation failed for target '" + profile.target() + "': "
                            + String.join("; ", failures));
        }
    }

    private static IllegalStateException fail(String origin, String path, String detail) {
        return new IllegalStateException(origin + ": " + path + ": " + detail);
    }
}
