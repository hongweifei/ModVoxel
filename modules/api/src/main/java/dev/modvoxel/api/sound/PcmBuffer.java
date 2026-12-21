package dev.modvoxel.api.sound;

import java.util.Arrays;
import java.util.Objects;

/**
 * 标准化 {@code [-1, 1]} 浮动范围内的不可变单声道或立体声线性 PCM 音频资源。Mono 缓冲区存储一个样本数组并为两个通道返回它；Stereo 缓冲区存储配对的右通道并将两个数组公开为混音器热路径只读。
 */
public final class PcmBuffer {

    /** 引擎混音器和程序库使用的默认采样率。 */
    public static final int DEFAULT_SAMPLE_RATE = 48_000;

    private final int sampleRate;
    private final float[] samples;
    private final float[] rightSamples;

    public PcmBuffer(int sampleRate, float[] samples) {
        this(sampleRate, samples, null);
    }

    public PcmBuffer(int sampleRate, float[] leftSamples, float[] rightSamples) {
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("Sample rate must be positive, got " + sampleRate);
        }
        Objects.requireNonNull(leftSamples, "samples");
        if (rightSamples != null && rightSamples.length != leftSamples.length) {
            throw new IllegalArgumentException(
                    "Stereo channels must have equal length: " + leftSamples.length + " vs " + rightSamples.length);
        }
        this.sampleRate = sampleRate;
        this.samples = leftSamples.clone();
        this.rightSamples = rightSamples == null ? null : rightSamples.clone();
    }

    public static PcmBuffer of(float[] samples) {
        return new PcmBuffer(DEFAULT_SAMPLE_RATE, samples);
    }

    public static PcmBuffer of(int sampleRate, float[] samples) {
        return new PcmBuffer(sampleRate, samples);
    }

    public static PcmBuffer stereo(int sampleRate, float[] leftSamples, float[] rightSamples) {
        return new PcmBuffer(sampleRate, leftSamples, rightSamples);
    }

    public static PcmBuffer silence(int sampleRate, int frames) {
        if (frames < 0) {
            throw new IllegalArgumentException("Frames must not be negative, got " + frames);
        }
        return new PcmBuffer(sampleRate, new float[frames]);
    }

    public int sampleRate() {
        return sampleRate;
    }

    public int channels() {
        return rightSamples == null ? 1 : 2;
    }

    public boolean isStereo() {
        return rightSamples != null;
    }

    public int length() {
        return samples.length;
    }

    public double durationSeconds() {
        return sampleRate == 0 ? 0.0 : samples.length / (double) sampleRate;
    }

    public float sample(int index) {
        return samples[index];
    }

    public float rightSample(int index) {
        return rightSamples == null ? samples[index] : rightSamples[index];
    }

    /** 混音器热路径使用的左/单声道通道的直接只读视图。 */
    public float[] rawSamples() {
        return samples;
    }

    /** 右通道的直接只读视图，或单声道缓冲区的 {@code null}。 */
    public float[] rawRightSamples() {
        return rightSamples;
    }

    public float[] toArray() {
        return samples.clone();
    }

    public float[] toRightArray() {
        return rightSamples == null ? samples.clone() : rightSamples.clone();
    }

    /** 在小数帧索引处线性插值左/单声道样本。 */
    public float sampleLinear(double frame) {
        return interpolate(samples, frame);
    }

    /** 在小数帧索引处线性插值的右通道样本。 */
    public float sampleRightLinear(double frame) {
        return rightSamples == null ? sampleLinear(frame) : interpolate(rightSamples, frame);
    }

    private static float interpolate(float[] channel, double frame) {
        if (frame < 0.0 || frame > channel.length - 1) {
            return 0.0f;
        }
        int index = (int) frame;
        double fraction = frame - index;
        float first = channel[index];
        if (fraction <= 0.0 || index + 1 >= channel.length) {
            return first;
        }
        return (float) (first + (channel[index + 1] - first) * fraction);
    }

    public float sampleAt(double seconds) {
        return sampleLinear(seconds * sampleRate);
    }

    public float peakAbs() {
        float peak = 0.0f;
        for (float value : samples) {
            float magnitude = Math.abs(value);
            if (magnitude > peak) {
                peak = magnitude;
            }
        }
        if (rightSamples != null) {
            for (float value : rightSamples) {
                float magnitude = Math.abs(value);
                if (magnitude > peak) {
                    peak = magnitude;
                }
            }
        }
        return peak;
    }

    public float rms() {
        if (samples.length == 0) {
            return 0.0f;
        }
        double sum = 0.0;
        for (float value : samples) {
            sum += value * value;
        }
        int count = samples.length;
        if (rightSamples != null) {
            for (float value : rightSamples) {
                sum += value * value;
            }
            count += rightSamples.length;
        }
        return (float) Math.sqrt(sum / count);
    }

    public boolean contentEquals(PcmBuffer other) {
        if (other == null || other.sampleRate != sampleRate
                || other.samples.length != samples.length
                || (other.rightSamples == null) != (rightSamples == null)) {
            return false;
        }
        if (!Arrays.equals(samples, other.samples)) {
            return false;
        }
        return rightSamples == null || Arrays.equals(rightSamples, other.rightSamples);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof PcmBuffer buffer && contentEquals(buffer);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * sampleRate + Arrays.hashCode(samples)) + Arrays.hashCode(rightSamples);
    }

    @Override
    public String toString() {
        return "PcmBuffer[sampleRate=" + sampleRate + ", frames=" + samples.length
                + ", channels=" + channels() + "]";
    }
}
