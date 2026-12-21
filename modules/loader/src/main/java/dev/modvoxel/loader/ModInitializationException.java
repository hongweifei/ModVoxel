package dev.modvoxel.loader;

/**
 * 当构造或初始化模组失败，或者注册表终结失败时抛出。
 */
public final class ModInitializationException extends ModLoadException {

    private final String modId;

    public ModInitializationException(String modId, String message, Throwable cause) {
        super(message, cause);
        this.modId = modId;
    }

    public ModInitializationException(String modId, String message) {
        super(message);
        this.modId = modId;
    }

    /** 发生故障的模组的标识符，如果不是模组特定的，则为空。 */
    public String modId() {
        return modId;
    }
}
