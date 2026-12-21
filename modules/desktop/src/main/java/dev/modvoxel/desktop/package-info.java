/**
 * 桌面客户端入口点。{@link dev.modvoxel.desktop.DesktopMain} 解析 CLI 选项并委托给 {@link dev.modvoxel.desktop.session.ClientSession}；配置位于 {@code dev.modvoxel.desktop.config}、GLFW/{@code dev.modvoxel.desktop.input} 和 {@code dev.modvoxel.desktop.client} 中的输入翻译，以及 {@code gl}、{@code vk}、{@code render} 和 {@code audio} 包中的渲染后端。
 *
 * <p>所有会话/窗口/UI 突变都发生在渲染线程上。资源所有者实现 {@link java.lang.AutoCloseable} 并由会话以反向依赖顺序关闭。</p>
 */
package dev.modvoxel.desktop;
