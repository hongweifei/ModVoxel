package dev.modvoxel.render;

/**
 * 渲染后端或表面报告的失败。后端使用它进行初始化、管线/着色器编译和表面损失错误；调用者可能会在模拟边界将其视为致命的。
 */
public final class RenderException extends RuntimeException {

    public RenderException(String message) {
        super(message);
    }

    public RenderException(String message, Throwable cause) {
        super(message, cause);
    }
}
