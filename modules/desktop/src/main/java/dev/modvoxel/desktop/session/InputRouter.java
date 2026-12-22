package dev.modvoxel.desktop.session;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.target.EntityTargeting;
import dev.modvoxel.client.target.Targeting;
import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiPointerEvent;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;
import dev.modvoxel.client.ui.UiWindowCapabilities;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.input.UiInputMapping;
import dev.modvoxel.desktop.player.PlayerController;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.menu.WorkstationMenu;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;

/**
 * 每个帧输入路由器：将 GLFW 键/按钮映射到游戏操作、框架 UI 事件或模态符号编辑器，并拥有 IME 焦点握手和 F11 全屏快捷方式。
 */
final class InputRouter {

    private final SessionContext ctx;

    InputRouter(SessionContext ctx) {
        this.ctx = ctx;
    }

    void handleInput(float deltaSeconds) {
        InputState input = ctx.window.input();
        if (input.consumeKeyPress(GLFW.GLFW_KEY_F11)) {
            input.clearKeyPresses();
            toggleFullscreenShortcut();
            if (ctx.signEditor.active()) {
                return;
            }
        }
        // IME 所有权仅遵循真实文本字段焦点：符号编辑器或焦点框架
        // 文本字段（例如聊天/世界创建）。幂等同步也会恢复请求
        // 窗口焦点重新获得后，永远不能通过 Shift 或其他游戏键切换。
        boolean uiTextFocus = ctx.uiHost != null && ctx.uiHost.topScreen() != null && ctx.uiHost.focusedTextInput();
        ctx.window.syncTextInputFocus(ctx.signEditor.active() || uiTextFocus);
        if (ctx.signEditor.active()) {
            ctx.signEditor.handleInput();
            return;
        }
        if (ctx.uiHost.topScreen() != null) {
            handleUiScreenInput(input);
            return;
        }
        // 文本字段外的已提交/预编辑文本绝不能泄漏到游戏操作或字段中。
        List<TextInputEvent> discarded = input.drainTextEvents();
        if (ctx.options.imeDebug() && !discarded.isEmpty()) {
            long discardedText = 0;
            for (int index = 0; index < discarded.size(); index++) {
                if (!(discarded.get(index) instanceof TextInputEvent.ImeStatus)) {
                    discardedText++;
                }
            }
            if (discardedText > 0) {
                ctx.imeLog("discarded " + discardedText + " text event(s) outside a text field");
            }
        }
        input.clearKeyRepeats();
        if (consumeAction(input, UiKeybindings.DEBUG)) {
            ctx.debugOverlay = !ctx.debugOverlay;
        }
        boolean pausePressed = consumeAction(input, UiKeybindings.PAUSE)
                || input.consumeKeyPress(GLFW.GLFW_KEY_ESCAPE);
        if (pausePressed) {
            if (ctx.window.isCaptured()) {
                ctx.screens.openPauseScreen();
            } else {
                ctx.window.requestClose();
            }
            input.clearKeyPresses();
            return;
        }
        if (consumeAction(input, UiKeybindings.INVENTORY)) {
            ctx.screens.openInventoryScreen();
            input.clearKeyPresses();
            return;
        }
        if (consumeAction(input, UiKeybindings.CHAT)) {
            ctx.screens.openChatScreen("");
            input.clearKeyPresses();
            return;
        }
        if (consumeAction(input, UiKeybindings.COMMAND)) {
            ctx.screens.openChatScreen("/");
            input.clearKeyPresses();
            return;
        }
        if (ctx.window.isCaptured() && input.consumeRightPress()) {
            Targeting.RayHit hit = ctx.player.raycast();
            Optional<EntityTargeting.EntityHit> entityHit = ctx.player.raycastEntity();
            if (entityHit.isPresent()) {
                double blockDistance = hit == null ? Double.MAX_VALUE
                        : ctx.player.position().distanceTo(new dev.modvoxel.api.math.Vec3(
                                hit.block().x() + 0.5, hit.block().y() + 0.5,
                                hit.block().z() + 0.5));
                if (entityHit.get().distance() <= blockDistance
                        && ctx.screens.openTradeScreen(entityHit.get().entity().id())) {
                    input.clearKeyPresses();
                    input.clearKeyRepeats();
                    input.clearTextEvents();
                    return;
                }
            }
            if (hit != null) {
                Optional<BlockEntity> entity = ctx.runtime.world().getBlockEntity(hit.block());
                if (entity.isPresent() && entity.get() instanceof SignBlockEntity) {
                    ctx.signEditor.open(hit.block());
                    input.clearKeyPresses();
                    input.clearKeyRepeats();
                    input.clearTextEvents();
                    return;
                }
                if (WorkstationMenu.isWorkstationBlock(ctx.runtime.world(), hit.block())) {
                    ctx.screens.openContainerScreen(hit.block());
                    input.clearKeyPresses();
                    input.clearKeyRepeats();
                    input.clearTextEvents();
                    return;
                }
            }
            input.requeueRightPress();
        }
        ctx.player.update(ctx.window, deltaSeconds, ctx.chunks, ctx.atlas);
        ctx.ui.updateToast(deltaSeconds);
        ItemStack picked = ctx.player.consumePickedUp();
        ctx.ui.showPickupToast(picked);
    }

