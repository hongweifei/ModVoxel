package dev.modvoxel.desktop.session;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.WorldAccess;
import dev.modvoxel.client.ui.WorldSave;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.desktop.client.ShaderResources;
import dev.modvoxel.desktop.demo.DemoShowcase;
import dev.modvoxel.desktop.player.PlayerController;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import dev.modvoxel.client.command.LocalCommandService;

/**
 * 拥有已加载的 {@link GameRuntime} 以及从中派生的所有内容（图集、视觉效果、区块、玩家、粒子、库存界面）、世界保存/加载操作和演示布局。在重建派生的状态之前，替换运行时会关闭之前的区块/scene/运行时。
 */
final class WorldManager {

    private final SessionContext ctx;
    private String worldName = "New World";
    private DemoShowcase.DemoLayout demoLayout;
    private boolean demoDebrisBroken;

    WorldManager(SessionContext ctx) {
        this.ctx = ctx;
    }

    String worldName() {
        return worldName;
    }

    DemoShowcase.DemoLayout demoLayout() {
        return demoLayout;
    }

    void demoLayout(DemoShowcase.DemoLayout layout) {
        this.demoLayout = layout;
    }

    WorldAccess worldAccess() {
        return new SessionWorldAccess();
    }

    void initializeDerivedState() {
        ctx.particles = new ParticleSystem(ctx.options.seed());
        ctx.player = new PlayerController(ctx.runtime.world(), ctx.runtime.events(),
                PlayerController.HOTBAR_SIZE, ctx.particles);
        if (ctx.options.fly()) {
            ctx.player.setFlying(true);
        }
        ctx.inventoryScreen = new InventoryScreen(
                ctx.player.inventory(), ctx.runtime.recipes(), itemRegistry(), ctx.player.body(),
                ctx.runtime.registries());
        initializeLocalCommands();
        ctx.ui.syncSelectedSlot();
    }

    private void initializeLocalCommands() {
        ctx.commands = new LocalCommandService(
                ctx.runtime.world(), ctx.player.inventory(), ctx.player.body(),
                ctx.runtime.advancements(), ctx.runtime.localProgress(),
                () -> {
                    saveCurrentWorld();
                    return true;
                },
                () -> {
                    if (ctx.window != null) {
                        ctx.window.requestClose();
                    }
                },
                null);
        ctx.commands.attach(ctx.chatModel);
        ctx.runtime.setAdvancementListener(advancement -> {
            ctx.chatModel.addSystem("Advancement unlocked: [" + advancement.title() + "]");
            for (dev.modvoxel.api.content.ItemStack reward
                    : ctx.runtime.advancements().rewardStacks(advancement, ctx.runtime.registries())) {
                ctx.player.inventory().insert(reward);
            }
            if (ctx.uiHost != null) {
                ctx.uiHost.toast("Advancement: " + advancement.title(),
                        dev.modvoxel.client.ui.UiTheme.Status.SUCCESS);
            }
        });
    }

    private Registry<Item> itemRegistry() {
        return ctx.runtime.registries().registry(Registries.ITEM);
    }

    boolean demoDebrisBroken() {
        return demoDebrisBroken;
    }

    void performDemoDebrisBreak() {
        demoDebrisBroken = true;
        if (demoLayout == null || demoLayout.debrisTarget() == null) {
            return;
        }
        BreakResult result;
        synchronized (ctx.runtime.world()) {
            result = BlockActions.breakBlock(
                    ctx.runtime.world(), ctx.runtime.events(), ctx.player.inventory(),
                    ctx.player.selectedSlot(), demoLayout.debrisTarget());
        }
        if (result.broken()) {
            BlockState broken = result.previousState();
            ResourceLocation id = ctx.runtime.registries().registry(Registries.BLOCK)
                    .keyOf(broken.block()).map(key -> key.location()).orElse(null);
            var sprite = id == null
                    ? null
                    : ctx.atlas.findSprite(ProceduralAtlas.spriteId(id)).orElse(null);
            ctx.particles.spawnBlockDebris(
                    demoLayout.debrisTarget().center(), sprite, broken.block().settings().hardness());
            ctx.chunks.markDirty(demoLayout.debrisTarget().x(), demoLayout.debrisTarget().z());
        }
    }

    // ------------------------------------------------------------------ 运行时交换

