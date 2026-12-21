package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.menu.WorkstationMenu;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.clickNode;
import static dev.modvoxel.client.ui.UiTestSupport.draw;
import static dev.modvoxel.client.ui.UiTestSupport.host;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkstationContainerUiTest {

    @Test
    void workstationModelAndScreenUseRealMenuCraftingShiftAndCursor() {
        try (BundledModsFixture fixture = BundledModsFixture.open("workstation-ui-", 9L)) {
            var runtime = fixture.runtime();
            Block craftingBlock = runtime.registries().registry(Registries.BLOCK)
                    .getOrThrow(ResourceLocation.parse("modvoxel.workstations:crafting_table"));
            BlockPos position = new BlockPos(4, 40, 4);
            runtime.world().setBlockState(position, craftingBlock.defaultState());
            WorkstationMenu menu = WorkstationMenu.open(runtime.world(), position);
            assertEquals(10, menu.size());

            Item planks = runtime.registries().registry(Registries.ITEM)
                    .getOrThrow(ResourceLocation.parse("modvoxel.wood:oak_planks"));
            Item stick = runtime.registries().registry(Registries.ITEM)
                    .getOrThrow(ResourceLocation.parse("modvoxel.base:stick"));
            Inventory player = new Inventory(36);
            player.setStack(0, ItemStack.of(planks, 2));
            ContainerModel model = new ContainerModel(menu, player,
                    runtime.registries().registry(Registries.ITEM));
            assertTrue(model.hasWorkstationMenu());
            assertEquals(3, model.primaryColumns());
            assertTrue(model.clickPlayer(0, false, false));
            assertEquals(2, model.cursorStack().count());
            assertTrue(model.clickPrimary(0, true, false));
            assertTrue(model.clickPrimary(3, true, false));
            assertTrue(model.cursorStack().isEmpty());
            ItemStack result = model.slotStack(true, 9);
            assertEquals(stick, result.item());
            assertEquals(4, result.count());
            assertTrue(model.clickPrimary(9, false, true));
            long sticks = 0;
            for (int slot = 0; slot < player.size(); slot++) {
                if (!player.getStack(slot).isEmpty() && player.getStack(slot).item() == stick) {
                    sticks += player.getStack(slot).count();
                }
            }
            assertEquals(4, sticks);
            assertTrue(model.closeAndCollectDrops().isEmpty());

            // UI 外壳渲染所有主槽位与玩家槽位，并可通过真实槽位点击拾取光标。
            WorkstationMenu openMenu = WorkstationMenu.open(runtime.world(), position);
            openMenu.inventory().setStack(0, ItemStack.of(planks, 2));
            Inventory uiPlayer = new Inventory(36);
            ContainerModel uiModel = new ContainerModel(openMenu, uiPlayer,
                    runtime.registries().registry(Registries.ITEM));
            ContainerScreen screen = new ContainerScreen(
                    "container.title", "Block 4, 40, 4", uiModel, null, null);
            UiHost uiHost = host(1280, 720);
            uiHost.pushImmediate(screen);
            var mesh = draw(uiHost, 1280, 720);
            assertTrue(mesh.solid().vertexCount() > 100);
            for (int index = 0; index < 10; index++) {
                String id = "cslot.primary." + index;
                assertTrue(uiHost.accessibilityTree().stream().anyMatch(node -> node.id().equals(id)), id);
            }
            assertTrue(uiHost.accessibilityTree().stream()
                    .anyMatch(node -> node.id().equals("cslot.player.0")));
            clickNode(uiHost, "cslot.primary.0");
            draw(uiHost, 1280, 720);
            assertEquals(2, uiModel.cursorStack().count());
            assertFalse(uiModel.cursorStack().isEmpty());
        }
    }

    @Test
    void stonecutterScreenExposesSelectableOptions() {
        try (BundledModsFixture fixture = BundledModsFixture.open("stonecutter-ui-", 11L)) {
            var runtime = fixture.runtime();
            Block stonecutter = runtime.registries().registry(Registries.BLOCK)
                    .getOrThrow(ResourceLocation.parse("modvoxel.workstations:stonecutter"));
            BlockPos position = new BlockPos(5, 40, 5);
            runtime.world().setBlockState(position, stonecutter.defaultState());
            WorkstationMenu menu = WorkstationMenu.open(runtime.world(), position);
            Item stone = runtime.registries().registry(Registries.ITEM)
                    .getOrThrow(ResourceLocation.parse("modvoxel.stone:stone"));
            menu.inventory().setStack(0, ItemStack.of(stone, 1));
            menu.refresh();
            assertFalse(menu.stonecuttingOptions().isEmpty());
            Inventory player = new Inventory(36);
            ContainerModel model = new ContainerModel(menu, player,
                    runtime.registries().registry(Registries.ITEM));
            ContainerScreen screen = new ContainerScreen("container.title", "Block 5, 40, 5",
                    model, null, null);
            UiHost uiHost = host(1280, 720);
            uiHost.pushImmediate(screen);
            assertTrue(draw(uiHost, 1280, 720).solid().vertexCount() > 100);
            assertNotNull(uiHost.accessibilityTree().stream()
                    .filter(node -> node.role().equals("button"))
                    .findFirst()
                    .orElse(null));
        }
    }
}
