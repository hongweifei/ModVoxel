package dev.modvoxel.api.sound;

import java.util.Objects;

/**
 * 描述可选择的音频输出设备。
 *
 * @param id 设置中使用的稳定平台标识符
 * @param name 人类可读的设备名称
 * @param defaultDevice 平台是否将此标记为默认输出
 * @param available 设备当前是否可用
 */
public record AudioDevice(String id, String name, boolean defaultDevice, boolean available) {

    public static final AudioDevice DEFAULT = new AudioDevice("default", "Default output", true, true);

    public AudioDevice {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Device id must not be blank");
        }
        name = name == null || name.isBlank() ? id : name;
    }
}
