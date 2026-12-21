package dev.modvoxel.android.ui;

/** 左上角覆盖菜单按钮的共享布局几何图形。 */
final class OverlayMenuLayout {

    static final OverlayActions.MenuButton[] MENU_BUTTONS = {
            OverlayActions.MenuButton.PAUSE,
            OverlayActions.MenuButton.INVENTORY,
            OverlayActions.MenuButton.DEBUG,
            OverlayActions.MenuButton.QUALITY
    };

    private OverlayMenuLayout() {
    }

    static float radius(int width, int height) {
        return Math.max(14.0f, Math.min(width, height) * 0.030f);
    }

    static float centerX(OverlayActions.MenuButton button, int width, float radius) {
        float startX = Math.max(radius, width * 0.02f);
        int index = button.ordinal();
        return startX + radius + index * (2.8f * radius);
    }

    static float centerY(int height, float radius) {
        return Math.max(radius, height * 0.02f) + radius;
    }

    static OverlayActions.MenuButton menuAt(float x, float y, int width, int height) {
        float radius = radius(width, height);
        for (OverlayActions.MenuButton button : MENU_BUTTONS) {
            float centerX = centerX(button, width, radius);
            float centerY = centerY(height, radius);
            if (x >= centerX - radius && x <= centerX + radius
                    && y >= centerY - radius && y <= centerY + radius) {
                return button;
            }
        }
        return null;
    }
}
