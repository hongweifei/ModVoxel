package dev.modvoxel.android.mods;

import java.util.Objects;
import java.util.regex.Pattern;

/** 扫描器、缓存和 Android 加载器工厂共享的命名、验证和缓存路径规则。 */
public final class ModPackageFormat {

    /** 包根目录下的描述符文件。 */
    public static final String DESCRIPTOR_NAME = "modvoxel.mod.json";
    /** 运行时模组包的存档扩展。 */
    public static final String ARCHIVE_EXTENSION = ".mvmod";
    /** 标准多 dex 前缀。 */
    public static final String DEX_PREFIX = "classes";
    /** 标准多 dex 后缀。 */
    public static final String DEX_SUFFIX = ".dex";

    private static final Pattern DEX_NAME = Pattern.compile("classes[0-9]*\\.dex");
    private static final Pattern FINGERPRINT = Pattern.compile("[0-9a-f]{64}");

    private ModPackageFormat() {
    }

    public static boolean isDexName(String name) {
        return name != null && DEX_NAME.matcher(name).matches();
    }

    public static boolean isAllowedEntryName(String name) {
        return DESCRIPTOR_NAME.equals(name) || isDexName(name);
    }

    /**
     * 返回 dex 排序索引：{@code classes.dex} 为 1，{@code classes2.dex} 为 2，依此类推。对于不支持的名称或溢出索引，抛出 {@link IllegalArgumentException}。
     */
    public static int dexIndex(String name) {
        if (!isDexName(name)) {
            throw new IllegalArgumentException("Unsupported dex file name '" + name + "'");
        }
        String digits = name.substring(DEX_PREFIX.length(), name.length() - DEX_SUFFIX.length());
        if (digits.isEmpty()) {
            return 1;
        }
        try {
            int index = Integer.parseInt(digits);
            if (index < 0) {
                throw new IllegalArgumentException("Unsupported dex file name '" + name + "'");
            }
            return index == 0 ? 0 : index;
        } catch (NumberFormatException overflow) {
            throw new IllegalArgumentException("Dex file index is out of range in '" + name + "'", overflow);
        }
    }

    /** 当 {@code value} 是 64 个字符的小写十六进制 SHA-256 指纹时为真。 */
    public static boolean isFingerprint(String value) {
        return value != null && FINGERPRINT.matcher(value).matches();
    }

    /**
     * 将模组 id 转换为安全的单个缓存路径段。只保留小写字母、数字、下划线和连字符；所有其他字符都变为下划线。
     */
    public static String sanitizeId(String modId) {
        Objects.requireNonNull(modId, "modId");
        StringBuilder out = new StringBuilder(modId.length());
        for (int index = 0; index < modId.length(); index++) {
            char value = Character.toLowerCase(modId.charAt(index));
            boolean safe = (value >= 'a' && value <= 'z')
                    || (value >= '0' && value <= '9')
                    || value == '_'
                    || value == '-';
            out.append(safe ? value : '_');
        }
        if (out.length() == 0) {
            return "mod";
        }
        return out.toString();
    }

    /** 稳定缓存目录名 {@code <sanitized-id>-<fingerprint>}。 */
    public static String fingerprintDirectoryName(String modId, String fingerprint) {
        Objects.requireNonNull(modId, "modId");
        if (!isFingerprint(fingerprint)) {
            throw new IllegalArgumentException("Fingerprint must be 64 lower-case hex characters");
        }
        return sanitizeId(modId) + "-" + fingerprint;
    }

    /** 当 {@code directoryName} 是 {@code modId} 的版本缓存目录时为真。 */
    public static boolean isVersionDirectoryFor(String directoryName, String modId) {
        if (directoryName == null) {
            return false;
        }
        return Pattern.compile("^" + Pattern.quote(sanitizeId(modId)) + "-[0-9a-f]{64}$")
                .matcher(directoryName)
                .matches();
    }
}
