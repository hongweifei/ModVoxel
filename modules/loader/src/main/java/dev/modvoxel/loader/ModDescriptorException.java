package dev.modvoxel.loader;

/**
 * 当 {@code modvoxel.mod.json} 描述符格式错误或违反描述符架构时抛出。
 */
public final class ModDescriptorException extends ModLoadException {

    public ModDescriptorException(String message) {
        super(message);
    }

    public ModDescriptorException(String message, Throwable cause) {
        super(message, cause);
    }
}
