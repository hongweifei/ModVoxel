package dev.modvoxel.network.server;

import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.app.GameRuntime;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 刻-线程拥有的播放器 sidecar 编排：在启动时加载保存的播放器，在断开连接时记录快照，并在配置时自动写入 sidecar。
 */
final class PlayerPersistence {

    private final DedicatedServer server;
    private final Map<String, SavedPlayer> savedPlayers = new HashMap<>();

    PlayerPersistence(DedicatedServer server) {
        this.server = server;
    }

    void load(GameRuntime opened) throws IOException {
        Path saveFile = server.config().saveFile();
        if (saveFile == null) {
            return;
        }
        Path playerFile = PlayerDataStore.sidecarPath(saveFile);
        if (!Files.exists(playerFile)) {
            return;
        }
        try {
            savedPlayers.clear();
            Map<String, SavedPlayer> loaded = PlayerDataStore.load(playerFile, opened.world());
            for (Map.Entry<String, SavedPlayer> entry : loaded.entrySet()) {
                try {
                    dev.modvoxel.engine.advancement.PlayerProgress probe =
                            new dev.modvoxel.engine.advancement.PlayerProgress();
                    server.advancements.restore(probe, entry.getValue().advancements());
                } catch (IllegalArgumentException invalid) {
                    throw new IOException("Invalid advancement progress for '" + entry.getKey()
                            + "': " + invalid.getMessage(), invalid);
                }
            }
            savedPlayers.putAll(loaded);
        } catch (IOException failure) {
            throw new IOException(
                    "Failed to load player data from " + playerFile + ": " + failure.getMessage(), failure);
        }
    }

    SavedPlayer takeSaved(String username) {
        return savedPlayers.remove(PlayerNames.normalize(username));
    }

    void record(ClientSession session) {
        if (server.config().saveFile() == null) {
            return;
        }
        savedPlayers.put(PlayerNames.normalize(session.username), snapshot(session));
        writeFile();
    }

    void recordForShutdown(ClientSession session) {
        if (server.config().saveFile() != null) {
            savedPlayers.put(PlayerNames.normalize(session.username), snapshot(session));
        }
    }

    void save(RegistryAccess registries) throws IOException {
        Path saveFile = server.config().saveFile();
        if (saveFile == null) {
            return;
        }
        PlayerDataStore.save(PlayerDataStore.sidecarPath(saveFile), savedPlayers, registries);
    }

    Path sidecarPath() {
        Path saveFile = server.config().saveFile();
        return saveFile == null ? null : PlayerDataStore.sidecarPath(saveFile);
    }

    private SavedPlayer snapshot(ClientSession session) {
        return new SavedPlayer(
                session.x, session.y, session.z, session.yaw, session.pitch, session.heldSlot,
                session.inventory.snapshot(), Map.copyOf(session.equipment), session.currentSurvival(),
                session.currentRespawnPoint(), session.advancements.snapshot(),
                session.experience, Map.copyOf(session.effects), session.raidsWon);
    }

    private void writeFile() {
        Path saveFile = server.config().saveFile();
        GameRuntime current = server.runtime;
        if (saveFile == null || current == null) {
            return;
        }
        try {
            PlayerDataStore.save(
                    PlayerDataStore.sidecarPath(saveFile), savedPlayers, current.registries());
        } catch (IOException failure) {
            server.log("Failed to save player data: " + failure.getMessage());
        }
    }
}
