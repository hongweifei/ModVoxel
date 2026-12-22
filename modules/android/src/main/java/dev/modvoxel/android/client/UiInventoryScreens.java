package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.ui.ContainerModel;
import dev.modvoxel.client.ui.ContainerScreen;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.TradeModel;
import dev.modvoxel.client.ui.TradeScreen;
import dev.modvoxel.engine.menu.MenuOpenException;
import dev.modvoxel.engine.menu.WorkstationMenu;

/** 打开共享库存/容器界面并选择库存选项卡。 */
final class UiInventoryScreens {

    private final UiCoordinator ui;
    private final GameRenderer renderer;

    UiInventoryScreens(UiCoordinator ui, GameRenderer renderer) {
        this.ui = ui;
        this.renderer = renderer;
    }

    void request() {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || ui.uiHost.topScreen() != null || session.inventoryScreen == null) {
            return;
        }
        renderer.touchControls.cancel();
        AndroidPlayer player = session.player;
        if (player != null) {
            player.resetTargeting();
        }
        ui.uiHost.push(new InventoryScreenView(
                session.inventoryScreen, session.atlas, ui::onGameplayScreenClosed));
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened inventory screen");
    }

    void openWorkstation(BlockPos position) {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || ui.uiHost.topScreen() != null || session.inventoryScreen == null
                || session.runtime == null || session.player == null) {
            return;
        }
        WorkstationMenu menu;
        try {
            menu = WorkstationMenu.open(session.runtime.world(), position);
        } catch (MenuOpenException failure) {
            Log.w(GameRenderer.TAG, "Workstation menu unavailable: " + failure.getMessage());
            return;
        }
        renderer.touchControls.cancel();
        session.player.resetTargeting();
        Registry<Item> items = session.runtime.registries().registry(Registries.ITEM);
        ContainerModel model = new ContainerModel(menu, session.player.inventory(), items);
        String subtitle = ui.uiHost.strings().format("container.position",
                position.x(), position.y(), position.z());
        ui.uiHost.push(new ContainerScreen(
                menu.type().titleKey(), subtitle, model, session.atlas, ui::onGameplayScreenClosed));
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened workstation screen " + menu.type());
    }

     void openTrade(int entityId) {
        ClientSession session = renderer.session;
        if (ui.uiHost == null || ui.uiHost.topScreen() != null || session.inventoryScreen == null
                || session.runtime == null || session.player == null) {
            return;
        }
        var entity = session.runtime.world().entity(entityId).orElse(null);
        if (entity == null || !entity.isAlive()) {
            Log.w(GameRenderer.TAG, "Trade target is unavailable: " + entityId);
            return;
        }
        Registry<Item> items = session.runtime.registries().registry(Registries.ITEM);
        TradeModel model = TradeModel.local(
                session.runtime.world(), entity, session.player.inventory(), items);
        renderer.touchControls.cancel();
        session.player.resetTargeting();
        ui.uiHost.push(new TradeScreen(model, session.atlas, ui::onGameplayScreenClosed));
        ui.refreshModalState();
        Log.i(GameRenderer.TAG, "Opened trade screen for entity " + entityId);
    }

    void openTab(int tab) {
        request();
        if (ui.uiHost != null && ui.uiHost.topScreen() instanceof InventoryScreenView view) {
            view.selectTab(tab);
            ui.refreshModalState();
            Log.i(GameRenderer.TAG, "Inventory tab selected: " + tab);
        }
    }
}
