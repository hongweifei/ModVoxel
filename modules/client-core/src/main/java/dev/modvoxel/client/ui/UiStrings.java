package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.lang.UiStringCatalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 内置 ModVoxel 界面的本地化 UI
 * 字符串。英语（{@code en_us}）和简体中文（{@code zh_cn}）捆绑为 UTF-8 核心资源表（{@code modvoxel:ui/strings/*.tsv}）；模组可以通过 {@link #withOverrides(Map)} 对每个语言环境的按键进行分层，并将结果传递给 {@code UiHost#setStrings(UiStrings)}。丢失的按键回落到英语，再回落到按键本身，因此部分翻译不会使控件空白。
 */
public final class UiStrings {

    /** 设置 > 语言中显示可选择的语言条目。 */
    public record Language(String code, String nativeName, String englishName) {
        public Language {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(nativeName, "nativeName");
            Objects.requireNonNull(englishName, "englishName");
        }
    }

    public static final String ENGLISH = "en_us";
    public static final String SIMPLIFIED_CHINESE = "zh_cn";
    public static final List<Language> LANGUAGES = loadLanguages();

    private static List<Language> loadLanguages() {
        List<Language> languages = new java.util.ArrayList<>(UiStringCatalog.languages().size());
        for (UiStringCatalog.LanguageEntry entry : UiStringCatalog.languages()) {
            languages.add(new Language(entry.code(), entry.nativeName(), entry.englishName()));
        }
        return List.copyOf(languages);
    }

    private final String languageCode;
    private final Map<String, String> messages;
    private final UiStrings fallback;

    private UiStrings(String languageCode, Map<String, String> messages, UiStrings fallback) {
        this.languageCode = languageCode;
        this.messages = messages;
        this.fallback = fallback;
    }

    public static UiStrings of(String languageCode) {
        Objects.requireNonNull(languageCode, "languageCode");
        String normalized = normalize(languageCode);
        return new UiStrings(normalized, builtIn(normalized), null);
    }

    public static UiStrings english() {
        return of(ENGLISH);
    }

    public static UiStrings simplifiedChinese() {
        return of(SIMPLIFIED_CHINESE);
    }

    /** 返回捆绑的字符串，上面有额外的 {@code overrides} 分层。 */
    public UiStrings withOverrides(Map<String, String> overrides) {
        Objects.requireNonNull(overrides, "overrides");
        if (overrides.isEmpty()) {
            return this;
        }
        Map<String, String> merged = new LinkedHashMap<>(messages);
        for (Map.Entry<String, String> entry : overrides.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                merged.put(entry.getKey(), entry.getValue());
            }
        }
        return new UiStrings(languageCode, Map.copyOf(merged), fallback);
    }

    /** 添加一个后备层，咨询此捆绑包中缺少的密钥。 */
    public UiStrings withFallback(UiStrings newFallback) {
        return new UiStrings(languageCode, messages, newFallback);
    }

    public String languageCode() {
        return languageCode;
    }

    public String text(String key) {
        Objects.requireNonNull(key, "key");
        String direct = messages.get(key);
        if (direct != null) {
            return direct;
        }
        if (fallback != null) {
            String inherited = fallback.text(key);
            if (!inherited.equals(key)) {
                return inherited;
            }
        }
        if (!ENGLISH.equals(languageCode)) {
            String english = builtIn(ENGLISH).get(key);
            if (english != null) {
                return english;
            }
        }
        return key;
    }

    /**
     * 选择复数模板：{@code count == 1} 时为 {@code key + ".one"}，否则为 {@code key + ".other"}。缺失的变体回落到 {@code key}。计数填充 {@code {0}}，任何其他参数填充 {@code {1}}、{@code {2}}、……
     */
    public String plural(String key, int count, Object... args) {
        Objects.requireNonNull(key, "key");
        String variant = key + (count == 1 ? ".one" : ".other");
        String template = hasKey(variant) ? text(variant) : text(key);
        template = template.replace("{0}", String.valueOf(count));
        for (int index = 0; index < args.length; index++) {
            template = template.replace("{" + (index + 1) + "}", String.valueOf(args[index]));
        }
        return template;
    }

    /** 按确定顺序替换 {@code {0}}、{@code {1}}、…… 占位符。 */
    public String format(String key, Object... args) {
        String template = text(key);
        for (int index = 0; index < args.length; index++) {
            template = template.replace("{" + index + "}", String.valueOf(args[index]));
        }
        return template;
    }

    public boolean hasKey(String key) {
        return messages.containsKey(key)
                || fallback != null && fallback.hasKey(key)
                || builtIn(ENGLISH).containsKey(key);
    }

    /** 将 BCP-47-ish 标签标准化为捆绑代码之一（中文变体映射到 zh_cn）。 */
    public static String normalize(String languageCode) {
        String lower = languageCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if (lower.startsWith("zh")) {
            return SIMPLIFIED_CHINESE;
        }
        return lower.startsWith("en") ? ENGLISH : ENGLISH;
    }

    public static Language language(String code) {
        String normalized = normalize(code);
        for (Language language : LANGUAGES) {
            if (language.code().equals(normalized)) {
                return language;
            }
        }
        return LANGUAGES.get(0);
    }

    private static Map<String, String> builtIn(String code) {
        return UiStringCatalog.messages(code);
    }
}
