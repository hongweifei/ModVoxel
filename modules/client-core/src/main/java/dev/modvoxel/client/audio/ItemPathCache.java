package dev.modvoxel.client.audio;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.World;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 每个接收端身份缓存解析物品注册表路径令牌物品使用声音分类。拥有游戏线程；缓存命中不分配任何内容。
 */
final class ItemPathCache {

    private final World world;
    private final Map<Item, String> paths = new IdentityHashMap<>();

    ItemPathCache(World world) {
        this.world = world;
    }

    String pathOf(ItemStack stack) {
        if (world == null) {
            return "";
        }
        Item item = stack.item();
        String cached = paths.get(item);
        if (cached != null) {
            return cached;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        String path = items.keyOf(item).map(key -> key.location().path().toLowerCase(Locale.ROOT)).orElse("");
        paths.put(item, path);
        return path;
    }
}
