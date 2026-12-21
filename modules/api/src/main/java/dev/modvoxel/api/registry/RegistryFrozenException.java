package dev.modvoxel.api.registry;

/**
 * 在注册表集被冻结后尝试注册或标签绑定时抛出。
 */
public final class RegistryFrozenException extends IllegalStateException {

    public RegistryFrozenException(String message) {
        super(message);
    }
}
