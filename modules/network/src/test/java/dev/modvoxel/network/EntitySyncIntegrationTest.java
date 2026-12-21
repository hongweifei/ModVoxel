package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.action.BlockBreakEvent;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.client.BlockEditOutcome;
import dev.modvoxel.network.client.ChatEntry;
import dev.modvoxel.network.client.ClientListener;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.LoginRejectedException;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.OpenContainer;
import dev.modvoxel.network.client.RemoteEntity;
import dev.modvoxel.network.client.RemotePlayer;
import dev.modvoxel.network.client.ServerStatus;
import dev.modvoxel.network.client.SurvivalState;
import dev.modvoxel.network.protocol.BlockEditAction;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.ContentFingerprint;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.PacketCodec;
import dev.modvoxel.network.protocol.PacketIds;
import dev.modvoxel.network.protocol.PacketWriter;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.server.DedicatedServer;
import dev.modvoxel.network.server.PlayerSnapshot;
import dev.modvoxel.network.server.PlayerSurvival;
import dev.modvoxel.network.server.ServerConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntitySyncIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void entitySynchronizationSpawnUpdateRemoveAndVisibility() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            Item serverStone = serverItem(server, STONE);
            int itemEntityId = server.callOnServer(world -> {
                var itemType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:item"));
                int id = world.allocateEntityId();
                // 通过扫描实体方块来使用（8, 8）处的地形顶部。
                int top = world.maxYExclusive() - 1;
                for (int y = world.maxYExclusive() - 1; y >= world.minY(); y--) {
                    BlockState state = world.getBlockState(8, y, 8);
                    if (!state.equals(world.emptyState()) && state.block().settings().solid()) {
                        top = y;
                        break;
                    }
                }
                double y = top + 4.0;
                world.addEntity(new ItemEntity(id, itemType, new Vec3(11.5, y, 8.5),
                        ItemStack.of(serverStone, 3)));
                return id;
            });
            RecordingListener events = new RecordingListener();
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), events);
            alice.await(snapshot -> snapshot.survival() != null && snapshot.inventory().size() == 36,
                    Duration.ofSeconds(10));
            ClientState withEntity = alice.await(snapshot -> {
                RemoteEntity entity = snapshot.entities().get(itemEntityId);
                return entity != null && entity.itemCount() == 3;
            }, Duration.ofSeconds(10));
            RemoteEntity itemEntity = withEntity.entities().get(itemEntityId);
            assertEquals(ResourceLocation.parse("modvoxel.base:item"), itemEntity.entityType());
            assertTrue(itemEntity.isItemEntity());
            assertEquals(3, itemEntity.itemStack().count());
            assertEquals(1.0, itemEntity.health());
            assertTrue(events.await(listener -> listener.spawnedEntities.containsKey(itemEntityId),
                    Duration.ofSeconds(10)));

            // 显式的服务端位置变化会产生确定性的实体更新。
            server.callOnServer(world -> {
                ItemEntity entity = (ItemEntity) world.entity(itemEntityId).orElseThrow();
                Vec3 position = entity.position();
                entity.setPosition(new Vec3(12.5, position.y(), position.z()));
                return null;
            });
            alice.await(snapshot -> {
                RemoteEntity entity = snapshot.entities().get(itemEntityId);
                return entity != null && entity.x() == 12.5;
            }, Duration.ofSeconds(10));
            assertTrue(events.await(listener -> listener.updatedEntities.containsKey(itemEntityId),
                    Duration.ofSeconds(10)));

            // 物品计数更改作为实体更新传播。
            server.callOnServer(world -> {
                ItemEntity entity = (ItemEntity) world.entity(itemEntityId).orElseThrow();
                entity.setStack(ItemStack.of(serverStone, 1));
                return null;
            });
            alice.await(snapshot -> {
                RemoteEntity entity = snapshot.entities().get(itemEntityId);
                return entity != null && entity.itemCount() == 1;
            }, Duration.ofSeconds(10));

            // 通用实体生成，更新和显式删除。
            int otherId = server.callOnServer(world -> {
                var frostType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.deepfreeze:frostbite"));
                int id = world.allocateEntityId();
                world.addEntity(new Entity(id, frostType, new Vec3(9.5, world.dimension().settings().seaLevel() + 10, 8.5)));
                return id;
            });
            alice.await(snapshot -> snapshot.entities().containsKey(otherId), Duration.ofSeconds(10));
            double halfHealth = server.callOnServer(world -> {
                Entity entity = world.entity(otherId).orElseThrow();
                double half = entity.maxHealth() / 2.0;
                entity.setHealth(half);
                entity.setPosition(new Vec3(10.5, entity.position().y(), 9.5));
                return half;
            });
            alice.await(snapshot -> {
                RemoteEntity entity = snapshot.entities().get(otherId);
                return entity != null && Math.abs(entity.health() - halfHealth) < 1.0e-9
                        && entity.x() == 10.5 && entity.z() == 9.5;
            }, Duration.ofSeconds(10));
            assertTrue(events.await(listener -> listener.updatedEntities.containsKey(otherId),
                    Duration.ofSeconds(10)));
            server.callOnServer(world -> world.removeEntity(otherId));
            alice.await(snapshot -> !snapshot.entities().containsKey(otherId), Duration.ofSeconds(10));
            assertTrue(events.await(listener -> listener.removedEntities.containsKey(otherId),
                    Duration.ofSeconds(10)));

            // 超过 128 方块会将实体删除为超出范围；向后移动会重生它。
            alice.sendMove(200.5, alice.state().spawnY(), 200.5, 0.0f, 0.0f);
            alice.await(snapshot -> !snapshot.entities().containsKey(itemEntityId), Duration.ofSeconds(10));
            assertTrue(events.await(listener -> listener.removedEntities.containsKey(itemEntityId),
                    Duration.ofSeconds(10)));
            alice.sendMove(8.5, alice.state().spawnY(), 8.5, 0.0f, 0.0f);
            alice.await(snapshot -> snapshot.entities().containsKey(itemEntityId), Duration.ofSeconds(10));

            alice.close();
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
