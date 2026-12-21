package dev.modvoxel.client.ui.lang;

import dev.modvoxel.client.resource.ClientResources;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 从核心资源管理器加载包含 {@code key<TAB>value} 行的捆绑 UTF-8 TSV 表。
 *
 * <p>资源位置统一使用 {@code modvoxel:ui/...}；空白行和以 {@code #} 开头的行被忽略。
 * 非注释行必须包含制表符与非空首列，首列不得重复，否则快速失败。</p>
 */
public final class UiTsvTable {

    private UiTsvTable() {
    }

    public static Map<String, String> load(String resourceId) {
        return parse(resourceId, ClientResources.readUtf8(resourceId));
    }

    public static Map<String, String> parse(String resourceId, String text) {
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        String[] lines = text.split("\\r\\n|\\n|\\r", -1);
        Map<String, String> entries = new LinkedHashMap<>();
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            int tab = line.indexOf('\t');
            if (tab < 1 || line.substring(0, tab).isBlank()) {
                throw new IllegalStateException(
                        "Malformed TSV row " + resourceId + ":" + (index + 1));
            }
            String key = line.substring(0, tab);
            if (entries.putIfAbsent(key, line.substring(tab + 1)) != null) {
                throw new IllegalStateException(
                        "Duplicate TSV key '" + key + "' at " + resourceId + ":" + (index + 1));
            }
        }
        return Collections.unmodifiableMap(entries);
    }
}
