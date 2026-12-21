package dev.modvoxel.client.ui.lang;

import java.util.Map;

/**
 * 简体中文物品/方块/实体名称数据的资源目录：全名覆盖（{@code modvoxel:ui/names/zh_whole.tsv}）
 * 和有序组件标记（{@code modvoxel:ui/names/zh_tokens.tsv}）。表在类初始化后是不可变的；
 * 公共 {@code UiNames} 外观应用规范化和后缀规则。
 */
public final class UiNameCatalog {

    private static final Map<String, String> WHOLE_ZH =
            UiTsvTable.load("modvoxel:ui/names/zh_whole.tsv");
    private static final Map<String, String> TOKEN_ZH =
            UiTsvTable.load("modvoxel:ui/names/zh_tokens.tsv");

    private UiNameCatalog() {
    }

    public static Map<String, String> wholeNames() {
        return WHOLE_ZH;
    }

    public static Map<String, String> tokens() {
        return TOKEN_ZH;
    }
}
