package dev.modvoxel.android.client;

import dev.modvoxel.client.ui.DebugHistory;
import dev.modvoxel.client.ui.DebugInfo;

/** 由 GL 线程拥有的可变 HUD/debug 状态。 */
final class UiDebugState {

    final DebugHistory history = new DebugHistory();

    boolean overlayEnabled;
    DebugInfo currentFrameDebug;

    boolean toggleOverlay() {
        overlayEnabled = !overlayEnabled;
        return overlayEnabled;
    }
}
