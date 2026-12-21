package dev.modvoxel.mods.tools;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑工具、盔甲、食物、植物和工作站内容的入口点模组。
 */
public final class ToolsMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        ToolsContent.register(new ContentCatalog(context));
    }
}
