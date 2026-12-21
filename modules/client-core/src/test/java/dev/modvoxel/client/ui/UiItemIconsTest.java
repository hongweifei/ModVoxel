package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.world.ProceduralAtlas;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import dev.modvoxel.client.ui.InventoryTestSupport.BaseFixture;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiItemIconsTest {

    private static int opaqueCount(UiIcon icon) {
        int count = 0;
        for (int y = 0; y < icon.height(); y++) {
            for (int x = 0; x < icon.width(); x++) {
                if ((icon.pixel(x, y) >>> 24) != 0) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int pixelHash(UiIcon icon) {
        int hash = 1;
        for (int y = 0; y < icon.height(); y++) {
            for (int x = 0; x < icon.width(); x++) {
                hash = 31 * hash + icon.pixel(x, y);
            }
        }
        return hash;
    }

    private static int pixelDifference(UiIcon a, UiIcon b) {
        int diff = 0;
        for (int y = 0; y < a.height(); y++) {
            for (int x = 0; x < a.width(); x++) {
                if (a.pixel(x, y) != b.pixel(x, y)) {
                    diff++;
                }
            }
        }
        return diff;
    }

    @Test
    void baseAndSyntheticItemIconsAreCompleteDistinctAndPaginated() {
        allBaseItemsProduceNonBlankDeterministicDistinctIcons();
        syntheticItemFamiliesCoverBucketsBottlesBoatsMinecartsAndModOverrides();
        iconGalleryRendersPagesAndLabelsAcrossSizes();
    }

    private void allBaseItemsProduceNonBlankDeterministicDistinctIcons() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            UiItemIcons.clearCache();
            List<String> blank = new ArrayList<>();
            int checked = 0;
            for (Item item : fixture.items.values()) {
                ResourceLocation id = fixture.items.keyOf(item).map(key -> key.location()).orElse(null);
                if (id == null) {
                    continue;
                }
                UiIcon icon = UiItemIcons.icon(ItemStack.of(item, 1), atlas, id);
                checked++;
                if (icon == null || opaqueCount(icon) < 24) {
                    blank.add(id + "=" + (icon == null ? "null" : opaqueCount(icon)));
                }
            }
            assertTrue(checked > 10, "expected registered starter items, got " + checked);
            assertTrue(blank.isEmpty(), "blank/underfilled icons (" + blank.size() + "): "
                    + blank.subList(0, Math.min(30, blank.size())));

            String[] representative = {
                    "stone", "oak_planks", "oak_log", "oak_leaves", "oak_slab", "oak_stairs",
                    "oak_fence", "oak_fence_gate", "oak_door", "oak_trapdoor", "oak_sign",
                    "oak_sapling", "glass", "glass_pane", "white_wool", "red_wool", "blue_concrete",
                    "white_bed", "white_banner", "white_candle", "torch", "lantern", "rail",
                    "deepslate_iron_ore", "coal_ore", "diamond_ore", "gold_block", "diamond_block",
                    "copper_block", "oxidized_copper", "amethyst_block", "target", "sculk_sensor",
                    "stone_pickaxe", "stone_axe", "stone_shovel", "stone_hoe", "diamond_sword",
                    "shears", "iron_helmet", "diamond_chestplate", "leather_leggings", "golden_boots",
                    "iron_ingot", "copper_ingot", "netherite_ingot", "iron_nugget", "raw_iron",
                    "diamond", "emerald", "lapis_lazuli", "amethyst_shard", "redstone", "gunpowder",
                    "apple", "bread", "cooked_beef", "cod", "carrot", "baked_potato", "melon_slice",
                    "pumpkin_pie", "cookie", "wheat_seeds", "stick", "feather", "paper", "book",
                    "flint_and_steel", "fishing_rod", "bow", "arrow", "shield", "bowl",
                    "black_dye", "music_disc_flurry", "frostbite_spawn_egg", "honeycomb",
                    "shulker_shell", "tinted_glass", "disc_chest", "lightning_rod",
                    "exposed_lightning_rod", "weathered_lightning_rod", "oxidized_lightning_rod",
                    "waxed_oxidized_lightning_rod", "stone_brick_wall", "brick_wall",
                    "cobblestone_wall", "mossy_cobblestone_wall", "polished_calcite_wall",
                    "polished_calcite_brick_wall", "deepslate_tiles", "cracked_deepslate_tiles",
                    "tuff_wall", "bamboo_block", "stripped_bamboo_block", "kelp", "kelp_plant",
                    "mangrove_roots", "crimson_roots", "warped_roots", "blue_orchid", "cornflower",
                    "azure_bluet", "oxeye_daisy", "flowering_azalea", "wheat",
                    "potted_oak_sapling", "potted_birch_sapling", "potted_poppy",
                    "potted_red_tulip", "potted_lily_of_the_valley", "potted_white_tulip",
                    "potted_oxeye_daisy", "potted_flowering_azalea_bush", "potted_fern",
                    "potted_azalea_bush", "potted_cactus", "potted_torchflower",
                    "flower_pot", "decorated_pot", "brain_coral", "bubble_coral", "fire_coral",
                    "horn_coral", "tube_coral", "brain_coral_fan", "dead_brain_coral",
                    "dead_fire_coral", "dead_horn_coral", "dead_tube_coral",
                    "copper_golem_statue", "copper_chest", "exposed_copper_chest",
                    "oxidized_copper_chest", "waxed_copper_chest", "copper_torch",
                    "copper_lantern", "soul_lantern", "sea_lantern", "jack_o_lantern",
                    "carved_pumpkin", "pumpkin", "torchflower", "torchflower_crop",
                    "melon_stem", "attached_melon_stem", "pumpkin_stem", "attached_pumpkin_stem",
                    "mushroom_stem", "red_mushroom_block", "brown_mushroom_block", "shelf_mushroom",
                    "nether_wart", "nether_wart_block", "dried_kelp_block", "seagrass",
                    "tall_seagrass", "cave_vines", "cave_vines_plant", "twisting_vines",
                    "weeping_vines", "glow_lichen", "leaf_litter", "short_grass", "tall_grass",
                    "fern", "large_fern", "short_dry_grass", "tall_dry_grass", "bush",
                    "firefly_bush", "dead_bush", "hanging_roots", "muddy_mangrove_roots",
                    "nether_sprouts", "big_dripleaf", "small_dripleaf", "big_dripleaf_stem",
                    "pitcher_crop", "sweet_berry_bush", "cauldron", "water_cauldron",
                    "lava_cauldron", "powder_snow_cauldron", "candle_cake", "black_candle_cake",
                    "white_candle_cake", "moss_carpet", "pale_moss_carpet", "command_block",
                    "chain_command_block", "repeating_command_block", "spawner", "trial_spawner",
                    "note_block", "jukebox"
            };
            java.util.Map<Integer, String> hashes = new java.util.HashMap<>();
            for (String path : representative) {
                ResourceLocation id = ResourceLocation.of("modvoxel.base", path);
                Item item = fixture.items.get(id).orElse(null);
                ProceduralAtlas iconAtlas = atlas;
                if (item == null) {
                    item = representativeItem(path);
                    iconAtlas = null;
                }
                UiIcon icon = UiItemIcons.icon(ItemStack.of(item, 1), iconAtlas, id);
                assertNotNull(icon, path);
                assertTrue(opaqueCount(icon) >= 24, "underfilled " + path + "=" + opaqueCount(icon));
                String duplicate = hashes.put(pixelHash(icon), path);
                assertTrue(duplicate == null, "duplicate icon output for " + path + " (same as " + duplicate + ")");
            }

            // 成对的视觉隔离，让家庭永远不会崩溃。
            String[][] distinctPairs = {
                    {"stone", "oak_planks"}, {"oak_slab", "oak_stairs"}, {"oak_fence", "oak_door"},
                    {"stone_pickaxe", "stone_axe"}, {"stone_pickaxe", "diamond_pickaxe"},
                    {"iron_helmet", "diamond_chestplate"}, {"apple", "bread"}, {"cod", "cooked_beef"},
                    {"coal_ore", "diamond_ore"}, {"white_wool", "red_wool"},
                    {"copper_block", "oxidized_copper"}, {"torch", "lantern"},
                    {"deepslate_iron_ore", "deepslate"}, {"compass", "clock"},
                    {"glass", "tinted_glass"}, {"chest", "disc_chest"},
                    {"lightning_rod", "exposed_lightning_rod"}, {"exposed_lightning_rod", "weathered_lightning_rod"},
                    {"weathered_lightning_rod", "oxidized_lightning_rod"},
                    {"oxidized_lightning_rod", "waxed_oxidized_lightning_rod"},
                    {"stone_brick_wall", "brick_wall"}, {"cobblestone_wall", "mossy_cobblestone_wall"},
                    {"polished_calcite_wall", "polished_calcite_brick_wall"},
                    {"deepslate_tiles", "cracked_deepslate_tiles"},
                    {"bamboo_block", "stripped_bamboo_block"}, {"kelp", "kelp_plant"},
                    {"mangrove_roots", "crimson_roots"}, {"crimson_roots", "warped_roots"},
                    {"blue_orchid", "cornflower"}, {"cornflower", "azure_bluet"},
                    {"oxeye_daisy", "flowering_azalea"}, {"beef", "cooked_beef"},
                    {"beef", "porkchop"}, {"lapis_lazuli", "lapis_block"},
                    {"bowl", "mushroom_stew"}, {"potted_oak_sapling", "potted_birch_sapling"},
                    {"potted_poppy", "potted_red_tulip"}, {"potted_lily_of_the_valley", "potted_white_tulip"},
                    {"potted_oxeye_daisy", "potted_flowering_azalea_bush"},
                    {"potted_azalea_bush", "potted_flowering_azalea_bush"},
                    {"torchflower", "torchflower_crop"}, {"brain_coral", "bubble_coral"},
                    {"fire_coral", "horn_coral"}, {"dead_brain_coral", "dead_fire_coral"},
                    {"copper_chest", "exposed_copper_chest"}, {"exposed_copper_chest", "oxidized_copper_chest"},
                    {"oxidized_copper_chest", "waxed_copper_chest"},
                    {"copper_golem_statue", "copper_block"}, {"copper_torch", "torch"},
                    {"copper_lantern", "lantern"}, {"sea_lantern", "lantern"},
                    {"jack_o_lantern", "lantern"}, {"pumpkin", "carved_pumpkin"},
                    {"carved_pumpkin", "jack_o_lantern"}, {"melon_stem", "attached_melon_stem"},
                    {"mushroom_stem", "red_mushroom_block"}, {"shelf_mushroom", "red_mushroom_block"},
                    {"nether_wart", "nether_wart_block"}, {"dried_kelp_block", "kelp"},
                    {"seagrass", "tall_seagrass"}, {"cave_vines", "twisting_vines"},
                    {"twisting_vines", "weeping_vines"}, {"glow_lichen", "leaf_litter"},
                    {"short_grass", "tall_grass"}, {"fern", "large_fern"},
                    {"short_dry_grass", "tall_dry_grass"}, {"bush", "firefly_bush"},
                    {"firefly_bush", "dead_bush"}, {"hanging_roots", "muddy_mangrove_roots"},
                    {"muddy_mangrove_roots", "mangrove_roots"}, {"nether_sprouts", "crimson_roots"},
                    {"big_dripleaf", "small_dripleaf"}, {"big_dripleaf", "big_dripleaf_stem"},
                    {"cauldron", "water_cauldron"}, {"water_cauldron", "lava_cauldron"},
                    {"lava_cauldron", "powder_snow_cauldron"}, {"candle_cake", "black_candle_cake"},
                    {"black_candle_cake", "white_candle_cake"}, {"moss_carpet", "pale_moss_carpet"},
                    {"command_block", "chain_command_block"}, {"chain_command_block", "repeating_command_block"},
                    {"spawner", "trial_spawner"}, {"note_block", "jukebox"}
            };
            for (String[] pair : distinctPairs) {
                Item first = fixture.items.get(ResourceLocation.of("modvoxel.base", pair[0]))
                        .orElseGet(() -> representativeItem(pair[0]));
                Item second = fixture.items.get(ResourceLocation.of("modvoxel.base", pair[1]))
                        .orElseGet(() -> representativeItem(pair[1]));
                ProceduralAtlas firstAtlas = fixture.items.get(ResourceLocation.of("modvoxel.base", pair[0])).isPresent()
                        ? atlas : null;
                ProceduralAtlas secondAtlas = fixture.items.get(ResourceLocation.of("modvoxel.base", pair[1])).isPresent()
                        ? atlas : null;
                UiIcon a = UiItemIcons.icon(ItemStack.of(first, 1), firstAtlas, ResourceLocation.of("modvoxel.base", pair[0]));
                UiIcon b = UiItemIcons.icon(ItemStack.of(second, 1), secondAtlas, ResourceLocation.of("modvoxel.base", pair[1]));
                assertTrue(pixelDifference(a, b) > 24,
                        pair[0] + " and " + pair[1] + " are too similar: diff=" + pixelDifference(a, b));
            }

            // 完整的立方体填满了画布的大部分；物品保持清晰、不平凡的轮廓。
            UiIcon stone = UiItemIcons.icon(ItemStack.of(fixture.item("stone"), 1), atlas,
                    ResourceLocation.of("modvoxel.base", "stone"));
            UiIcon slab = UiItemIcons.icon(ItemStack.of(representativeItem("oak_slab"), 1), null,
                    ResourceLocation.of("modvoxel.base", "oak_slab"));
            assertTrue(opaqueCount(stone) >= 140, "cube should fill the icon canvas: " + opaqueCount(stone));
            assertTrue(opaqueCount(slab) >= 90 && opaqueCount(slab) < opaqueCount(stone),
                    "slab silhouette should be smaller than a full cube: " + opaqueCount(slab));

            // 缓存和确定性。
            ResourceLocation stoneId = ResourceLocation.of("modvoxel.base", "stone");
            UiIcon cached = UiItemIcons.icon(ItemStack.of(fixture.item("stone"), 1), atlas, stoneId);
            assertSame(stone, cached, "icons are cached per atlas and item id");
            int before = pixelHash(cached);
            UiItemIcons.clearCache();
            UiIcon regenerated = UiItemIcons.icon(ItemStack.of(fixture.item("stone"), 1), atlas, stoneId);
            assertNotEquals(cached, regenerated);
            assertEquals(before, pixelHash(regenerated), "generation is deterministic after cache clear");
        }
    }

    private static Item representativeItem(String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.base", path);
        ItemSettings.Builder settings = ItemSettings.builder();
        boolean blockLike = path.equals("stone") || path.equals("glass") || path.equals("glass_pane")
                || path.equals("tinted_glass") || path.equals("disc_chest")
                || path.equals("torch") || path.equals("lantern") || path.equals("rail")
                || path.equals("target") || path.equals("sculk_sensor") || path.equals("deepslate")
                || path.equals("oxidized_copper") || path.contains("lightning_rod")
                || path.endsWith("_wall") || path.endsWith("_tiles") || path.endsWith("_glass")
                || path.contains("bamboo_block") || path.contains("roots")
                || path.equals("kelp") || path.equals("kelp_plant")
                || path.equals("flowering_azalea") || path.equals("blue_orchid")
                || path.equals("cornflower") || path.equals("azure_bluet")
                || path.equals("oxeye_daisy") || path.startsWith("potted_")
                || path.equals("flower_pot") || path.equals("decorated_pot")
                || path.contains("golem_statue") || path.contains("coral") || path.contains("chest")
                || path.contains("melon_stem") || path.contains("fern")
                || path.equals("kelp") || path.equals("kelp_plant")
                || path.contains("torch") || path.contains("lantern")
                || path.contains("pumpkin") && !path.contains("pie") || path.contains("mushroom")
                || path.contains("nether_wart") || path.equals("dried_kelp_block")
                || path.contains("seagrass") || path.contains("vines")
                || path.contains("lichen") || path.contains("litter")
                || path.contains("grass") || path.contains("bush")
                || path.contains("roots") || path.contains("sprouts")
                || path.contains("dripleaf") || path.contains("crop")
                || path.contains("berry_bush") || path.contains("cauldron")
                || path.contains("candle_cake") || path.contains("moss_carpet")
                || path.contains("command_block") || path.contains("spawner")
                || path.equals("note_block") || path.contains("jukebox")
                || path.endsWith("_planks") || path.endsWith("_log") || path.endsWith("_leaves")
                || path.endsWith("_slab") || path.endsWith("_stairs") || path.endsWith("_fence")
                || path.endsWith("_fence_gate") || path.endsWith("_door") || path.endsWith("_trapdoor")
                || path.endsWith("_sign") || path.endsWith("_sapling") || path.endsWith("_wool")
                || path.endsWith("_concrete") || path.endsWith("_bed") || path.endsWith("_banner")
                || path.endsWith("_candle") || path.endsWith("_ore") || path.endsWith("_block");
        if (blockLike) {
            settings.placeableBlock(id);
        }
        return new Item(settings.build());
    }

    private void syntheticItemFamiliesCoverBucketsBottlesBoatsMinecartsAndModOverrides() {
        UiItemIcons.clearCache();
        Item item = new Item(ItemSettings.builder().build());
        String[] families = {
                "water_bucket", "lava_bucket", "milk_bucket", "empty_bucket",
                "potion", "splash_potion", "lingering_potion", "honey_bottle", "glass_bottle",
                "oak_boat", "bamboo_raft", "chest_boat",
                "minecart", "chest_minecart", "furnace_minecart", "tnt_minecart",
                "banner_pattern", "music_disc_cat", "wheat_seeds", "sweet_berries",
                "golden_apple", "rabbit_stew", "leather", "name_tag", "saddle",
                "iron_helmet", "diamond_chestplate", "copper_pickaxe", "netherite_sword",
                "redstone", "glowstone_dust", "black_dye", "compass", "clock", "spyglass",
                "black_cushion", "cyan_harness", "red_bundle", "arms_up_pottery_sherd",
                "archer_pottery_sherd", "goat_horn", "armor_stand", "disc_fragment_5",
                "rabbit_foot", "firework_rocket", "firework_star", "totem_of_undying", "elytra",
                "trial_key", "ominous_trial_key", "cooked_rabbit", "spider_eye",
                "fermented_spider_eye", "ghast_tear", "phantom_membrane", "rabbit_hide",
                "nautilus_shell", "turtle_scute", "armadillo_scute", "blue_egg", "brown_egg",
                "map", "filled_map", "music_disc_11",
                "creeper_banner_pattern", "bolt_armor_trim_smithing_template",
                "netherite_upgrade_smithing_template", "crossbow", "spectral_arrow",
                "tipped_arrow", "recovery_compass", "dark_oak_boat",
                "oak_chest_boat", "hopper_minecart", "command_block_minecart",
                "sulfur_cube_bucket", "cod_bucket", "pufferfish_bucket",
                "glistering_melon_slice", "golden_carrot", "poisonous_potato", "dried_kelp",
                "glow_berries", "cooked_salmon", "tropical_fish", "pufferfish",
                "copper_nautilus_armor", "iron_horse_armor", "diamond_horse_armor",
                "iron_nautilus_armor", "enchanted_golden_apple",
                "knowledge_book", "writable_book", "written_book", "debug_stick",
                "carrot_on_a_stick", "warped_fungus_on_a_stick", "ominous_bottle",
                "wind_charge", "fire_charge", "copper_spear", "diamond_spear", "mace", "brush"
        };
        java.util.Map<Integer, String> hashes = new java.util.HashMap<>();
        for (String path : families) {
            ResourceLocation id = ResourceLocation.of("test", path);
            UiIcon icon = UiItemIcons.icon(ItemStack.of(item, 1), null, id);
            assertNotNull(icon, path);
            assertTrue(opaqueCount(icon) >= 24, "underfilled synthetic family " + path + "=" + opaqueCount(icon));
            String duplicate = hashes.put(pixelHash(icon), path);
            assertTrue(duplicate == null, "duplicate synthetic icon for " + path + " (same as " + duplicate + ")");
        }

        // 没有图集的方块形状仍然会产生确定性轮廓。
        Item syntheticStairsItem = new Item(ItemSettings.builder()
                .placeableBlock(ResourceLocation.of("test", "mossy_stairs")).build());
        Item syntheticDoorItem = new Item(ItemSettings.builder()
                .placeableBlock(ResourceLocation.of("test", "mossy_door")).build());
        UiIcon syntheticStairs = UiItemIcons.icon(syntheticStairsItem, null, ResourceLocation.of("test", "mossy_stairs"));
        UiIcon syntheticDoor = UiItemIcons.icon(syntheticDoorItem, null, ResourceLocation.of("test", "mossy_door"));
        assertNotNull(syntheticStairs);
        assertNotNull(syntheticDoor);
        assertTrue(pixelDifference(syntheticStairs, syntheticDoor) > 16);

        // 模组扩展 API：注册的自定义图标总是胜过生成。
        ResourceLocation customId = ResourceLocation.of("samplemod", "custom_gem");
        UiIcon custom = new UiIcon(2, 2, new int[] {0xFFFF00FF, 0xFF00FFFF, 0xFF00FF00, 0xFFFFFFFF});
        UiIconRegistry.shared().register(customId, custom);
        assertSame(custom, UiItemIcons.icon(ItemStack.of(item, 1), null, customId));
    }

    private void iconGalleryRendersPagesAndLabelsAcrossSizes() {
        Item item = new Item(ItemSettings.builder().build());
        List<IconGalleryScreen.Entry> entries = new ArrayList<>();
        for (int index = 0; index < 70; index++) {
            String path = switch (index % 6) {
                case 0 -> "stone_pickaxe";
                case 1 -> "oak_stairs";
                case 2 -> "red_wool";
                case 3 -> "apple";
                case 4 -> "iron_ingot";
                default -> "torch";
            };
            ResourceLocation id = ResourceLocation.of("test", path + "_" + index);
            UiIcon icon = UiItemIcons.icon(ItemStack.of(item, 1), null, id);
            entries.add(new IconGalleryScreen.Entry(icon, "Icon " + index, index % 2 == 0 ? "Block" : "Item"));
        }
        IconGalleryScreen screen = new IconGalleryScreen(entries);
        assertEquals(2, screen.pageCount());
        UiHost host = host(1280, 720);
        host.pushImmediate(screen);
        UiMesh mesh = draw(host);
        assertFalse(mesh.isEmpty());
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().startsWith("Icon 0")));
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().startsWith("Icon 55")));
        assertFalse(host.accessibilityTree().stream().anyMatch(node -> node.label().startsWith("Icon 56 ")));
        UiHost.AccessibilityNode next = node(host, "icons.next");
        assertTrue(next.enabled());
        clickNode(host, "icons.next");
        draw(host);
        assertEquals(1, screen.page());
        assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label().startsWith("Icon 56")));
        assertFalse(node(host, "icons.next").enabled());
        clickNode(host, "icons.prev");
        draw(host);
        assertEquals(0, screen.page());

        for (int[] size : new int[][] {{589, 1237}, {640, 360}, {960, 540}, {1568, 1056}, {1920, 1080}}) {
            UiHost sized = host(size[0], size[1]);
            sized.pushImmediate(new IconGalleryScreen(entries));
            assertFalse(draw(sized).isEmpty(), "gallery at " + size[0] + "x" + size[1]);
            assertTrue(sized.accessibilityTree().stream().anyMatch(node -> node.label().startsWith("Icon 0")));
        }
    }
}
