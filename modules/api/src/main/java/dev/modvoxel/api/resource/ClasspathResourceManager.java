package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 基于有序 {@link ResourceSource} 的只读类路径资源管理器。
 *
 * <p>来源按构造顺序从低优先级到高优先级排列；同一个 {@link ResourceLocation} 同时存在于多个来源时，
 * 列表中靠后的来源覆盖靠前的来源。资源首次成功读取后缓存不可变字节与严格解码的 UTF-8 文本，
 * 并发读取复用同一份内容；{@link #readBytes(ResourceLocation)} 返回独立副本，
 * {@link #open(ResourceLocation)} 返回调用方拥有的新流。</p>
 *
 * <p>{@link #close()} 幂等，关闭时清空缓存并拒绝后续读取。资源缺失返回空结果仅用于
 * {@link #exists(ResourceLocation)}；其余读取方法在缺失、I/O 失败、非法 UTF-8 或关闭后均抛出
 * {@link ResourceException}。</p>
 */
public final class ClasspathResourceManager implements ResourceManager {

    private final List<ResourceSource> sources;
    private final ConcurrentHashMap<ResourceLocation, CachedResource> bytesCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ResourceLocation, String> utf8Cache = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    /** 使用单个类路径来源创建管理器。 */
    public ClasspathResourceManager(ClassLoader classLoader) {
        this("classpath", classLoader);
    }

    /** 使用指定来源名称与类路径加载器创建管理器。 */
    public ClasspathResourceManager(String sourceName, ClassLoader classLoader) {
        this(List.of(new ClasspathResourceSource(sourceName, classLoader)));
    }

    /** 使用有序来源列表创建管理器；列表末尾的来源优先级最高。 */
    public ClasspathResourceManager(List<? extends ResourceSource> sources) {
        Objects.requireNonNull(sources, "sources");
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("At least one resource source is required");
        }
        this.sources = List.copyOf(sources);
    }

    /** 使用当前代码来源所在的类路径创建核心命名空间资源管理器。 */
    public static ClasspathResourceManager core() {
        ClassLoader loader = ClasspathResourceManager.class.getClassLoader();
        return new ClasspathResourceManager(
                "classpath:modvoxel-core",
                loader != null ? loader : ClassLoader.getPlatformClassLoader());
    }

    @Override
    public InputStream open(ResourceLocation location) {
        return new ByteArrayInputStream(resolve(location).bytes());
    }

    @Override
    public byte[] readBytes(ResourceLocation location) {
        return resolve(location).bytes().clone();
    }

    @Override
    public String readUtf8(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        requireOpen(location);
        String cached = utf8Cache.get(location);
        if (cached != null) {
            return cached;
        }
        CachedResource resource = resolve(location);
        String decoded;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(resource.bytes()))
                    .toString();
        } catch (CharacterCodingException failure) {
            throw new ResourceException(location, resource.source(), "Resource is not valid UTF-8", failure);
        }
        String previous = utf8Cache.putIfAbsent(location, decoded);
        return previous != null ? previous : decoded;
    }

    @Override
    public boolean exists(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        requireOpen(location);
        if (bytesCache.containsKey(location)) {
            return true;
        }
        for (int index = sources.size() - 1; index >= 0; index--) {
            ResourceSource source = sources.get(index);
            Optional<InputStream> opened;
            try {
                opened = source.open(location);
            } catch (IOException failure) {
                throw new ResourceException(location, source.name(), "Failed to open resource", failure);
            }
            if (opened.isPresent()) {
                InputStream probe = opened.get();
                try {
                    return true;
                } finally {
                    try {
                        probe.close();
                    } catch (IOException failure) {
                        throw new ResourceException(location, source.name(), "Failed to close resource probe", failure);
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            bytesCache.clear();
            utf8Cache.clear();
        }
    }

    private CachedResource resolve(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        requireOpen(location);
        CachedResource cached = bytesCache.get(location);
        if (cached != null) {
            return cached;
        }
        CachedResource loaded = load(location);
        CachedResource previous = bytesCache.putIfAbsent(location, loaded);
        return previous != null ? previous : loaded;
    }

    private CachedResource load(ResourceLocation location) {
        for (int index = sources.size() - 1; index >= 0; index--) {
            ResourceSource source = sources.get(index);
            Optional<InputStream> opened;
            try {
                opened = source.open(location);
            } catch (IOException failure) {
                throw new ResourceException(location, source.name(), "Failed to open resource", failure);
            }
            if (opened.isEmpty()) {
                continue;
            }
            try (InputStream stream = opened.get()) {
                return new CachedResource(source.name(), stream.readAllBytes());
            } catch (IOException failure) {
                throw new ResourceException(location, source.name(), "Failed to read resource", failure);
            }
        }
        throw new ResourceException(location, "sources=[" + String.join(", ", sourceNames()) + "]", "Resource not found");
    }

    private List<String> sourceNames() {
        return sources.stream().map(ResourceSource::name).toList();
    }

    private void requireOpen(ResourceLocation location) {
        if (closed.get()) {
            throw new ResourceException(location, "classpath-resource-manager", "Resource manager is closed");
        }
    }

    private record CachedResource(String source, byte[] bytes) {
    }
}
