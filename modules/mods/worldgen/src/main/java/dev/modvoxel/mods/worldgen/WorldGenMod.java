package dev.modvoxel.mods.worldgen;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑的主世界 worldgen 和方块行为模组的入口点。它取决于它装饰的每个内容系列，因此它在木材、石头、颜色、铜、工具和 Deep Freeze 内容之后初始化。
 */
public final class WorldGenMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        OverworldBiomes.register(new ContentCatalog(context));
        FrozenWorldFeatures.registerEvents(context);
        OverworldBlockBehaviors.registerEvents(context);
    }
}
