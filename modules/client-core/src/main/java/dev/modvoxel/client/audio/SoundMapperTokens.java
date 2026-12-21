package dev.modvoxel.client.audio;

import java.util.Locale;

/**
 * 用于声音事件 id 分类的共享标准化/散列助手。在所有映射规则中保持路径规范化、标识符清理、段连接和 FNV-1a 散列一致。
 */
final class SoundMapperTokens {

    private SoundMapperTokens() {
    }

    /** 小写并将点/破折号奇偶校验分隔符转换为斜杠/下划线路径段。 */
    static String normalize(String path) {
        return path.toLowerCase(Locale.ROOT).replace('.', '/').replace('-', '_');
    }

    /** 生成声音路径安全的小写标记，仅保留 {@code [a-z0-9_/]}。 */
    static String sanitize(String value) {
        StringBuilder builder = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if ((character >= 'a' && character <= 'z') || (character >= '0' && character <= '9')
                    || character == '_') {
                builder.append(character);
            } else if (character == '/' || character == '.' || character == '-') {
                builder.append('_');
            }
        }
        String result = builder.toString();
        return result.isEmpty() ? "generic" : result;
    }

    /** 连接从 {@code from} 开始到 {@code '/'} 的规范化路径段。 */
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

    /** FNV-1a 用于确定性映射变化的 64 位哈希。 */
    static long hash(String text) {
        long hash = 0xCBF29CE484222325L;
        for (int index = 0; index < text.length(); index++) {
            hash ^= text.charAt(index);
            hash *= 0x100000001B3L;
        }
        return hash;
    }
}
