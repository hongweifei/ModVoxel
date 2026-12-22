package dev.modvoxel.network.server;

import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/**
 * 世界旁边写入的 Sidecar 播放器数据文件另存为 {@code <save>.players}。
 *
 * <p>文件布局（大端）：magic{@code MVPL}（0x4D56504C），格式版本 6，有效负载长度，有效负载的 32 字节 SHA-256 摘要，然后是有效负载。版本 6 在效果之后写入玩家袭击胜利次数；物品槽位携带规范化数据组件负载；有效负载编码和验证位于 {@link PlayerDataCodec}；此类拥有校验和文件信封和原子替换。</p>
 */
final class PlayerDataStore {

    static final int MAGIC = 0x4D56504C; // "MVPL"
    static final int VERSION = 6;
    static final int MAX_PLAYERS = 4096;
    static final int MAX_PAYLOAD_BYTES = 16 * 1024 * 1024;
    private static final int DIGEST_BYTES = 32;
    private static final int HEADER_BYTES = 4 + 4 + 4 + DIGEST_BYTES;

    private PlayerDataStore() {
    }

    static Path sidecarPath(Path saveFile) {
        Objects.requireNonNull(saveFile, "saveFile");
        return saveFile.resolveSibling(saveFile.getFileName().toString() + ".players");
    }

    /**
     * 针对正在运行的世界加载并验证玩家 sidecar。
     *
     * @throws IOException 如果文件已损坏、不受支持或验证失败
     */
    static Map<String, SavedPlayer> load(Path file, World world) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(world, "world");
        if (!Files.exists(file)) {
            return Map.of();
        }
        long size = Files.size(file);
        if (size > HEADER_BYTES + MAX_PAYLOAD_BYTES) {
            throw new IOException("Player data file is too large: " + size + " bytes");
        }
        if (size < HEADER_BYTES) {
            throw new IOException("Truncated player data header (" + size + " bytes)");
        }
        byte[] all = Files.readAllBytes(file);
        DataInputStream header = new DataInputStream(new ByteArrayInputStream(all));
        int magic = header.readInt();
        if (magic != MAGIC) {
            throw new IOException("Invalid player data magic 0x" + Integer.toHexString(magic));
        }
        int version = header.readInt();
        if (version != VERSION) {
            throw new IOException("Unsupported player data version " + version);
        }
        int payloadLength = header.readInt();
        if (payloadLength < 0 || payloadLength > MAX_PAYLOAD_BYTES) {
            throw new IOException("Invalid player data payload length " + payloadLength);
        }
        byte[] storedDigest = new byte[DIGEST_BYTES];
        header.readFully(storedDigest);
        if (all.length != HEADER_BYTES + payloadLength) {
            throw new IOException("Player data length mismatch: file has " + all.length
                    + " bytes, expected " + (HEADER_BYTES + payloadLength));
        }
        byte[] payload = Arrays.copyOfRange(all, HEADER_BYTES, all.length);
        byte[] actualDigest = sha256(payload);
        if (!MessageDigest.isEqual(storedDigest, actualDigest)) {
            throw new IOException("Player data checksum mismatch");
        }
        return PlayerDataCodec.decode(payload, world);
    }

    static void save(Path file, Map<String, SavedPlayer> players, RegistryAccess registries) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(players, "players");
        Objects.requireNonNull(registries, "registries");
        byte[] payloadBytes = PlayerDataCodec.encode(players, registries);
        byte[] digest = sha256(payloadBytes);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = Files.createTempFile(parent, "players-", ".tmp");
        try {
            ByteArrayOutputStream all = new ByteArrayOutputStream(HEADER_BYTES + payloadBytes.length);
            DataOutputStream header = new DataOutputStream(all);
            header.writeInt(MAGIC);
            header.writeInt(VERSION);
            header.writeInt(payloadBytes.length);
            header.write(digest);
            header.write(payloadBytes);
            header.flush();
            Files.write(temp, all.toByteArray());
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static byte[] sha256(byte[] data) throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException("SHA-256 is not available", impossible);
        }
    }
}
