/**
 * 无头应用程序引导：通过加载器加载模组，组装注册表/事件/世界堆栈，并将 {@link dev.modvoxel.app.GameRuntime} 暴露为前端嵌入外观。
 *
 * <p>默认的 {@link dev.modvoxel.app.Main} 入口点运行有界无头模拟。图形和网络前端直接嵌入 {@link dev.modvoxel.app.GameRuntime}，并且必须从单个模拟线程驱动它，除非另有说明。</p>
 */
package dev.modvoxel.app;
