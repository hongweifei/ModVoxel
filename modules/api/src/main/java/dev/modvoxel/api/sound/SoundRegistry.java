package dev.modvoxel.api.sound;

import dev.modvoxel.api.ResourceLocation;

import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每运行时注册表模组提供的音频资源和程序生成器。条目以命名空间声音 ID 为键控。内置程序声音位于客户端运行时中；在 {@code modvoxel} 命名空间中注册或覆盖 id
 * 会替换相应的内置声音，而通常模组应在其自己的命名空间中注册资产。
 *
 * <p>注册是为了模组初始化；读取是线程安全的，因此音频线程可以解析源，而 UI 线程编辑设置。</p>
 */
public final class SoundRegistry {

    private final ConcurrentHashMap<ResourceLocation, SoundSource> sources = new ConcurrentHashMap<>();

    public SoundRegistry() {
    }

    /** 创建一个空的模组面向注册表（也是 {@code ModContext} 返回的默认值）。 */
    public static SoundRegistry create() {
        return new SoundRegistry();
    }

    /**
     * 在 {@code id} 下注册声源。
     *
     * @throws IllegalStateException 如果该 id 已被注册
     */
    public SoundRegistry register(ResourceLocation id, SoundSource source) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        SoundSource existing = sources.putIfAbsent(id, source);
        if (existing != null) {
            throw new IllegalStateException("Sound id already registered: " + id);
        }
        return this;
    }

    /** 在 {@code id} 下注册固定 PCM 资产。 */
    public SoundRegistry registerAsset(ResourceLocation id, PcmBuffer buffer) {
        return register(id, SoundSource.of(buffer));
    }

    /** 注册或替换声源，包括覆盖内置声音 ID。 */
    public SoundRegistry override(ResourceLocation id, SoundSource source) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        sources.put(id, source);
        return this;
    }

    /** 注册或替换固定的 PCM 资产，包括覆盖内置声音 ID。 */
    public SoundRegistry overrideAsset(ResourceLocation id, PcmBuffer buffer) {
        return override(id, SoundSource.of(buffer));
    }

    public boolean contains(ResourceLocation id) {
        return id != null && sources.containsKey(id);
    }

    public Optional<SoundSource> source(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(sources.get(id));
    }

    /** 已注册 id 的确定性排序快照。 */
    public Set<ResourceLocation> ids() {
        return Collections.unmodifiableSet(new TreeSet<>(sources.keySet()));
    }

    public int size() {
        return sources.size();
    }

    public void clear() {
        sources.clear();
    }
}
