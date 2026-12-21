package dev.modvoxel.android.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * 读取和写入存储在 {@code world.mvxw} 旁边的小客户端侧 {@code player.properties} 文件。丢失文件会产生空结果；格式错误或不一致的文件会产生空结果以及诊断警告，以便调用者可以确定性地回退到生成。
 */
public final class PlayerStateStore {

    /** 播放器状态文件格式版本。 */
    public static final int FORMAT_VERSION = 1;

    /**
     * 加载播放器的结果状态。
     *
     * @param state 当文件存在且有效时解析状态
     * @param warning 当文件存在但被拒绝时诊断消息，否则 null
     */
    public record LoadResult(Optional<PlayerState> state, String warning) {
        public LoadResult {
            Objects.requireNonNull(state, "state");
        }

        public static LoadResult missing() {
            return new LoadResult(Optional.empty(), null);
        }

        public static LoadResult loaded(PlayerState state) {
            return new LoadResult(Optional.of(Objects.requireNonNull(state, "state")), null);
        }

        public static LoadResult invalid(String warning) {
            return new LoadResult(Optional.empty(), Objects.requireNonNull(warning, "warning"));
        }
    }

    private PlayerStateStore() {
    }

    /**
     * 当文件系统支持替换移动时，自动保存 {@code state}，根据需要创建父目录。
     */
    public static void save(Path file, PlayerState state) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(state, "state");
        Path absolute = file.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Properties properties = new Properties();
        properties.setProperty("formatVersion", Integer.toString(FORMAT_VERSION));
        properties.setProperty("x", Double.toString(state.x()));
        properties.setProperty("y", Double.toString(state.y()));
        properties.setProperty("z", Double.toString(state.z()));
        properties.setProperty("yaw", Float.toString(state.yawDegrees()));
        properties.setProperty("pitch", Float.toString(state.pitchDegrees()));
        properties.setProperty("selectedSlot", Integer.toString(state.selectedSlot()));
        properties.setProperty("flying", Boolean.toString(state.flying()));
        properties.setProperty("timeOfDay", Float.toString(state.timeOfDay()));

        Path temp = absolute.resolveSibling(absolute.getFileName().toString() + ".tmp");
        try (OutputStream output = Files.newOutputStream(temp)) {
            properties.store(output, "ModVoxel Android player state");
        }
        try {
            Files.move(temp, absolute,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** 从 {@code file} 加载玩家状态；丢失文件不是错误。 */
    public static LoadResult load(Path file) {
        Objects.requireNonNull(file, "file");
        if (!Files.exists(file)) {
            return LoadResult.missing();
        }
        if (!Files.isRegularFile(file)) {
            return LoadResult.invalid("Ignoring player state path that is not a file: " + file.toAbsolutePath());
        }
        try (InputStream input = Files.newInputStream(file)) {
            Properties properties = new Properties();
            properties.load(input);
            int version = parseInt(properties, "formatVersion");
            if (version != FORMAT_VERSION) {
                throw new IllegalArgumentException("unsupported formatVersion " + version);
            }
            double x = parseFiniteDouble(properties, "x");
            double y = parseFiniteDouble(properties, "y");
            double z = parseFiniteDouble(properties, "z");
            float yaw = parseFiniteFloat(properties, "yaw");
            float pitch = parseFiniteFloat(properties, "pitch");
            int selectedSlot = parseInt(properties, "selectedSlot");
            boolean flying = parseBoolean(properties, "flying");
            float timeOfDay = parseFiniteFloat(properties, "timeOfDay");
            return LoadResult.loaded(new PlayerState(x, y, z, yaw, pitch, selectedSlot, flying, timeOfDay));
        } catch (IOException | RuntimeException failure) {
            String message = failure.getMessage();
            if (message == null || message.trim().isEmpty()) {
                message = failure.getClass().getSimpleName();
            }
            return LoadResult.invalid(
                    "Ignoring invalid player state " + file.toAbsolutePath() + ": " + message);
        }
    }

    private static String require(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("missing property '" + key + "'");
        }
        return value.trim();
    }

    private static int parseInt(Properties properties, String key) {
        try {
            return Integer.parseInt(require(properties, key));
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("property '" + key + "' is not an integer: " + properties.getProperty(key));
        }
    }

    private static double parseFiniteDouble(Properties properties, String key) {
        double value;
        try {
            value = Double.parseDouble(require(properties, key));
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("property '" + key + "' is not a number: " + properties.getProperty(key));
        }
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("property '" + key + "' must be finite");
        }
        return value;
    }

    private static float parseFiniteFloat(Properties properties, String key) {
        float value;
        try {
            value = Float.parseFloat(require(properties, key));
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("property '" + key + "' is not a number: " + properties.getProperty(key));
        }
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException("property '" + key + "' must be finite");
        }
        return value;
    }

    private static boolean parseBoolean(Properties properties, String key) {
        String value = require(properties, key);
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw new IllegalArgumentException("property '" + key + "' is not a boolean: " + value);
    }
}
