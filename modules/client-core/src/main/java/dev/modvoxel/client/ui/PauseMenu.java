package dev.modvoxel.client.ui;

import java.util.List;

/** 具有确定性按钮命中测试的平台中立暂停菜单模型。 */
public final class PauseMenu {

    /** 单击暂停按钮时桌面层执行的操作。 */
    public enum Action {
        RESUME,
        TOGGLE_FLY,
        SCREENSHOT,
        QUIT
    }

    public record Button(Action action, String label) {
    }

    public static final int BUTTON_COUNT = 4;
    private boolean flying;

    public PauseMenu() {
        this(false);
    }

    public PauseMenu(boolean flying) {
        this.flying = flying;
    }

    public boolean isFlying() {
        return flying;
    }

    public void setFlying(boolean flying) {
        this.flying = flying;
    }

    public List<Button> buttons() {
        return List.of(
                new Button(Action.RESUME, "RESUME"),
                new Button(Action.TOGGLE_FLY, "FLY: " + (flying ? "ON" : "OFF")),
                new Button(Action.SCREENSHOT, "SCREENSHOT"),
                new Button(Action.QUIT, "QUIT"));
    }

    public static int buttonWidth(int screenWidth) {
        return Math.max(180, Math.min(280, screenWidth - 80));
    }

    public static int buttonHeight(int screenHeight) {
        return Math.max(32, Math.min(46, screenHeight / 12));
    }

    public static int buttonGap(int screenHeight) {
        return Math.max(6, buttonHeight(screenHeight) / 5);
    }

    /** 按钮列的左上角像素 x。 */
    public static int buttonX(int screenWidth) {
        return (screenWidth - buttonWidth(screenWidth)) / 2;
    }

    /** {@code [0, 4)} 中按钮 {@code index} 的左上角像素 y。 */
    public static int buttonY(int index, int screenHeight) {
        if (index < 0 || index >= BUTTON_COUNT) {
            throw new IndexOutOfBoundsException("Button index " + index + " outside [0, " + BUTTON_COUNT + ")");
        }
        int height = buttonHeight(screenHeight);
        int gap = buttonGap(screenHeight);
        int total = BUTTON_COUNT * height + (BUTTON_COUNT - 1) * gap;
        int panelHeight = total + 120;
        int panelY = Math.max(0, (screenHeight - panelHeight) / 2);
        return panelY + 74 + index * (height + gap);
    }

    /** 按钮 {@code index} 的矩形。 */
    public InventoryLayout.Rect buttonRect(int index, int screenWidth, int screenHeight) {
        int x = buttonX(screenWidth);
        int y = buttonY(index, screenHeight);
        return new InventoryLayout.Rect(x, y, x + buttonWidth(screenWidth), y + buttonHeight(screenHeight));
    }

    /** 返回像素位置处的按钮动作，或在按钮之外时返回 null。 */
    public Action buttonAt(float x, float y, int screenWidth, int screenHeight) {
        List<Button> buttons = buttons();
        for (int index = 0; index < buttons.size(); index++) {
            if (buttonRect(index, screenWidth, screenHeight).contains(x, y)) {
                return buttons.get(index).action();
            }
        }
        return null;
    }
}
