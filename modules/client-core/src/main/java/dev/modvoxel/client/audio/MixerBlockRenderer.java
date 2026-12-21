package dev.modvoxel.client.audio;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 音频线程音频块渲染器将活动 {@link MixerVoice} 槽位混合到立体声浮点缓冲区中，并具有线性重采样、衰减、平移、削波安全求和和峰值测量。使用可重用的声部槽位、监听器临时双打，并且没有每音频块分配；快速路径无需插值即可处理 1:1 单声道/立体声播放。
 */
final class MixerBlockRenderer {

    private MixerBlockRenderer() {
    }

    /**
     * 将所有活动声部混合到 {@code mixLeft}/{@code mixRight} 中并返回钳位峰值幅度。{@code listenerPose} 是 {@code [px, py, pz, rightX, rightY, rightZ]}。
     */
    static float render(MixerVoice[] voices, int sampleRate, AudioSettings settings,
            EntityPositionResolver resolver, double[] listenerPose,
            float[] mixLeft, float[] mixRight, int frames) {
        double listenerPosX = listenerPose[0];
        double listenerPosY = listenerPose[1];
        double listenerPosZ = listenerPose[2];
        double rightVecX = listenerPose[3];
        double rightVecY = listenerPose[4];
        double rightVecZ = listenerPose[5];

        float masterGain = settings.categoryGain(SoundCategory.MASTER);
        float musicGain = settings.categoryGain(SoundCategory.MUSIC);
        float ambientGain = settings.categoryGain(SoundCategory.AMBIENT);
        float effectsGain = settings.categoryGain(SoundCategory.BLOCK);
        boolean muted = settings.muted();

        for (MixerVoice voice : voices) {
            if (!voice.active || voice.paused) {
                continue;
            }
            if (voice.entityId >= 0) {
                Vec3 resolved = resolver.resolve(voice.entityId);
                if (resolved == null) {
                    if (!voice.fallbackHasPosition) {
                        voice.deactivate();
                        continue;
                    }
                    voice.posX = voice.fallbackX;
                    voice.posY = voice.fallbackY;
                    voice.posZ = voice.fallbackZ;
                    voice.hasPosition = true;
                } else {
                    voice.posX = resolved.x();
                    voice.posY = resolved.y();
                    voice.posZ = resolved.z();
                    voice.hasPosition = true;
                }
            }
            float categoryGain = muted ? 0.0f : switch (voice.category) {
                case MASTER -> masterGain;
                case MUSIC -> musicGain;
                case AMBIENT, WEATHER -> ambientGain;
                case BLOCK, ENTITY, PLAYER, UI -> effectsGain;
            };
            float baseGain = categoryGain * voice.volume;
            float pan = voice.pan;
            if (voice.positional) {
                if (!voice.hasPosition) {
                    voice.deactivate();
                    continue;
                }
                double dx = voice.posX - listenerPosX;
                double dy = voice.posY - listenerPosY;
                double dz = voice.posZ - listenerPosZ;
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double attenuation = voice.attenuation.factor(distance, voice.range);
                baseGain *= (float) attenuation;
                if (distance > 1.0e-4) {
                    double dot = (dx * rightVecX + dy * rightVecY + dz * rightVecZ) / distance;
                    pan = (float) Math.max(-1.0, Math.min(1.0, dot));
                } else {
                    pan = 0.0f;
                }
            }
            float leftGain = baseGain * (pan > 0.0f ? 1.0f - pan : 1.0f);
            float rightGain = baseGain * (pan < 0.0f ? 1.0f + pan : 1.0f);
            float[] srcLeft = voice.leftRaw;
            int length = srcLeft.length;
            if (length == 0) {
                voice.deactivate();
                continue;
            }
            double step = voice.buffer.sampleRate() / (double) sampleRate * voice.pitch;
            double cursor = voice.cursor;
            boolean looping = voice.looping;
            if (leftGain == 0.0f && rightGain == 0.0f) {
                cursor += step * frames;
                if (looping) {
                    cursor %= length;
                } else if (cursor >= length) {
                    voice.deactivate();
                    continue;
                }
                voice.cursor = cursor;
                continue;
            }
            boolean finished = false;
            if (Math.abs(step - 1.0) < 1.0e-7 && !voice.stereo) {
                // 快速路径：1:1 单声道播放，无需每个样本插值数学。
                float gl = leftGain;
                float gr = rightGain;
                int frame = 0;
                while (frame < frames) {
                    int index = (int) cursor;
                    if (looping) {
                        if (index >= length) {
                            cursor -= length * (double) (int) (cursor / length);
                            index = (int) cursor;
                        }
                    } else if (index >= length) {
                        finished = true;
                        break;
                    }
                    int run = Math.min(frames - frame, length - index);
                    for (int k = 0; k < run; k++) {
                        float sample = srcLeft[index + k];
                        mixLeft[frame + k] += sample * gl;
                        mixRight[frame + k] += sample * gr;
                    }
                    frame += run;
                    cursor += run;
                }
            } else if (Math.abs(step - 1.0) < 1.0e-7 && voice.stereo) {
                float[] srcRight = voice.rightRaw;
                float gl = leftGain;
                float gr = rightGain;
                int frame = 0;
                while (frame < frames) {
                    int index = (int) cursor;
                    if (looping) {
                        if (index >= length) {
                            cursor %= length;
                            index = (int) cursor;
                        }
                    } else if (index >= length) {
                        finished = true;
                        break;
                    }
                    int run = Math.min(frames - frame, length - index);
                    for (int k = 0; k < run; k++) {
                        mixLeft[frame + k] += srcLeft[index + k] * gl;
                        mixRight[frame + k] += srcRight[index + k] * gr;
                    }
                    frame += run;
                    cursor += run;
                }
            } else if (voice.stereo) {
                float[] srcRight = voice.rightRaw;
                float gl = leftGain;
                float gr = rightGain;
                for (int frame = 0; frame < frames; frame++) {
                    if (looping) {
                        if (cursor >= length) {
                            cursor %= length;
                        }
                    } else if (cursor >= length) {
                        finished = true;
                        break;
                    }
                    int index0 = (int) cursor;
                    double fraction = cursor - index0;
                    int index1 = index0 + 1;
                    if (index1 >= length) {
                        index1 = looping ? 0 : index0;
                    }
                    float l = (float) (srcLeft[index0] + (srcLeft[index1] - srcLeft[index0]) * fraction);
                    float r = (float) (srcRight[index0] + (srcRight[index1] - srcRight[index0]) * fraction);
                    mixLeft[frame] += l * gl;
                    mixRight[frame] += r * gr;
                    cursor += step;
                }
            } else {
                float gl = leftGain;
                float gr = rightGain;
                for (int frame = 0; frame < frames; frame++) {
                    if (looping) {
                        if (cursor >= length) {
                            cursor %= length;
                        }
                    } else if (cursor >= length) {
                        finished = true;
                        break;
                    }
                    int index0 = (int) cursor;
                    double fraction = cursor - index0;
                    int index1 = index0 + 1;
                    if (index1 >= length) {
                        index1 = looping ? 0 : index0;
                    }
                    float sample = (float) (srcLeft[index0] + (srcLeft[index1] - srcLeft[index0]) * fraction);
                    mixLeft[frame] += sample * gl;
                    mixRight[frame] += sample * gr;
                    cursor += step;
                }
            }
            voice.cursor = cursor;
            if (finished) {
                voice.deactivate();
            }
        }
        float peak = 0.0f;
        for (int frame = 0; frame < frames; frame++) {
            float l = mixLeft[frame];
            float r = mixRight[frame];
            if (l > 1.0f) {
                l = 1.0f;
            } else if (l < -1.0f) {
                l = -1.0f;
            }
            if (r > 1.0f) {
                r = 1.0f;
            } else if (r < -1.0f) {
                r = -1.0f;
            }
            mixLeft[frame] = l;
            mixRight[frame] = r;
            float magnitude = Math.max(Math.abs(l), Math.abs(r));
            if (magnitude > peak) {
                peak = magnitude;
            }
        }
        return peak;
    }
}
