package dev.modvoxel.api.log;

import java.io.PrintStream;
import java.util.Objects;

/**
 * {@link ModLogs} 工厂使用流支持的 {@link ModLog}。每个发出的记录写入一个格式化行；该流由主机提供，并且永远不会被该记录器关闭。
 */
final class StreamModLog implements ModLog {

    private final String name;
    private final Level minimumLevel;
    private final PrintStream output;

    StreamModLog(String name, Level minimumLevel, PrintStream output) {
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Logger name must not be blank");
        }
        this.name = name;
        this.minimumLevel = Objects.requireNonNull(minimumLevel, "minimumLevel");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public boolean isEnabled(Level level) {
        return Objects.requireNonNull(level, "level").isEnabledBy(minimumLevel);
    }

    @Override
    public void log(Level level, String message, Object... args) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(args, "args");
        if (!level.isEnabledBy(minimumLevel)) {
            return;
        }
        output.println("[" + level + "] " + name + ": " + ModLog.format(message, args));
    }
}
