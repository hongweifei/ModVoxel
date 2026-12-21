package dev.modvoxel.client.ui.lang;

import java.util.Map;

/**
 * 捆绑的 UI 转换表（{@code ui/strings/*.tsv}）的类路径目录。公共 {@code UiStrings} 门面拥有语言规范化和覆盖分层。
 */
public final class UiStringCatalog {

    private static final Map<String, String> EN_US = UiTsvTable.load("/ui/strings/en_us.tsv");
    private static final Map<String, String> ZH_CN = UiTsvTable.load("/ui/strings/zh_cn.tsv");

    private UiStringCatalog() {
    }

    /** 返回规范化语言代码的不可变捆绑消息表。 */
    public static Map<String, String> messages(String normalizedCode) {
        return "zh_cn".equals(normalizedCode) ? ZH_CN : EN_US;
    }
}
