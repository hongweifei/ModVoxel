package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockBreakEvent;

/**
 * 订阅引擎事件钩子，证明模组可以使用共享的运行时契约，同时仍与加载程序和应用程序内部隔离。
 */
public final class HookMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        context.events().subscribe(BlockBreakEvent.class, EventPriority.NORMAL, event -> {
            // 故意无操作监听器仅用于观察测试中的订阅接线。
        });
        context.registries().register(
                Registries.BLOCK,
                ResourceLocation.of("hook", "hook_block"),
                new Block(BlockSettings.builder().hardness(1.0f).build()));
    }
}