    void replaceRuntime(GameRuntime next) {
        ChunkRenderer oldChunks = ctx.chunks;
        dev.modvoxel.client.render.SceneRenderer oldScene = ctx.sceneRenderer;
        GameRuntime oldRuntime = ctx.runtime;
        if (oldChunks != null) {
            oldChunks.close();
        }
        if (oldScene != null) {
            oldScene.close();
        }
        if (oldRuntime != null) {
            oldRuntime.close();
        }
        ctx.chunks = null;
        ctx.sceneRenderer = null;
        ctx.runtime = next;
        rebuildRuntimeState();
    }

    private void rebuildRuntimeState() {
        Registry<Block> blocks = ctx.runtime.registries().registry(Registries.BLOCK);
        Registry<EntityType> entityTypes = ctx.runtime.registries().registry(Registries.ENTITY_TYPE);
        Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
        ResourceLocation emptyBlockId = ctx.runtime.world().dimension().settings().emptyBlock();
        ctx.atlas = ProceduralAtlas.generate(
                blocks, ctx.runtime.registries().registry(Registries.FLUID), entityTypes, items);
        ctx.visuals = new BlockVisuals(
                blocks, ctx.runtime.registries().registry(Registries.FLUID), ctx.atlas, emptyBlockId);
        ctx.particles = new ParticleSystem(ctx.runtime.world().seed());
        ctx.player = new PlayerController(ctx.runtime.world(), ctx.runtime.events(),
                PlayerController.HOTBAR_SIZE, ctx.particles);
        ctx.player.setKeybindings(ctx.uiKeybindings);
        ctx.player.setFovDegrees(ctx.uiSettings.fov());
        ctx.player.setLookOptions(ctx.uiSettings.mouseSensitivity(), ctx.uiSettings.invertY());
        ctx.inventoryScreen = new InventoryScreen(ctx.player.inventory(), ctx.runtime.recipes(), items,
                ctx.player.body(), ctx.runtime.registries());
        initializeLocalCommands();
        ctx.chunks = new ChunkRenderer(ctx.device, ctx.runtime.world(), ctx.visuals,
                ctx.uiSettings.renderDistance(), true);
        ctx.sceneRenderer = new dev.modvoxel.client.render.SceneRenderer(
                ctx.device, ctx.surface, ctx.atlas, ShaderResources.sceneShaders(ctx.options.backend()),
                ctx.textRenderer);
        ctx.tickAccumulator = 0.0;
        demoLayout = null;
        ctx.ui.syncSelectedSlot();
    }

    // ------------------------------------------------------------------ 保存/加载

    private Path savesDirectory() {
        return Path.of("saves");
    }

    private Path saveFileFor(String name) {
        String sanitized = name.trim().replaceAll("[^A-Za-z0-9 _.-]", "_");
        if (sanitized.isEmpty()) {
            sanitized = "world";
        }
        return savesDirectory().resolve(sanitized + ".mvw");
    }

    void saveCurrentWorld() {
        try {
            Files.createDirectories(savesDirectory());
            ctx.runtime.save(saveFileFor(worldName));
            if (ctx.uiHost != null) {
                ctx.uiHost.toast(ctx.uiHost.strings().text("toast.world_saved"), UiTheme.Status.SUCCESS);
            }
        } catch (IOException | RuntimeException failure) {
            if (ctx.uiHost != null) {
                ctx.uiHost.toast(ctx.uiHost.strings().text("worlds.error") + ": " + failure.getMessage(),
                        UiTheme.Status.DANGER);
            }
        }
    }

