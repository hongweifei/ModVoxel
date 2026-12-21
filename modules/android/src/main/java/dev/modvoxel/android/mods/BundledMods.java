package dev.modvoxel.android.mods;

import android.content.res.AssetManager;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import dev.modvoxel.api.content.ContentProfile;
import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.loader.ModClassHandle;
import dev.modvoxel.loader.ModDescriptorException;
import dev.modvoxel.loader.ModDescriptorParser;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.loader.PreloadedModSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 从 APK 资源 {@code assets/modvoxel/bundled-mods.json} 读取内置模组描述符并构造预加载源。
 *
 * <p>资源由 Android 构建任务从活动内容目标的可加载内容包描述符生成，是内置模组描述符的唯一来源。
 * 运行时严格校验资源 JSON、描述符字段、内容 profile 的 id 与版本、包依赖、依赖顺序与重复 id；
 * 任何缺失、额外或不一致的数据都会立即抛出明确异常。</p>
 */
public final class BundledMods {

    /** 内置模组描述符资源路径（相对于 Android assets 根目录）。 */
    public static final String RESOURCE_PATH = "modvoxel/bundled-mods.json";

    private static final int MAX_RESOURCE_BYTES = 1_048_576;

    private final List<ModDescriptor> descriptors;
    private final List<String> reservedModIds;

    private BundledMods(List<ModDescriptor> descriptors) {
        this.descriptors = descriptors;
        List<String> ids = new ArrayList<>(descriptors.size());
        for (ModDescriptor descriptor : descriptors) {
            ids.add(descriptor.id());
        }
        this.reservedModIds = List.copyOf(ids);
    }

    /**
     * 通过 Android {@link AssetManager} 读取并严格解析内置模组资源。
     *
     * @throws IllegalStateException 资源缺失、无法读取或内容非法
     */
    public static BundledMods load(AssetManager assets) {
        Objects.requireNonNull(assets, "assets");
        ContentProfile profile = ContentProfile.load();
        try (InputStream input = assets.open(RESOURCE_PATH)) {
            return read(input, "asset " + RESOURCE_PATH, MAX_RESOURCE_BYTES, profile);
        } catch (IOException failure) {
            throw new IllegalStateException(
                    "Failed to open bundled mods resource '" + RESOURCE_PATH + "': "
                            + failure.getMessage(),
                    failure);
        }
    }

    /**
     * 从输入流读取并严格解析内置模组资源，并与内容 profile 交叉校验。
     *
     * @throws IllegalStateException 输入流缺失、读取失败或内容非法
     */
    public static BundledMods read(InputStream input, String origin, ContentProfile profile) {
        return read(input, origin, MAX_RESOURCE_BYTES, profile);
    }

