package dev.modvoxel.network.server;

import java.nio.file.Path;
import java.util.Objects;

/**
 * {@link DedicatedServer} 的不可变配置。
 *
 * @param bindHost 绑定的接口地址
 * @param port TCP 端口；0 向操作系统请求临时端口
 * @param modsDirectory 扫描目录中是否有模组 jars/exploded 模组
 * @param seed 世界生成种子
 * @param saveFile 可选的 MVXW 保存停止时写入的文件；{@code null} 禁用保存
 * @param maxPlayers 最大登录玩家数
 * @param chunkRadius 区块区块中每个玩家周围的流半径（0.。{@value #MAX_CHUNK_RADIUS}）
 * @param motd 服务端状态响应中显示的描述
 * @param keepaliveIntervalMillis 保活请求之间的间隔
 * @param keepaliveTimeoutMillis 客户端断开连接后空闲超时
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
        long keepaliveTimeoutMillis) {

    /** 可配置区块流半径的上限。 */
    public static final int MAX_CHUNK_RADIUS = 8;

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
        if (motd == null || motd.length() > dev.modvoxel.network.protocol.Protocol.MAX_MOTD_LENGTH) {
            throw new IllegalArgumentException(
                    "motd must not be null and at most " + dev.modvoxel.network.protocol.Protocol.MAX_MOTD_LENGTH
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
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 具有环回安全默认值的可变构建器。 */
    public static final class Builder {
        private String bindHost = "127.0.0.1";
        private int port = 25565;
        private Path modsDirectory = Path.of("mods");
        private long seed;
        private Path saveFile;
        private int maxPlayers = 16;
        private int chunkRadius = 4;
        private String motd = "ModVoxel dedicated server";
        private long keepaliveIntervalMillis = 5000;
        private long keepaliveTimeoutMillis = 30000;

        private Builder() {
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

        public ServerConfig build() {
            return new ServerConfig(
                    bindHost, port, modsDirectory, seed, saveFile, maxPlayers, chunkRadius, motd,
                    keepaliveIntervalMillis, keepaliveTimeoutMillis);
        }
    }
}
