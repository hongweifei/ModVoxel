package dev.modvoxel.mods.nether_stone;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** nether_stone 主题内容入口点。 */
public final class NetherStoneMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        NetherStoneContent.register(context);
    }
}
