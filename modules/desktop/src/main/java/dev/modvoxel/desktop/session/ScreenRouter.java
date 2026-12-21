package dev.modvoxel.desktop.session;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.ui.ChatModel;
import dev.modvoxel.client.ui.ChatScreen;
import dev.modvoxel.client.ui.ContainerModel;
import dev.modvoxel.client.ui.ContainerScreen;
import dev.modvoxel.client.ui.DeathScreen;
import dev.modvoxel.client.ui.IconGalleryScreen;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.LoadingScreen;
import dev.modvoxel.client.ui.PauseScreen;
import dev.modvoxel.client.ui.SettingsScreen;
import dev.modvoxel.client.ui.TitleScreen;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiNames;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.WorldSelectScreen;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.crafting.CookingResult;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 构建并打开每个框架界面（标题、世界、设置、暂停、库存、聊天、死亡、加载、容器、图标库）并托管启动 {@code --screen} 开关。
 */
final class ScreenRouter {

    private final SessionContext ctx;

    ScreenRouter(SessionContext ctx) {
        this.ctx = ctx;
    }

    void openStartupScreen() {
        switch (ctx.options.screen()) {
            case SIGN -> ctx.signEditor.openDemo();
            case INVENTORY -> openInventoryScreen();
            case INVENTORY_CRAFTING -> openInventoryScreen(InventoryScreenView.TAB_CRAFTING);
            case INVENTORY_EQUIPMENT -> openInventoryScreen(InventoryScreenView.TAB_EQUIPMENT);
            case PAUSE -> openPauseScreen();
            case PAUSE_CONFIRM -> {
                openPauseScreen();
                if (ctx.uiHost.topScreen() instanceof PauseScreen pause) {
                    pause.requestQuitConfirmation();
                }
            }
            case TITLE -> openTitleScreen();
            case WORLDS -> {
                openTitleScreen();
                openWorldSelectScreen();
            }
            case SETTINGS -> openSettingsTabOverTitle(SettingsScreen.TAB_VIDEO);
            case SETTINGS_CONTROLS -> openSettingsTabOverTitle(SettingsScreen.TAB_CONTROLS);
            case SETTINGS_AUDIO -> openSettingsTabOverTitle(SettingsScreen.TAB_AUDIO);
            case SETTINGS_LANGUAGE -> openSettingsTabOverTitle(SettingsScreen.TAB_LANGUAGE);
            case SETTINGS_ACCESSIBILITY -> openSettingsTabOverTitle(SettingsScreen.TAB_ACCESSIBILITY);
            case SETTINGS_MODS -> openSettingsTabOverTitle(SettingsScreen.TAB_MODS);
            case SETTINGS_ABOUT -> openSettingsTabOverTitle(SettingsScreen.TAB_ABOUT);
            case CHAT -> openChatScreen("");
            case DEATH -> openDeathScreen();
            case LOADING -> {
                ctx.ui.beginOverlayCursor();
                ctx.uiHost.push(new LoadingScreen(this::loadingProgress));
            }
            case HUD -> ctx.demoHud = true;
            case CONTAINER -> openContainerDemo(false);
            case FURNACE -> openContainerDemo(true);
            case ICONS -> openIconGallery();
            case DEBUG -> ctx.debugOverlay = true;
            case NONE -> {
                if (ctx.options.frames() == 0) {
                    openTitleScreen();
                }
            }
        }
    }

    void openIconGallery() {
        ctx.ui.beginOverlayCursor();
        ctx.uiHost.push(new IconGalleryScreen(iconGalleryEntries()));
    }

