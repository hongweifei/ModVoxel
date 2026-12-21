package dev.modvoxel.loader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 模组加载成功的结果。按初始化顺序保存已初始化的模组并拥有它们的类加载器。关闭结果会关闭每个模组类加载器；关闭是幂等的。
 */
public final class ModLoadResult implements AutoCloseable {

    private final List<ModContainer> mods;
    private final AtomicBoolean closed = new AtomicBoolean();

    ModLoadResult(List<ModContainer> mods) {
        this.mods = List.copyOf(Objects.requireNonNull(mods, "mods"));
    }

    /** 模组按照初始化顺序（依赖项位于依赖项之前）。 */
    public List<ModContainer> mods() {
        return mods;
    }

    public int size() {
        return mods.size();
    }

    public Optional<ModContainer> find(String modId) {
        Objects.requireNonNull(modId, "modId");
        for (ModContainer mod : mods) {
            if (mod.id().equals(modId)) {
                return Optional.of(mod);
            }
        }
        return Optional.empty();
    }

    public boolean isClosed() {
        return closed.get();
    }

    /**
     * 关闭每个模组类加载器一次。
     *
     * @throws UncheckedIOException 如果一个或多个类加载器无法关闭；额外的
     * 失败被附加为抑制的异常
     */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        IOException firstFailure = null;
        for (ModContainer mod : mods) {
            try {
                mod.classHandle().close();
            } catch (IOException failure) {
                if (firstFailure == null) {
                    firstFailure = failure;
                } else {
                    firstFailure.addSuppressed(failure);
                }
            }
        }
        if (firstFailure != null) {
            throw new UncheckedIOException("Failed to close one or more mod class loaders", firstFailure);
        }
    }
}
