/**
 * 桌面音频后端超过 {@code javax.sound.sampled}。{@link dev.modvoxel.desktop.audio.JavaSoundAudioBackend} 实现平台中立 {@code AudioBackend}/{@code AudioSink}契约；内部设备发现和输出端 I/O 位于此包中的包私有帮助程序中。
 *
 * <p>打开、写入和关闭由共享音频线程驱动；故障表面为 {@code AudioException}，因此客户端可以退回到静音模式而不会崩溃。不需要 LWJGL OpenAL 依赖性。</p>
 */
package dev.modvoxel.desktop.audio;
