package dev.modvoxel.mods.base;

import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogs;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.version.SemanticVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 核心基础模组可独立初始化，不依赖任何主题模组先加载。 */
class BaseStandaloneTest {
    @Test
    void baseInitializesWithoutThemeModules() {
        GameRegistry registries = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();
        ResourceManager resources = new ClasspathResourceManager(
                "base-standalone-test", BaseStandaloneTest.class.getClassLoader());
        ModContext context = new ModContext() {
            @Override
            public String modId() {
                return BaseMod.NAMESPACE;
            }

            @Override
            public SemanticVersion modVersion() {
                return SemanticVersion.of(0, 1, 0);
            }

            @Override
            public RegistryAccess registries() {
                return registries;
            }

            @Override
            public SimpleEventBus events() {
                return events;
            }

            @Override
            public ModLog logger() {
                return ModLogs.stderr("base.standalone.tests");
            }

            @Override
            public ResourceManager resources() {
                return resources;
            }
        };
        new BaseMod().onInitialize(context);
        registries.freeze();
        assertTrue(registries.registry(Registries.BLOCK).contains(
                dev.modvoxel.api.ResourceLocation.of(BaseMod.NAMESPACE, "air")));
        assertTrue(registries.registry(Registries.ITEM).contains(
                dev.modvoxel.api.ResourceLocation.of(BaseMod.NAMESPACE, "stick")));
        assertTrue(registries.registry(Registries.ITEM).contains(
                dev.modvoxel.api.ResourceLocation.of(BaseMod.NAMESPACE, "string")));
    }
}