    /**
     * 从输入流读取并严格解析内置模组资源，最多接受 {@code maxBytes} 字节，并与内容 profile 交叉校验。
     *
     * <p>使用 minSdk 26 可用的有界 {@code read(byte[])} 循环；读满上限后探测额外字节，
     * 超过上限、空流或读取失败均快速失败，并关闭输入流。</p>
     *
     * @throws IllegalStateException 输入流缺失、读取失败、超过上限、为空或内容非法
     */
    public static BundledMods read(
            InputStream input, String origin, int maxBytes, ContentProfile profile) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(profile, "profile");
        if (input == null) {
            throw new IllegalStateException("Missing bundled mods resource: " + origin);
        }
        if (maxBytes < 0) {
            throw new IllegalArgumentException("maxBytes must be non-negative, got " + maxBytes);
        }
        try (InputStream stream = input) {
            byte[] bytes = readBounded(stream, origin, maxBytes);
            if (bytes.length == 0) {
                throw new IllegalStateException(
                        "Bundled mods resource '" + origin + "' is empty");
            }
            return parse(new String(bytes, StandardCharsets.UTF_8), origin, profile);
        } catch (IOException failure) {
            throw new IllegalStateException(
                    "Failed to read bundled mods resource '" + origin + "'", failure);
        }
    }

    private static byte[] readBounded(InputStream input, String origin, int maxBytes)
            throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(maxBytes, 8192));
        byte[] buffer = new byte[Math.min(Math.max(maxBytes, 1), 8192)];
        int total = 0;
        while (true) {
            int remaining = maxBytes - total;
            if (remaining == 0) {
                int extra = input.read();
                if (extra != -1) {
                    throw tooLarge(origin, maxBytes);
                }
                break;
            }
            int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read == -1) {
                break;
            }
            if (read == 0) {
                int single = input.read();
                if (single == -1) {
                    break;
                }
                output.write(single);
                total++;
                continue;
            }
            if (read > remaining) {
                throw tooLarge(origin, maxBytes);
            }
            output.write(buffer, 0, read);
            total += read;
        }
        return output.toByteArray();
    }

    private static IllegalStateException tooLarge(String origin, int maxBytes) {
        return new IllegalStateException(
                "Bundled mods resource '" + origin + "' exceeds limit of "
                        + maxBytes + " bytes");
    }

    /**
     * 严格解析内置模组描述符 JSON 数组，并校验其 id、版本与依赖与内容 profile 一致。
     *
     * @param json 描述符数组 JSON
     * @param origin 诊断中使用的来源名称
     * @param profile 当前活动内容目标 profile
     * @throws IllegalStateException JSON 格式错误、字段非法、profile 不一致、版本不匹配或 id 重复
     */
    public static BundledMods parse(String json, String origin, ContentProfile profile) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(profile, "profile");
        if (json == null) {
            throw new IllegalStateException("Missing bundled mods resource: " + origin);
        }
        JsonElement root;
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            root = JsonParser.parseReader(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalStateException(
                        "Bundled mods resource '" + origin + "' contains trailing content");
            }
        } catch (JsonParseException | IOException failure) {
            throw new IllegalStateException(
                    "Malformed bundled mods resource '" + origin + "': " + failure.getMessage(),
                    failure);
        }
        if (root == null || !root.isJsonArray()) {
            throw new IllegalStateException(
                    "Bundled mods resource '" + origin + "' must be a JSON array");
        }
        List<ModDescriptor> parsed = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        int index = 0;
        for (JsonElement element : root.getAsJsonArray()) {
            String entryOrigin = origin + "[" + index + "]";
            if (!element.isJsonObject()) {
                throw new IllegalStateException(entryOrigin + ": descriptor must be a JSON object");
            }
            ModDescriptor descriptor;
            try {
                descriptor = ModDescriptorParser.parse(element.toString(), entryOrigin);
            } catch (ModDescriptorException failure) {
                throw new IllegalStateException(
                        entryOrigin + ": invalid descriptor: " + failure.getMessage(), failure);
            }
            if (!ids.add(descriptor.id())) {
                throw new IllegalStateException(
                        "Duplicate bundled mod id '" + descriptor.id() + "' in " + origin);
            }
            for (ModDependency dependency : descriptor.dependencies()) {
                if (!ids.contains(dependency.modId())) {
                    throw new IllegalStateException(
                            entryOrigin + ": dependency '" + dependency.modId()
                                    + "' must appear before '" + descriptor.id() + "'");
                }
            }
            parsed.add(descriptor);
            index++;
        }
        if (parsed.isEmpty()) {
            throw new IllegalStateException(
                    "Bundled mods resource '" + origin + "' contains no descriptors");
        }
        profile.validateLoadedMods(parsed);
        int entryIndex = 0;
        for (ModDescriptor descriptor : parsed) {
            String entryOrigin = origin + "[" + entryIndex + "]";
            ContentProfile.ContentPackage pack = profile.findPackage(descriptor.id()).orElseThrow();
            LinkedHashSet<String> actualRequires = new LinkedHashSet<>();
            for (ModDependency dependency : descriptor.dependencies()) {
                actualRequires.add(dependency.modId());
            }
            if (!actualRequires.equals(new LinkedHashSet<>(pack.requires()))) {
                throw new IllegalStateException(
                        entryOrigin + ": dependencies " + actualRequires
                                + " do not match content profile requires " + pack.requires());
            }
            if (!descriptor.optionalDependencies().isEmpty()) {
                throw new IllegalStateException(
                        entryOrigin + ": optional dependencies are not declared by content profile");
            }
            entryIndex++;
        }
        return new BundledMods(List.copyOf(parsed));
    }

    /** 第一个内置模组的描述符；资源按依赖顺序排列，base 模组位于首位。 */
    public ModDescriptor baseDescriptor() {
        return descriptors.get(0);
    }

    /** 按依赖顺序返回全部内置模组描述符。 */
    public List<ModDescriptor> descriptors() {
        return descriptors;
    }

    /** 返回内置预加载源提供的模组 id。 */
    public List<String> reservedModIds() {
        return reservedModIds;
    }

    /**
     * 返回 APK 中内置的预加载模组源，使用 {@code hostClassLoader} 解析入口类。
     */
    public List<ModSource> sources(ClassLoader hostClassLoader) {
        Objects.requireNonNull(hostClassLoader, "hostClassLoader");
        List<ModSource> sources = new ArrayList<>(descriptors.size());
        for (ModDescriptor descriptor : descriptors) {
            sources.add(androidSafePreloaded(descriptor, hostClassLoader));
        }
        return List.copyOf(sources);
    }

    /**
     * 预加载源适配器：Android 启动类加载器不实现 {@code ClassLoader.getName()}，
     * 此处提供稳定的 origin 字符串，同时保留 {@link PreloadedModSource} 的类加载行为。
     */
    private static ModSource androidSafePreloaded(
            ModDescriptor descriptor, ClassLoader hostClassLoader) {
        PreloadedModSource delegate = new PreloadedModSource(descriptor, hostClassLoader);
        return new ModSource() {
            @Override
            public ModDescriptor descriptor() {
                return delegate.descriptor();
            }

            @Override
            public String origin() {
                return "preloaded:" + delegate.descriptor().id() + " (android app class loader)";
            }

            @Override
            public ModClassHandle openClassHandle(ClassLoader sharedClassLoader) {
                return delegate.openClassHandle(sharedClassLoader);
            }
        };
    }
}
