package dev.modvoxel.loader;

/**
 * 模组发现、描述符解析、依赖解析和初始化失败的基本异常。消息标识有问题的模组、来源和要求。
 */
public class ModLoadException extends RuntimeException {

    public ModLoadException(String message) {
        super(message);
    }

    public ModLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
