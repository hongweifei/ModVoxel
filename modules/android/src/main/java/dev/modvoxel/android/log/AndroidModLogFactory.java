package dev.modvoxel.android.log;

import android.util.Log;

import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;

import java.util.Objects;

/**
 * 将加载器和模组记录器（{@link ModLog}）路由到 {@code ModVoxel} logcat 标签下的 {@code android.util.Log}。调用 {@code adb shell setprop log.tag.ModVoxel DEBUG} 开启调试/跟踪输出；默认情况下会发出 info 及以上信息。
 */
public final class AndroidModLogFactory implements ModLogFactory {

    /** Logcat 标签用于每个加载程序、模组和客户端日志行。 */
    public static final String TAG = "ModVoxel";

    @Override
    public ModLog create(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Logger name must not be null or blank");
        }
        return new AndroidModLog(name);
    }

    private static int priority(ModLog.Level level) {
        return switch (Objects.requireNonNull(level, "level")) {
            case ERROR -> Log.ERROR;
            case WARN -> Log.WARN;
            case INFO -> Log.INFO;
            case DEBUG -> Log.DEBUG;
            case TRACE -> Log.VERBOSE;
        };
    }

    private static final class AndroidModLog implements ModLog {

        private final String name;

        private AndroidModLog(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public boolean isEnabled(Level level) {
            return Log.isLoggable(TAG, priority(level));
        }

        @Override
        public void log(Level level, String message, Object... args) {
            Objects.requireNonNull(level, "level");
            Objects.requireNonNull(message, "message");
            Objects.requireNonNull(args, "args");
            int priority = priority(level);
            if (!Log.isLoggable(TAG, priority)) {
                return;
            }
            Log.println(priority, TAG, "[" + name + "] " + ModLog.format(message, args));
        }
    }
}
