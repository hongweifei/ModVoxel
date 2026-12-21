package dev.modvoxel.client.ui;

/**
 * 世界-选择界面中显示的一个已保存或活动世界的不可变摘要。
 *
 * @param name 保存名称（文件基本名称）
 * @param seed 世界种子
 * @param sizeBytes 保存大小（以字节为单位），当活动世界尚未写入时为 0
 * @param current 这是否是活动的运行时世界
 * @param lastModifiedEpochMillis 以纪元毫秒保存文件修改时间，未知时为 0
 * @param mode 可选的世界模式标签；当平台没有模式概念时为空
 */
public record WorldSave(
        String name,
        long seed,
        long sizeBytes,
        boolean current,
        long lastModifiedEpochMillis,
        String mode) {

    public WorldSave(String name, long seed, long sizeBytes, boolean current) {
        this(name, seed, sizeBytes, current, 0L, "");
    }

    public WorldSave {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("World name must not be blank");
        }
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("World size must not be negative");
        }
        if (lastModifiedEpochMillis < 0) {
            throw new IllegalArgumentException("World modification time must not be negative");
        }
        mode = mode == null ? "" : mode;
    }
}