    private boolean consumeAction(InputState input, String actionId) {
        int key = UiInputMapping.toGlfw(ctx.uiKeybindings.key(actionId));
        return key >= 0 && input.consumeKeyPress(key);
    }

    private void handleUiScreenInput(InputState input) {
        UiViewport viewport = ctx.uiHost.viewport();
        float vx = viewport.toVirtualX((float) input.mouseX());
        float vy = viewport.toVirtualY((float) input.mouseY());
        boolean shift = heldKey(GLFW.GLFW_KEY_LEFT_SHIFT) || heldKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean ctrl = heldKey(GLFW.GLFW_KEY_LEFT_CONTROL) || heldKey(GLFW.GLFW_KEY_RIGHT_CONTROL);
        boolean alt = heldKey(GLFW.GLFW_KEY_LEFT_ALT) || heldKey(GLFW.GLFW_KEY_RIGHT_ALT);
        ctx.uiHost.pointerMove(vx, vy, shift, ctrl, alt);
        boolean leftPress = input.consumeLeftPress();
        boolean rightPress = input.consumeRightPress();
        boolean leftRelease = input.consumeLeftRelease();
        boolean rightRelease = input.consumeRightRelease();
        double wheel = input.consumeScroll();
        if (leftPress) {
            ctx.uiHost.pointerPress(vx, vy, UiPointerEvent.Button.LEFT, shift, ctrl, alt);
        }
        if (rightPress) {
            ctx.uiHost.pointerPress(vx, vy, UiPointerEvent.Button.RIGHT, shift, ctrl, alt);
        }
        if (wheel != 0.0) {
            ctx.uiHost.pointerWheel(vx, vy, (float) wheel, shift, ctrl, alt);
        }
        if (leftRelease) {
            ctx.uiHost.pointerRelease(vx, vy, UiPointerEvent.Button.LEFT, shift, ctrl, alt);
        }
        if (rightRelease) {
            ctx.uiHost.pointerRelease(vx, vy, UiPointerEvent.Button.RIGHT, shift, ctrl, alt);
        }
        List<Integer> presses = input.queuedKeyPresses();
        input.clearKeyPresses();
        List<Integer> repeats = input.queuedKeyRepeats();
        input.clearKeyRepeats();
        int inventoryGlfwKey = UiInputMapping.toGlfw(ctx.uiKeybindings.key(UiKeybindings.INVENTORY));
        List<TextInputEvent> textEvents = input.drainTextEvents();
        boolean imeGeometryChanged = leftPress || rightPress || leftRelease || rightRelease || wheel != 0.0
                || !presses.isEmpty() || !repeats.isEmpty() || !textEvents.isEmpty();
        for (Integer glfwKey : presses) {
            if (ctx.uiHost.topScreen() == null) {
                break;
            }
            if (inventoryGlfwKey >= 0 && glfwKey == inventoryGlfwKey
                    && "inventory".equals(ctx.uiHost.topScreen().id())) {
                ctx.uiHost.pop();
                continue;
            }
            ctx.uiHost.key(UiInputMapping.keyEvent(glfwKey, shift, ctrl, alt, false));
        }
        if (ctx.uiHost.topScreen() != null && ctx.uiHost.focusedTextInput()) {
            for (Integer glfwKey : repeats) {
                ctx.uiHost.key(UiInputMapping.keyEvent(glfwKey, shift, ctrl, alt, true));
            }
        }
        if (ctx.uiHost.topScreen() != null && ctx.uiHost.focusedTextInput()) {
            for (TextInputEvent event : textEvents) {
                ctx.uiHost.textInput(event);
            }
        } else {
            long discarded = textEvents.stream()
                    .filter(event -> !(event instanceof TextInputEvent.ImeStatus)).count();
            if (ctx.options.imeDebug() && discarded > 0) {
                ctx.imeLog("discarded " + discarded + " text event(s) outside a text field");
            }
        }
        if (imeGeometryChanged) {
            ctx.ui.updateUiPreeditRectangle();
        }
    }

    private void toggleFullscreenShortcut() {
        if (ctx.window == null || ctx.uiHost == null) {
            return;
        }
        UiSettings.WindowMode next;
        if (ctx.window.windowMode() == UiSettings.WindowMode.WINDOWED) {
            UiWindowCapabilities capabilities = ctx.window.windowCapabilities();
            if (capabilities.fullscreenSupported()) {
                next = UiSettings.WindowMode.FULLSCREEN;
            } else if (capabilities.borderlessSupported()) {
                next = UiSettings.WindowMode.BORDERLESS;
            } else {
                ctx.uiHost.toast(ctx.uiHost.strings().text("settings.video.fullscreen.reason"),
                        UiTheme.Status.WARNING);
                return;
            }
        } else {
            next = UiSettings.WindowMode.WINDOWED;
        }
        ctx.uiSettings.setWindowMode(next);
    }

    private boolean heldKey(int glfwKey) {
        return ctx.window.isKeyDown(glfwKey);
    }
}
