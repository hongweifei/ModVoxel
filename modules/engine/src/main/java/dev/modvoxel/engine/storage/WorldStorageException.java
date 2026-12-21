package dev.modvoxel.engine.storage;

/**
 * 当无法保存世界或保存文件格式错误或引用缺失内容时抛出。
 */
public final class WorldStorageException extends RuntimeException {

    public WorldStorageException(String message) {
        super(message);
    }

    public WorldStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