    private static Long readSaveSeed(Path file) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != 0x4D565857) {
                return null;
            }
            in.readInt();
            in.readUTF();
            return in.readLong();
        } catch (IOException invalid) {
            return null;
        }
    }

    private final class SessionWorldAccess implements WorldAccess {
        @Override
        public List<WorldSave> list() {
            List<WorldSave> saves = new ArrayList<>();
            boolean sawCurrent = false;
            Path directory = savesDirectory();
            if (Files.isDirectory(directory)) {
                try (Stream<Path> stream = Files.list(directory)) {
                    for (Path file : stream.sorted().toList()) {
                        String fileName = file.getFileName().toString();
                        if (!fileName.endsWith(".mvw")) {
                            continue;
                        }
                        Long seed = readSaveSeed(file);
                        if (seed == null) {
                            continue;
                        }
                        String name = fileName.substring(0, fileName.length() - 4);
                        boolean current = name.equalsIgnoreCase(worldName);
                        sawCurrent |= current;
                        long size;
                        long modified;
                        try {
                            size = Files.size(file);
                            modified = Files.getLastModifiedTime(file).toMillis();
                        } catch (IOException ignored) {
                            size = 0L;
                            modified = 0L;
                        }
                        saves.add(new WorldSave(name, seed, size, current, modified, ""));
                    }
                } catch (IOException ignored) {
                    // 当无法读取保存目录时，列表为空。
                }
            }
            if (!sawCurrent) {
                saves.add(new WorldSave(worldName, ctx.runtime.world().seed(), 0L, true));
            }
            saves.sort((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(left.name(), right.name()));
            return saves;
        }

        @Override
        public WorldSave current() {
            return new WorldSave(worldName, ctx.runtime.world().seed(), 0L, true);
        }

        @Override
        public Result create(String name, long seed) {
            String trimmed = name == null ? "" : name.trim();
            if (trimmed.isEmpty()) {
                return Result.error("World name must not be empty");
            }
            Path target = saveFileFor(trimmed);
            if (Files.exists(target)) {
                return Result.error("A saved world already uses that name");
            }
            GameRuntime next = null;
            try {
                Files.createDirectories(savesDirectory());
                next = GameRuntime.open(
                        RuntimeOptions.of(ctx.options.modsDirectory(), seed)
                                .withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                        List.of(), null);
                next.save(target);
                replaceRuntime(next);
                next = null;
                worldName = trimmed;
                return Result.ok();
            } catch (IOException | RuntimeException failure) {
                if (next != null) {
                    next.close();
                }
                try {
                    Files.deleteIfExists(target);
                } catch (IOException ignored) {
                    // 保留原来的失败。
                }
                return Result.error(failure.getMessage() == null ? "Could not create world" : failure.getMessage());
            }
        }

        @Override
        public Result load(WorldSave save) {
            Path file = saveFileFor(save.name());
            if (!Files.isRegularFile(file)) {
                return Result.error("Save file not found: " + file.getFileName());
            }
            try {
                GameRuntime next = GameRuntime.load(
                        RuntimeOptions.of(ctx.options.modsDirectory(), ctx.runtime.world().seed())
                                .withDimension(ctx.runtime.world().settings().dimensionId()),
                        file, List.of(), null);
                replaceRuntime(next);
                worldName = save.name();
                return Result.ok();
            } catch (RuntimeException failure) {
                return Result.error(failure.getMessage() == null ? "Could not load world" : failure.getMessage());
            }
        }

        @Override
        public Result delete(WorldSave save) {
            if (save.name().equalsIgnoreCase(worldName) || save.current()) {
                return Result.error("The active world cannot be deleted");
            }
            try {
                Files.deleteIfExists(saveFileFor(save.name()));
                return Result.ok();
            } catch (IOException failure) {
                return Result.error(failure.getMessage() == null ? "Could not delete world" : failure.getMessage());
            }
        }

        @Override
        public Result rename(WorldSave save, String newName) {
            String trimmed = newName == null ? "" : newName.trim();
            if (trimmed.isEmpty()) {
                return Result.error("World name must not be empty");
            }
            if (save.name().equalsIgnoreCase(worldName) || save.current()) {
                return Result.error("The active world cannot be renamed while loaded");
            }
            Path source = saveFileFor(save.name());
            if (!Files.isRegularFile(source)) {
                return Result.error("Save file not found: " + source.getFileName());
            }
            Path target = saveFileFor(trimmed);
            if (Files.exists(target)) {
                return Result.error("A saved world already uses that name");
            }
            try {
                Files.move(source, target);
                return Result.ok();
            } catch (IOException failure) {
                return Result.error(failure.getMessage() == null ? "Could not rename world" : failure.getMessage());
            }
        }

        @Override
        public Result duplicate(WorldSave save, String newName) {
            String trimmed = newName == null ? "" : newName.trim();
            if (trimmed.isEmpty()) {
                return Result.error("World name must not be empty");
            }
            Path target = saveFileFor(trimmed);
            if (Files.exists(target)) {
                return Result.error("A saved world already uses that name");
            }
            boolean active = save.name().equalsIgnoreCase(worldName) || save.current();
            try {
                Files.createDirectories(savesDirectory());
                if (active) {
                    ctx.runtime.save(target);
                } else {
                    Path source = saveFileFor(save.name());
                    if (!Files.isRegularFile(source)) {
                        return Result.error("Save file not found: " + source.getFileName());
                    }
                    Files.copy(source, target);
                }
                return Result.ok();
            } catch (IOException failure) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException ignored) {
                    // 保留原来的失败。
                }
                return Result.error(failure.getMessage() == null ? "Could not duplicate world" : failure.getMessage());
            }
        }
    }
}
