package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.server.DedicatedServer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkstationIntegrationTest extends NetworkIntegrationTestBase {

    private static final ResourceLocation OAK_PLANKS = ResourceLocation.parse("modvoxel.wood:oak_planks");
    private static final ResourceLocation STICK = ResourceLocation.parse("modvoxel.base:stick");
    private static final ResourceLocation CRAFTING_TABLE =
            ResourceLocation.parse("modvoxel.workstations:crafting_table");
    private static final ResourceLocation STONECUTTER =
            ResourceLocation.parse("modvoxel.workstations:stonecutter");

    @Test
    void craftingGridDragDropHotbarSwapStonecutterAndComponentSync() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            RecordingListener events = new RecordingListener();
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), events);
            long aliceId = alice.state().playerId();
            alice.await(snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                    && snapshot.survival() != null, Duration.ofSeconds(10));
            int spawnY = (int) Math.floor(alice.state().spawnY());
            BlockPos craftingPos = new BlockPos(10, spawnY, 8);
            BlockPos stonecutterPos = new BlockPos(11, spawnY, 8);
            placeBlock(server, craftingPos, CRAFTING_TABLE);
            placeBlock(server, stonecutterPos, STONECUTTER);
            Item serverPlanks = serverItem(server, OAK_PLANKS);

            // 工作台：右键/点击将两格木板放入 3x3 网格，结果槽产出 4 根木棍，Shift 批量收入玩家库存。
            alice.openContainer(craftingPos);
            ClientState opened = alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(craftingPos)
                    && snapshot.openContainer().slots().size() == 10, Duration.ofSeconds(10));
            assertEquals(CRAFTING_TABLE, opened.openContainer().blockEntityType());
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverPlanks, 2));
            alice.clickContainer(10, 0, ContainerClickMode.CLICK);
            alice.clickContainer(0, 1, ContainerClickMode.RIGHT_CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().get(0).count() == 1
                    && snapshot.openContainer().cursor().count() == 1, Duration.ofSeconds(10));
            alice.clickContainer(3, 1, ContainerClickMode.RIGHT_CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().get(9).count() == 4
                    && snapshot.openContainer().slots().get(9).item().equals(clientItem(STICK))
                    && snapshot.inventory().get(0).isEmpty(), Duration.ofSeconds(10));
            alice.clickContainer(9, 0, ContainerClickMode.SHIFT_CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().get(9).isEmpty()
                    && snapshot.inventory().stream().anyMatch(stack -> !stack.isEmpty()
                            && stack.item().equals(clientItem(STICK)) && stack.count() == 4),
                    Duration.ofSeconds(10));
            assertInventoryInSync(server, alice, aliceId);

            // 组件同步：带自定义名称的木板放入网格后关闭，仍保留组件回到玩家库存。
            ItemStack namedPlanks = ItemStack.of(serverPlanks, 1)
                    .withComponent(DataComponents.CUSTOM_NAME, "Menu Bound");
            setServerSlotAndAwait(server, alice, aliceId, 1, namedPlanks);
            alice.clickContainer(11, 0, ContainerClickMode.CLICK);
            alice.clickContainer(8, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().get(8).count() == 1, Duration.ofSeconds(10));
            alice.closeContainer();
            alice.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));
            alice.await(snapshot -> snapshot.inventory().stream().anyMatch(stack -> !stack.isEmpty()
                    && stack.item().equals(clientItem(OAK_PLANKS))
                    && stack.getComponent(DataComponents.CUSTOM_NAME).orElse("").equals("Menu Bound")),
                    Duration.ofSeconds(10));
            assertInventoryInSync(server, alice, aliceId);

            // 箱子：拖拽分配、丢弃与数字键快捷栏交换。
            BlockPos chestPos = new BlockPos(9, spawnY, 8);
            createContainer(server, chestPos, ResourceLocation.parse("modvoxel.workstations:chest"),
                    ResourceLocation.parse("modvoxel.base:chest"));
            Item serverStone = serverItem(server, STONE);
            alice.openContainer(chestPos);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(chestPos)
                    && snapshot.openContainer().slots().size() == 27, Duration.ofSeconds(10));
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverStone, 4));
            alice.clickContainer(27, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 4, Duration.ofSeconds(10));
            alice.dragContainer(0, List.of(0, 1, 2, 3));
            alice.await(snapshot -> snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().slots().get(0).count() == 1
                    && snapshot.openContainer().slots().get(1).count() == 1
                    && snapshot.openContainer().slots().get(2).count() == 1
                    && snapshot.openContainer().slots().get(3).count() == 1, Duration.ofSeconds(10));
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverStone, 2));
            alice.dropContainer(27 + 1, false);
            alice.await(snapshot -> snapshot.inventory().get(1).count() == 1, Duration.ofSeconds(10));
            alice.swapContainerHotbar(4, 1);
            alice.await(snapshot -> snapshot.openContainer().slots().get(4).count() == 1
                    && snapshot.openContainer().slots().get(4).item().equals(clientItem(STONE))
                    && snapshot.inventory().get(1).isEmpty(), Duration.ofSeconds(10));
            assertInventoryInSync(server, alice, aliceId);
            alice.closeContainer();
            alice.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));

            // 切石机：输入石头后选择第二个可用结果并取走，输入计数减少。
            List<StonecuttingResult> clientOptions = clientRuntime.world().recipes()
                    .findStonecutting(ItemStack.of(clientItem(STONE), 1));
            assertFalse(clientOptions.isEmpty(), "stone must have at least one stonecutting option");
            Item chosenItem = clientOptions.get(clientOptions.size() > 1 ? 1 : 0).result().item();
            ResourceLocation chosen = clientRuntime.registries().registry(Registries.ITEM)
                    .keyOfOrThrow(chosenItem).location();
            assertTrue(chosen != null);
            alice.openContainer(stonecutterPos);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(stonecutterPos)
                    && snapshot.openContainer().slots().size() == 2, Duration.ofSeconds(10));
            setServerSlotAndAwait(server, alice, aliceId, 2, ItemStack.of(serverStone, 2));
            alice.clickContainer(2 + 2, 0, ContainerClickMode.CLICK);
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().slots().get(1).isEmpty()
                    && snapshot.openContainer().cursor().isEmpty(), Duration.ofSeconds(10));
            alice.selectContainerResult(chosen);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().slots().get(1).isEmpty()
                    && snapshot.openContainer().slots().get(1).item().equals(clientItem(chosen)),
                    Duration.ofSeconds(10));
            alice.clickContainer(1, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && !snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().cursor().item().equals(clientItem(chosen))
                    && snapshot.openContainer().slots().get(0).count() == 1, Duration.ofSeconds(10));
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

    private static void placeBlock(DedicatedServer server, BlockPos position, ResourceLocation blockId) {
        server.callOnServer(world -> {
            Block block = world.registries().registry(Registries.BLOCK).getOrThrow(blockId);
            world.setBlockState(position, block.defaultState());
            return null;
        });
    }
}
