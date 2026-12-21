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
 * 读取和写入存储在 {@code world.mvxw} 旁边的小客户端侧 {@code player.properties} 文件。
 * 格式版本 2 保存位置、外观、模式、时间、生存/死亡状态与床重生点；缺失文件产生空结果，
 * 格式错误或字段越界会产生空结果与诊断警告。
 */
public final class PlayerStateStore {

    /** 播放器状态文件格式版本。 */
    public static final int FORMAT_VERSION = 2;

    /**
     * 加载播放器的结果状态。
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
        properties.setProperty("health", Double.toString(state.health()));
        properties.setProperty("food", Integer.toString(state.foodLevel()));
        properties.setProperty("saturation", Float.toString(state.saturation()));
        properties.setProperty("exhaustion", Float.toString(state.exhaustion()));
        properties.setProperty("airSupply", Integer.toString(state.airSupply()));
        properties.setProperty("dead", Boolean.toString(state.dead()));
        properties.setProperty("hasRespawnPoint", Boolean.toString(state.hasRespawnPoint()));
        if (state.hasRespawnPoint()) {
            properties.setProperty("respawnX", Double.toString(state.respawnX()));
            properties.setProperty("respawnY", Double.toString(state.respawnY()));
            properties.setProperty("respawnZ", Double.toString(state.respawnZ()));
        }
        Path temp = Files.createTempFile(parent, "player-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temp)) {
                properties.store(output, "ModVoxel Android player state v2");
            }
            try {
                Files.move(temp, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * 读取玩家状态；文件缺失时返回空结果和空警告。
     */
    public static LoadResult load(Path file) {
        Objects.requireNonNull(file, "file");
        if (!Files.exists(file)) {
            return LoadResult.missing();
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
            PlayerState state = parse(properties);
            return LoadResult.loaded(state);
        } catch (IOException | IllegalArgumentException failure) {
            return LoadResult.invalid(
                    "invalid player state in " + file + ": " + failure.getMessage());
        }
    }

    private static PlayerState parse(Properties properties) {
        int version = parseInt(properties, "formatVersion");
        if (version != FORMAT_VERSION) {
            throw new IllegalArgumentException(
                    "unsupported formatVersion " + version + " (expected " + FORMAT_VERSION + ")");
        }
        double x = parseFiniteDouble(properties, "x");
        double y = parseFiniteDouble(properties, "y");
        double z = parseFiniteDouble(properties, "z");
        float yaw = parseFiniteFloat(properties, "yaw");
        float pitch = parseFiniteFloat(properties, "pitch");
        int selectedSlot = parseInt(properties, "selectedSlot");
        boolean flying = parseBoolean(properties, "flying");
        float timeOfDay = parseFiniteFloat(properties, "timeOfDay");
        double health = parseFiniteDouble(properties, "health");
        int food = parseInt(properties, "food");
        float saturation = parseFiniteFloat(properties, "saturation");
        float exhaustion = parseFiniteFloat(properties, "exhaustion");
        int airSupply = parseInt(properties, "airSupply");
        boolean dead = parseBoolean(properties, "dead");
        boolean hasRespawnPoint = parseBoolean(properties, "hasRespawnPoint");
        double respawnX = hasRespawnPoint ? parseFiniteDouble(properties, "respawnX") : 0.0;
        double respawnY = hasRespawnPoint ? parseFiniteDouble(properties, "respawnY") : 0.0;
        double respawnZ = hasRespawnPoint ? parseFiniteDouble(properties, "respawnZ") : 0.0;
        return new PlayerState(
                x,
                y,
                z,
                yaw,
                pitch,
                selectedSlot,
                flying,
                timeOfDay,
                health,
                food,
                saturation,
                exhaustion,
                airSupply,
                dead,
                hasRespawnPoint,
                respawnX,
                respawnY,
                respawnZ);
    }

    private static String require(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("missing property '" + key + "'");
        }
        return value;
    }

    private static int parseInt(Properties properties, String key) {
        try {
            return Integer.parseInt(require(properties, key));
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException(
                    "property '" + key + "' is not an integer: " + properties.getProperty(key), invalid);
        }
    }

    private static double parseFiniteDouble(Properties properties, String key) {
        double value;
        try {
            value = Double.parseDouble(require(properties, key));
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException(
                    "property '" + key + "' is not a number: " + properties.getProperty(key), invalid);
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
            throw new IllegalArgumentException(
                    "property '" + key + "' is not a number: " + properties.getProperty(key), invalid);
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
