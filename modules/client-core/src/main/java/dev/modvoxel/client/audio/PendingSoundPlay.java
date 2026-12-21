package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.PositionalSound;

/** 一个延迟句柄支持的播放请求正在等待音频线程解析。 */
record PendingSoundPlay(PositionalSound request, DeferredSoundHandle handle) {
}
