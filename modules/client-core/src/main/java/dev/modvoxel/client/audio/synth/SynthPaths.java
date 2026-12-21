package dev.modvoxel.client.audio.synth;

/** 由程序合成族调度程序共享的小型标准化路径助手。 */
final class SynthPaths {

    private SynthPaths() {
    }

    static String join(String[] parts, int from) {
        StringBuilder builder = new StringBuilder();
        for (int index = from; index < parts.length; index++) {
            if (builder.length() > 0) {
                builder.append('/');
            }
            builder.append(parts[index]);
        }
        return builder.toString();
    }

    static String part(String[] parts, int index, String fallback) {
        return index < parts.length ? parts[index] : fallback;
    }
}
