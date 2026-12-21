package dev.modvoxel.tools;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.loader.ModContainer;

import java.util.List;

/**
 * 打印加载的模组元数据、注册表尺寸和选定的世界尺寸。
 */
final class InfoCommand {

    private InfoCommand() {
    }

    static void run(ToolOptions.Info options) {
        try (GameRuntime runtime = GameRuntime.open(
                RuntimeOptions.of(options.modsDirectory(), 0L)
                        .withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                List.of(), null)) {
            System.out.println("Mods (" + runtime.mods().size() + "):");
            for (ModContainer mod : runtime.mods().mods()) {
                System.out.printf("  %s %s [%s] %s%n",
                        mod.id(), mod.descriptor().version(), mod.state(), mod.origin());
            }
            RegistryAccess registries = runtime.registries();
            System.out.println("Registries:");
            printRegistrySize(registries, "block", Registries.BLOCK);
            printRegistrySize(registries, "item", Registries.ITEM);
            printRegistrySize(registries, "entity_type", Registries.ENTITY_TYPE);
            printRegistrySize(registries, "mob_effect", Registries.MOB_EFFECT);
            printRegistrySize(registries, "sound_event", Registries.SOUND_EVENT);
            printRegistrySize(registries, "block_entity_type", Registries.BLOCK_ENTITY_TYPE);
            printRegistrySize(registries, "recipe", Registries.RECIPE);
            printRegistrySize(registries, "loot_table", Registries.LOOT_TABLE);
            printRegistrySize(registries, "biome", Registries.BIOME);
            printRegistrySize(registries, "dimension", Registries.DIMENSION);
            printRegistrySize(registries, "enchantment", Registries.ENCHANTMENT);
            printRegistrySize(registries, "particle", Registries.PARTICLE);
            printRegistrySize(registries, "menu", Registries.MENU);
            System.out.printf("World: dimension=%s seed=%d%n",
                    runtime.world().settings().dimensionId(), runtime.world().settings().seed());
        }
    }

    private static <T> void printRegistrySize(RegistryAccess registries, String label, RegistryType<T> type) {
        System.out.printf("  %-18s %d%n", label, registries.registry(type).size());
    }
}
