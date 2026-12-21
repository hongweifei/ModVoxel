package dev.modvoxel.client.ui;

/** 行和列内使用的空的灵活或固定空间。 */
public class UiSpacer extends UiNode {

    public UiSpacer() {
        grow(1.0f);
    }

    public static UiSpacer flexible() {
        return new UiSpacer();
    }

    public static UiSpacer fixed(float width, float height) {
        UiSpacer spacer = new UiSpacer();
        spacer.grow(0.0f);
        spacer.size(width, height);
        return spacer;
    }

    public static UiSpacer horizontal(float width) {
        return fixed(width, 0.0f);
    }

    public static UiSpacer vertical(float height) {
        return fixed(0.0f, height);
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        return clampSize(0.0f, 0.0f);
    }

    @Override
    public void draw(UiPainter painter) {
        // 间隔物不绘制任何内容。
    }
}
