package dev.modvoxel.loader;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.SoundGenerationContext;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModSoundRegistryTest {

    /** 公共预加载初始化程序注册自定义资产并覆盖内置 ID。 */
    public static final class SoundMod implements ModInitializer {
        public SoundMod() {
        }

        @Override
        public void onInitialize(ModContext context) {
            context.sounds().registerAsset(
                    ResourceLocation.of("samplemod", "coin"),
                    PcmBuffer.of(new float[] {0.25f, -0.25f}));
            context.sounds().overrideAsset(
                    ResourceLocation.of("modvoxel", "ui/click"),
                    PcmBuffer.of(new float[] {0.5f, -0.5f}));
        }
    }

    @Test
    void modContextSharesSoundRegistryWithLoader() {
        ModDescriptor descriptor = TestMods.descriptor(
                "soundmod", "1.0.0", SoundMod.class.getName(), List.of(), List.of());
        ModSource source = ModSource.preloaded(descriptor, SoundMod.class.getClassLoader());
        GameRegistry registry = new GameRegistry();
        ModLoader loader = new ModLoader(registry, new SimpleEventBus());
        try (ModLoadResult result = loader.loadSources(List.of(source))) {
            assertEquals(1, result.mods().size());
            assertTrue(loader.sounds().contains(ResourceLocation.of("samplemod", "coin")));
            assertTrue(loader.sounds().contains(ResourceLocation.of("modvoxel", "ui/click")));
            assertEquals(2, loader.sounds().size());
            PcmBuffer coin = loader.sounds().source(ResourceLocation.of("samplemod", "coin"))
                    .orElseThrow()
                    .generate(new SoundGenerationContext(ResourceLocation.of("samplemod", "coin"), 44_100, 0L));
            assertEquals(0.25f, coin.sample(0));
            PcmBuffer overridden = loader.sounds().source(ResourceLocation.of("modvoxel", "ui/click"))
                    .orElseThrow()
                    .generate(new SoundGenerationContext(ResourceLocation.of("modvoxel", "ui/click"), 44_100, 0L));
            assertEquals(0.5f, overridden.sample(0));
        }
    }
}
