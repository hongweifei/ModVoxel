package dev.modvoxel.mods.workstations;

import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.BrewingStandBlockEntity;
import dev.modvoxel.engine.block.CauldronBlockEntity;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 工作台、熔炉、容器、照明、红石基础与功能方块。 */
final class WorkstationsContent {
    private WorkstationsContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        registerMigratedBlockEntities(context);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        registerMenus(context);
        registerContainers(catalog);
        registerTorchAndLight(catalog);
        registerStations(catalog);
        registerFunctional(catalog);
        registerMigratedRecipes(catalog);
        bindTags(catalog);
    }

    private static void registerMigratedBlockEntities(ModContext context) {
        ResourceLocation location = ResourceLocation.of(context.modId(), "data/block_entities.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 4)) {
            String path = row.key();
            boolean ticking = Boolean.parseBoolean(row.column(1));
            int slots = Integer.parseInt(row.column(2));
            String factory = row.column(3);
            RegistryKey<BlockEntityType> key = context.registries().register(Registries.BLOCK_ENTITY_TYPE,
                    ResourceLocation.of(context.modId(), path),
                    new BlockEntityType(new BlockEntitySettings(ticking, slots)));
            if (!factory.equals("none")) {
                BlockEntityFactory beFactory = switch (factory) {
                    case "chest" -> new BlockEntityFactory() {

                        public dev.modvoxel.engine.block.BlockEntity create(
                                dev.modvoxel.api.content.BlockEntityType type,
                                dev.modvoxel.api.math.BlockPos position) {
                            return new ChestBlockEntity(type, position);
                        }
                    };
                    case "brewing" -> new BlockEntityFactory() {

                        public dev.modvoxel.engine.block.BlockEntity create(
                                dev.modvoxel.api.content.BlockEntityType type,
                                dev.modvoxel.api.math.BlockPos position) {
                            return new BrewingStandBlockEntity(type, position);
                        }
                    };
                    case "cauldron" -> new BlockEntityFactory() {

                        public dev.modvoxel.engine.block.BlockEntity create(
                                dev.modvoxel.api.content.BlockEntityType type,
                                dev.modvoxel.api.math.BlockPos position) {
                            CauldronBlockEntity cauldron = new CauldronBlockEntity(type, position);
                            switch (path) {
                                case "water_cauldron" -> cauldron.fill(
                                        CauldronBlockEntity.Kind.WATER, CauldronBlockEntity.MAX_LEVEL,
                                        null, -1);
                                case "lava_cauldron" -> cauldron.fill(
                                        CauldronBlockEntity.Kind.LAVA, CauldronBlockEntity.MAX_LEVEL,
                                        null, -1);
                                case "powder_snow_cauldron" -> cauldron.fill(
                                        CauldronBlockEntity.Kind.POWDER_SNOW,
                                        CauldronBlockEntity.MAX_LEVEL, null, -1);
                                default -> {
                                }
                            }
                            return cauldron;
                        }
                    };
                    default -> throwUnknownFactory(path, factory);
                };
                context.registries().register(BlockEntityFactory.REGISTRY_TYPE, key.location(), beFactory);
            }
        }
    }

    private static BlockEntityFactory throwUnknownFactory(String path, String factory) {
        throw new IllegalStateException("Unknown block entity factory  + factory +  for " + path);
    }

    private static void registerMenus(ModContext context) {
        ResourceLocation location = ResourceLocation.of(context.modId(), "data/menus.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 3)) {
            String path = row.key();
            int slots = Integer.parseInt(row.column(1));
            boolean player = Boolean.parseBoolean(row.column(2));
            context.registries().register(Registries.MENU, ResourceLocation.of(context.modId(), path),
                    new Menu(new MenuSettings(slots, player,
                            "menu.modvoxel.workstations." + path.replace('/', '.'))));
        }
    }

    private static void registerMigratedRecipes(ContentCatalog catalog) {
        catalog.registerRecipe("chiseled_bookshelf", new ShapedRecipe(
                List.of("PPP", "PBP", "PPP"), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'B', ItemIngredient.of(catalog.id("bookshelf"))), catalog.id("chiseled_bookshelf"), 1));
        catalog.registerRecipe("lectern", new ShapedRecipe(
                List.of("PPP", " B ", " S "), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'B', ItemIngredient.of(catalog.id("bookshelf")),
                        'S', ItemIngredient.of(catalog.id("oak_slab"))), catalog.id("lectern"), 1));
        catalog.registerRecipe("trapped_chest", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("chest")), ItemIngredient.of(ContentIds.base("lever"))),
                catalog.id("trapped_chest"), 1));
        catalog.registerRecipe("ender_chest", new ShapedRecipe(
                List.of("CCC", "CEC", "CCC"), Map.of('C', ItemIngredient.of(catalog.id("chest")),
                        'E', ItemIngredient.of(ContentIds.base("ender_eye"))), catalog.id("ender_chest"), 1));
        catalog.registerRecipe("bell", new ShapedRecipe(
                List.of("GGG", "GGG", "G G"), Map.of('G', ItemIngredient.of(catalog.id("gold_ingot"))),
                catalog.id("bell"), 1));
        catalog.registerRecipe("brewing_stand", new ShapedRecipe(
                List.of(" B ", "CCC"), Map.of('B', ItemIngredient.of(ContentIds.base("blaze_rod")),
                        'C', ItemIngredient.of(catalog.id("cobblestone"))), catalog.id("brewing_stand"), 1));
        catalog.registerRecipe("cauldron", new ShapedRecipe(
                List.of("I I", "I I", "III"), Map.of('I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("cauldron"), 1));
        catalog.registerRecipe("enchanting_table", new ShapedRecipe(
                List.of(" O ", "DOD", "OOO"), Map.of('O', ItemIngredient.of(catalog.id("obsidian")),
                        'D', ItemIngredient.of(catalog.id("diamond"))), catalog.id("enchanting_table"), 1));
        catalog.registerRecipe("decorated_pot", new ShapedRecipe(
                List.of(" B ", "B B", " B "), Map.of('B', ItemIngredient.of(ContentIds.base("brick"))),
                catalog.id("decorated_pot"), 1));
        catalog.registerRecipe("note_block", new ShapedRecipe(
                List.of("PPP", "PRP", "PPP"), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'R', ItemIngredient.of(catalog.id("redstone"))), catalog.id("note_block"), 1));
        catalog.registerRecipe("conduit", new ShapedRecipe(
                List.of("NNN", "NHN", "NNN"), Map.of('N', ItemIngredient.of(ContentIds.base("nautilus_shell")),
                        'H', ItemIngredient.of(ContentIds.base("heart_of_the_sea"))), catalog.id("conduit"), 1));
        catalog.registerRecipe("respawn_anchor", new ShapedRecipe(
                List.of("CCC", "CGC", "CCC"), Map.of('C', ItemIngredient.of(catalog.id("crying_obsidian")),
                        'G', ItemIngredient.of(ContentIds.base("glowstone"))), catalog.id("respawn_anchor"), 1));
        catalog.registerRecipe("lodestone", new ShapedRecipe(
                List.of("SSS", "SIS", "SSS"), Map.of('S', ItemIngredient.of(catalog.id("chiseled_stone_bricks")),
                        'I', ItemIngredient.of(catalog.id("iron_ingot"))), catalog.id("lodestone"), 1));
        catalog.registerRecipe("soul_torch", new ShapedRecipe(
                List.of("C", "S", "O"), Map.of('C', ItemIngredient.of(catalog.id("coal")),
                        'S', ItemIngredient.of(catalog.id("stick")),
                        'O', ItemIngredient.of(catalog.id("soul_sand"))), catalog.id("soul_torch"), 4));
    }

    private static void registerContainers(ContentCatalog catalog) {
        catalog.ensureBlock("chest", () -> Shapes.full(2.5f, null)
                .blockEntityType(ContentIds.base("chest"))
                .collisionShape(BaseBlockShapes::chest).outlineShape(BaseBlockShapes::chest), null, "chest", 1);
        catalog.registerRecipe("chest", new ShapedRecipe(
                List.of("PPP", "P P", "PPP"), Map.of('P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("chest"), 1));
        catalog.ensureBlock("furnace", () -> Shapes.full(3.5f, ToolClass.PICKAXE)
                .blockEntityType(ContentIds.base("furnace")), null, "furnace", 1);
        catalog.registerRecipe("furnace", new ShapedRecipe(
                List.of("CCC", "C C", "CCC"), Map.of('C', ItemIngredient.of(catalog.id("cobblestone"))),
                catalog.id("furnace"), 1));
    }

    private static void registerTorchAndLight(ContentCatalog catalog) {
        catalog.ensureBlock("torch", () -> dev.modvoxel.api.content.BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f).lightEmission(14)
                .property(BlockProperty.bool("lit", true))
                .outlineShape(BaseBlockShapes::torchOutline), null, "torch", 1);
        catalog.registerRecipe("torch_from_stick_and_planks", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("stick")), new TagIngredient(ContentIds.PLANKS)),
                catalog.id("torch"), 2));
        catalog.registerRecipe("torch", new ShapedRecipe(
                List.of("C", "S"), Map.of('C', ItemIngredient.of(catalog.id("coal")),
                        'S', ItemIngredient.of(catalog.id("stick"))), catalog.id("torch"), 4));
        catalog.ensureBlock("lantern", () -> Shapes.lantern(3.5f, 15), null, "lantern", 1);
        catalog.registerRecipe("lantern", new ShapedRecipe(
                List.of(" N ", "NTN", " N "), Map.of('N', ItemIngredient.of(catalog.id("iron_nugget")),
                        'T', ItemIngredient.of(catalog.id("torch"))), catalog.id("lantern"), 1));
        catalog.ensureBlock("soul_lantern", () -> Shapes.lantern(3.5f, 10), null, "soul_lantern", 1);
        catalog.registerRecipe("soul_lantern", new ShapedRecipe(
                List.of(" N ", "NTN", " N "), Map.of('N', ItemIngredient.of(catalog.id("iron_nugget")),
                        'T', ItemIngredient.of(catalog.id("torch"))), catalog.id("soul_lantern"), 1));
    }

    private static void registerStations(ContentCatalog catalog) {
        station(catalog, "crafting_table", 2.5f, ToolClass.AXE);
        catalog.registerRecipe("crafting_table", new ShapedRecipe(
                List.of("PP", "PP"), Map.of('P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("crafting_table"), 1));
        station(catalog, "bookshelf", 1.5f, ToolClass.AXE);
        catalog.registerRecipe("bookshelf", new ShapedRecipe(
                List.of("PPP", "BBB", "PPP"), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'B', ItemIngredient.of(catalog.id("book"))), catalog.id("bookshelf"), 1));
        station(catalog, "stonecutter", 3.5f, ToolClass.PICKAXE);
        catalog.registerRecipe("stonecutter", new ShapedRecipe(
                List.of(" S ", "III"), Map.of('S', ItemIngredient.of(catalog.id("stone")),
                        'I', ItemIngredient.of(catalog.id("iron_ingot"))), catalog.id("stonecutter"), 1));
        station(catalog, "smithing_table", 2.5f, ToolClass.AXE);
        catalog.registerRecipe("smithing_table", new ShapedRecipe(
                List.of("II", "PP", "PP"), Map.of('I', ItemIngredient.of(catalog.id("iron_ingot")),
                        'P', new TagIngredient(ContentIds.PLANKS)), catalog.id("smithing_table"), 1));
        station(catalog, "fletching_table", 2.5f, ToolClass.AXE);
        catalog.registerRecipe("fletching_table", new ShapedRecipe(
                List.of("FF", "PP", "PP"), Map.of('F', ItemIngredient.of(catalog.id("flint")),
                        'P', new TagIngredient(ContentIds.PLANKS)), catalog.id("fletching_table"), 1));
        station(catalog, "cartography_table", 2.5f, ToolClass.AXE);
        catalog.registerRecipe("cartography_table", new ShapedRecipe(
                List.of("PP", "PP"), Map.of('P', ItemIngredient.of(catalog.id("paper"))),
                catalog.id("cartography_table"), 1));
        station(catalog, "loom", 2.5f, ToolClass.AXE);
        catalog.registerRecipe("loom", new ShapedRecipe(
                List.of("SS", "PP"), Map.of('S', ItemIngredient.of(catalog.id("string")),
                        'P', new TagIngredient(ContentIds.PLANKS)), catalog.id("loom"), 1));
        catalog.ensureBlock("barrel", () -> Shapes.full(2.5f, ToolClass.AXE)
                .blockEntityType(ContentIds.base("barrel")), null, "barrel", 1);
        catalog.registerRecipe("barrel", new ShapedRecipe(
                List.of("PSP", "P P", "PPP"), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'S', new TagIngredient(ContentIds.STICKS)), catalog.id("barrel"), 1));
        catalog.ensureBlock("composter", () -> Shapes.nonFullSolid(0.6f, ToolClass.AXE)
                .property(BlockProperty.integer("level", 0, 8, 0))
                .collisionShape(BaseBlockShapes::composter).outlineShape(BaseBlockShapes::composter),
                null, "composter", 1);
        catalog.registerRecipe("composter", new ShapedRecipe(
                List.of(" S ", "S S", "SSS"), Map.of('S', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("composter"), 1));
        for (String anvil : List.of("anvil", "chipped_anvil", "damaged_anvil")) {
            catalog.ensureBlock(anvil, () -> Shapes.full(5.0f, ToolClass.PICKAXE)
                    .collisionShape(BaseBlockShapes::anvil).outlineShape(BaseBlockShapes::anvil), null, anvil, 1);
        }
        catalog.registerRecipe("anvil", new ShapedRecipe(
                List.of("III", " I ", "III"), Map.of('I', ItemIngredient.of(catalog.id("iron_block"))),
                catalog.id("anvil"), 1));
        catalog.ensureBlock("grindstone", () -> Shapes.nonFullSolid(2.0f, ToolClass.PICKAXE)
                .property(Shapes.FACING)
                .collisionShape(BaseBlockShapes::grindstone).outlineShape(BaseBlockShapes::grindstone),
                null, "grindstone", 1);
        catalog.registerRecipe("grindstone", new ShapedRecipe(
                List.of("S S", "STS"), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("stone_slab"))), catalog.id("grindstone"), 1));
        catalog.ensureBlock("blast_furnace", () -> Shapes.full(3.5f, ToolClass.PICKAXE)
                .blockEntityType(ContentIds.base("blast_furnace")), null, "blast_furnace", 1);
        catalog.registerRecipe("blast_furnace", new ShapedRecipe(
                List.of("III", "IFI", "III"), Map.of('I', ItemIngredient.of(catalog.id("iron_ingot")),
                        'F', ItemIngredient.of(catalog.id("furnace"))), catalog.id("blast_furnace"), 1));
        catalog.ensureBlock("smoker", () -> Shapes.full(3.5f, ToolClass.PICKAXE)
                .blockEntityType(ContentIds.base("smoker")), null, "smoker", 1);
        catalog.registerRecipe("smoker", new ShapedRecipe(
                List.of("LLL", "LFL", "LLL"), Map.of('L', ItemIngredient.of(catalog.id("oak_log")),
                        'F', ItemIngredient.of(catalog.id("furnace"))), catalog.id("smoker"), 1));
        catalog.ensureBlock("campfire", () -> Shapes.campfire(2.0f)
                .blockEntityType(ContentIds.base("campfire")), null, "campfire", 1);
        catalog.registerRecipe("campfire", new ShapedRecipe(
                List.of(" S ", "SCS", "LLL"), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'C', ItemIngredient.of(catalog.id("coal")),
                        'L', ItemIngredient.of(catalog.id("oak_log"))), catalog.id("campfire"), 1));
        catalog.ensureBlock("soul_campfire", () -> Shapes.campfire(2.0f)
                .blockEntityType(ContentIds.base("campfire")), null, "soul_campfire", 1);
        catalog.registerRecipe("soul_campfire", new ShapedRecipe(
                List.of(" S ", "SCS", "LLL"), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'C', ItemIngredient.of(catalog.id("charcoal")),
                        'L', ItemIngredient.of(catalog.id("oak_log"))), catalog.id("soul_campfire"), 1));
    }

    private static void registerFunctional(ContentCatalog catalog) {
        catalog.ensureBlock("ladder", () -> Shapes.ladder(0.4f), null, "ladder", 1);
        catalog.registerRecipe("ladder", new ShapedRecipe(
                List.of("S S", "SSS", "S S"), Map.of('S', new TagIngredient(ContentIds.STICKS)),
                catalog.id("ladder"), 3));
        catalog.ensureBlock("iron_bars", () -> Shapes.pane(5.0f, ToolClass.PICKAXE), null, "iron_bars", 1);
        catalog.registerRecipe("iron_bars", new ShapedRecipe(
                List.of("III", "III"), Map.of('I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("iron_bars"), 16));
        catalog.ensureBlock("target", () -> Shapes.full(0.5f, ToolClass.HOE), null, "target", 1);
        catalog.ensureBlock("slime_block", () -> Shapes.transparentFull(0.0f, null)
                .slipperiness(0.8).bounce(0.6), null, "slime_block", 1);
        catalog.ensureBlock("honey_block", () -> Shapes.transparentFull(0.0f, null)
                .slipperiness(0.8).speedFactor(0.4).sticky(true), null, "honey_block", 1);
    }

    private static void station(ContentCatalog catalog, String path, float hardness, ToolClass tool) {
        catalog.ensureBlock(path, () -> Shapes.full(hardness, tool), null, path, 1);
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindBlockTag("enchantment_power_provider", "bookshelf");
        catalog.bindBlockTag("campfires", "campfire", "soul_campfire");
        catalog.bindBlockTag("lanterns", "lantern", "soul_lantern");
        catalog.bindBlockTag("climbable", "ladder");
        catalog.bindBlockTag("bars", "iron_bars");
        catalog.bindBlockTag("anvil", "anvil", "chipped_anvil", "damaged_anvil");
        catalog.bindBlockTag("mineable/axe", "crafting_table", "bookshelf", "smithing_table", "fletching_table",
                "cartography_table", "loom", "barrel", "composter", "campfire", "soul_campfire", "ladder");
        catalog.bindBlockTag("mineable/pickaxe", "stonecutter", "grindstone", "anvil", "chipped_anvil",
                "damaged_anvil", "blast_furnace", "smoker", "iron_bars", "lantern", "soul_lantern",
                "brewing_stand", "enchanting_table", "conduit", "end_portal_frame", "respawn_anchor", "lodestone",
                "cauldron", "water_cauldron", "lava_cauldron", "powder_snow_cauldron", "decorated_pot",
                "ender_chest", "trapped_chest", "note_block");
        catalog.bindBlockTag("mineable/axe", "chiseled_bookshelf", "lectern");
        catalog.bindBlockTag("enchantment_power_provider", "chiseled_bookshelf");
        catalog.bindItemTag("soul_fire_base_blocks", "soul_sand");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
