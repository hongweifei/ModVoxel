package dev.modvoxel.client.audio;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.SoundListener;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Seqlock 发布了监听器位姿/右向量。游戏/渲染线程在不分配或锁定的情况下写入原语；音频线程在音频块渲染期间将一致的六双快照读取到可重用的临时数组中。基于对象的 {@link #listener()} 视图对于渲染循环之外的调用者/测试来说是一种便利 API。
 */
final class MixerListenerState {

    private final AtomicLong sequence = new AtomicLong();
    private double listenerX;
    private double listenerY;
    private double listenerZ;
    private double rightX = 1.0;
    private double rightY;
    private double rightZ;

    void setPrimitives(double px, double py, double pz, double rx, double ry, double rz) {
        long current = sequence.get();
        sequence.set(current + 1);
        listenerX = px;
        listenerY = py;
        listenerZ = pz;
        rightX = rx;
        rightY = ry;
        rightZ = rz;
        sequence.set(current + 2);
    }

    /** 从监听器基导出归一化右向量并发布。 */
    void setListener(SoundListener listener) {
        Objects.requireNonNull(listener, "listener");
        Vec3 position = listener.position();
        Vec3 forward = listener.forward();
        Vec3 up = listener.up();
        double rx = forward.y() * up.z() - forward.z() * up.y();
        double ry = forward.z() * up.x() - forward.x() * up.z();
        double rz = forward.x() * up.y() - forward.y() * up.x();
        double length = Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (length < 1.0e-9) {
            rx = 1.0;
            ry = 0.0;
            rz = 0.0;
        } else {
            rx /= length;
            ry /= length;
            rz /= length;
        }
        setPrimitives(position.x(), position.y(), position.z(), rx, ry, rz);
    }

    /**
     * 将一致的姿势读入 {@code out[0..5]} = {@code px, py, pz, rx, ry, rz}。该数组是调用者拥有的临时数组，因此音频线程渲染永远不会分配。
     */
    void readPose(double[] out) {
        while (true) {
            long start = sequence.get();
            if ((start & 1L) != 0L) {
                Thread.onSpinWait();
                continue;
            }
            double px = listenerX;
            double py = listenerY;
            double pz = listenerZ;
            double rx = rightX;
            double ry = rightY;
            double rz = rightZ;
            if (sequence.get() == start) {
                out[0] = px;
                out[1] = py;
                out[2] = pz;
                out[3] = rx;
                out[4] = ry;
                out[5] = rz;
                return;
            }
        }
    }

    SoundListener listener() {
        while (true) {
            long start = sequence.get();
            if ((start & 1L) != 0L) {
                Thread.onSpinWait();
                continue;
            }
            double px = listenerX;
            double py = listenerY;
            double pz = listenerZ;
            double rx = rightX;
            double ry = rightY;
            double rz = rightZ;
            if (sequence.get() == start) {
                // 从右开始重建向前 = 向前 x 向上，向上 = （0,1,0）：向前 = （rz，0, -rx）。
                double fx = rz;
                double fz = -rx;
                double len = Math.sqrt(fx * fx + fz * fz);
                if (len < 1.0e-9) {
                    fx = 0.0;
                    fz = -1.0;
                } else {
                    fx /= len;
                    fz /= len;
                }
                return new SoundListener(new Vec3(px, py, pz), new Vec3(fx, 0.0, fz), new Vec3(0.0, 1.0, 0.0));
            }
        }
    }
}
