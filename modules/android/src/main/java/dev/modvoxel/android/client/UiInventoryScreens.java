package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.client.ui.InventoryScreenView;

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

    void openTab(int tab) {
        request();
        if (ui.uiHost != null && ui.uiHost.topScreen() instanceof InventoryScreenView view) {
            view.selectTab(tab);
            ui.refreshModalState();
            Log.i(GameRenderer.TAG, "Inventory tab selected: " + tab);
        }
    }
}
