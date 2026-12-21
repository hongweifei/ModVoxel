/**
 * 桌面会话编排。{@link dev.modvoxel.desktop.session.ClientSession} 是稳定的公共立面（打开/运行/关闭）；剩下的类是协作类共享 {@link dev.modvoxel.desktop.session.SessionContext}：
 *
 * <ul>
 * <li>{@code ClientSession}：自举，帧循环接线和命令关闭</li>
 * <li>{@code WorldManager}：运行时所有权，世界交换，保存/加载和演示碎片</li>
 * <li>{@code ScreenRouter}、{@code UiSession}：界面堆栈、设置、视口、吐司、聊天</li>
 * <li>{@code InputRouter}、{@code SignEditorController}：游戏玩法/UI/IME 输入和符号编辑</li>
 * <li>{@code AudioController}，{@code FrameRenderer}，{@code AmbientEffects}，{@code CursorManager}</li>
 * <li>{@code BenchmarkRecorder}、{@code ResizeSmoke}：基准阶段并调整烟雾诊断大小</li>
 * </ul>
 *
 * <p>线程：每个协作者都仅限于渲染线程。音频设备 I/O 在 {@code AudioEngine}
 * 工作线程上运行；回调仅将声音请求排队。生命周期：资源由 {@code ClientSession#open} 创建，由 {@code ClientSession#close} 按相反顺序释放（音频、清单光标、光标、区块、场景渲染器、表面、设备、后端、运行时）；关闭两次是无操作。</p>
 */
package dev.modvoxel.desktop.session;
