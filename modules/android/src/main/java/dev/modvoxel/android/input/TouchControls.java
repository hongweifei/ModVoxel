package dev.modvoxel.android.input;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * 适用于 ModVoxel Android 控件的独立于平台的多点触控输入映射器。
 *
 * <p>指针 ID 分别绑定到一个角色：左侧虚拟操纵杆、右侧外观拖动或 on-界面操作按钮之一。点击底部热栏选择槽位。该类保持绝对触摸状态并对边缘触发的操作进行排队；{@link #snapshot()}
 * 消耗外观增量和边缘，同时将保持的按钮和操纵杆矢量保留在适当的位置。所有方法都是同步的，因此 UI 线程可以在 GL 线程轮询时喂食事件。</p>
 */
public final class TouchControls {

    /** 交互角色分配给一个指针 id。 */
    public enum Role {
        JOYSTICK,
        LOOK,
        HOTBAR,
        BUTTON_UP,
        BUTTON_DOWN,
        BUTTON_BREAK,
        BUTTON_PLACE,
        BUTTON_NEXT,
        BUTTON_FLY
    }

    /** 两次 UP 点击切换飞行之间的最大间隔。 */
    public static final long DOUBLE_TAP_NANOS = 300_000_000L;
    private static final float MIN_SENSITIVITY = 0.0001f;
    private static final Role[] BUTTON_ROLES = {
            Role.BUTTON_BREAK,
            Role.BUTTON_PLACE,
            Role.BUTTON_UP,
            Role.BUTTON_DOWN,
            Role.BUTTON_NEXT,
            Role.BUTTON_FLY
    };

    private float sensitivityDegreesPerPixel;
    private float hudScale = 1.0f;
    private final LongSupplier nanoClock;
    private final Map<Integer, Role> pointerRoles = new HashMap<>();
    private float forward;
    private float strafe;
    private int joystickPointer = -1;
    private int lookPointer = -1;
    private float lookLastX;
    private float lookLastY;
    private float pendingYawDegrees;
    private float pendingPitchDegrees;
    private boolean breakQueued;
    private boolean placeQueued;
    private boolean cycleQueued;
    private boolean flyToggled;
    private boolean upQueued;
    private boolean downQueued;
    private int selectedSlotQueued = -1;
    private long lastUpTapNanos;
    private TouchSnapshot lastSnapshot = TouchSnapshot.EMPTY;

    /**
     * @param sensitivityDegreesPerPixel 外观敏感度；一个可拖动的像素可旋转相机
     * 这么多度数（通常为 {@code 0.12 / density}）
     */
    public TouchControls(float sensitivityDegreesPerPixel) {
        this(sensitivityDegreesPerPixel, System::nanoTime);
    }

    /** 使用显式单调纳秒时钟创建控件，主要用于测试。 */
    public TouchControls(float sensitivityDegreesPerPixel, LongSupplier nanoClock) {
        if (!Float.isFinite(sensitivityDegreesPerPixel) || sensitivityDegreesPerPixel < MIN_SENSITIVITY) {
            throw new IllegalArgumentException(
                    "sensitivityDegreesPerPixel must be finite and at least " + MIN_SENSITIVITY);
        }
        this.sensitivityDegreesPerPixel = sensitivityDegreesPerPixel;
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
    }

    /** 显示密度配置更改后更新外观灵敏度。 */
    public synchronized void setSensitivityDegreesPerPixel(float value) {
        if (!Float.isFinite(value) || value < MIN_SENSITIVITY) {
            throw new IllegalArgumentException(
                    "sensitivityDegreesPerPixel must be finite and at least " + MIN_SENSITIVITY);
        }
        this.sensitivityDegreesPerPixel = value;
    }

    /** 当前外观灵敏度（以每个触摸像素的度数为单位）。 */
    public synchronized float sensitivityDegreesPerPixel() {
        return sensitivityDegreesPerPixel;
    }

    /**
     * 设置降低分辨率的 HUD 帧缓冲区与全尺寸覆盖视图之间的比率。仅当直接表面缓冲区缩放处于活动状态时用于热键点击测试。
     */
    public synchronized void setHudScale(float scale) {
        if (!Float.isFinite(scale) || scale <= 0.0f || scale > 1.0f) {
            throw new IllegalArgumentException("hudScale must be finite and in (0, 1], got " + scale);
        }
        hudScale = scale;
    }

    public synchronized float hudScale() {
        return hudScale;
    }

    // ---- 事件喂食 ----

    /** 处理接触界面的新指针。当覆盖视觉效果更改时返回 true。 */
    public synchronized boolean pointerDown(int pointerId, float x, float y, float width, float height) {
        requireValidSize(width, height);
        boolean changed = releasePointer(pointerId);
        Role button = buttonAt(x, y, width, height);
        if (button != null) {
            pointerRoles.put(pointerId, button);
            switch (button) {
                case BUTTON_BREAK -> breakQueued = true;
                case BUTTON_PLACE -> placeQueued = true;
                case BUTTON_NEXT -> cycleQueued = true;
                case BUTTON_FLY -> flyToggled = true;
                case BUTTON_UP -> {
                    upQueued = true;
                    registerUpTap();
                }
                case BUTTON_DOWN -> downQueued = true;
                default -> {
                }
            }
            return true;
        }
        int hotbarSlot = hotbarSlotAt(x, y, width, height);
        if (hotbarSlot >= 0) {
            pointerRoles.put(pointerId, Role.HOTBAR);
            selectedSlotQueued = hotbarSlot;
            return changed;
        }
        if (x < width * TouchLayout.JOYSTICK_ZONE_FRACTION) {
            if (joystickPointer != -1) {
                return changed;
            }
            joystickPointer = pointerId;
            pointerRoles.put(pointerId, Role.JOYSTICK);
            updateJoystick(x, y, width, height);
            return true;
        }
        if (lookPointer != -1) {
            return changed;
        }
        lookPointer = pointerId;
        pointerRoles.put(pointerId, Role.LOOK);
        lookLastX = x;
        lookLastY = y;
        return changed;
    }

    private void registerUpTap() {
        long now = nanoClock.getAsLong();
        if (lastUpTapNanos != 0L && now - lastUpTapNanos <= DOUBLE_TAP_NANOS) {
            flyToggled = true;
            lastUpTapNanos = 0L;
        } else {
            lastUpTapNanos = now;
        }
    }

    /** 处理任何活动指针的移动。当覆盖视觉效果更改时返回 true。 */
    public synchronized boolean pointerMove(int pointerId, float x, float y, float width, float height) {
        requireValidSize(width, height);
        Role role = pointerRoles.get(pointerId);
        if (role == null) {
            return false;
        }
        switch (role) {
            case JOYSTICK -> {
                float oldForward = forward;
                float oldStrafe = strafe;
                updateJoystick(x, y, width, height);
                return Float.compare(oldForward, forward) != 0 || Float.compare(oldStrafe, strafe) != 0;
            }
            case LOOK -> {
                float dx = x - lookLastX;
                float dy = y - lookLastY;
                lookLastX = x;
                lookLastY = y;
                pendingYawDegrees -= dx * sensitivityDegreesPerPixel;
                pendingPitchDegrees -= dy * sensitivityDegreesPerPixel;
                return false;
            }
            default -> {
                // 按钮和热键栏交互在指针向下时触发。
                return false;
            }
        }
    }

    /** 释放一个指针而不干扰其他活动指针。当覆盖视觉效果更改时返回 true。 */
    public synchronized boolean pointerUp(int pointerId) {
        return releasePointer(pointerId);
    }

    /** 重置所有指针绑定和挂起的输入，例如 {@code ACTION_CANCEL} 上。 */
    public synchronized void cancel() {
        pointerRoles.clear();
        joystickPointer = -1;
        lookPointer = -1;
        forward = 0.0f;
        strafe = 0.0f;
        pendingYawDegrees = 0.0f;
        pendingPitchDegrees = 0.0f;
        breakQueued = false;
        placeQueued = false;
        cycleQueued = false;
        flyToggled = false;
        upQueued = false;
        downQueued = false;
        selectedSlotQueued = -1;
        lastUpTapNanos = 0L;
    }

    // ---- 投票 ----

    /** 返回当前状态并消耗外观增量和一次性边缘。 */
    public synchronized TouchSnapshot snapshot() {
        boolean upHeld = isHeld(Role.BUTTON_UP) || upQueued;
        boolean downHeld = isHeld(Role.BUTTON_DOWN) || downQueued;
        TouchSnapshot snapshot = lastSnapshot;
        if (Float.compare(lastSnapshot.forward(), forward) != 0
                || Float.compare(lastSnapshot.strafe(), strafe) != 0
                || Float.compare(lastSnapshot.lookYawDegrees(), pendingYawDegrees) != 0
                || Float.compare(lastSnapshot.lookPitchDegrees(), pendingPitchDegrees) != 0
                || lastSnapshot.upHeld() != upHeld
                || lastSnapshot.downHeld() != downHeld
                || lastSnapshot.breakPressed() != breakQueued
                || lastSnapshot.placePressed() != placeQueued
                || lastSnapshot.selectedSlot() != selectedSlotQueued
                || lastSnapshot.cycleHotbar() != cycleQueued
                || lastSnapshot.flyToggled() != flyToggled) {
            snapshot = new TouchSnapshot(
                    forward,
                    strafe,
                    pendingYawDegrees,
                    pendingPitchDegrees,
                    upHeld,
                    downHeld,
                    breakQueued,
                    placeQueued,
                    selectedSlotQueued,
                    cycleQueued,
                    flyToggled);
            lastSnapshot = snapshot;
        }
        pendingYawDegrees = 0.0f;
        pendingPitchDegrees = 0.0f;
        breakQueued = false;
        placeQueued = false;
        cycleQueued = false;
        flyToggled = false;
        upQueued = false;
        downQueued = false;
        selectedSlotQueued = -1;
        return snapshot;
    }

    /** 当前摇杆向前组件（正为向前），在 {@code [-1, 1]}。 */
    public synchronized float forward() {
        return forward;
    }

    /** 当前操纵杆平移组件（正值是正确的），在 {@code [-1, 1]}。 */
    public synchronized float strafe() {
        return strafe;
    }

    /** 当任何指针持有给定的按钮角色时，返回 true。 */
    public synchronized boolean isHeld(Role role) {
        Objects.requireNonNull(role, "role");
        return pointerRoles.containsValue(role);
    }

    /** 当操纵杆被指针捕获时确实如此。 */
    public synchronized boolean joystickActive() {
        return joystickPointer != -1;
    }

    private boolean releasePointer(int pointerId) {
        Role role = pointerRoles.remove(pointerId);
        if (role == null) {
            return false;
        }
        if (role == Role.JOYSTICK && joystickPointer == pointerId) {
            joystickPointer = -1;
            forward = 0.0f;
            strafe = 0.0f;
            return true;
        } else if (role == Role.LOOK && lookPointer == pointerId) {
            lookPointer = -1;
            return false;
        }
        return role != Role.HOTBAR;
    }

    private void updateJoystick(float x, float y, float width, float height) {
        float centerX = TouchLayout.joystickCenterX(width);
        float centerY = TouchLayout.joystickCenterY(height);
        float radius = Math.max(1.0f, TouchLayout.joystickRadius(width, height));
        float dx = (x - centerX) / radius;
        float dy = (y - centerY) / radius;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length > 1.0f) {
            dx /= length;
            dy /= length;
        }
        strafe = dx;
        forward = -dy;
    }

    private static Role buttonAt(float x, float y, float width, float height) {
        float radius = TouchLayout.buttonRadius(width, height) * 1.15f;
        float radiusSquared = radius * radius;
        for (Role role : BUTTON_ROLES) {
            float dx = x - TouchLayout.buttonCenterX(role, width, height);
            float dy = y - TouchLayout.buttonCenterY(role, width, height);
            if (dx * dx + dy * dy <= radiusSquared) {
                return role;
            }
        }
        return null;
    }

    private int hotbarSlotAt(float x, float y, float width, float height) {
        // 共享的 HudBuilder 在 HUD 帧缓冲区像素中布局热栏；当
        // SurfaceView 缓冲区已缩放，将这些坐标映射回覆盖视图像素。
        float bufferWidth = width * hudScale;
        float bufferHeight = height * hudScale;
        float slot = TouchLayout.hotbarSlotSize(bufferHeight) / hudScale;
        float gap = TouchLayout.hotbarGap(bufferHeight) / hudScale;
        float startX = TouchLayout.hotbarStartX(bufferWidth, bufferHeight) / hudScale;
        float top = TouchLayout.hotbarTop(bufferHeight) / hudScale;
        float total = 9 * slot + 8 * gap;
        if (y < top - 6.0f || y > top + slot + 10.0f) {
            return -1;
        }
        if (x < startX - 6.0f || x > startX + total + 6.0f) {
            return -1;
        }
        int index = (int) Math.floor((x - startX) / (slot + gap));
        return Math.max(0, Math.min(8, index));
    }

    private static void requireValidSize(float width, float height) {
        if (!(width > 0.0f) || !(height > 0.0f) || !Float.isFinite(width) || !Float.isFinite(height)) {
            throw new IllegalArgumentException("View dimensions must be finite and positive: " + width + "x" + height);
        }
    }
}
