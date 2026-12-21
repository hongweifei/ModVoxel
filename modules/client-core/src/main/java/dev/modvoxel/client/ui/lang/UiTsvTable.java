package dev.modvoxel.client.ui.lang;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 从类路径加载包含 {@code key<TAB>value} 行的捆绑 UTF-8 TSV 表。空白行和以 {@code #} 开头的行将被忽略；重复的键会就地覆盖，与以前的 Java 映射文字行为相匹配。
 */
final class UiTsvTable {

    private UiTsvTable() {
    }

    static Map<String, String> load(String resourcePath) {
        InputStream stream = UiTsvTable.class.getResourceAsStream(resourcePath);
        if (stream == null) {
            throw new IllegalStateException("Missing bundled UI resource: " + resourcePath);
        }
        Map<String, String> entries = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            int row = 0;
            while ((line = reader.readLine()) != null) {
                row++;
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int tab = line.indexOf('\t');
                if (tab < 1) {
                    throw new IllegalStateException(
                            "Malformed TSV row " + resourcePath + ":" + row);
                }
                entries.put(line.substring(0, tab), line.substring(tab + 1));
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to read bundled UI resource: " + resourcePath, failure);
        }
        return Collections.unmodifiableMap(entries);
    }
}
