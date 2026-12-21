package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.util.Objects;

/**
 * 运行时一个模组的句柄：描述符、起源、类加载句柄和生命周期状态。
 */
public final class ModContainer {

    private final ModSource source;
    private final ModClassHandle classHandle;
    private volatile ModState state = ModState.RESOLVED;
    private final Object stateLock = new Object();

    ModContainer(ModSource source, ModClassHandle classHandle) {
        this.source = Objects.requireNonNull(source, "source");
        this.classHandle = Objects.requireNonNull(classHandle, "classHandle");
    }

    public String id() {
        return source.descriptor().id();
    }

    public ModDescriptor descriptor() {
        return source.descriptor();
    }

    public ModSource source() {
        return source;
    }

    public String origin() {
        return source.origin();
    }

    /** 解析此模组入口点的类加载器（为文件模组隔离，为预加载模组共享）。 */
    public ClassLoader classLoader() {
        return classHandle.classLoader();
    }

    ModClassHandle classHandle() {
        return classHandle;
    }

    public ModState state() {
        return state;
    }

    void transition(ModState next) {
        Objects.requireNonNull(next, "next");
        synchronized (stateLock) {
            if (!isAllowed(state, next)) {
                throw new IllegalStateException(
                        "Invalid lifecycle transition for mod '" + id() + "': " + state + " -> " + next);
            }
            state = next;
        }
    }

    private static boolean isAllowed(ModState from, ModState to) {
        if (to == ModState.FAILED) {
            return from != ModState.FAILED && from != ModState.INITIALIZED;
        }
        return switch (from) {
            case DISCOVERED -> to == ModState.RESOLVED;
            case RESOLVED -> to == ModState.CONSTRUCTED;
            case CONSTRUCTED -> to == ModState.INITIALIZING;
            case INITIALIZING -> to == ModState.INITIALIZED;
            case INITIALIZED, FAILED -> false;
        };
    }
}
