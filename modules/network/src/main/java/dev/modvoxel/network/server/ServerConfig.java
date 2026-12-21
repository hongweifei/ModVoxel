package dev.modvoxel.network.server;

import dev.modvoxel.network.protocol.Protocol;

import java.nio.file.Path;
import java.util.Objects;

/**
 * {@link DedicatedServer} 的不可变配置。
 *
 * <p>构建器默认值来自 {@link ServerDefaults} 加载的
 * {@code modvoxel:network/server-defaults.json}，显式调用构建器方法可覆盖任意字段。</p>
 *
 * @param bindHost 绑定的接口地址
 * @param port TCP 端口；0 向操作系统请求临时端口
 * @param modsDirectory 扫描目录中是否有模组 jars/exploded 模组
 * @param seed 世界生成种子
 * @param saveFile 可选的 MVXW 保存停止时写入的文件；{@code null} 禁用保存
 * @param maxPlayers 最大登录玩家数
 * @param chunkRadius 每个玩家周围区块流式半径（0..{@value #MAX_CHUNK_RADIUS}）
 * @param motd 服务端状态响应中显示的描述
 * @param keepaliveIntervalMillis 保活请求之间的间隔
 * @param keepaliveTimeoutMillis 服务端断开空闲客户端前的超时时间
 * @param tickRate 固定服务端刻频率（每秒刻数）
 */
public record ServerConfig(
        String bindHost,
        int port,
        Path modsDirectory,
        long seed,
        Path saveFile,
        int maxPlayers,
        int chunkRadius,
        String motd,
        long keepaliveIntervalMillis,
        long keepaliveTimeoutMillis,
        int tickRate) {

    /** 可配置区块流半径的上限。 */
    public static final int MAX_CHUNK_RADIUS = 8;

    /** 可配置刻频率的下限。 */
    public static final int MIN_TICK_RATE = 1;

    /** 可配置刻频率的上限。 */
    public static final int MAX_TICK_RATE = 1000;

    public ServerConfig {
        if (bindHost == null || bindHost.isBlank()) {
            throw new IllegalArgumentException("bindHost must not be blank");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port must be in [0, 65535], got " + port);
        }
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        if (saveFile != null && saveFile.toString().isBlank()) {
            throw new IllegalArgumentException("saveFile must not be blank when present");
        }
        if (maxPlayers < 1 || maxPlayers > 1024) {
            throw new IllegalArgumentException("maxPlayers must be in [1, 1024], got " + maxPlayers);
        }
        if (chunkRadius < 0 || chunkRadius > MAX_CHUNK_RADIUS) {
            throw new IllegalArgumentException(
                    "chunkRadius must be in [0, " + MAX_CHUNK_RADIUS + "], got " + chunkRadius);
        }
        if (motd == null || motd.length() > Protocol.MAX_MOTD_LENGTH) {
            throw new IllegalArgumentException(
                    "motd must not be null and at most " + Protocol.MAX_MOTD_LENGTH
                            + " characters");
        }
        if (keepaliveIntervalMillis < 1) {
            throw new IllegalArgumentException(
                    "keepaliveIntervalMillis must be positive, got " + keepaliveIntervalMillis);
        }
        if (keepaliveTimeoutMillis < 1) {
            throw new IllegalArgumentException(
                    "keepaliveTimeoutMillis must be positive, got " + keepaliveTimeoutMillis);
        }
        if (tickRate < MIN_TICK_RATE || tickRate > MAX_TICK_RATE) {
            throw new IllegalArgumentException(
                    "tickRate must be in [" + MIN_TICK_RATE + ", " + MAX_TICK_RATE + "], got "
                            + tickRate);
        }
    }

    /** 单个服务端刻对应的纳秒周期。 */
    public long tickNanos() {
        return 1_000_000_000L / tickRate;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 以资源默认值初始化、可逐项覆盖的配置构建器。 */
    public static final class Builder {
        private String bindHost;
        private int port;
        private Path modsDirectory;
        private long seed;
        private Path saveFile;
        private int maxPlayers;
        private int chunkRadius;
        private String motd;
        private long keepaliveIntervalMillis;
        private long keepaliveTimeoutMillis;
        private int tickRate;

        private Builder() {
            ServerDefaults defaults = ServerDefaults.current();
            bindHost = defaults.bindHost();
            port = defaults.port();
            modsDirectory = defaults.modsDirectory();
            seed = defaults.seed();
            maxPlayers = defaults.maxPlayers();
            chunkRadius = defaults.chunkRadius();
            motd = defaults.motd();
            keepaliveIntervalMillis = defaults.keepaliveIntervalMillis();
            keepaliveTimeoutMillis = defaults.keepaliveTimeoutMillis();
            tickRate = defaults.tickRate();
        }

        public Builder bindHost(String value) {
            this.bindHost = value;
            return this;
        }

        public Builder port(int value) {
            this.port = value;
            return this;
        }

        public Builder modsDirectory(Path value) {
            this.modsDirectory = value;
            return this;
        }

        public Builder seed(long value) {
            this.seed = value;
            return this;
        }

        public Builder saveFile(Path value) {
            this.saveFile = value;
            return this;
        }

        public Builder maxPlayers(int value) {
            this.maxPlayers = value;
            return this;
        }

        public Builder chunkRadius(int value) {
            this.chunkRadius = value;
            return this;
        }

        public Builder motd(String value) {
            this.motd = value;
            return this;
        }

        public Builder keepaliveIntervalMillis(long value) {
            this.keepaliveIntervalMillis = value;
            return this;
        }

        public Builder keepaliveTimeoutMillis(long value) {
            this.keepaliveTimeoutMillis = value;
            return this;
        }

        public Builder tickRate(int value) {
            this.tickRate = value;
            return this;
        }

        public ServerConfig build() {
            return new ServerConfig(
                    bindHost, port, modsDirectory, seed, saveFile, maxPlayers, chunkRadius, motd,
                    keepaliveIntervalMillis, keepaliveTimeoutMillis, tickRate);
        }
    }
}
