package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.experience.ExperienceOrbs;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.server.DedicatedServer;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionIntegrationTest extends NetworkIntegrationTestBase {

    @Test
    void enchantingTableSpendsExperienceAndAppliesOfferOverNetwork() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), new RecordingListener());
            long aliceId = alice.state().playerId();
            ClientState online = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE,
                    Duration.ofSeconds(10));
            Vec3 spawn = new Vec3(online.spawnX(), online.spawnY(), online.spawnZ());
            server.callOnServer(world -> {
                ExperienceOrbs.spawn(world, spawn, 7);
                return null;
            });
            alice.await(snapshot -> snapshot.experienceTotal() == 7L, Duration.ofSeconds(10));
            ResourceLocation pickaxeId = itemIdByPath("diamond_pickaxe");
            ResourceLocation lapisId = itemIdByPath("lapis_lazuli");
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, pickaxeId), 1));
            setServerSlotAndAwait(server, alice, aliceId, 1,
                    ItemStack.of(serverItem(server, lapisId), 3));
            BlockPos tablePos = new BlockPos(
                    (int) Math.floor(spawn.x()) + 1, (int) Math.floor(spawn.y()),
                    (int) Math.floor(spawn.z()));
            server.callOnServer(world -> {
                world.setBlockState(tablePos, world.registries().registry(Registries.BLOCK)
                        .getOrThrow(ResourceLocation.parse("modvoxel.workstations:enchanting_table"))
                        .defaultState());
                return null;
            });
            alice.openContainer(tablePos);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(tablePos)
                    && snapshot.openContainer().slots().size() == 3, Duration.ofSeconds(10));
            alice.clickContainer(3 + 0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().cursor().item().equals(clientItem(pickaxeId)),
                    Duration.ofSeconds(10));
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().slots().get(0).isEmpty()
                    && snapshot.openContainer().slots().get(0).item().equals(clientItem(pickaxeId)),
                    Duration.ofSeconds(10));
            alice.clickContainer(3 + 1, 0, ContainerClickMode.CLICK);
            alice.clickContainer(1, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().get(1).count() == 3
                    && !snapshot.openContainer().enchantOffers().isEmpty(),
                    Duration.ofSeconds(10));
            alice.selectContainerEnchant(0);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().slots().get(2).isEmpty(),
                    Duration.ofSeconds(10));
            alice.clickContainer(2, 0, ContainerClickMode.CLICK);
            ClientState enchanted = alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().cursor().hasComponent(DataComponents.ENCHANTMENTS)
                    && snapshot.experienceLevel() == 0, Duration.ofSeconds(10));
            assertEquals(0L, enchanted.experienceTotal());
            alice.closeContainer();
            alice.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));
            assertInventoryInSync(server, alice, aliceId);
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    private static ResourceLocation itemIdByPath(String path) {
        return clientRuntime.registries().registry(Registries.ITEM).locations().stream()
                .filter(location -> location.path().equals(path))
                .sorted()
                .findFirst()
                .orElseThrow(() -> new AssertionError("No item path " + path));
    }

    @Test
    void experienceAndActiveEffectsPersistAcrossServerRestart() throws Exception {
        Path saveFile = workspace.resolve("progression-persist.mvxw");
        DedicatedServer first = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", first.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), new RecordingListener());
            long aliceId = alice.state().playerId();
            ClientState online = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE,
                    Duration.ofSeconds(10));
            Vec3 spawn = new Vec3(online.spawnX(), online.spawnY(), online.spawnZ());
            first.callOnServer(world -> {
                ExperienceOrbs.spawn(world, spawn, 7);
                return null;
            });
            alice.await(snapshot -> snapshot.experienceTotal() == 7L, Duration.ofSeconds(10));
            Item potion = serverItem(first, ResourceLocation.parse("modvoxel.base:potion"));
            ItemStack swiftness = ItemStack.of(potion, 1)
                    .withComponent(DataComponents.POTION, ResourceLocation.parse("modvoxel.base:swiftness"));
            setServerSlotAndAwait(first, alice, aliceId, 0, swiftness);
            alice.startUsingItem(0);
            alice.await(snapshot -> snapshot.effects().stream().anyMatch(effect ->
                    effect.effectId().equals(ResourceLocation.parse("modvoxel.base:speed"))),
                    Duration.ofSeconds(15));
            alice.close();
            alice = null;
        } finally {
            if (alice != null) {
                alice.close();
            }
            first.close();
        }
        DedicatedServer second = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient restored = null;
        try {
            restored = NetworkClient.connect("127.0.0.1", second.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), new RecordingListener());
            ClientState state = restored.await(snapshot ->
                    snapshot.experienceTotal() == 7L
                            && snapshot.effects().stream().anyMatch(effect ->
                                    effect.effectId().equals(ResourceLocation.parse("modvoxel.base:speed"))),
                    Duration.ofSeconds(10));
            assertEquals(7L, state.experienceTotal());
            assertEquals(1, state.experienceLevel());
        } finally {
            if (restored != null) {
                restored.close();
            }
            second.close();
        }
    }

    @Test
    void experienceOrbsSyncAndPotionDrinkThrowUpdateAuthorityState() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), new RecordingListener());
            long aliceId = alice.state().playerId();
            ClientState online = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && snapshot.survival() != null, Duration.ofSeconds(10));

            Vec3 spawn = new Vec3(online.spawnX(), online.spawnY(), online.spawnZ());
            server.callOnServer(world -> {
                ExperienceOrbs.spawn(world, spawn, 7);
                return null;
            });
            ClientState leveled = alice.await(snapshot ->
                    snapshot.experienceTotal() == 7L
                            && snapshot.experienceLevel() == 1
                            && snapshot.experienceProgress() == 0
                            && snapshot.experienceRequiredForNext() == 9,
                    Duration.ofSeconds(10));
            assertEquals(7L, leveled.experience());
            assertEquals(1, leveled.xpLevel());

            Item potion = serverItem(server, ResourceLocation.parse("modvoxel.base:potion"));
            ItemStack swiftness = ItemStack.of(potion, 1)
                    .withComponent(DataComponents.POTION, ResourceLocation.parse("modvoxel.base:swiftness"));
            setServerSlotAndAwait(server, alice, aliceId, 0, swiftness);
            alice.startUsingItem(0);
            ClientState effectState = alice.await(snapshot -> snapshot.inventory().get(0).isEmpty()
                    && snapshot.effects().stream().anyMatch(effect ->
                            effect.effectId().equals(ResourceLocation.parse("modvoxel.base:speed"))
                                    && effect.durationTicks() > 3000),
                    Duration.ofSeconds(15));
            assertTrue(effectState.effects().stream().anyMatch(effect ->
                    effect.effectId().equals(ResourceLocation.parse("modvoxel.base:speed"))));

            Item splash = serverItem(server, ResourceLocation.parse("modvoxel.base:splash_potion"));
            ItemStack splashSpeed = ItemStack.of(splash, 1)
                    .withComponent(DataComponents.POTION, ResourceLocation.parse("modvoxel.base:swiftness"));
            setServerSlotAndAwait(server, alice, aliceId, 1, splashSpeed);
            alice.throwItem(1);
            alice.await(snapshot -> snapshot.inventory().get(1).isEmpty(), Duration.ofSeconds(10));
            assertInventoryInSync(server, alice, aliceId);
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }
}
