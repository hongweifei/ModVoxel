/**
 * 适用于 Android 的 GL-线程客户端编排。
 *
 * <p>{@code GameRenderer} 是公共 {@code GLSurfaceView.Renderer}
 * 门面。它委托给单一职责协调员：{@code ClientSession} 拥有运行时/世界/玩家状态和持久性，{@code GlRenderCoordinator} 拥有 EGL/GLES 资源和质量缩放，{@code UiCoordinator} 是菜单/设置上的 UI 外观，库存，输入调度，符号编辑器/IME，HUD/调试和覆盖-缓存合作者，{@code AudioCoordinator} 拥有游戏音频挂钩，{@code BenchmarkCoordinator} 拥有计时输出，{@code FrameLoop} 运行每个帧更新/渲染序列。主机线程规则：UI-线程调用者通过命令队列发布工作；GL
 * 对象和游戏状态仅在 GL 线程上接触。</p>
 */
package dev.modvoxel.android.client;
