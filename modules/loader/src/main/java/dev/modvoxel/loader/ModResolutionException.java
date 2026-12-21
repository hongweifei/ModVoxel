package dev.modvoxel.loader;

/**
 * 当模组无法解析时抛出：重复的 id、缺失或不兼容的依赖项或依赖项循环。
 */
public final class ModResolutionException extends ModLoadException {

    public ModResolutionException(String message) {
        super(message);
    }
}
