/**
 * GLFW 窗口主机（{@link dev.modvoxel.desktop.client.ClientWindow}），具有几何缓存（{@link dev.modvoxel.desktop.client.WindowMetrics}）、实时窗口模式切换（{@link dev.modvoxel.desktop.client.WindowModeController}）、IME/preadit 绑定（{@link dev.modvoxel.desktop.client.GlfwImeBinding}）和着色器资源加载（{@link dev.modvoxel.desktop.client.ShaderResources}）。窗口在渲染线程上创建和销毁，并在 {@code dev.modvoxel.desktop.input.ImeFocusController} 中强制执行 IME
 * 所有权规则。
 */
package dev.modvoxel.desktop.client;
