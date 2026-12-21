package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 命名空间图标注册表用于程序物品/方块/UI 图标。模组在 {@link ResourceLocation} 下注册 {@link UiIcon} 或 {@link IconProvider}（保留引擎图标使用 {@code modvoxel} 命名空间）；调用者通过带有可选图集的 id 进行解析。生成是按
 * id/图集缓存的，因此绘制完整的库存或 HUD 不会分配任何内容，也不执行任何像素工作。
 */
public final class UiIconRegistry {

    /** 上下文在延迟生成图标时可用。 */
    public record IconContext(ResourceLocation iconId, ProceduralAtlas atlas) {
    }

    @FunctionalInterface
    public interface IconProvider {
        UiIcon create(IconContext context);
    }

    private static final UiIconRegistry SHARED = new UiIconRegistry();

    private final Map<ResourceLocation, IconProvider> providers = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, UiIcon> fixed = new ConcurrentHashMap<>();
    private final Map<IconCacheKey, UiIcon> cache = new ConcurrentHashMap<>();

    private record IconCacheKey(ResourceLocation id, ProceduralAtlas atlas) {
    }

    /** 由内置界面和物品图标生成使用的共享进程范围图标注册表。 */
    public static UiIconRegistry shared() {
        return SHARED;
    }

    /** 在命名空间 id 下注册一个现成的图标；取代任何先前的注册。 */
    public UiIconRegistry register(ResourceLocation iconId, UiIcon icon) {
        Objects.requireNonNull(iconId, "iconId");
        Objects.requireNonNull(icon, "icon");
        fixed.put(iconId, icon);
        providers.remove(iconId);
        cache.keySet().removeIf(key -> key.id().equals(iconId));
        return this;
    }

    /** 注册一个延迟生成的图标提供程序（按 id + 图集缓存）。 */
    public UiIconRegistry register(ResourceLocation iconId, IconProvider provider) {
        Objects.requireNonNull(iconId, "iconId");
        Objects.requireNonNull(provider, "provider");
        providers.put(iconId, provider);
        fixed.remove(iconId);
        cache.keySet().removeIf(key -> key.id().equals(iconId));
        return this;
    }

    /** 返回已注册或已生成的图标，如果尚不存在则返回 null。 */
    public UiIcon cached(ResourceLocation iconId) {
        if (iconId == null) {
            return null;
        }
        UiIcon icon = fixed.get(iconId);
        return icon != null ? icon : cache.get(new IconCacheKey(iconId, null));
    }

    /** 解决自定义注册图标；从不生成内置物品图标（请参阅 UiItemIcons）。 */
    public UiIcon resolve(ResourceLocation iconId, ProceduralAtlas atlas) {
        if (iconId == null) {
            return null;
        }
        UiIcon icon = fixed.get(iconId);
        if (icon != null) {
            return icon;
        }
        IconProvider provider = providers.get(iconId);
        if (provider == null) {
            return null;
        }
        IconCacheKey key = new IconCacheKey(iconId, atlas);
        UiIcon existing = cache.get(key);
        if (existing != null) {
            return existing;
        }
        UiIcon created = Objects.requireNonNull(provider.create(new IconContext(iconId, atlas)),
                "Icon provider returned null for " + iconId);
        cache.put(key, created);
        return created;
    }

    /** 返回固定图标或提供商注册图标而不分配（如果存在）。 */
    public boolean isRegistered(ResourceLocation iconId) {
        return fixed.containsKey(iconId) || providers.containsKey(iconId);
    }

    /** 用于工具/测试的已排序注册图标 ID。 */
    public java.util.List<ResourceLocation> iconIds() {
        java.util.TreeSet<ResourceLocation> ids = new java.util.TreeSet<>(ResourceLocation::compareTo);
        ids.addAll(fixed.keySet());
        ids.addAll(providers.keySet());
        return Collections.unmodifiableList(new java.util.ArrayList<>(ids));
    }

    /** 清除生成的缓存条目（保留注册）；对主题/图集热重载很有用。 */
    public void clearCache() {
        cache.clear();
    }

    /** 将生成的图标直接存储在缓存中（由内置物品图标生成使用）。 */
    UiIcon putGenerated(ResourceLocation iconId, ProceduralAtlas atlas, UiIcon icon) {
        IconCacheKey key = new IconCacheKey(iconId, atlas);
        UiIcon existing = cache.get(key);
        if (existing != null) {
            return existing;
        }
        cache.put(key, icon);
        return icon;
    }

    Map<ResourceLocation, UiIcon> registeredSnapshot() {
        Map<ResourceLocation, UiIcon> copy = new TreeMap<>(ResourceLocation::compareTo);
        copy.putAll(fixed);
        return copy;
    }
}
