package dev.modvoxel.mods.base;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.TagKey;

/** 支持世界内容：车站/矿石/材料、设备和生物群系/标签。 */
final class ExpandedContent {

    public static final TagKey<dev.modvoxel.api.content.Block> TAG_ORES =
            TagKey.of(Registries.BLOCK, BaseMod.NAMESPACE, "ores");
    public static final TagKey<dev.modvoxel.api.content.Block> TAG_STONE_ORES =
            TagKey.of(Registries.BLOCK, BaseMod.NAMESPACE, "stone_ores");
    public static final TagKey<dev.modvoxel.api.content.Block> TAG_DEEPSLATE_ORES =
            TagKey.of(Registries.BLOCK, BaseMod.NAMESPACE, "deepslate_ores");
    public static final TagKey<dev.modvoxel.api.content.Item> TAG_FUELS =
            TagKey.of(Registries.ITEM, BaseMod.NAMESPACE, "fuels");

    private ExpandedContent() {
    }

    static void register(ModContext context) {
        ExpandedTables tables = ExpandedTables.load(context.resources());
        ExpandedBlocks.Tags blocks = ExpandedBlocks.register(context, tables);
        ExpandedEquipment.register(context, tables);
        ExpandedWorld.register(context, blocks, tables);
    }
}
