package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/**
 * 捆绑的 Deep Freeze 内容模组：冰系列、Frostbite、冻结和自动点唱机播放列表行为的入​​口点。
 */
public final class DeepFreezeMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        DeepFreezeContent content = DeepFreezeContent.register(context);
        FrostbiteRuntime.registerEvents(context, content);
        JukeboxPlaylist.registerEvents(context, content);
        DeepFreezeFeatures.registerEvents(context);
    }
}
