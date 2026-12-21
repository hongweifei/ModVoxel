package dev.modvoxel.render;

import java.util.Objects;

/**
 * 窗口或偏离界面表面的参数。
 *
 * @param title 窗口标题，对于偏离界面表面忽略
 * @param width 初始宽度（以像素为单位），正数
 * @param height 初始高度（以像素为单位），正数
 * @param vsync 请求垂直同步
 * @param resizable 允许用户调整窗口大小
 * @param highDpi 在支持时请求高 DPI 可绘制对象
 */
public record SurfaceDescriptor(String title, int width, int height, boolean vsync, boolean resizable, boolean highDpi) {

    public SurfaceDescriptor {
        Objects.requireNonNull(title, "title");
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Surface dimensions must be positive");
        }
    }

    public static SurfaceDescriptor window(String title, int width, int height) {
        return new SurfaceDescriptor(title, width, height, true, true, true);
    }

    public static SurfaceDescriptor offscreen(int width, int height) {
        return new SurfaceDescriptor("offscreen", width, height, false, false, false);
    }
}
