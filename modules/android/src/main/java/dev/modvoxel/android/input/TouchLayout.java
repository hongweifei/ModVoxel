package dev.modvoxel.android.input;

/**
 * Android 触摸覆盖层的纯几何：操纵杆、action-按钮集群和热键点击测试。输入是覆盖视图像素；所有坐标都与绘图叠加层和共享的 {@code HudBuilder} 热栏布局匹配。
 */
public final class TouchLayout {

    /** 为左操纵杆区域保留的视图宽度的一部分。 */
    public static final float JOYSTICK_ZONE_FRACTION = 0.45f;

    private TouchLayout() {
    }

    public static float joystickCenterX(float width) {
        return width * 0.15f;
    }

    public static float joystickCenterY(float height) {
        return height * 0.68f;
    }

    public static float joystickRadius(float width, float height) {
        return Math.min(width, height) * 0.16f;
    }

    public static float buttonRadius(float width, float height) {
        float min = Math.min(width, height);
        return isPortrait(width, height) ? Math.max(18.0f, min * 0.06f) : min * 0.075f;
    }

    static boolean isPortrait(float width, float height) {
        return height > width * 1.15f;
    }

    /**
     * 按钮簇：两列，每列三个按钮固定在右下角，间隔 2.8 半径，因此击中圆圈（1.15
     * 半径）在横向纵横比下不会重叠。顶行：NEXT（左）、FLY（右）；中：DOWN（左）、UP（右）；底部：PLACE（左）、BREAK（右）。
     */
    public static float buttonCenterX(TouchControls.Role role, float width, float height) {
        float radius = buttonRadius(width, height);
        float rightX = width - 1.5f * radius;
        float leftX = rightX - 2.8f * radius;
        return switch (role) {
            case BUTTON_FLY, BUTTON_UP, BUTTON_BREAK -> rightX;
            case BUTTON_NEXT, BUTTON_DOWN, BUTTON_PLACE -> leftX;
            default -> throw new IllegalArgumentException("Not a button role: " + role);
        };
    }

    public static float buttonCenterY(TouchControls.Role role, float width, float height) {
        float radius = buttonRadius(width, height);
        float bottomY = height - 1.55f * radius;
        if (isPortrait(width, height)) {
            float hotbarReserve = hotbarSlotSize(height) + Math.max(10.0f, height * 0.04f);
            bottomY = height - hotbarReserve - 1.35f * radius;
        }
        float rowStep = 2.8f * radius;
        return switch (role) {
            case BUTTON_BREAK, BUTTON_PLACE -> bottomY;
            case BUTTON_UP, BUTTON_DOWN -> bottomY - rowStep;
            case BUTTON_FLY, BUTTON_NEXT -> bottomY - 2.0f * rowStep;
            default -> throw new IllegalArgumentException("Not a button role: " + role);
        };
    }

    /** 对于相同的帧缓冲区尺寸，Hotbar 槽位尺寸匹配 {@code HudBuilder}。 */
    public static float hotbarSlotSize(float height) {
        return Math.max(30.0f, Math.min(64.0f, height / 15.0f));
    }

    /** 热栏间隙匹配 {@code HudBuilder}。 */
    public static float hotbarGap(float height) {
        return Math.max(2.0f, hotbarSlotSize(height) * 0.08f);
    }

    /** 热栏左边缘匹配 {@code HudBuilder}。 */
    public static float hotbarStartX(float width, float height) {
        float slot = hotbarSlotSize(height);
        float gap = hotbarGap(height);
        float total = 9 * slot + 8 * gap;
        return (width - total) * 0.5f;
    }

    /** 热栏顶部边缘匹配 {@code HudBuilder}。 */
    public static float hotbarTop(float height) {
        float slot = hotbarSlotSize(height);
        return height - slot - Math.max(10.0f, height * 0.04f);
    }
}
