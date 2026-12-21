/**
 * 面向公共模组的声音契约由引擎、客户端运行时和平台后端共享。
 *
 * <p>该包仅包含不可变值类型，注册表和播放契约；它没有客户端、渲染器或平台依赖性。声音资源是标准化 {@code [-1, 1]} float PCM 中不可变的单声道/立体声 {@link dev.modvoxel.api.sound.PcmBuffer} 实例。可变的运行时状态存在于 {@code dev.modvoxel.client.audio} 中。</p>
 *
 * <ul>
 * <li><strong>不变性：</strong>{@code PcmBuffer}、{@code PositionalSound}、{@code AudioSettings}、{@code SoundListener}、{@code SoundGenerationContext}、{@code AudioDevice} 和 {@code SoundMapping}快照构建后永不改变；{@code with*} 助手返回新实例。</li>
 * <li><strong>线程：</strong>{@link dev.modvoxel.api.sound.SoundRegistry} 对于模组初始化和并发音频线程解析来说，读取和写入是线程安全的。{@link dev.modvoxel.api.sound.SoundHandle} 控制方法是线程安全的，并将命令排队到音频线程；它们在设备 I/O 上从不音频块。</li>
 * <li><strong>注册：</strong>模组注册资产或程序 {@code SoundSource} 至 {@code ModContext.sounds()}/{@code GameRuntime.sounds()}；覆盖 {@code modvoxel} id 会替换内置的程序提示。</li>
 * </ul>
 */
package dev.modvoxel.api.sound;
