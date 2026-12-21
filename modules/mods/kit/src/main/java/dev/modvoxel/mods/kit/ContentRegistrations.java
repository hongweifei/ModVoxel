package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;

import java.util.Collection;
import java.util.Objects;

/**
 * 模组的低级直接注册助手，无需使用 {@link ContentCatalog} 即可注册自己的命名空间内容（基础、Deep Freeze 和奇偶校验表）。帮助者维护注册秩序并通过公众快速失败注册表 API。
 */
public final class ContentRegistrations {

    private ContentRegistrations() {
    }

    public static RegistryKey<BlockEntityType> blockEntityType(
            ModContext context, String namespace, String path, BlockEntitySettings settings) {
        Objects.requireNonNull(context, "context");
        return context.registries().register(
                Registries.BLOCK_ENTITY_TYPE, ContentIds.id(namespace, path),
                new BlockEntityType(Objects.requireNonNull(settings, "settings")));
    }

    public static RegistryKey<Block> block(
            ModContext context, String namespace, String path, BlockSettings settings) {
        Objects.requireNonNull(context, "context");
        return context.registries().register(
                Registries.BLOCK, ContentIds.id(namespace, path), new Block(settings));
    }

    public static RegistryKey<Item> item(
            ModContext context, String namespace, String path, ItemSettings settings) {
        Objects.requireNonNull(context, "context");
        return context.registries().register(
                Registries.ITEM, ContentIds.id(namespace, path), new Item(settings));
    }

    public static RegistryKey<Item> blockItem(
            ModContext context, String namespace, String path, RegistryKey<Block> block) {
        return item(context, namespace, path, ItemSettings.builder()
                .placeableBlock(Objects.requireNonNull(block, "block").location())
                .build());
    }

    public static RegistryKey<Item> tool(
            ModContext context,
            String namespace,
            String path,
            int durability,
            ToolClass toolClass,
            float miningSpeed) {
        Objects.requireNonNull(toolClass, "toolClass");
        return item(context, namespace, path, ItemSettings.builder()
                .maxStackSize(1)
                .maxDamage(durability)
                .tool(new ToolSpec(toolClass, miningSpeed))
                .build());
    }

    public static void loot(
            ModContext context, String namespace, String lootPath, String itemPath, int count) {
        Objects.requireNonNull(context, "context");
        ResourceLocation lootId = ContentIds.id(namespace, lootPath);
        ResourceLocation itemId = ContentIds.id(namespace, itemPath);
        context.registries().register(Registries.LOOT_TABLE, lootId, LootTable.single(itemId, count));
    }

    public static void recipe(ModContext context, String namespace, String path, Recipe recipe) {
        Objects.requireNonNull(context, "context");
        context.registries().register(
                Registries.RECIPE, ContentIds.id(namespace, path), Objects.requireNonNull(recipe, "recipe"));
    }

    public static <T> void bind(ModContext context, TagKey<T> tag, Collection<RegistryKey<T>> members) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(tag, "tag");
        for (RegistryKey<T> member : members) {
            context.registries().tags().bind(tag, member);
        }
    }

    @SafeVarargs
    public static <T> void bind(ModContext context, TagKey<T> tag, RegistryKey<T>... members) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(tag, "tag");
        for (RegistryKey<T> member : members) {
            context.registries().tags().bind(tag, member);
        }
    }
}
