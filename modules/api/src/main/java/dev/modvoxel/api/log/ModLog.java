package dev.modvoxel.api.log;

import java.util.Objects;

/**
 * 平台中立的日志门面暴露于模组并由加载器和运行时使用。
 *
 * <p>消息使用以下形式的索引占位符：<code>{0}</code>、<code>{1}</code>、……；文字大括号写为双大括号（<code>{{</code> 和 <code>}}</code>）。格式有意严格：格式错误的大括号、缺少参数和未使用的参数会从 {@link #format(String, Object...)} 抛出
 * {@link IllegalArgumentException}。实现应在格式化之前检查 {@link #isEnabled(Level)}，以避免对禁用级别进行工作。</p>
 *
 * <p>共享的运行时模块仅依赖于该接口。平台主机（例如 Android 应用程序或桌面启动器）可以提供由平台记录器支持的自己的实现。</p>
 */
public interface ModLog {

    /**
     * 日志严重性从最严重（{@link #ERROR}）到最详细（{@link #TRACE}）排序。
     */
    enum Level {
        ERROR(1),
        WARN(2),
        INFO(3),
        DEBUG(4),
        TRACE(5);

        private final int verbosity;

        Level(int verbosity) {
            this.verbosity = verbosity;
        }

        /**
         * 值越高则越详细。配置为 {@code minimumLevel} 的记录器在 {@code this.verbosity() <= minimumLevel.verbosity()} 时接受此级别。
         */
        public int verbosity() {
            return verbosity;
        }

        /** 当具有给定阈值的记录器应发出此级别时，返回 true。 */
        public boolean isEnabledBy(Level minimumLevel) {
            Objects.requireNonNull(minimumLevel, "minimumLevel");
            return verbosity <= minimumLevel.verbosity;
        }
    }

    /** 稳定的记录器名称，例如 {@code dev.modvoxel.loader} 或 {@code modvoxel.mod.<id>}。 */
    String name();

    /** 如果 {@link #log(Level, String, Object...)} 将在给定级别发射，则返回 true。 */
    boolean isEnabled(Level level);

    /**
     * 记录一封格式化消息。
     *
     * @param level 非 null 严重程度
     * @param message 非 null 占位符模式
     * @param args 占位符参数；可能为空但不是 null
     */
    void log(Level level, String message, Object... args);

    default void error(String message, Object... args) {
        if (isEnabled(Level.ERROR)) {
            log(Level.ERROR, message, args);
        }
    }

    default void warn(String message, Object... args) {
        if (isEnabled(Level.WARN)) {
            log(Level.WARN, message, args);
        }
    }

    default void info(String message, Object... args) {
        if (isEnabled(Level.INFO)) {
            log(Level.INFO, message, args);
        }
    }

    default void debug(String message, Object... args) {
        if (isEnabled(Level.DEBUG)) {
            log(Level.DEBUG, message, args);
        }
    }

    default void trace(String message, Object... args) {
        if (isEnabled(Level.TRACE)) {
            log(Level.TRACE, message, args);
        }
    }

    /**
     * 设置严格的 {@code {0}} 样式占位符模式的格式。
     *
     * @throws NullPointerException 如果模式或参数数组是 null
     * @throws IllegalArgumentException 如果大括号格式错误，则占位符索引无效或
     * 超出范围，或者参数未被任何占位符引用
     */
    static String format(String pattern, Object... args) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(args, "args");
        StringBuilder result = new StringBuilder(pattern.length() + 16);
        boolean[] referenced = new boolean[args.length];
        int index = 0;
        while (index < pattern.length()) {
            char current = pattern.charAt(index);
            if (current == '{') {
                if (index + 1 < pattern.length() && pattern.charAt(index + 1) == '{') {
                    result.append('{');
                    index += 2;
                    continue;
                }
                int close = pattern.indexOf('}', index + 1);
                if (close < 0) {
                    throw new IllegalArgumentException("Unclosed placeholder in log message: " + pattern);
                }
                String digits = pattern.substring(index + 1, close);
                if (digits.isEmpty()) {
                    throw new IllegalArgumentException("Empty placeholder in log message: " + pattern);
                }
                long parsedIndex = 0L;
                for (int digitIndex = 0; digitIndex < digits.length(); digitIndex++) {
                    char digit = digits.charAt(digitIndex);
                    if (digit < '0' || digit > '9') {
                        throw new IllegalArgumentException(
                                "Invalid placeholder '{" + digits + "}' in log message: " + pattern);
                    }
                    parsedIndex = parsedIndex * 10L + (digit - '0');
                    if (parsedIndex > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException(
                                "Placeholder index overflows in log message: " + pattern);
                    }
                }
                int argumentIndex = (int) parsedIndex;
                if (argumentIndex >= args.length) {
                    throw new IllegalArgumentException(
                            "Log placeholder {" + argumentIndex + "} has no argument (provided "
                                    + args.length + "): " + pattern);
                }
                referenced[argumentIndex] = true;
                result.append(String.valueOf(args[argumentIndex]));
                index = close + 1;
            } else if (current == '}') {
                if (index + 1 < pattern.length() && pattern.charAt(index + 1) == '}') {
                    result.append('}');
                    index += 2;
                } else {
                    throw new IllegalArgumentException("Unmatched '}' in log message: " + pattern);
                }
            } else {
                result.append(current);
                index++;
            }
        }
        for (int argumentIndex = 0; argumentIndex < referenced.length; argumentIndex++) {
            if (!referenced[argumentIndex]) {
                throw new IllegalArgumentException(
                        "Log argument " + argumentIndex + " is not referenced by any placeholder: " + pattern);
            }
        }
        return result.toString();
    }
}
