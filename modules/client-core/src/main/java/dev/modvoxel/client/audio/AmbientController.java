package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundHandle;

/**
 * 驱动循环天气/环境床和环境状态的背景音乐。切换轨道会停止之前的声部并开始确定性循环；{@code null} 引擎使控制器惰性（无头测试）。曲目选择位于 {@link AmbientTrackSpec}。
 *
 * <p><strong>线程：</strong>可变句柄状态旨在从一个游戏/UI 线程进行更新（通常限制为〜5 Hz）；返回的句柄是线程安全的，并且引擎队列是无锁的。仅当所选床/轨道实际更改时才会分配新句柄。</p>
 */
public final class AmbientController {

    private final AudioEngine engine;
    private SoundHandle ambientHandle;
    private ResourceLocation ambientId;
    private SoundHandle musicHandle;
    private ResourceLocation musicId;

    public AmbientController(AudioEngine engine) {
        this.engine = engine;
    }

    public AudioEngine engine() {
        return engine;
    }

    public ResourceLocation ambientId() {
        return ambientId;
    }

    public ResourceLocation musicId() {
        return musicId;
    }

    /**
     * 更新当前环境的环境和音乐循环。
     *
     * @param deltaSeconds 帧 delta（为未来交叉淡入淡出保留；必须是有限/非负）
     * @param underwater 监听器是否浸入液体中
     * @param inLava 监听器是否淹没在熔岩中
     * @param daylight {@code [0, 1]} 标准化日光
     * @param paused true 而模态暂停菜单会抑制世界氛围
     */
    public void update(float deltaSeconds, boolean underwater, boolean inLava, float daylight, boolean paused) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        if (engine == null || paused) {
            return;
        }
        AmbientTrackSpec.Track ambient = AmbientTrackSpec.ambientFor(underwater, inLava);
        if (ambientHandle == null || ambientHandle.isStopped() || !ambient.sound().equals(ambientId)) {
            if (ambientHandle != null) {
                ambientHandle.stop();
            }
            ambientId = ambient.sound();
            ambientHandle = engine.play(PositionalSound.builder(ambient.sound())
                    .category(ambient.category())
                    .volume(ambient.volume())
                    .looping(true)
                    .priority(ambient.priority())
                    .maxConcurrent(1)
                    .build());
        }
        AmbientTrackSpec.Track music = AmbientTrackSpec.musicFor(daylight);
        if (musicHandle == null || musicHandle.isStopped() || !music.sound().equals(musicId)) {
            if (musicHandle != null) {
                musicHandle.stop();
            }
            musicId = music.sound();
            musicHandle = engine.play(PositionalSound.builder(music.sound())
                    .category(music.category())
                    .volume(music.volume())
                    .looping(true)
                    .priority(music.priority())
                    .maxConcurrent(1)
                    .build());
        }
    }

    /** 停止两个循环并清除活动 ID。 */
    public void stopAll() {
        if (ambientHandle != null) {
            ambientHandle.stop();
            ambientHandle = null;
        }
        if (musicHandle != null) {
            musicHandle.stop();
            musicHandle = null;
        }
        ambientId = null;
        musicId = null;
    }
}
