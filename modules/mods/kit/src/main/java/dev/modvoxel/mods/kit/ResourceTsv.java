package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 模组声明式资源的严格 TSV 解析器。
 *
 * <p>所有数据行必须以制表符分隔，列数与调用方声明的模式完全一致；空字段、首尾空白、空行键、
 * 重复首列以及非法 UTF-8 都会快速失败并携带资源位置与行号。以 {@code #} 开头的注释行和空行
 * 会被跳过。解析结果不可变，文本读取复用 {@link ResourceManager} 的内容缓存。</p>
 */
public final class ResourceTsv {

    /** 一行严格 TSV 数据。 */
    public record Row(int lineNumber, List<String> columns) {

        public Row {
            Objects.requireNonNull(columns, "columns");
            if (columns.isEmpty()) {
                throw new IllegalArgumentException("TSV row requires at least one column");
            }
            columns = List.copyOf(columns);
        }

        /** 首列键。 */
        public String key() {
            return columns.get(0);
        }

        /** 读取指定下标的列。 */
        public String column(int index) {
            return columns.get(index);
        }
    }

    private ResourceTsv() {
    }

    /**
     * 读取并校验指定列数的严格 TSV 资源。
     *
     * @param resources 资源管理器，不能为 null
     * @param location 逻辑资源位置
     * @param columnCount 每行必须包含的列数，至少为 1
     * @return 不可变行列表，保持文件顺序
     * @throws ResourceException 资源缺失、无效 UTF-8、列数错误、空字段、首尾空白或重复首列
     */
    public static List<Row> load(ResourceManager resources, ResourceLocation location, int columnCount) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(location, "location");
        if (columnCount < 1) {
            throw new IllegalArgumentException("columnCount must be positive, got " + columnCount);
        }
        String text = resources.readUtf8(location);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        String[] lines = text.split("\\r\\n|\\n|\\r", -1);
        List<Row> rows = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (int index = 0; index < lines.length; index++) {
            int lineNumber = index + 1;
            String line = lines[index];
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] fields = line.split("\t", -1);
            if (fields.length != columnCount) {
                throw invalid(location, lineNumber,
                        "expected " + columnCount + " tab-separated columns, got " + fields.length);
            }
            for (String field : fields) {
                if (field.isEmpty() || !field.equals(field.strip())) {
                    throw invalid(location, lineNumber,
                            "columns must be non-empty without surrounding whitespace");
                }
            }
            if (!keys.add(fields[0])) {
                throw invalid(location, lineNumber, "duplicate key '" + fields[0] + "'");
            }
            rows.add(new Row(lineNumber, List.of(fields)));
        }
        return List.copyOf(rows);
    }

    /** 构造带资源位置和行号的严格校验失败异常。 */
    public static ResourceException invalid(ResourceLocation location, int lineNumber, String detail) {
        return new ResourceException(location.toString(), "tsv-validation",
                "line " + lineNumber + ": " + detail, null);
    }
}
