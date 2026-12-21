package dev.modvoxel.client.audio;

/** 当音频输出后端无法打开、写入或关闭时引发。 */
public final class AudioException extends RuntimeException {

    public AudioException(String message) {
        super(message);
    }

    public AudioException(String message, Throwable cause) {
        super(message, cause);
    }
}
