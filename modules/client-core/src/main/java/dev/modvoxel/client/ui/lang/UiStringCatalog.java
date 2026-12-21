package dev.modvoxel.client.ui.lang;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 捆绑 UI 语言元数据与消息表的资源目录。
 *
 * <p>{@code modvoxel:ui/strings/languages.tsv} 以 {@code code<TAB>nativeName<TAB>englishName}
 * 声明语言顺序与显示名；每条语言必须存在同名消息表 {@code modvoxel:ui/strings/<code>.tsv}。
 * 语言资源缺失、重复、列数错误或缺少英语基准时在类初始化阶段快速失败。</p>
 */
public final class UiStringCatalog {

    public static final String LANGUAGES_RESOURCE = "modvoxel:ui/strings/languages.tsv";
    public static final String ENGLISH_CODE = "en_us";

    /** 一种捆绑语言的规范信息。 */
    public record LanguageEntry(String code, String nativeName, String englishName) {
        public LanguageEntry {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(nativeName, "nativeName");
            Objects.requireNonNull(englishName, "englishName");
            if (!code.matches("[a-z0-9_]+") || nativeName.isBlank() || englishName.isBlank()) {
                throw new IllegalArgumentException("Invalid language metadata entry: " + code);
            }
        }
    }

    /** 严格加载后的语言列表与各自不可变消息表。 */
    public record Catalog(List<LanguageEntry> languages, Map<String, Map<String, String>> messages) {
        public Catalog {
            languages = List.copyOf(Objects.requireNonNull(languages, "languages"));
            messages = Map.copyOf(Objects.requireNonNull(messages, "messages"));
        }
    }

    private static final Catalog CATALOG = load(ClientResources.manager());

    private UiStringCatalog() {
    }

    /** 按资源声明顺序返回语言元数据。 */
    public static List<LanguageEntry> languages() {
        return CATALOG.languages();
    }

    /** 返回规范化语言代码的不可变消息表。 */
    public static Map<String, String> messages(String normalizedCode) {
        Map<String, String> messages = CATALOG.messages().get(normalizedCode);
        if (messages == null) {
            throw new IllegalArgumentException("Unknown bundled UI language: " + normalizedCode);
        }
        return messages;
    }

    /** 从指定资源管理器严格加载语言元数据和全部消息表。 */
    public static Catalog load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        Map<String, String> metadata = UiTsvTable.parse(LANGUAGES_RESOURCE,
                resources.readUtf8(LANGUAGES_RESOURCE));
        if (metadata.isEmpty()) {
            throw new IllegalStateException("Language metadata resource is empty: " + LANGUAGES_RESOURCE);
        }
        List<LanguageEntry> languages = new java.util.ArrayList<>(metadata.size());
        Map<String, Map<String, String>> messages = new java.util.LinkedHashMap<>();
        boolean hasEnglish = false;
        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            String code = entry.getKey();
            if (!code.matches("[a-z0-9_]+")) {
                throw new IllegalStateException("Malformed language code '" + code + "' in "
                        + LANGUAGES_RESOURCE);
            }
            String[] columns = entry.getValue().split("\t", -1);
            if (columns.length != 2) {
                throw new IllegalStateException("Language metadata row for '" + code
                        + "' must contain nativeName and englishName columns");
            }
            LanguageEntry language = new LanguageEntry(code, columns[0], columns[1]);
            String resource = "modvoxel:ui/strings/" + code + ".tsv";
            Map<String, String> table = UiTsvTable.parse(resource, resources.readUtf8(resource));
            if (table.isEmpty()) {
                throw new IllegalStateException("Language message table is empty: " + resource);
            }
            languages.add(language);
            messages.put(code, table);
            hasEnglish |= ENGLISH_CODE.equals(code);
        }
        if (!hasEnglish) {
            throw new IllegalStateException("Language metadata must include the English fallback '"
                    + ENGLISH_CODE + "'");
        }
        return new Catalog(languages, messages);
    }
}
