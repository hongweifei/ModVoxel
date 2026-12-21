package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.ui.UiHostScreens.Entry;
import dev.modvoxel.client.ui.internal.host.UiNodeNavigator;
import dev.modvoxel.client.ui.internal.host.UiOverlayPainter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 平台中立的保留模式 UI 主机：界面堆栈具有模式优先级、焦点管理和键盘遍历、带有剪切、工具提示和 Toast 覆盖层的指针命中测试、确定性固定时间步长交互动画以及运行时可切换主题/区域设置/比例。
 *
 * <p>输入坐标为虚拟 UI 单位；桌面/Android 层通过 {@link UiViewport#toVirtualX(float)}/{@link UiViewport#toVirtualY(float)} 转换物理指针坐标。渲染使用与其余 HUD （{@link UiMesh}）相同的实心 + Unicode 文本网格管线发射到一个 {@link UiCanvas}。这里不存在平台/GL/音频依赖性，因此每个界面和控件都可以在测试中无头驱动。</p>
 */
public final class UiHost {

    private static final float FIXED_STEP = 1.0f / 60.0f;
    private static final int MAX_STEPS_PER_UPDATE = 8;
    private static final float DOUBLE_CLICK_SECONDS = 0.35f;
    private static final float DOUBLE_CLICK_DISTANCE = 8.0f;

    /** 界面-读者友好快照一个暴露的节点。 */
    public record AccessibilityNode(
            String id,
            String role,
            String label,
            String description,
            UiRect bounds,
            boolean enabled,
            boolean focused,
            boolean visible) {
    }

    private final UiHostScreens screens = new UiHostScreens();
    private final UiHostEnvironment env;
    private final UiHostFocus focus = new UiHostFocus();
    private final UiHostOverlays overlays = new UiHostOverlays();
    private final List<AccessibilityNode> accessibilityScratch = new ArrayList<>(32);

    private float pointerX = -1.0f;
    private float pointerY = -1.0f;
    private UiNode hoveredNode;
    private UiNode pressedNode;
    private UiNode activeNode;
    private UiNode pressTarget;
    private boolean suppressClick;
    private UiPointerEvent.Button activeButton = UiPointerEvent.Button.NONE;
    private boolean shiftDown;
    private boolean ctrlDown;
    private boolean altDown;

    private float lastClickClock = -10.0f;
    private float lastClickX;
    private float lastClickY;
    private UiNode lastClickTarget;

    public UiHost(UiTheme theme, UiViewport viewport, UiStrings strings) {
        this.env = new UiHostEnvironment(theme, viewport, strings);
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  配置

    public UiTheme theme() {
        return env.theme();
    }

    public void setTheme(UiTheme newTheme) {
        env.setTheme(newTheme);
    }

    public UiStrings strings() {
        return env.strings();
    }

    public void setStrings(UiStrings newStrings) {
        // 内置界面解析 build() 中的本地化标签；重建它们，使更改生效。
        if (env.setStrings(newStrings)) {
            screens.rebuildAll();
        }
    }

    public UiViewport viewport() {
        return env.viewport();
    }

    public void setViewport(UiViewport newViewport) {
        if (!env.setViewport(newViewport)) {
            return;
        }
        overlays.viewportChanged();
        if (activeNode == null) {
            screens.rebuildAll();
        } else {
            env.setPendingViewportRebuild(true);
        }
        env.markLayoutDirty();
    }

    private void rebuildIfViewportChanged() {
        if (!env.pendingViewportRebuild() || activeNode != null) {
            return;
        }
        env.setPendingViewportRebuild(false);
        screens.rebuildAll();
        env.markLayoutDirty();
    }

    public TextRenderer textRenderer() {
        return env.textRenderer();
    }

    public void setTextRenderer(TextRenderer newRenderer) {
        env.setTextRenderer(newRenderer);
    }

    /** 可选配平台音响挂钩；null 保持 UI 交互静默（无头默认）。 */
    public UiSoundSink soundSink() {
        return env.soundSink();
    }

    public void setSoundSink(UiSoundSink newSoundSink) {
        env.setSoundSink(newSoundSink);
    }

    private void emitSound(UiSound sound, UiNode source) {
        env.emitSound(sound, source);
    }

    /**
     * 将抽象游戏手柄/远程操作路由到框架中：定向操作移动焦点（或由聚焦滑块/选项卡栏/无线电消耗），确认/取消激活或关闭聚焦控件/界面，选项卡操作遍历焦点。平台将控制器按钮映射到这些操作一次；控件不需要特定于游戏手柄的代码。
     */
    public boolean button(UiAction action) {
        Objects.requireNonNull(action, "action");
        UiKeyEvent event = switch (action) {
            case UP -> new UiKeyEvent(UiKey.UP, "GAMEPAD_UP", false, false, false, false, 0);
            case DOWN -> new UiKeyEvent(UiKey.DOWN, "GAMEPAD_DOWN", false, false, false, false, 0);
            case LEFT -> new UiKeyEvent(UiKey.LEFT, "GAMEPAD_LEFT", false, false, false, false, 0);
            case RIGHT -> new UiKeyEvent(UiKey.RIGHT, "GAMEPAD_RIGHT", false, false, false, false, 0);
            case CONFIRM -> new UiKeyEvent(UiKey.ENTER, "GAMEPAD_SOUTH", false, false, false, false, 0);
            case CANCEL, MENU -> new UiKeyEvent(UiKey.ESCAPE, "GAMEPAD_EAST", false, false, false, false, 0);
            case NEXT_TAB -> new UiKeyEvent(UiKey.TAB, "GAMEPAD_R1", false, false, false, false, 0);
            case PREVIOUS_TAB -> new UiKeyEvent(UiKey.TAB, "GAMEPAD_L1", true, false, false, false, 0);
        };
        if (key(event)) {
            return true;
        }
        if (action == UiAction.LEFT || action == UiAction.RIGHT) {
            boolean moved = focusNext(action == UiAction.LEFT);
            if (moved) {
                emitSound(UiSound.NAVIGATE, focus.focusedNode());
            }
            return moved;
        }
        return false;
    }

    public boolean reducedMotion() {
        return env.reducedMotion();
    }

    public void setReducedMotion(boolean value) {
        env.setReducedMotion(value);
        screens.completeAllTransitions(value);
        env.markLayoutDirty();
    }

    /** 虚拟单元动画时钟（以秒为单位）。 */
    public float clock() {
        return env.clock();
    }

    /** 请求布局传递下一个输入事件或绘画（例如滚动后）。 */
    public void invalidateLayout() {
        env.markLayoutDirty();
    }

    // ------------------------------------------------------------------ 界面堆栈

    /** 将界面推到当前值之上。新的界面接收焦点和所有输入。 */
    public void push(UiScreen screen) {
        Objects.requireNonNull(screen, "screen");
        if (screen.host() != null) {
            throw new IllegalStateException("Screen already attached to a host: " + screen.id());
        }
        layoutIfNeeded();
        Entry previous = topEntry();
        UiNode focused = focus.focusedNode();
        if (previous != null) {
            previous.focusedId = focused != null ? focused.id() : previous.focusedId;
        }
        Entry entry = new Entry(screen, env.reducedMotion() ? 1.0f : 0.0f);
        screens.add(entry);
        clearInteraction();
        screen.attach(this);
        screen.setOpenProgress(entry.open);
        emitSound(UiSound.OPEN, null);
        env.markLayoutDirty();
    }

    public void pushModal(UiScreen screen) {
        Objects.requireNonNull(screen, "screen");
        if (!screen.modal()) {
            throw new IllegalArgumentException("pushModal requires a modal screen: " + screen.id());
        }
        push(screen);
    }

    /** 推动已经完全打开的界面，跳过其进入转换（无状态覆盖/测试）。 */
    public void pushImmediate(UiScreen screen) {
        push(screen);
        Entry entry = entryOf(screen);
        if (entry != null) {
            entry.open = 1.0f;
            screen.setOpenProgress(1.0f);
        }
    }

    /** 条目数，包括仍在播放退出动画的界面。 */
    public int size() {
        return screens.size();
    }

    /** 从下到上非闭合界面的 ID。 */
    public List<String> screenIds() {
        return screens.screenIds();
    }

    /** 最上面的活动（非关闭）界面或 null。 */
    public UiScreen topScreen() {
        return screens.topScreen();
    }

    public boolean isOpen(String screenId) {
        return screens.isOpen(screenId);
    }

    /** 请求关闭最顶层的活动界面。 */
    public void pop() {
        Entry top = topEntry();
        if (top == null) {
            return;
        }
        closeEntry(top);
    }

    private void closeEntry(Entry entry) {
        if (entry.closing) {
            return;
        }
        screens.markClosing(entry);
        clearInteraction();
        focus.clear();
        overlays.dismissTooltip();
        if (env.reducedMotion()) {
            screens.remove(entry);
            entry.screen.setOpenProgress(0.0f);
        }
        entry.screen.onClose();
        emitSound(UiSound.CLOSE, null);
        env.markLayoutDirty();
    }

    /** 立即删除所有界面并通知它们的关闭钩子。 */
    public void clearScreens() {
        List<Entry> closing = new ArrayList<>(screens.entries());
        screens.clear();
        clearInteraction();
        focus.clear();
        for (Entry entry : closing) {
            if (!entry.closing) {
                entry.closing = true;
                entry.screen.setClosing(true);
                entry.screen.onClose();
            }
        }
        env.markLayoutDirty();
    }

    private Entry topEntry() {
        return screens.topEntry();
    }

    private Entry entryOf(UiScreen screen) {
        return screens.entryOf(screen);
    }

    /** 由 {@link UiScreen#rebuild()} 调用：将布局标记为脏并通过 id 恢复焦点。 */
    void screenRebuilt(UiScreen screen) {
        Entry entry = screens.entryOf(screen);
        UiNode focused = focus.focusedNode();
        if (entry != null && screens.topEntry() == entry && focused != null) {
            entry.focusedId = focused.id();
        }
        env.markLayoutDirty();
    }

    // ------------------------------------------------------------------ 布局 & 焦点

    private UiLayoutContext layoutContext() {
        return new UiLayoutContext(env.theme(), env.viewport(), env.strings(), env.textRenderer());
    }

    private void layoutIfNeeded() {
        if (!env.layoutDirty()) {
            return;
        }
        env.clearLayoutDirty();
        UiViewport viewport = env.viewport();
        if (viewport.framebufferWidth() <= 0 || viewport.framebufferHeight() <= 0) {
            return;
        }
        UiLayoutContext ctx = layoutContext();
        for (Entry entry : screens.entries()) {
            UiNode root = entry.screen.root();
            if (root == null) {
                continue;
            }
            root.measure(ctx, viewport.virtualWidth(), viewport.virtualHeight());
            root.arrange(ctx, viewport.canvas());
            bindInvalidators(root);
        }
        validateReferences();
        focus.resolve(screens.topEntry());
    }

    private void bindInvalidators(UiNode node) {
        node.bindInvalidator(this::invalidateLayout);
        for (UiNode child : node.children()) {
            bindInvalidators(child);
        }
    }

    private void validateReferences() {
        Entry top = topEntry();
        UiNode root = top == null ? null : top.screen.root();
        // 重建界面（例如库存拖放更新）替换节点实例；恢复
        // 通过稳定 ID 进行交互引用，以便飞行中的拖动/焦点能够在重建中幸存下来。
        if (!UiNodeNavigator.inTree(root, hoveredNode)) {
            hoveredNode = UiNodeNavigator.restoreNode(root, hoveredNode);
        }
        if (!UiNodeNavigator.inTree(root, pressedNode)) {
            pressedNode = UiNodeNavigator.restoreNode(root, pressedNode);
        }
        if (!UiNodeNavigator.inTree(root, activeNode)) {
            UiNode restored = UiNodeNavigator.restoreNode(root, activeNode);
            if (restored != null && restored.interactive()) {
                activeNode = restored;
                if (pressTarget != null) {
                    UiNode restoredTarget = UiNodeNavigator.restoreNode(root, pressTarget);
                    pressTarget = restoredTarget != null ? restoredTarget : restored;
                }
            } else {
                activeNode = null;
                pressTarget = null;
                suppressClick = false;
            }
        }
        focus.validate(root);
        overlays.validate(root);
    }

    /** 聚焦顶部界面的节点，或 null。 */
    public UiNode focusedNode() {
        return focus.focusedNode();
    }

    /** 顶部界面的焦点节点是否接受提交/预编辑文本（IME 所有权）。 */
    public boolean focusedTextInput() {
        layoutIfNeeded();
        return focus.focusedNode() instanceof UiTextFieldWidget;
    }

    /** 焦点文本字段的帧缓冲区空间插入矩形，或当没有焦点时为 null。 */
    public float[] focusedTextCaretRectangle() {
        layoutIfNeeded();
        if (!(focus.focusedNode() instanceof UiTextFieldWidget field) || env.textRenderer() == null) {
            return null;
        }
        return field.caretRectangleFramebuffer(env.viewport(), env.textRenderer(), env.theme());
    }

    public UiNode hoveredNode() {
        return hoveredNode;
    }

    /** 活动/悬停的节点请求的逻辑光标形状；平台将其映射到 OS 光标。 */
    public UiCursorShape cursorShape() {
        return UiNodeNavigator.cursorShape(topEntry() != null, activeNode, hoveredNode, pressTarget);
    }

    /** 聚焦当前附加的顶部界面的节点。 */
    public boolean requestFocus(UiNode node) {
        layoutIfNeeded();
        Entry top = topEntry();
        if (top == null || !focus.canRequest(top.screen.root(), node)) {
            return false;
        }
        focusNode(node);
        return true;
    }

    private void focusNode(UiNode node) {
        focus.focus(node, topEntry());
    }

    /** 按视觉顺序遍历可聚焦节点（环绕）。Tab/Shift+Tab 使用此功能。 */
    public boolean focusNext(boolean backward) {
        layoutIfNeeded();
        Entry top = topEntry();
        if (top == null || top.screen.root() == null) {
            return false;
        }
        UiNode next = focus.next(top.screen.root(), backward);
        if (next == null) {
            return false;
        }
        focusNode(next);
        return true;
    }

    // ------------------------------------------------------------------ 动画和叠加层更新

    /** 将动画、界面过渡、吐司和工具提示计时提前 {@code deltaSeconds}。 */
    public void update(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0f) {
            return;
        }
        float dt = Math.min(0.1f, deltaSeconds);
        env.advanceClock(dt);
        Entry top = topEntry();
        UiNode focused = focus.focusedNode();
        if (env.reducedMotion()) {
            for (Entry entry : screens.entries()) {
                UiNode root = entry.screen.root();
                if (root == null) {
                    continue;
                }
                boolean active = entry == top && !entry.closing;
                root.advanceInteraction(active ? hoveredNode : null, active ? pressedNode : null,
                        active ? focused : null, dt, true);
            }
        } else {
            float accumulator = env.accumulator() + dt;
            int steps = 0;
            while (accumulator >= FIXED_STEP && steps < MAX_STEPS_PER_UPDATE) {
                for (Entry entry : screens.entries()) {
                    UiNode root = entry.screen.root();
                    if (root == null) {
                        continue;
                    }
                    boolean active = entry == top && !entry.closing;
                    root.advanceInteraction(active ? hoveredNode : null, active ? pressedNode : null,
                            active ? focused : null, FIXED_STEP, false);
                }
                accumulator -= FIXED_STEP;
                steps++;
            }
            if (steps == MAX_STEPS_PER_UPDATE) {
                accumulator = 0.0f;
            }
            env.setAccumulator(accumulator);
        }
        rebuildIfViewportChanged();
        float enterSeconds = Math.max(0.001f, env.theme().motion().normalMs() / 1000.0f);
        float exitSeconds = Math.max(0.001f, env.theme().motion().fastMs() / 1000.0f);
        if (screens.advanceTransitions(dt, enterSeconds, exitSeconds, env.reducedMotion())) {
            env.markLayoutDirty();
        }
        overlays.update(dt, env.theme(), env.reducedMotion(), hoveredNode, activeNode);
    }

    public boolean tooltipVisible() {
        return overlays.tooltipVisible();
    }

    public String visibleTooltipText() {
        return overlays.visibleTooltipText();
    }

    // ------------------------------------------------------------------ 祝酒

    public void toast(String message, UiTheme.Status status) {
        toast(message, status, env.theme().motion().toastMs(), null);
    }

    public void toast(String message, UiTheme.Status status, UiIcon icon) {
        toast(message, status, env.theme().motion().toastMs(), icon);
    }

    public void toast(String message, UiTheme.Status status, int durationMs) {
        toast(message, status, durationMs, null);
    }

    public void toast(String message, UiTheme.Status status, int durationMs, UiIcon icon) {
        overlays.toast(message, status, durationMs, icon);
    }

    public List<String> toastMessages() {
        return overlays.toastMessages();
    }

    public void clearToasts() {
        overlays.clearToasts();
    }

    // ------------------------------------------------------------------ 指针输入

    public float pointerX() {
        return pointerX;
    }

    public float pointerY() {
        return pointerY;
    }

    /** 在最近的指针事件期间是否按住 Shift（库存快速移动等）。 */
    public boolean shiftDown() {
        return shiftDown;
    }

    public boolean ctrlDown() {
        return ctrlDown;
    }

    public boolean altDown() {
        return altDown;
    }

    public void pointerMove(float x, float y, boolean shift, boolean ctrl, boolean alt) {
        layoutIfNeeded();
        pointerX = x;
        pointerY = y;
        shiftDown = shift;
        ctrlDown = ctrl;
        altDown = alt;
        UiPointerEvent event = UiPointerEvent.move(x, y, shift, ctrl, alt);
        if (activeNode != null) {
            activeNode.onPointer(event);
        }
        Entry top = topEntry();
        UiNode hit = top == null ? null : hitTest(top.screen.root(), x, y);
        updateHover(hit);
    }

    private UiNode hitTest(UiNode root, float x, float y) {
        return root == null ? null
                : UiNodeNavigator.hitTestIncludingOverlays(root, x, y, env.viewport().canvas());
    }

    private void updateHover(UiNode hit) {
        if (hit != hoveredNode) {
            hoveredNode = hit;
            overlays.hoverChanged();
            if (hit != null && hit.enabled() && (hit.interactive() || hit.focusable())) {
                emitSound(UiSound.HOVER, hit);
            }
        }
        if (hoveredNode != null) {
            String text = UiNodeNavigator.tooltipTextFor(hoveredNode);
            if (overlays.tooltipNode() != hoveredNode && !text.isEmpty()) {
                overlays.trackTooltip(hoveredNode);
            }
        }
    }

    public void pointerPress(float x, float y, UiPointerEvent.Button button, boolean shift, boolean ctrl, boolean alt) {
        layoutIfNeeded();
        pointerX = x;
        pointerY = y;
        shiftDown = shift;
        ctrlDown = ctrl;
        altDown = alt;
        overlays.pointerPressed();
        Entry top = topEntry();
        activeNode = null;
        pressTarget = null;
        pressedNode = null;
        suppressClick = false;
        activeButton = button;
        if (top == null) {
            return;
        }
        UiNode root = top.screen.root();
        if (UiNodeNavigator.dismissOverlaysOutside(root, x, y)) {
            layoutIfNeeded();
        }
        UiNode hit = hitTest(root, x, y);
        hoveredNode = hit;
        if (hit == null) {
            return;
        }
        UiNode focusCandidate = hit;
        while (focusCandidate != null && !(focusCandidate.focusable() && focusCandidate.enabled())) {
            focusCandidate = focusCandidate.parent();
            if (focusCandidate == top.screen.root()) {
                break;
            }
        }
        if (focusCandidate != null && focusCandidate.focusable() && focusCandidate.enabled()) {
            focusNode(focusCandidate);
        }
        if (!hit.enabled()) {
            emitSound(UiSound.ERROR, hit);
            return;
        }
        emitSound(UiSound.PRESS, hit);
        UiPointerEvent event = UiPointerEvent.press(x, y, button, shift, ctrl, alt);
        UiNode consumer = null;
        UiNode cursor = hit;
        while (cursor != null) {
            if (cursor.onPointer(event)) {
                consumer = cursor;
                break;
            }
            if (cursor == top.screen.root()) {
                break;
            }
            cursor = cursor.parent();
        }
        pressTarget = hit;
        activeNode = consumer;
        suppressClick = consumer != null && consumer != hit;
        pressedNode = consumer == hit ? hit : null;
    }

    public void pointerRelease(float x, float y, UiPointerEvent.Button button, boolean shift, boolean ctrl, boolean alt) {
        layoutIfNeeded();
        pointerX = x;
        pointerY = y;
        shiftDown = shift;
        ctrlDown = ctrl;
        altDown = alt;
        Entry top = topEntry();
        UiNode captured = activeNode;
        UiNode target = pressTarget;
        boolean suppressed = suppressClick;
        activeNode = null;
        pressTarget = null;
        pressedNode = null;
        suppressClick = false;
        activeButton = UiPointerEvent.Button.NONE;
        if (top == null) {
            return;
        }
        UiPointerEvent release = UiPointerEvent.release(x, y, button, shift, ctrl, alt);
        if (captured != null && UiNodeNavigator.inTree(top.screen.root(), captured)) {
            captured.onPointer(release);
        }
        UiNode hit = hitTest(top.screen.root(), x, y);
        hoveredNode = hit;
        boolean click = target != null && target.enabled() && !suppressed && hit == target
                && button == UiPointerEvent.Button.LEFT;
        if (click && target != null) {
            boolean doubleClick = target == lastClickTarget
                    && env.clock() - lastClickClock <= DOUBLE_CLICK_SECONDS
                    && Math.abs(x - lastClickX) <= DOUBLE_CLICK_DISTANCE
                    && Math.abs(y - lastClickY) <= DOUBLE_CLICK_DISTANCE;
            if (doubleClick) {
                lastClickClock = -10.0f;
                lastClickTarget = null;
                if (!target.onDoubleClick(release)) {
                    target.onClick(release);
                }
            } else {
                lastClickClock = env.clock();
                lastClickX = x;
                lastClickY = y;
                lastClickTarget = target;
                target.onClick(release);
            }
        }
        rebuildIfViewportChanged();
    }

    /** 在虚拟位置发送轮子事件；气泡从最深处向上冲击节点。 */
    public void pointerWheel(float x, float y, float wheel, boolean shift, boolean ctrl, boolean alt) {
        layoutIfNeeded();
        pointerX = x;
        pointerY = y;
        shiftDown = shift;
        ctrlDown = ctrl;
        altDown = alt;
        Entry top = topEntry();
        if (top == null) {
            return;
        }
        UiNode hit = hitTest(top.screen.root(), x, y);
        UiPointerEvent event = UiPointerEvent.wheel(x, y, wheel, shift, ctrl, alt);
        UiNode cursor = hit;
        while (cursor != null) {
            if (cursor.onPointer(event)) {
                return;
            }
            if (cursor == top.screen.root()) {
                break;
            }
            cursor = cursor.parent();
        }
    }

    // ------------------------------------------------------------------ 键盘和文本输入

    /** 路由键事件。消耗后返回 true。 */
    public boolean key(UiKeyEvent event) {
        Objects.requireNonNull(event, "event");
        layoutIfNeeded();
        Entry top = topEntry();
        if (top == null) {
            return false;
        }
        UiNode focused = focus.focusedNode();
        if (event.printable() && focused != null) {
            if (focused.onTextInput(new TextInputEvent.CommitCodePoint(event.codePoint()))) {
                return true;
            }
        }
        if (focused != null && focused.onKey(event)) {
            return true;
        }
        if (top.screen.onKey(this, event)) {
            return true;
        }
        if (event.key() == UiKey.TAB) {
            boolean moved = focusNext(event.shift());
            if (moved) {
                emitSound(UiSound.NAVIGATE, focus.focusedNode());
            }
            return true;
        }
        if (event.key() == UiKey.ESCAPE) {
            if (UiNodeNavigator.dismissOpenOverlay(top.screen.root())) {
                return true;
            }
            if (top.screen.onBack()) {
                return true;
            }
            if (top.screen.closable()) {
                pop();
                return true;
            }
            return false;
        }
        if (event.key() == UiKey.ENTER || event.key() == UiKey.SPACE) {
            UiNode target = focus.focusedNode();
            if (target != null && target.enabled() && target.onActivate()) {
                emitSound(UiSound.PRESS, target);
                return true;
            }
        }
        if (event.key() == UiKey.DOWN) {
            boolean moved = focusNext(false);
            if (moved) {
                emitSound(UiSound.NAVIGATE, focus.focusedNode());
            }
            return moved;
        }
        if (event.key() == UiKey.UP) {
            boolean moved = focusNext(true);
            if (moved) {
                emitSound(UiSound.NAVIGATE, focus.focusedNode());
            }
            return moved;
        }
        return false;
    }

    /** 将平台文本/IME 事件（提交和预编辑）路由到焦点节点。 */
    public boolean textInput(TextInputEvent event) {
        Objects.requireNonNull(event, "event");
        layoutIfNeeded();
        UiNode focused = focus.focusedNode();
        return focused != null && focused.onTextInput(event);
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  绘画

    /** 当界面时为真，toast 或工具提示将几何形状贡献给覆盖层。 */
    public boolean hasOverlayContent() {
        return !screens.entries().isEmpty() || !overlays.toasts().isEmpty() || overlays.tooltipVisible();
    }

    /** 当前 Toast 与提示框面板的虚拟矩形，供 HUD 等下层文本发射时排除遮挡区域。 */
    List<UiRect> overlayTextOcclusions(UiPainter painter) {
        UiNode tooltip = overlays.tooltipVisible() ? overlays.tooltipNode() : null;
        String tooltipText = tooltip == null ? "" : UiNodeNavigator.tooltipTextFor(tooltip);
        return UiOverlayPainter.occlusionRects(painter, env.theme(), env.viewport(), overlays.toasts(),
                env.reducedMotion(), tooltip, tooltipText, pointerX, pointerY);
    }

    /** 将每个界面层以及叠加层布置并绘制到 {@code canvas} 中。 */
    public void draw(UiCanvas canvas, TextRenderer text) {
        Objects.requireNonNull(canvas, "canvas");
        if (text != null && text != env.textRenderer()) {
            env.setTextRenderer(text);
        }
        layoutIfNeeded();
        if (canvas.width() <= 0.0f || canvas.height() <= 0.0f || !hasOverlayContent()) {
            return;
        }
        UiHostPainter.draw(canvas, screens, env, focus, overlays, hoveredNode, pressedNode, pointerX, pointerY);
    }

    // ------------------------------------------------------------------ 无障碍

    /** 展平顶部界面暴露的节点，用于界面阅读器集成或测试。 */
    public List<AccessibilityNode> accessibilityTree() {
        layoutIfNeeded();
        accessibilityScratch.clear();
        Entry top = topEntry();
        if (top != null && top.screen.root() != null) {
            UiNodeNavigator.collectAccessibility(top.screen.root(), focus.focusedNode(), accessibilityScratch);
        }
        return List.copyOf(accessibilityScratch);
    }

    /** 重置瞬态交互状态（替换界面时使用）。 */
    private void clearInteraction() {
        hoveredNode = null;
        pressedNode = null;
        activeNode = null;
        pressTarget = null;
        suppressClick = false;
        activeButton = UiPointerEvent.Button.NONE;
        overlays.clearTooltip();
        pointerX = -1.0f;
        pointerY = -1.0f;
    }
}
