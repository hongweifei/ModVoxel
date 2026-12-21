package dev.modvoxel.engine.alchemy;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.World;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 酿造台配方：下界疣、红石、萤石、发酵蛛眼、火药、龙息、箭矢与基础材料转换。
 * 配方以物品注册路径和 {@link DataComponents#POTION} 组件为依据，不依赖硬编码内容实例。
 */
public final class BrewingRecipes {

    private BrewingRecipes() {
    }

    private static final Map<String, String> AWKWARD_EFFECTS = Map.ofEntries(
            Map.entry("sugar", "swiftness"),
            Map.entry("rabbit_foot", "leaping"),
            Map.entry("glistering_melon_slice", "healing"),
            Map.entry("spider_eye", "poison"),
            Map.entry("ghast_tear", "regeneration"),
            Map.entry("blaze_powder", "strength"),
            Map.entry("magma_cream", "fire_resistance"),
            Map.entry("pufferfish", "water_breathing"),
            Map.entry("golden_carrot", "night_vision"),
            Map.entry("turtle_helmet", "turtle_master"),
            Map.entry("phantom_membrane", "slow_falling"),
            Map.entry("breeze_rod", "wind_charged"),
            Map.entry("cobweb", "weaving"),
            Map.entry("slime_block", "oozing"),
            Map.entry("stone", "infested"),
            Map.entry("ice_ball", "freezing")
    );

    private static final Map<String, String> FERMENTED = Map.ofEntries(
            Map.entry("night_vision", "invisibility"),
            Map.entry("long_night_vision", "long_invisibility"),
            Map.entry("leaping", "slowness"),
            Map.entry("long_leaping", "long_slowness"),
            Map.entry("swiftness", "slowness"),
            Map.entry("long_swiftness", "long_slowness"),
            Map.entry("healing", "harming"),
            Map.entry("strong_healing", "strong_harming"),
            Map.entry("poison", "harming"),
            Map.entry("long_poison", "harming"),
            Map.entry("strong_poison", "strong_harming")
    );

    public static Optional<ItemStack> brew(World world, ItemStack input, ItemStack ingredient) {
        Objects.requireNonNull(world, "world");
        if (input.isEmpty() || ingredient.isEmpty()) {
            return Optional.empty();
        }
        String inputPath = pathOf(world, input.item());
        String ingredientPath = pathOf(world, ingredient.item());
        if (inputPath == null || ingredientPath == null) {
            return Optional.empty();
        }
        ResourceLocation potion = potionId(input);

        if ("nether_wart".equals(ingredientPath)) {
            if ("potion".equals(inputPath) && potion.equals(Potions.water())) {
                return Optional.of(withPotion(world, input, "potion", awkwardId()));
            }
            return Optional.empty();
        }

        if ("gunpowder".equals(ingredientPath)) {
            if ("potion".equals(inputPath)) {
                return Optional.of(withPotion(world, input, "splash_potion", potion));
            }
            return Optional.empty();
        }

        if ("dragon_breath".equals(ingredientPath)) {
            if ("splash_potion".equals(inputPath)) {
                return Optional.of(withPotion(world, input, "lingering_potion", potion));
            }
            return Optional.empty();
        }

        if ("arrow".equals(ingredientPath)) {
            if ("lingering_potion".equals(inputPath)) {
                return Optional.of(withPotion(world, input, "tipped_arrow", potion));
            }
            return Optional.empty();
        }

        if ("redstone".equals(ingredientPath)) {
            String base = potionPath(potion);
            ResourceLocation longId = potionWithPath("long_" + base);
            if (Potions.find(longId).isPresent() && !base.startsWith("long_") && !base.startsWith("strong_")) {
                return Optional.of(withPotion(world, input, inputPath, longId));
            }
            return Optional.empty();
        }

        if ("glowstone_dust".equals(ingredientPath)) {
            String base = potionPath(potion);
            ResourceLocation strongId = potionWithPath("strong_" + base);
            if (Potions.find(strongId).isPresent() && !base.startsWith("long_") && !base.startsWith("strong_")) {
                return Optional.of(withPotion(world, input, inputPath, strongId));
            }
            return Optional.empty();
        }

        if ("fermented_spider_eye".equals(ingredientPath)) {
            String mapped = FERMENTED.get(potionPath(potion));
            if (mapped == null) {
                return Optional.empty();
            }
            return Optional.of(withPotion(world, input, inputPath, potionWithPath(mapped)));
        }

        String effect = AWKWARD_EFFECTS.get(ingredientPath);
        if (effect != null && ("potion".equals(inputPath) || "splash_potion".equals(inputPath)
                || "lingering_potion".equals(inputPath)) && potion.equals(awkwardId())) {
            ResourceLocation result = potionWithPath(effect);
            if (Potions.find(result).isPresent()) {
                return Optional.of(withPotion(world, input, inputPath, result));
            }
        }
        return Optional.empty();
    }

    /** 检查某瓶药水是否可以被该材料继续酿造。 */
    public static boolean canBrew(World world, ItemStack input, ItemStack ingredient) {
        return brew(world, input, ingredient).isPresent();
    }

    public static ResourceLocation potionId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Potions.water();
        }
        return stack.getComponent(DataComponents.POTION).orElse(Potions.water());
    }

    private static ResourceLocation awkwardId() {
        return Potions.awkward();
    }

    private static ResourceLocation potionWithPath(String path) {
        return ResourceLocation.of(Potions.water().namespace(), path);
    }

    private static String potionPath(ResourceLocation id) {
        return id == null ? "water" : id.path();
    }

    private static ItemStack withPotion(World world, ItemStack input, String resultPath, ResourceLocation potion) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item resultItem = items.get(ResourceLocation.of(Potions.water().namespace(), resultPath))
                .orElseGet(() -> items.locations().stream()
                        .filter(location -> location.path().equals(resultPath))
                        .sorted()
                        .findFirst()
                        .flatMap(items::get)
                        .orElse(input.item()));
        return ItemStack.of(resultItem, 1).withComponent(DataComponents.POTION, potion);
    }

    private static String pathOf(World world, Item item) {
        return world.registries().registry(Registries.ITEM)
                .keyOf(item)
                .map(key -> key.location().path())
                .orElse(null);
    }
}
