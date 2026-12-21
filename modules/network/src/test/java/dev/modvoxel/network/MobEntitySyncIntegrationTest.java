package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.RemoteEntity;
import dev.modvoxel.network.server.DedicatedServer;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobEntitySyncIntegrationTest extends NetworkIntegrationTestBase {

    @Test
    void spawnedBaseMobIsVisibleToClientAndRemovedAfterDeath() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            int zombieId = server.callOnServer(world -> {
                var zombieType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:zombie"));
                int top = world.maxYExclusive() - 1;
                for (int y = world.maxYExclusive() - 1; y >= world.minY(); y--) {
                    BlockState state = world.getBlockState(8, y, 8);
                    if (!state.equals(world.emptyState()) && state.block().settings().solid()) {
                        top = y;
                        break;
                    }
                }
                Entity zombie = world.spawnEntity(zombieType, new Vec3(8.5, top + 1.0, 8.5)).orElseThrow();
                return zombie.id();
            });
            RecordingListener events = new RecordingListener();
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), events);
            NetworkClient connected = alice;
            connected.await(snapshot -> snapshot.survival() != null
                    && snapshot.entities().containsKey(zombieId), Duration.ofSeconds(10));
            RemoteEntity zombie = connected.state().entities().get(zombieId);
            assertEquals(ResourceLocation.parse("modvoxel.base:zombie"), zombie.entityType());
            assertEquals(20.0, zombie.health(), 1.0e-9);
            assertTrue(events.await(listener -> listener.spawnedEntities.containsKey(zombieId),
                    Duration.ofSeconds(10)));

            server.callOnServer(world -> {
                Entity target = world.entity(zombieId).orElseThrow();
                Combat.damage(world, target,
                        DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000.0);
                return null;
            });
            connected.await(snapshot -> !snapshot.entities().containsKey(zombieId), Duration.ofSeconds(10));
            assertTrue(events.await(listener -> listener.removedEntities.containsKey(zombieId),
                    Duration.ofSeconds(10)));

            connected.close();
            alice = null;
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }
}
