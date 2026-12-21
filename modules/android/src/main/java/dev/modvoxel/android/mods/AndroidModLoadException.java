package dev.modvoxel.android.mods;

/**
 * 针对格式错误或无法使用的 Android 运行时模组包的专用快速失败异常。消息总是命名包（存档或分解目录）和原因。
 */
public final class AndroidModLoadException extends RuntimeException {

    public AndroidModLoadException(String message) {
        super(message);
    }

    public AndroidModLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
