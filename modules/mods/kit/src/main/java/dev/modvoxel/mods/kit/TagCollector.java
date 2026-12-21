package dev.modvoxel.mods.kit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内容系列注册时使用的标记路径列表的可变注册表。家庭在创建方块/物品时添加路径，然后在最后调用 {@link #bind(ContentCatalog)} 一次，以便标签排序和分组在模块之间保持确定性。
 */
public final class TagCollector {

    private final Map<String, List<String>> blockTags = new LinkedHashMap<>();
    private final Map<String, List<String>> itemTags = new LinkedHashMap<>();

    public TagCollector blockNames(String... names) {
        for (String name : names) {
            blockTags.put(name, new ArrayList<>());
        }
        return this;
    }

    public TagCollector itemNames(String... names) {
        for (String name : names) {
            itemTags.put(name, new ArrayList<>());
        }
        return this;
    }

    public TagCollector addBlock(String tag, String... paths) {
        blockTags.computeIfAbsent(tag, ignored -> new ArrayList<>()).addAll(List.of(paths));
        return this;
    }

    public TagCollector addItem(String tag, String... paths) {
        itemTags.computeIfAbsent(tag, ignored -> new ArrayList<>()).addAll(List.of(paths));
        return this;
    }

    public List<String> blocks(String tag) {
        return blockTags.computeIfAbsent(tag, ignored -> new ArrayList<>());
    }

    public List<String> items(String tag) {
        return itemTags.computeIfAbsent(tag, ignored -> new ArrayList<>());
    }

    public void bind(ContentCatalog catalog) {
        for (Map.Entry<String, List<String>> entry : blockTags.entrySet()) {
            catalog.bindBlockTag(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, List<String>> entry : itemTags.entrySet()) {
            catalog.bindItemTag(entry.getKey(), entry.getValue());
        }
    }
}
