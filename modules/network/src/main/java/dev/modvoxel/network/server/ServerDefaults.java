package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.network.protocol.Protocol;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 专用服务端默认配置的不可变快照。
 *
 * <p>默认值唯一来源于核心资源 {@code modvoxel:network/server-defaults.json}，通过
 * {@link ResourceManager} 严格读取一次并缓存。该 JSON 必须且只能包含以下字段：
 * {@code bindHost}、{@code cliBindHost}、{@code port}、{@code modsDirectory}、
 * {@code seed}、{@code maxPlayers}、{@code chunkRadius}、{@code motd}、
 * {@code keepaliveIntervalMillis}、{@code keepaliveTimeoutMillis} 和 {@code tickRate}。
 * 资源缺失、语法错误、未知字段、缺失字段、类型错误或越界值均快速失败，错误信息包含资源标识。</p>
 */
public record ServerDefaults(
        String bindHost,
        String cliBindHost,
        int port,
        Path modsDirectory,
        long seed,
        int maxPlayers,
        int chunkRadius,
        String motd,
        long keepaliveIntervalMillis,
        long keepaliveTimeoutMillis,
        int tickRate) {

    /** 默认配置资源的唯一逻辑位置。 */
    public static final ResourceLocation RESOURCE =
            ResourceLocation.parse("modvoxel:network/server-defaults.json");

    private static final List<String> FIELDS = List.of(
            "bindHost",
            "cliBindHost",
            "port",
            "modsDirectory",
            "seed",
            "maxPlayers",
            "chunkRadius",
            "motd",
            "keepaliveIntervalMillis",
            "keepaliveTimeoutMillis",
            "tickRate");

    private static final Object CACHE_LOCK = new Object();
    private static volatile ServerDefaults cached;

    public ServerDefaults {
        if (bindHost == null || bindHost.isBlank()) {
            throw new IllegalArgumentException("bindHost must not be blank");
        }
        if (cliBindHost == null || cliBindHost.isBlank()) {
            throw new IllegalArgumentException("cliBindHost must not be blank");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port must be in [0, 65535], got " + port);
        }
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        if (maxPlayers < 1 || maxPlayers > 1024) {
            throw new IllegalArgumentException("maxPlayers must be in [1, 1024], got " + maxPlayers);
        }
        if (chunkRadius < 0 || chunkRadius > ServerConfig.MAX_CHUNK_RADIUS) {
            throw new IllegalArgumentException(
                    "chunkRadius must be in [0, " + ServerConfig.MAX_CHUNK_RADIUS + "], got " + chunkRadius);
        }
        if (motd == null || motd.length() > Protocol.MAX_MOTD_LENGTH) {
            throw new IllegalArgumentException(
                    "motd must not be null and at most " + Protocol.MAX_MOTD_LENGTH + " characters");
        }
        if (keepaliveIntervalMillis < 1) {
            throw new IllegalArgumentException(
                    "keepaliveIntervalMillis must be positive, got " + keepaliveIntervalMillis);
        }
        if (keepaliveTimeoutMillis < 1) {
            throw new IllegalArgumentException(
                    "keepaliveTimeoutMillis must be positive, got " + keepaliveTimeoutMillis);
        }
        if (tickRate < ServerConfig.MIN_TICK_RATE || tickRate > ServerConfig.MAX_TICK_RATE) {
            throw new IllegalArgumentException(
                    "tickRate must be in [" + ServerConfig.MIN_TICK_RATE + ", "
                            + ServerConfig.MAX_TICK_RATE + "], got " + tickRate);
        }
    }

    /**
     * 返回进程级默认配置；首次访问时严格加载资源，之后复用同一不可变实例。
     *
     * @throws dev.modvoxel.api.resource.ResourceException 资源缺失或无法读取
     * @throws IllegalArgumentException 资源内容不符合默认配置模式
     */
    public static ServerDefaults current() {
        ServerDefaults value = cached;
        if (value == null) {
            synchronized (CACHE_LOCK) {
                value = cached;
                if (value == null) {
                    value = load(ClasspathResourceManager.core());
                    cached = value;
                }
            }
        }
        return value;
    }

    /**
     * 从指定资源管理器加载并严格校验默认配置。
     *
     * @throws dev.modvoxel.api.resource.ResourceException 资源缺失或无法读取
     * @throws IllegalArgumentException 资源语法或字段不符合要求
     */
    public static ServerDefaults load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        String text = resources.readUtf8(RESOURCE);
        Object parsed;
        try {
            parsed = StrictJson.parse(text);
        } catch (IllegalArgumentException malformed) {
            throw failure("malformed JSON: " + malformed.getMessage(), malformed);
        }
        if (!(parsed instanceof Map<?, ?> rawObject)) {
            throw failure("root must be a JSON object", null);
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> object = (Map<String, Object>) rawObject;
        for (String key : object.keySet()) {
            if (!FIELDS.contains(key)) {
                throw failure("unknown field '" + key + "'", null);
            }
        }
        for (String field : FIELDS) {
            if (!object.containsKey(field)) {
                throw failure("missing required field '" + field + "'", null);
            }
        }
        String bindHost = nonBlankString(object, "bindHost");
        String cliBindHost = nonBlankString(object, "cliBindHost");
        int port = intInRange(object, "port", 0, 65535);
        Path modsDirectory = path(object, "modsDirectory");
        long seed = integer(object, "seed");
        int maxPlayers = intInRange(object, "maxPlayers", 1, 1024);
        int chunkRadius = intInRange(object, "chunkRadius", 0, ServerConfig.MAX_CHUNK_RADIUS);
        String motd = string(object, "motd");
        if (motd.length() > Protocol.MAX_MOTD_LENGTH) {
            throw failure(
                    "field 'motd' must be at most " + Protocol.MAX_MOTD_LENGTH + " characters", null);
        }
        long keepaliveIntervalMillis = positiveLong(object, "keepaliveIntervalMillis");
        long keepaliveTimeoutMillis = positiveLong(object, "keepaliveTimeoutMillis");
        int tickRate = intInRange(
                object, "tickRate", ServerConfig.MIN_TICK_RATE, ServerConfig.MAX_TICK_RATE);
        try {
            return new ServerDefaults(
                    bindHost,
                    cliBindHost,
                    port,
                    modsDirectory,
                    seed,
                    maxPlayers,
                    chunkRadius,
                    motd,
                    keepaliveIntervalMillis,
                    keepaliveTimeoutMillis,
                    tickRate);
        } catch (IllegalArgumentException invalid) {
            throw failure(invalid.getMessage(), invalid);
        }
    }

    private static String string(Map<String, Object> object, String field) {
        Object value = object.get(field);
        if (!(value instanceof String text)) {
            throw failure("field '" + field + "' must be a string", null);
        }
        return text;
    }

    private static String nonBlankString(Map<String, Object> object, String field) {
        String value = string(object, field);
        if (value.isBlank()) {
            throw failure("field '" + field + "' must not be blank", null);
        }
        return value;
    }

    private static Path path(Map<String, Object> object, String field) {
        String value = nonBlankString(object, field);
        try {
            return Path.of(value);
        } catch (InvalidPathException invalid) {
            throw failure("field '" + field + "' is not a valid path: " + invalid.getMessage(), invalid);
        }
    }

    private static long integer(Map<String, Object> object, String field) {
        Object value = object.get(field);
        if (!(value instanceof Long number)) {
            throw failure("field '" + field + "' must be an integer", null);
        }
        return number;
    }

    private static int intInRange(
            Map<String, Object> object, String field, int minimum, int maximum) {
        long value = integer(object, field);
        if (value < minimum || value > maximum) {
            throw failure(
                    "field '" + field + "' must be in [" + minimum + ", " + maximum + "], got " + value,
                    null);
        }
        return (int) value;
    }

    private static long positiveLong(Map<String, Object> object, String field) {
        long value = integer(object, field);
        if (value < 1) {
            throw failure("field '" + field + "' must be positive, got " + value, null);
        }
        return value;
    }

    private static IllegalArgumentException failure(String detail, Throwable cause) {
        String message = RESOURCE + ": " + detail;
        return cause == null
                ? new IllegalArgumentException(message)
                : new IllegalArgumentException(message, cause);
    }
}
