package dev.modvoxel.api.log;

import java.io.PrintStream;
import java.util.Objects;

/**
 * 平台中立的记录器工厂。默认实现将格式化行写入 {@link PrintStream}（默认为 {@code System.err}），并且可以安全地在 Android 和桌面 JVM 上使用，无需任何平台日志记录依赖性。
 */
public final class ModLogs {

    private ModLogs() {
    }

    /** 返回一个由 stderr 支持的工厂，其最低级别为 {@link ModLog.Level#INFO}。 */
    public static ModLogFactory stderrFactory() {
        return stderrFactory(ModLog.Level.INFO);
    }

    /** 返回具有给定最低启用级别的 stderr 支持工厂。 */
    public static ModLogFactory stderrFactory(ModLog.Level minimumLevel) {
        return stderrFactory(minimumLevel, System.err);
    }

    /**
     * 返回一个以给定的最小启用级别写入提供的流的工厂。记录器未关闭该流。
     */
    public static ModLogFactory stderrFactory(ModLog.Level minimumLevel, PrintStream output) {
        Objects.requireNonNull(minimumLevel, "minimumLevel");
        Objects.requireNonNull(output, "output");
        return name -> new StreamModLog(name, minimumLevel, output);
    }

    /** 在 {@link ModLog.Level#INFO} 创建一个由 stderr 支持的记录器。 */
    public static ModLog stderr(String name) {
        return stderr(name, ModLog.Level.INFO);
    }

    /** 在给定的最低启用级别创建一个由 stderr 支持的记录器。 */
    public static ModLog stderr(String name, ModLog.Level minimumLevel) {
        return stderr(name, minimumLevel, System.err);
    }

    /** 创建一个记录器，以给定的最低启用级别写入提供的流。 */
    public static ModLog stderr(String name, ModLog.Level minimumLevel, PrintStream output) {
        return new StreamModLog(name, minimumLevel, output);
    }
}
