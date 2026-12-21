package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.ui.lang.UiNameCatalog;

import java.util.Locale;
import java.util.Map;

/**
 * 面向玩家的显示名称源自注册表 id 或路径。名称不显示为原始 {@code namespace:path} 标识符：命名空间被剥离，路径通过捆绑的简体中文词汇（{@code modvoxel:ui/names/*.tsv}）进行本地化，对于未知的模组回退到确定性标记名称。
 */
public final class UiNames {

    private static final Map<String, String> WHOLE_ZH = UiNameCatalog.wholeNames();
    private static final Map<String, String> TOKEN_ZH = UiNameCatalog.tokens();

    private UiNames() {
    }

    public static String display(ResourceLocation id, String languageCode) {
        return display(id == null ? "" : id.toString(), languageCode);
    }

    /** 人类可读的 id 名称（{@code namespace:path}）或普通路径；命名空间被删除。 */
    public static String display(String raw, String languageCode) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        int colon = value.indexOf(':');
        String path = colon >= 0 ? value.substring(colon + 1) : value;
        if (path.isEmpty()) {
            return "";
        }
        boolean chinese = languageCode != null
                && languageCode.toLowerCase(Locale.ROOT).startsWith("zh");
        return chinese ? chineseName(path) : englishName(path);
    }

    private static String englishName(String path) {
        String normalized = normalize(path);
        String[] parts = normalized.split("_+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.length() == 0 ? "Unknown" : builder.toString();
    }

    private static String chineseName(String path) {
        String normalized = normalize(path);
        String whole = WHOLE_ZH.get(normalized);
        if (whole != null) {
            return whole;
        }
        String suffix = matchedSuffix(normalized);
        if (suffix != null) {
            String base = chineseName(normalized.substring(0, normalized.length() - suffix.length()));
            return base + suffixLabel(suffix);
        }
        String[] parts = normalized.split("_+");
        StringBuilder builder = new StringBuilder();
        boolean translatedAny = false;
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            String token = TOKEN_ZH.get(part);
            translatedAny = true;
            builder.append(token == null ? "\u672a\u77e5" : token);
        }
        return translatedAny && builder.length() > 0 ? builder.toString() : "\u672a\u77e5";
    }

    private static String matchedSuffix(String normalized) {
        for (String suffix : new String[] {"_spawn_egg", "_chest_boat", "_chest_raft", "_raft"}) {
            if (normalized.endsWith(suffix) && normalized.length() > suffix.length()) {
                if (suffix.equals("_raft") && normalized.endsWith("_chest_raft")) {
                    continue;
                }
                return suffix;
            }
        }
        return null;
    }

    private static String suffixLabel(String suffix) {
        return switch (suffix) {
            case "_spawn_egg" -> "\u5237\u602a\u86cb";
            case "_chest_boat" -> "\u8fd0\u8f93\u8239";
            case "_chest_raft" -> "\u8fd0\u8f93\u6728\u7b4f";
            case "_raft" -> "\u6728\u7b4f";
            default -> "";
        };
    }

    private static String normalize(String path) {
        return path.replace('/', '_').replace('-', '_').replace('.', '_').toLowerCase(Locale.ROOT);
    }
}
