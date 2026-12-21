package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.api.registry.TagKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 捆绑内容的共享幂等注册助手模组。
 *
 * <p>新资源注册在模组自己的命名空间（{@code context.modId()}）中。对现有内容的查找通过捆绑内容命名空间的路径进行解析，因此跨模块的系列共享基本 ID，无需重复注册。共享标签保留在 {@link ContentIds#NAMESPACE} （{@code modvoxel.base}）中。</p>
 */
public final class ContentCatalog {

    public record BlockRef(RegistryKey<Block> block, RegistryKey<Item> item) {
        public boolean hasItem() {
            return item != null;
        }
    }

    public interface BlockSettingsBuilder {
        dev.modvoxel.api.content.BlockSettings.Builder build();
    }

    private final ModContext context;
    private final String namespace;
    private final Registry<Block> blocks;
    private final Registry<Item> items;
    private final Registry<LootTable> lootTables;
    private final Registry<Recipe> recipes;
    private final Map<String, BlockRef> registeredBlocks = new LinkedHashMap<>();

    public ContentCatalog(ModContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.namespace = context.modId();
        this.blocks = context.registries().registry(Registries.BLOCK);
        this.items = context.registries().registry(Registries.ITEM);
        this.lootTables = context.registries().registry(Registries.LOOT_TABLE);
        this.recipes = context.registries().registry(Registries.RECIPE);
    }

    public ModContext context() {
        return context;
    }

    public String namespace() {
        return namespace;
    }

    public ResourceLocation ownId(String path) {
        return ResourceLocation.of(namespace, path);
    }

    /**
     * 通过路径解析资源引用：任何捆绑命名空间中已注册的条目获胜；否则使用模组自己的命名空间。
     */
    public ResourceLocation id(String path) {
        return ContentIds.locateOrOwn(context.registries(), namespace, path);
    }

    public boolean hasBlock(String path) {
        return resolve(blocks, path) != null;
    }

    public boolean hasItem(String path) {
        return resolve(items, path) != null;
    }

    public RegistryKey<Block> blockKey(String path) {
        ResourceLocation location = resolve(blocks, path);
        if (location == null) {
            throw new IllegalStateException("Block '" + path + "' is not registered");
        }
        return RegistryKey.of(Registries.BLOCK, location);
    }

    public RegistryKey<Item> itemKey(String path) {
        ResourceLocation location = resolve(items, path);
        if (location == null) {
            throw new IllegalStateException("Item '" + path + "' is not registered");
        }
        return RegistryKey.of(Registries.ITEM, location);
    }

    public Block block(String path) {
        ResourceLocation location = resolve(blocks, path);
        if (location == null) {
            throw new IllegalStateException("Block '" + path + "' is not registered");
        }
        return blocks.getOrThrow(location);
    }

    public Item item(String path) {
        ResourceLocation location = resolve(items, path);
        if (location == null) {
            throw new IllegalStateException("Item '" + path + "' is not registered");
        }
        return items.getOrThrow(location);
    }

    public BlockState defaultState(String path) {
        return block(path).defaultState();
    }

    public BlockRef ensureBlock(
            String path,
            BlockSettingsBuilder settings,
            Consumer<ItemSettings.Builder> itemCustomizer,
            String lootDropItem,
            int lootDropCount) {
        return ensureBlockInternal(path, settings, itemCustomizer == null ? builder -> { } : itemCustomizer,
                true, lootDropItem, lootDropCount);
    }

    private BlockRef ensureBlockInternal(
            String path,
            BlockSettingsBuilder settings,
            Consumer<ItemSettings.Builder> itemCustomizer,
            boolean createItem,
            String lootDropItem,
            int lootDropCount) {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(settings, "settings");
        BlockRef existing = registeredBlocks.get(path);
        if (existing != null) {
            return existing;
        }
        ResourceLocation existingBlock = resolve(blocks, path);
        if (existingBlock != null) {
            BlockRef ref = new BlockRef(RegistryKey.of(Registries.BLOCK, existingBlock),
                    resolve(items, path) == null ? null : RegistryKey.of(Registries.ITEM, resolve(items, path)));
            registeredBlocks.put(path, ref);
            return ref;
        }
        ResourceLocation existingItem = resolve(items, path);
        dev.modvoxel.api.content.BlockSettings.Builder builder = settings.build();
        ResourceLocation blockId = ownId(path);
        ResourceLocation lootTableId = ownId("blocks/" + path);
        builder.lootTable(lootTableId);
        RegistryKey<Block> blockKey = context.registries().register(
                Registries.BLOCK, blockId, new Block(builder.build()));
        RegistryKey<Item> itemKey = null;
        if (existingItem != null) {
            itemKey = RegistryKey.of(Registries.ITEM, existingItem);
        } else if (createItem) {
            ItemSettings.Builder itemBuilder = ItemSettings.builder().placeableBlock(blockKey.location());
            itemCustomizer.accept(itemBuilder);
            itemKey = context.registries().register(Registries.ITEM, ownId(path), new Item(itemBuilder.build()));
        }
        if (lootDropItem != null && !lootExists(lootTableId)) {
            ResourceLocation drop = resolve(items, lootDropItem);
            if (drop == null) {
                throw new IllegalStateException("Loot drop item '" + lootDropItem + "' for block '" + path
                        + "' is not registered");
            }
            context.registries().register(Registries.LOOT_TABLE, lootTableId, LootTable.single(drop, lootDropCount));
        }
        BlockRef ref = new BlockRef(blockKey, itemKey);
        registeredBlocks.put(path, ref);
        return ref;
    }

    public RegistryKey<Block> ensureBlock(String path, BlockSettingsBuilder settings, Consumer<ItemSettings.Builder> item) {
        return ensureBlock(path, settings, item, path, 1).block();
    }

    public RegistryKey<Block> ensureBlock(String path, BlockSettingsBuilder settings) {
        return ensureBlock(path, settings, builder -> { }, path, 1).block();
    }

    public RegistryKey<Block> ensureWallBlock(String path, BlockSettingsBuilder settings, String dropItem) {
        return ensureBlockInternal(path, settings, builder -> { }, false, dropItem, 1).block();
    }

    public RegistryKey<Item> ensureItem(String path, Consumer<ItemSettings.Builder> customizer) {
        Objects.requireNonNull(path, "path");
        ResourceLocation existing = resolve(items, path);
        if (existing != null) {
            return RegistryKey.of(Registries.ITEM, existing);
        }
        ItemSettings.Builder builder = ItemSettings.builder();
        if (customizer != null) {
            customizer.accept(builder);
        }
        return context.registries().register(Registries.ITEM, ownId(path), new Item(builder.build()));
    }

    public void registerLoot(String dropItem, String path, int count) {
        ResourceLocation lootId = ownId(path);
        if (lootExists(lootId)) {
            return;
        }
        ResourceLocation drop = resolve(items, dropItem);
        if (drop == null) {
            throw new IllegalStateException("Loot table '" + path + "' references missing item '" + dropItem + "'");
        }
        context.registries().register(Registries.LOOT_TABLE, lootId, LootTable.single(drop, count));
    }

    public void registerCustomLoot(String path, LootTable table) {
        ResourceLocation lootId = ownId(path);
        if (!lootExists(lootId)) {
            context.registries().register(Registries.LOOT_TABLE, lootId, table);
        }
    }

    public void registerRecipe(String path, Recipe recipe) {
        if (recipeExists(path)) {
            return;
        }
        context.registries().register(Registries.RECIPE, ownId(path), recipe);
    }

    public void bindBlockTag(String tagPath, Collection<String> blockPaths) {
        TagKey<Block> tag = ContentIds.blockTag(tagPath);
        for (String path : blockPaths) {
            ResourceLocation location = resolve(blocks, path);
            if (location != null) {
                context.registries().tags().bind(tag, RegistryKey.of(Registries.BLOCK, location));
            }
        }
    }

    public void bindItemTag(String tagPath, Collection<String> itemPaths) {
        TagKey<Item> tag = ContentIds.itemTag(tagPath);
        for (String path : itemPaths) {
            ResourceLocation location = resolve(items, path);
            if (location != null) {
                context.registries().tags().bind(tag, RegistryKey.of(Registries.ITEM, location));
            }
        }
    }

    public void bindBlockTag(String tagPath, String... blockPaths) {
        bindBlockTag(tagPath, List.of(blockPaths));
    }

    public void bindItemTag(String tagPath, String... itemPaths) {
        bindItemTag(tagPath, List.of(itemPaths));
    }

    public List<String> existingBlocks(String... paths) {
        List<String> result = new ArrayList<>();
        for (String path : paths) {
            if (resolve(blocks, path) != null) {
                result.add(path);
            }
        }
        return result;
    }

    public List<String> existingItems(String... paths) {
        List<String> result = new ArrayList<>();
        for (String path : paths) {
            if (resolve(items, path) != null) {
                result.add(path);
            }
        }
        return result;
    }

    /** 将现有的物品路径解析为配方成分/结果。 */
    public ResourceLocation itemLocation(String path) {
        ResourceLocation location = resolve(items, path);
        return location != null ? location : ownId(path);
    }

    private ResourceLocation resolve(Registry<?> registry, String path) {
        ResourceLocation own = ResourceLocation.of(namespace, path);
        if (registry.contains(own)) {
            return own;
        }
        for (String candidateNamespace : ContentIds.CONTENT_NAMESPACES) {
            if (candidateNamespace.equals(namespace)) {
                continue;
            }
            ResourceLocation candidate = ResourceLocation.of(candidateNamespace, path);
            if (registry.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean lootExists(ResourceLocation lootId) {
        if (lootTables.contains(lootId)) {
            return true;
        }
        // 还要避免复制另一个捆绑的模组拥有的战利品表路径。
        ResourceLocation byPath = ContentIds.locateIn(lootTables, lootId.path());
        return byPath != null;
    }

    private boolean recipeExists(String path) {
        return ContentIds.locateIn(recipes, path) != null;
    }
}
