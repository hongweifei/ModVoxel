package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.ui.icon.IconArt;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 确定性 16x16 语义物品/方块图标生成，根据图集和物品 id 进行缓存，因此相同的堆栈共享一个不可变的 {@link UiIcon} 并且绘画保持无分配。
 *
 * <p>可放置的方块渲染为真实的等距立方体或特定于家庭的轮廓（平板，楼梯，栅栏，墙壁，门，活板门，窗格，酒吧，火炬，灯笼，蜡烛，标志，横幅，床，地毯，按钮，压力板，杠杆，导轨，植物，箱子，潜影盒，铁砧，大锅，篝火，……），使用图集瓷砖加上语义颜色/图案进行纹理化覆盖。非方块物品使用工具、盔甲、锭、宝石、矿石、灰尘、食物、桶、瓶子、种子、棍子、染料、圆盘、鸡蛋、弓、盾牌、纸、船、矿车等的专用轮廓。模组仍然可以通过在 {@link UiIconRegistry} 中注册来覆盖任何物品。</p>
 */
public final class UiItemIcons {

    public enum Rarity {
        COMMON,
        UNCOMMON,
        RARE,
        EPIC
    }

    private static final Map<ProceduralAtlas, Map<ResourceLocation, UiIcon>> CACHE = new WeakHashMap<>();
    private static final Map<String, Rarity> RARITY = new ConcurrentHashMap<>();

    private UiItemIcons() {
    }

    /** 返回物品堆栈的缓存语义图标（首次调用后从不分配）。 */
    public static UiIcon icon(ItemStack stack, ProceduralAtlas atlas, ResourceLocation itemId) {
        if (stack == null || stack.isEmpty() || itemId == null) {
            return null;
        }
        return icon(stack.item(), atlas, itemId);
    }

    /** 返回物品的缓存语义图标。 */
    public static UiIcon icon(Item item, ProceduralAtlas atlas, ResourceLocation itemId) {
        if (item == null || itemId == null) {
            return null;
        }
        UiIconRegistry registry = UiIconRegistry.shared();
        if (registry.isRegistered(itemId)) {
            UiIcon custom = registry.resolve(itemId, atlas);
            if (custom != null) {
                return custom;
            }
        }
        if (atlas == null) {
            return fallbackIcon(item, itemId);
        }
        Map<ResourceLocation, UiIcon> perAtlas;
        synchronized (CACHE) {
            perAtlas = CACHE.computeIfAbsent(atlas, ignored -> new ConcurrentHashMap<>());
        }
        UiIcon existing = perAtlas.get(itemId);
        if (existing != null) {
            return existing;
        }
        UiIcon generated = generate(item, atlas, itemId);
        UiIcon raced = perAtlas.putIfAbsent(itemId, generated);
        UiIcon result = raced == null ? generated : raced;
        registry.putGenerated(itemId, atlas, result);
        return result;
    }

    /** 确定性稀有度源自物品身份（工具/盔甲系列不常见+）。 */
    public static Rarity rarity(ItemStack stack, ResourceLocation itemId) {
        if (itemId == null) {
            return Rarity.COMMON;
        }
        return RARITY.computeIfAbsent(itemId.toString(),
                ignored -> computeRarity(itemId, stack == null ? null : stack.item()));
    }

    private static Rarity computeRarity(ResourceLocation id, Item item) {
        String path = id.path().toLowerCase(Locale.ROOT);
        if (path.contains("gem") || path.contains("diamond") || path.contains("crystal") || path.contains("star")
                || path.contains("eye") || path.contains("pearl") || path.contains("core")) {
            return Rarity.RARE;
        }
        if (item != null && (item.isDamageable() || item.settings().armorPoints() > 0
                || item.settings().equipmentSlot().isPresent() || item.settings().fuelTicks() > 0
                || path.contains("ingot"))) {
            return Rarity.UNCOMMON;
        }
        return Rarity.COMMON;
    }

    /** 清除生成的缓存（图集热重载/测试）。保持模组注册完好无损。 */
    public static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
        RARITY.clear();
        IconArt.clearCache();
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  一代

    private static UiIcon generate(Item item, ProceduralAtlas atlas, ResourceLocation itemId) {
        ResourceLocation placeable = item.settings().placeableBlock().orElse(null);
        if (placeable != null) {
            return new UiIcon(IconArt.SIZE, IconArt.SIZE, IconArt.block(placeable, atlas, item));
        }
        return new UiIcon(IconArt.SIZE, IconArt.SIZE, IconArt.item(itemId, atlas, item));
    }

    private static UiIcon fallbackIcon(Item item, ResourceLocation itemId) {
        ResourceLocation placeable = item.settings().placeableBlock().orElse(null);
        if (placeable != null) {
            return new UiIcon(IconArt.SIZE, IconArt.SIZE, IconArt.block(placeable, null, item));
        }
        return new UiIcon(IconArt.SIZE, IconArt.SIZE, IconArt.item(itemId, null, item));
    }

}
