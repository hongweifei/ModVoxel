package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ContentRegistrations;

import java.util.List;
import java.util.Map;

/** 核心启动方块、基础共享材料、核心自检实体/效果/音效和默认草地群系。 */
final class BaseStarterContent {

    private static final String NS = BaseMod.NAMESPACE;

    private BaseStarterContent() {
    }

    static void register(ModContext context) {
        RegistryAccess registries = context.registries();

        ContentRegistrations.block(context, NS, "air", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).hardness(0.0f).build());
        RegistryKey<Block> water = ContentRegistrations.block(context, NS, "water", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).hardness(0.0f)
                .property(BaseMod.WATER_LEVEL).property(BaseMod.WATER_FALLING).build());
        RegistryKey<Block> lava = ContentRegistrations.block(context, NS, "lava", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).hardness(0.0f)
                .lightEmission(15)
                .property(BaseMod.WATER_LEVEL).property(BaseMod.WATER_FALLING).build());
        ContentRegistrations.blockItem(context, NS, "lava", lava);
        ContentRegistrations.loot(context, NS, "blocks/lava", "lava", 1);
        ContentRegistrations.recipe(context, NS, "stick_from_planks", new dev.modvoxel.api.content.ShapedRecipe(
                List.of("P", "P"), Map.of('P', new dev.modvoxel.api.content.TagIngredient(BaseMod.PLANKS)),
                id("stick"), 4));

        RegistryKey<Item> stick = ContentRegistrations.item(context, NS, "stick",
                ItemSettings.builder().fuelTicks(100).build());
        ContentRegistrations.item(context, NS, "string", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "leather", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "paper", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "book", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "flint", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "feather", ItemSettings.builder().build());
        ContentRegistrations.item(context, NS, "honeycomb", ItemSettings.builder().build());
        registries.tags().bind(BaseMod.STICKS, stick);
        registries.tags().bind(ContentIds.FUELS, stick);

        registries.register(Registries.ENTITY_TYPE, id("drift_cube"),
                new EntityType(new EntitySettings(20.0, 0.8, 0.8, 0.15, EntityCategory.PASSIVE)));
        registries.register(Registries.ENTITY_TYPE, id("item"),
                new EntityType(new EntitySettings(
                        1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 20)));
        registries.register(Registries.MOB_EFFECT, id("steady_step"),
                new MobEffect(new MobEffectSettings(0x66CCAA, 2, true)));
        registries.register(Registries.SOUND_EVENT, id("block_break"), new SoundEvent(id("block.break"), 16.0f));
        registries.register(Registries.SOUND_EVENT, id("block_place"), new SoundEvent(id("block.place"), 16.0f));
        registries.register(Registries.BLOCK_ENTITY_TYPE, id("cache"),
                new BlockEntityType(new BlockEntitySettings(false, 27)));

    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }
}
