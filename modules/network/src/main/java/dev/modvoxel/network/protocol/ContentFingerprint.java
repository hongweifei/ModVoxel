package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryType;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * 冻结注册表集的确定性内容指纹。
 *
 * <p>规范 UTF-8 文本（LF 行结尾）：</p>
 * <pre>
 * modvoxel-content-v1
 * registry &lt;namespace&gt;:&lt;path&gt; &lt;count&gt;
 * id &lt;namespace&gt;:&lt;path&gt;
 * ... 每条注册表条目占一行 id，按排序顺序排列 ...
 * </pre>
 *
 * <p>注册表使用规范的 {@link Registries} 类型并按 id 文本排序；条目按 {@link ResourceLocation#compareTo} 排序。指纹是这些 UTF-8 字节的小写 SHA-256 十六进制摘要。由于只有 id 和计数参与计算，
 * 指纹在不同 JVM 运行之间保持稳定，并与注册顺序和对象身份无关。</p>
 */
public final class ContentFingerprint {

    /** 散列文本的规范前缀行。 */
    public static final String CANONICAL_HEADER = "modvoxel-content-v1";

    private static final List<RegistryType<?>> CANONICAL_REGISTRIES = List.of(
            Registries.ADVANCEMENT,
            Registries.BIOME,
            Registries.BLOCK,
            Registries.BLOCK_ENTITY_TYPE,
            Registries.DIMENSION,
            Registries.ENCHANTMENT,
            Registries.ENTITY_TYPE,
            Registries.ITEM,
            Registries.LOOT_TABLE,
            Registries.MENU,
            Registries.MOB_EFFECT,
            Registries.PARTICLE,
            Registries.RECIPE,
            Registries.SOUND_EVENT);

    private ContentFingerprint() {
    }

    /**
     * 计算冻结注册表集的小写 64 个字符 SHA-256 指纹。
     *
     * @throws IllegalStateException 如果 {@code registries} 没有冻结
     */
    public static String compute(RegistryAccess registries) {
        Objects.requireNonNull(registries, "registries");
        byte[] canonical = canonicalText(registries).getBytes(StandardCharsets.UTF_8);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is not available", impossible);
        }
    }

    /**
     * 返回精确的规范 UTF-8 文本，其 SHA-256 摘要是指纹。
     *
     * @throws IllegalStateException 如果 {@code registries} 没有冻结
     */
    public static String canonicalText(RegistryAccess registries) {
        Objects.requireNonNull(registries, "registries");
        if (!registries.isFrozen()) {
            throw new IllegalStateException("Content fingerprint requires a frozen registry set");
        }
        List<RegistryType<?>> types = new ArrayList<>(CANONICAL_REGISTRIES);
        types.sort(Comparator.comparing(type -> type.id().toString()));
        StringBuilder text = new StringBuilder(256);
        text.append(CANONICAL_HEADER).append('\n');
        for (RegistryType<?> type : types) {
            appendRegistry(text, registries, type);
        }
        return text.toString();
    }

    private static <T> void appendRegistry(StringBuilder text, RegistryAccess registries, RegistryType<T> type) {
        Registry<T> registry = registries.registry(type);
        List<ResourceLocation> locations = new ArrayList<>(registry.locations());
        locations.sort(ResourceLocation::compareTo);
        text.append("registry ").append(type.id()).append(' ').append(locations.size()).append('\n');
        for (ResourceLocation location : locations) {
            text.append("id ").append(location).append('\n');
        }
    }

    /** 当 {@code value} 是小写 64 字符十六进制 SHA-256 字符串时，返回 true。 */
    public static boolean isValid(String value) {
        if (value == null || value.length() != Protocol.CONTENT_FINGERPRINT_LENGTH) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            boolean digit = ch >= '0' && ch <= '9';
            boolean lowerHex = ch >= 'a' && ch <= 'f';
            if (!digit && !lowerHex) {
                return false;
            }
        }
        return true;
    }

    /** 参与指纹的规范注册表的数量。 */
    public static int registryCount() {
        return CANONICAL_REGISTRIES.size();
    }

    /** 返回指纹的前 12 个字符，用于非敏感诊断。 */
    public static String prefix(String fingerprint) {
        Objects.requireNonNull(fingerprint, "fingerprint");
        return fingerprint.substring(0, Math.min(12, fingerprint.length()));
    }
}
