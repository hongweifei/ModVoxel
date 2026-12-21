package dev.modvoxel.client.ui;

import java.util.List;

/**
 * {@link WorldSelectScreen} 使用平台桥来列出、创建、加载和删除世界。桌面实现将实时 {@code GameRuntime} 世界保留到 {@code saves/} 目录中，并在加载/创建时交换运行时；测试提供内存中的双精度。
 */
public interface WorldAccess {

    /** 世界突变的结果，带有用户可呈现的消息（成功时为空）。 */
    record Result(boolean success, String message) {
        public Result {
            message = message == null ? "" : message;
        }

        public static Result ok() {
            return new Result(true, "");
        }

        public static Result ok(String message) {
            return new Result(true, message);
        }

        public static Result error(String message) {
            return new Result(false, message == null ? "" : message);
        }
    }

    /** 已保存的世界按名称确定性排序，加上未保存时的活动世界。 */
    List<WorldSave> list();

    /** 世界当前已加载到运行时中。 */
    WorldSave current();

    /** 创建一个新的世界作为活动运行时世界。 */
    Result create(String name, long seed);

    /** 将保存的世界加载为活动运行时世界。 */
    Result load(WorldSave save);

    /** 永久删除已保存的世界。 */
    Result delete(WorldSave save);

    /** 重命名已保存的世界；不支持重命名的平台会返回错误结果。 */
    default Result rename(WorldSave save, String newName) {
        return Result.error("Renaming worlds is not supported on this platform");
    }

    /** 以新名称复制已保存的世界；不受支持的平台会返回错误结果。 */
    default Result duplicate(WorldSave save, String newName) {
        return Result.error("Duplicating worlds is not supported on this platform");
    }
}
