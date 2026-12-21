package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** 主题资源清单校验助手：确认声明的方块/物品均已在当前主题命名空间中实际注册。 */
public final class ContentManifest {

    private ContentManifest() {
    }

    public static void requireBlocks(ContentCatalog catalog, String file) {
        for (String path : paths(catalog, file)) {
            if (!catalog.hasBlock(path)) {
                throw new IllegalStateException("Manifest " + file + " references unregistered block '" + path + "'");
            }
        }
    }

    public static void requireItems(ContentCatalog catalog, String file) {
        for (String path : paths(catalog, file)) {
            if (!catalog.hasItem(path)) {
                throw new IllegalStateException("Manifest " + file + " references unregistered item '" + path + "'");
            }
        }
    }

    /**
     * 严格读取两列路径清单 {@code path<TAB>path}：键值必须一致，资源加载器同时校验列数、非空、
     * 首尾空白与唯一键。
     */
    public static List<String> paths(ContentCatalog catalog, String file) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/" + file);
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 2);
        List<String> paths = new ArrayList<>(rows.size());
        for (ResourceTsv.Row row : rows) {
            String key = row.column(0);
            if (!key.equals(row.column(1))) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "key '" + key + "' must equal value '" + row.column(1) + "'");
            }
            paths.add(key);
        }
        return List.copyOf(paths);
    }
}