    private List<IconGalleryScreen.Entry> iconGalleryEntries() {
        Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
        UiStrings strings = ctx.uiHost.strings();
        List<IconGalleryScreen.Entry> entries = new ArrayList<>();
        Set<ResourceLocation> added = new HashSet<>();
        String[] blocks = {
                "stone", "oak_log", "oak_planks", "oak_leaves", "oak_stairs", "oak_slab", "oak_fence",
                "oak_door", "oak_trapdoor", "oak_sign", "oak_sapling", "poppy", "glass", "glass_pane",
                "white_wool", "red_carpet", "blue_concrete", "orange_terracotta", "white_stained_glass",
                "purple_shulker_box", "chest", "furnace", "crafting_table", "torch", "lantern",
                "white_candle", "rail", "white_bed", "white_banner", "deepslate_iron_ore",
                "diamond_block", "copper_block", "oxidized_copper", "copper_grate", "copper_bulb",
                "amethyst_block", "target", "sculk_sensor", "cactus", "wheat", "carrots", "sugar_cane",
                "bamboo", "kelp", "lily_pad"
        };
        String[] nonBlocks = {
                "stone_pickaxe", "diamond_axe", "iron_shovel", "netherite_sword", "shears",
                "iron_helmet", "diamond_chestplate", "leather_leggings", "golden_boots",
                "iron_ingot", "copper_ingot", "netherite_ingot", "iron_nugget", "raw_iron",
                "diamond", "emerald", "lapis_lazuli", "amethyst_shard", "prismarine_crystals",
                "redstone", "gunpowder", "apple", "bread", "cooked_beef", "cod", "carrot",
                "baked_potato", "melon_slice", "pumpkin_pie", "cookie", "sweet_berries",
                "wheat_seeds", "stick", "feather", "string", "leather", "paper", "book",
                "flint_and_steel", "fishing_rod", "bow", "arrow", "shield", "bowl", "mushroom_stew",
                "black_dye", "music_disc_flurry", "frostbite_spawn_egg", "honeycomb", "shulker_shell"
        };
        int max = Math.max(blocks.length, nonBlocks.length);
        for (int index = 0; index < max; index++) {
            if (index < blocks.length) {
                addGalleryItem(items, ContentIds.locateItem(ctx.runtime.registries(), blocks[index]),
                        entries, added, strings);
            }
            if (index < nonBlocks.length) {
                addGalleryItem(items, ContentIds.locateItem(ctx.runtime.registries(), nonBlocks[index]),
                        entries, added, strings);
            }
        }
        List<ResourceLocation> rest = new ArrayList<>();
        for (dev.modvoxel.api.registry.RegistryKey<Item> key : items.keys()) {
            ResourceLocation id = key.location();
            if (!added.contains(id)) {
                rest.add(id);
            }
        }
        rest.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation id : rest) {
            addGalleryItem(items, id, entries, added, strings);
        }
        return entries;
    }

    private void addGalleryItem(Registry<Item> items, ResourceLocation id,
            List<IconGalleryScreen.Entry> entries, Set<ResourceLocation> added, UiStrings strings) {
        if (id == null || added.contains(id)) {
            return;
        }
        Item item = items.get(id).orElse(null);
        if (item == null) {
            return;
        }
        UiIcon icon = UiItemIcons.icon(ItemStack.of(item, 1), ctx.atlas, id);
        if (icon == null) {
            return;
        }
        added.add(id);
        String label = UiNames.display(id, strings.languageCode());
        String caption = strings.text(item.settings().placeableBlock().isPresent()
                ? "icon.gallery.block" : "icon.gallery.item");
        entries.add(new IconGalleryScreen.Entry(icon, label, caption));
    }

    void openSettingsTabOverTitle(int initialTab) {
        openTitleScreen();
        openSettingsScreen(initialTab);
    }

    void openSettingsScreen(int initialTab) {
        if (ctx.uiHost.isOpen("settings")) {
            return;
        }
        if (ctx.uiHost.size() == 0) {
            ctx.ui.beginOverlayCursor();
        } else {
            ctx.window.captureCursor(false);
        }
        ctx.uiHost.push(ctx.ui.createSettingsScreen(initialTab));
    }

    void openTitleScreen() {
        if (ctx.uiHost.isOpen("title")) {
            return;
        }
        ctx.returnCapture = false;
        ctx.window.captureCursor(false);
        ctx.player.resetTargeting();
        ctx.uiHost.push(new TitleScreen(
                ctx.world.worldName(),
                ctx.runtime.world().seed(),
                ctx.runtime.modDescriptors().size(),
                SessionContext.CLIENT_VERSION,
                ctx.ui::enterGameplayFromMenu,
                this::openWorldSelectScreen,
                () -> openSettingsScreen(SettingsScreen.TAB_VIDEO),
                () -> ctx.window.requestClose(),
                () -> {
                    String next = UiStrings.ENGLISH.equals(ctx.uiSettings.languageCode())
                            ? UiStrings.SIMPLIFIED_CHINESE : UiStrings.ENGLISH;
                    ctx.uiSettings.setLanguageCode(next);
                },
                () -> {
                    String current = ctx.uiSettings.themeId();
                    String next = UiTheme.DARK.id().equals(current) ? UiTheme.LIGHT.id()
                            : (UiTheme.LIGHT.id().equals(current) ? UiTheme.HIGH_CONTRAST.id() : UiTheme.DARK.id());
                    ctx.uiSettings.setThemeId(next);
                }));
    }

    void openWorldSelectScreen() {
        if (ctx.uiHost.isOpen("worlds")) {
            return;
        }
        ctx.returnCapture = false;
        ctx.window.captureCursor(false);
        ctx.player.resetTargeting();
        ctx.uiHost.push(new WorldSelectScreen(ctx.world.worldAccess(), null, ctx.ui::enterGameplayFromMenu));
    }

    void openPauseScreen() {
        if (ctx.uiHost.isOpen("pause")) {
            return;
        }
        ctx.ui.beginOverlayCursor();
        ctx.uiHost.push(new PauseScreen(
                this::pauseInfo,
                null,
                () -> ctx.ui.createSettingsScreen(SettingsScreen.TAB_VIDEO),
                () -> {
                    ctx.ui.manualScreenshotPending = true;
                    ctx.ui.manualScreenshotPath = ctx.options.screenshot() != null
                            ? ctx.options.screenshot()
                            : java.nio.file.Path.of("screenshots", "modvoxel-pause.png");
                },
                () -> {
                    ctx.world.saveCurrentWorld();
                    ctx.window.requestClose();
                },
                () -> ctx.window.requestClose(),
                () -> ctx.player.setFlying(!ctx.player.isFlying())));
    }

    private PauseScreen.PauseInfo pauseInfo() {
        Vec3 position = ctx.player.feetPosition();
        return new PauseScreen.PauseInfo(
                ctx.world.worldName(),
                ctx.runtime.world().seed(),
                position.x(), position.y(), position.z(),
                ctx.ui.playtimeSeconds(),
                ctx.runtime.world().settings().dimensionId().toString(),
                ctx.chunks.chunkCount(),
                ctx.player.isFlying());
    }

    void openInventoryScreen() {
        openInventoryScreen(InventoryScreenView.TAB_INVENTORY);
    }

    void openInventoryScreen(int initialTab) {
        if (ctx.uiHost.isOpen("inventory")) {
            return;
        }
        ctx.ui.beginOverlayCursor();
        InventoryScreenView view = new InventoryScreenView(ctx.inventoryScreen, ctx.atlas, null)
                .selectedHotbarSlot(ctx.player.selectedSlot());
        ctx.uiHost.push(view);
        if (initialTab > 0) {
            view.selectTab(initialTab);
        }
    }

    void openChatScreen(String initialText) {
        if (ctx.uiHost.isOpen("chat")) {
            return;
        }
        ctx.ui.beginOverlayCursor();
        ChatModel model = ctx.chatModel;
        ChatScreen screen = new ChatScreen(model, null);
        if (initialText != null && !initialText.isEmpty()) {
            screen.inputField().editor().setText(initialText);
            screen.inputField().editor().moveToEnd(false);
        }
        ctx.uiHost.push(screen);
    }

    void openDeathScreen() {
        ctx.ui.beginOverlayCursor();
        ctx.uiHost.push(new DeathScreen(UiSession.formatPlaytime(ctx.ui.playtimeSeconds()),
                () -> ctx.uiHost.pop(),
                () -> {
                    ctx.uiHost.clearScreens();
                    openTitleScreen();
                }));
    }

    LoadingScreen.Progress loadingProgress() {
        int tracked = ctx.chunks.chunkCount();
        int queued = ctx.chunks.pendingBuildCount() + ctx.chunks.readyBuildCount();
        int ready = Math.max(0, tracked - queued);
        int total = tracked + ctx.chunks.readyBuildCount();
        float fraction = total <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, ready / (float) total));
        String stageKey = total <= 0 ? "loading.stage.preparing"
                : (ready >= total ? "loading.stage.finalizing" : "loading.stage.generating");
        String stage = ctx.uiHost == null ? "" : ctx.uiHost.strings().text(stageKey);
        return new LoadingScreen.Progress(fraction, ready, total, stage);
    }

    void openContainerScreen(BlockPos position, BlockEntity entity) {
        Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
        ContainerModel.Kind kind;
        String titleKey;
        Supplier<ContainerModel.FurnaceProgress> progress = null;
        if (entity instanceof ChestBlockEntity) {
            kind = ContainerModel.Kind.CHEST;
            titleKey = "container.chest";
        } else if (entity instanceof FurnaceBlockEntity furnace) {
            kind = ContainerModel.Kind.FURNACE;
            titleKey = "container.furnace";
            progress = () -> {
                int cookTotal = 0;
                ItemStack input = furnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_INPUT);
                if (!input.isEmpty()) {
                    CookingResult recipe = ctx.runtime.world().recipes()
                            .findCooking(input, CookingMethod.SMELTING).orElse(null);
                    if (recipe != null) {
                        cookTotal = recipe.cookTicks();
                    }
                }
                return new ContainerModel.FurnaceProgress(
                        furnace.burnTimeRemaining(), furnace.burnTimeTotal(),
                        furnace.cookProgress(), cookTotal);
            };
        } else if (entity.hasInventory()) {
            kind = ContainerModel.Kind.GENERIC;
            titleKey = "container.title";
        } else {
            ctx.ui.beginOverlayCursor();
            String subtitle = ctx.uiHost.strings().format("container.position",
                    position.x(), position.y(), position.z());
            ctx.uiHost.push(new ContainerScreen("container.title", subtitle, null));
            return;
        }
        ContainerModel model = new ContainerModel(kind, entity.inventoryOrThrow(),
                ctx.player.inventory(), items, progress);
        String subtitle = ctx.uiHost.strings().format("container.position",
                position.x(), position.y(), position.z());
        ctx.ui.beginOverlayCursor();
        ctx.uiHost.push(new ContainerScreen(titleKey, subtitle, model, ctx.atlas, null));
    }

    private void openContainerDemo(boolean furnace) {
        int wantedSlots = furnace ? 3 : 27;
        Registry<Block> blocks = ctx.runtime.registries().registry(Registries.BLOCK);
        Registry<BlockEntityType> types = ctx.runtime.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        Block chosen = null;
        ResourceLocation chosenTypeId = null;
        for (Block block : blocks.values()) {
            ResourceLocation typeId = block.settings().blockEntityType().orElse(null);
            if (typeId == null) {
                continue;
            }
            BlockEntityType type = types.get(typeId).orElse(null);
            if (type == null || type.settings().inventorySlots() != wantedSlots) {
                continue;
            }
            String path = blocks.keyOf(block).map(key -> key.location().path()).orElse("");
            if (path.endsWith("_sign")) {
                continue;
            }
            chosen = block;
            chosenTypeId = typeId;
            if (path.contains(furnace ? "furnace" : "chest")) {
                break;
            }
        }
        if (chosen == null || chosenTypeId == null) {
            ctx.ui.beginOverlayCursor();
            ctx.uiHost.push(new ContainerScreen("container.title", "", null));
            return;
        }
        Vec3 feet = ctx.player.body().feetPosition();
        int blockX = (int) Math.floor(feet.x());
        int blockY = (int) Math.floor(feet.y());
        int blockZ = (int) Math.floor(feet.z()) - 2;
        BlockPos position = new BlockPos(blockX, blockY, blockZ);
        World world = ctx.runtime.world();
        Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
        synchronized (world) {
            world.setBlockState(position, chosen.defaultState());
            ctx.chunks.markDirty(blockX, blockZ);
            if (world.getBlockEntity(position).isEmpty()) {
                world.createBlockEntity(chosenTypeId, position);
            }
            world.getBlockEntity(position).ifPresent(entity -> {
                if (!entity.hasInventory()) {
                    return;
                }
                ItemStack first = ItemStack.EMPTY;
                ItemStack fuel = ItemStack.EMPTY;
                for (Item item : items.values()) {
                    if (first.isEmpty()) {
                        first = ItemStack.of(item, Math.min(16, item.settings().maxStackSize()));
                    }
                    if (item.settings().fuelTicks() > 0) {
                        fuel = ItemStack.of(item, Math.min(8, item.settings().maxStackSize()));
                        break;
                    }
                }
                if (!first.isEmpty()) {
                    entity.inventoryOrThrow().setStack(0, first);
                }
                if (entity instanceof FurnaceBlockEntity) {
                    if (!fuel.isEmpty()) {
                        entity.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_FUEL, fuel);
                    }
                } else if (!fuel.isEmpty()) {
                    entity.inventoryOrThrow().setStack(1, fuel);
                }
            });
        }
        ctx.runtime.world().getBlockEntity(position).ifPresentOrElse(
                entity -> openContainerScreen(position, entity),
                () -> {
                    ctx.ui.beginOverlayCursor();
                    ctx.uiHost.push(new ContainerScreen("container.title", "", null));
                });
    }

}
