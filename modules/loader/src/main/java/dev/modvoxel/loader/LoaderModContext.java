package dev.modvoxel.loader;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.api.version.SemanticVersion;

/**
 * 模组范围的上下文交给入口点初始值设定项。
 */
record LoaderModContext(
        String modId,
        SemanticVersion modVersion,
        RegistryAccess registries,
        EventBus events,
        ModLog logger,
        SoundRegistry sounds,
        ResourceManager resources) implements ModContext {
}
