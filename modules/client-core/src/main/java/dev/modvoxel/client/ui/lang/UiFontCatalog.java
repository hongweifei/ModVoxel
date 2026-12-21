package dev.modvoxel.client.ui.lang;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 字体资源的严格 UTF-8 目录：桌面与 Android 平台的默认字体族优先级均来自
 * {@code modvoxel:ui/fonts/*.txt}。
 *
 * <p>每行一个字体族名；空行与 {@code #} 开头的注释行被忽略。行内空白会被裁剪，含制表符、
 * 重复项或整个文件为空时快速失败；缺失资源直接由 {@link ClientResources} 抛出
 * {@link dev.modvoxel.api.resource.ResourceException}。</p>
 */
public final class UiFontCatalog {

    public static final String DESKTOP_FAMILIES_RESOURCE = "modvoxel:ui/fonts/desktop-families.txt";
    public static final String ANDROID_FAMILIES_RESOURCE = "modvoxel:ui/fonts/android-families.txt";

    private static final List<String> DESKTOP_FAMILIES =
            loadFamilies(ClientResources.manager(), DESKTOP_FAMILIES_RESOURCE);
    private static final List<String> ANDROID_FAMILIES =
            loadFamilies(ClientResources.manager(), ANDROID_FAMILIES_RESOURCE);

    private UiFontCatalog() {
    }

    /** 按优先级返回桌面字体族。 */
    public static List<String> desktopFamilies() {
        return DESKTOP_FAMILIES;
    }

    /** 按优先级返回 Android 逻辑字族。 */
    public static List<String> androidFamilies() {
        return ANDROID_FAMILIES;
    }

    /** 从指定资源管理器严格加载字体族列表。 */
    public static List<String> loadFamilies(ResourceManager resources, String resourceId) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(resourceId, "resourceId");
        return parseFamilies(resourceId, resources.readUtf8(resourceId));
    }

    /** 严格解析字体族文本内容。 */
    public static List<String> parseFamilies(String resourceId, String text) {
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(text, "text");
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<String> families = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        String[] lines = text.split("\\r\\n|\\n|\\r", -1);
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.indexOf('\t') >= 0) {
                throw new IllegalStateException("Font family row " + resourceId + ":" + (index + 1)
                        + " must not contain tab characters");
            }
            if (!seen.add(line)) {
                throw new IllegalStateException("Duplicate font family '" + line + "' in "
                        + resourceId + ":" + (index + 1));
            }
            families.add(line);
        }
        if (families.isEmpty()) {
            throw new IllegalStateException("Font family resource is empty: " + resourceId);
        }
        return List.copyOf(families);
    }
}
