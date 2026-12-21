package dev.modvoxel.client.ui.internal.host;

import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiTheme;

import java.util.Objects;

/**
 * 一个排队主机 toast 的可变记录。消息/状态/图标在创建后不可变；只有经过的年龄在主机的固定时间步长下前进。
 */
public final class UiToast {

    final String message;
    final UiTheme.Status status;
    final float durationSeconds;
    final UiIcon icon;
    float ageSeconds;

    public UiToast(String message, UiTheme.Status status, float durationSeconds, UiIcon icon) {
        this.message = Objects.requireNonNull(message, "message");
        this.status = status == null ? UiTheme.Status.NEUTRAL : status;
        this.durationSeconds = Math.max(0.1f, durationSeconds);
        this.icon = icon;
    }

    public String message() {
        return message;
    }

    public UiTheme.Status status() {
        return status;
    }

    public float durationSeconds() {
        return durationSeconds;
    }

    public UiIcon icon() {
        return icon;
    }

    public float ageSeconds() {
        return ageSeconds;
    }

    public void advance(float deltaSeconds) {
        ageSeconds += Math.max(0.0f, deltaSeconds);
    }

    public boolean expired() {
        return ageSeconds >= durationSeconds;
    }
}
