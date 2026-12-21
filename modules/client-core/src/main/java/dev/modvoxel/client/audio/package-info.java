/**
 * 独立于平台的客户端音频运行时：分辨率/缓存、声部混合、后台输出、游戏触发路由、环境/音乐控制和无头验证。
 *
 * <p>公共入口点是 {@link dev.modvoxel.client.audio.AudioEngine}（线程运行时），{@link dev.modvoxel.client.audio.SoundBank}（有界合成缓存），{@link dev.modvoxel.client.audio.AudioMixer}（确定性声部混合器），{@link dev.modvoxel.client.audio.GameplaySoundSink}（事件/UI 路由），{@link dev.modvoxel.client.audio.AmbientController}（环境床/音乐）以及 {@code AudioBackend}/{@code AudioSink} 平台契约。平台实现位于 {@code dev.modvoxel.desktop.audio} 和 {@code dev.modvoxel.android.audio}；合成存在于 {@code dev.modvoxel.client.audio.synth}。</p>
 *
 * <h2>线程模型</h2>
 * <ul>
 * <li>游戏/渲染线程调用 {@code updateListener}、池化原始 {@code playSpatial}/{@code playGlobal}/{@code playGlobalLoop}/{@code playAtEntity} 入队方法和 {@code GameplaySoundSink} 触发器。这些路径在预热后不执行综合、缓存查找或每次调用堆分配。</li>
 * <li>public {@code play(PositionalSound)} 返回 {@code SoundHandle}；线程引擎将请求推迟到有界无锁队列中，并在音频线程上解析它。</li>
 * <li>{@code ModVoxel-Audio} 线程拥有所有混音器状态，解析来自有界 LRU{@code SoundBank}缓存的声音，渲染固定的音频块并将它们写入平台 {@code AudioSink}。它在空闲/暂停时停车，并在负载下削减其声部预算。</li>
 * <li>低优先级 {@code ModVoxel-AudioWarmup} 线程预先合成一个小的、延迟的、字节/计数限制的短提示集；长循环在第一次使用时会被延迟合成。</li>
 * </ul>
 *
 * <h2>命名和布局</h2>
 * <ul>
 * <li>Facade API 名称稳定且公开；内聚内部协作者是该包中的包私有顶级类（例如，mixer 命令/声部/渲染器、缓存、映射规则、路由缓存、预热服务）。</li>
 * <li>所有可变的状态都用其所属线程记录；跨线程状态是基于 volatile、原子、seqlock 或无锁环的。</li>
 * </ul>
 */
package dev.modvoxel.client.audio;
