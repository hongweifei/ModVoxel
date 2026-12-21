package dev.modvoxel.client.audio;

/**
 * 平台音频输出使用交错立体声签名 16 位 PCM 帧。通常在 {@link #write} 中实现音频块来调整混合器线程（行写入/AudioTrack 写入）。
 */
public interface AudioSink extends AutoCloseable {

    int channels();

    /**
     * 写入 {@code frames} 立体声帧（{@code 2 * frames} 短裤，左/右交错）。当设备发生故障时，实现会抛出 {@link AudioException}。
     */
    void write(short[] interleavedStereo, int frames);

    default void flush() {
    }

    /** 可以选择在主机生命周期暂停期间暂停设备消耗。 */
    default void pause() {
    }

    /** {@link #pause()} 后恢复设备消耗。 */
    default void resume() {
    }

    @Override
    void close();
}
