/**
 * 在 16 位 PCM 流模式下，Android 音频后端通过 {@code AudioTrack} 输出。{@link dev.modvoxel.android.audio.AndroidAudioBackend} 是公共 {@code AudioBackend}/{@code AudioSink} 实现；创建过程、输出端生命周期与统计以及 procfs
 * 线程 CPU 诊断是此包中的包私有协作者。
 *
 * <p>后端使用 {@code USAGE_GAME}/{@code CONTENT_TYPE_SONIFICATION}，请求带优雅回退和小目标缓冲区的低延迟性能模式，并支持宿主生命周期暂停/恢复，使共享混音器线程在后台时仍能渲染音频块。它通过 {@code AndroidAudioBackend.SinkStats} 报告供基准日志使用的运行时统计信息，且不影响音频热路径。</p>
 */
package dev.modvoxel.android.audio;
