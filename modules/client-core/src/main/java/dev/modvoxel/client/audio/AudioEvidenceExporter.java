package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 将代表性合成线索写入 16 位 WAV 词干以及 {@code analysis.txt} 报告以获取离线质量证据（由 {@code --audio-test --audio-export <dir>} 和测试使用）。量化使用共享的 {@link PcmQuantizer}，因此茎与混音器输出路径匹配。
 */
final class AudioEvidenceExporter {

    private static final int RATE = 48_000;

    private AudioEvidenceExporter() {
    }

    static List<String> export(Path directory) {
        List<String> report = new ArrayList<>();
        try {
            Files.createDirectories(directory);
            List<ResourceLocation> reps = List.of(
                    MaterialKind.STONE.soundId("break"),
                    MaterialKind.DEEPSLATE.soundId("break"),
                    MaterialKind.OAK.soundId("break"),
                    MaterialKind.GLASS.soundId("break"),
                    MaterialKind.METAL.soundId("hit"),
                    MaterialKind.WATER.soundId("break"),
                    MaterialKind.LAVA.soundId("place"),
                    MaterialKind.CHEST.soundId("open"),
                    MaterialKind.ANVIL.soundId("use"),
                    SoundIds.PLAYER_PICKUP,
                    SoundIds.PLAYER_HURT,
                    SoundIds.COMBAT_EXPLOSION,
                    SoundIds.COMBAT_SWORD_HIT,
                    SoundIds.UI_CLICK,
                    SoundIds.UI_CONFIRM,
                    SoundIds.WEATHER_RAIN,
                    SoundIds.AMBIENT_FOREST,
                    SoundIds.MUSIC_OVERWORLD_DAY,
                    SoundIds.MUSIC_DEEPFREEZE,
                    SoundIds.MUSIC_JUKEBOX_1);
            for (ResourceLocation id : reps) {
                PcmBuffer buffer = ProceduralSoundLibrary.generateOrGeneric(id, RATE, 0L);
                String name = id.path().replace('/', '_').replace('.', '_') + ".wav";
                writeWav(directory.resolve(name), buffer);
                double correlation = buffer.isStereo() ? AudioMetrics.stereoCorrelation(buffer) : 1.0;
                report.add(String.format(Locale.ROOT,
                        "%s frames=%d ch=%d rate=%d duration=%.3fs peak=%.4f rms=%.4f rmsDb=%.1f stereoCorr=%.3f",
                        id, buffer.length(), buffer.channels(), buffer.sampleRate(), buffer.durationSeconds(),
                        buffer.peakAbs(), buffer.rms(),
                        20.0 * Math.log10(Math.max(1.0e-9, buffer.rms())), correlation));
            }
            Files.writeString(directory.resolve("analysis.txt"),
                    String.join(System.lineSeparator(), report) + System.lineSeparator());
        } catch (IOException failure) {
            report.add("AUDIO-EXPORT failed: " + failure.getMessage());
        }
        return List.copyOf(report);
    }

    private static void writeWav(Path file, PcmBuffer buffer) throws IOException {
        int channels = buffer.channels();
        int frames = buffer.length();
        int dataBytes = frames * channels * 2;
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(file))) {
            writeAscii(out, "RIFF");
            writeIntLE(out, 36 + dataBytes);
            writeAscii(out, "WAVE");
            writeAscii(out, "fmt ");
            writeIntLE(out, 16);
            writeShortLE(out, (short) 1);
            writeShortLE(out, (short) channels);
            writeIntLE(out, buffer.sampleRate());
            writeIntLE(out, buffer.sampleRate() * channels * 2);
            writeShortLE(out, (short) (channels * 2));
            writeShortLE(out, (short) 16);
            writeAscii(out, "data");
            writeIntLE(out, dataBytes);
            byte[] chunk = new byte[Math.min(8192, Math.max(2, dataBytes))];
            int position = 0;
            for (int frame = 0; frame < frames; frame++) {
                float left = buffer.sample(frame);
                float right = buffer.rightSample(frame);
                int ditherState = frame * 0x9E3779B9;
                short l = PcmQuantizer.toPcm16(left, ditherState);
                short r = PcmQuantizer.toPcm16(right, ditherState ^ 0x5BD1E995);
                for (int channel = 0; channel < channels; channel++) {
                    short value = channel == 0 ? l : r;
                    chunk[position++] = (byte) (value & 0xFF);
                    chunk[position++] = (byte) ((value >> 8) & 0xFF);
                    if (position >= chunk.length) {
                        out.write(chunk, 0, position);
                        position = 0;
                    }
                }
            }
            if (position > 0) {
                out.write(chunk, 0, position);
            }
        }
    }

    private static void writeAscii(OutputStream out, String text) throws IOException {
        for (int index = 0; index < text.length(); index++) {
            out.write(text.charAt(index));
        }
    }

    private static void writeIntLE(OutputStream out, int value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
        out.write((value >> 16) & 0xFF);
        out.write((value >> 24) & 0xFF);
    }

    private static void writeShortLE(OutputStream out, short value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }
}
