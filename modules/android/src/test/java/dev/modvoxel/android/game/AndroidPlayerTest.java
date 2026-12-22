package dev.modvoxel.android.game;

import dev.modvoxel.android.mods.BundledMods;
import dev.modvoxel.api.content.ContentProfile;
import dev.modvoxel.android.input.TouchSnapshot;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.ui.HudState;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.LiquidAppearance;
import dev.modvoxel.client.world.LiquidState;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidPlayerTest {

    private static final class Workspace implements AutoCloseable {
        private final Path root;

        private Workspace(Path root) {
            this.root = root;
        }

        static Workspace create() {
            Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                    .toAbsolutePath().resolve("android-tests");
            try {
                Files.createDirectories(base);
                return new Workspace(Files.createTempDirectory(base, "case-"));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        @Override
        public void close() {
            try (var walk = Files.walk(root)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                });
            } catch (IOException failure) {
                throw new UncheckedIOException("Failed to clean test workspace " + root, failure);
            }
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameRuntime runtime;
        final AndroidPlayer player;
        final ProceduralAtlas atlas;
        final ChunkRenderer chunks;

        Fixture(Workspace workspace) {
            BundledMods bundledMods = BundledMods.read(
                    AndroidPlayerTest.class.getClassLoader()
                            .getResourceAsStream(BundledMods.RESOURCE_PATH),
                    "test resource " + BundledMods.RESOURCE_PATH,
                    ContentProfile.load());
            this.runtime = GameRuntime.open(
                    RuntimeOptions.of(workspace.root.resolve("mods"), 0L)
                            .withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                    bundledMods.sources(AndroidPlayerTest.class.getClassLoader()),
                    null);
            var blocks = runtime.registries().registry(Registries.BLOCK);
            var fluids = runtime.registries().registry(Registries.FLUID);
            var entityTypes = runtime.registries().registry(Registries.ENTITY_TYPE);
            var items = runtime.registries().registry(Registries.ITEM);
            this.atlas = ProceduralAtlas.generate(blocks, fluids, entityTypes, items);
            BlockVisuals visuals = new BlockVisuals(
                    blocks, atlas, runtime.world().dimension().settings().emptyBlock());
            this.player = new AndroidPlayer(runtime.world(), runtime.events(), AndroidPlayer.HOTBAR_SIZE);
            this.chunks = new ChunkRenderer(new NoopRenderDevice(), runtime.world(), visuals, 1, false);
        }

        @Override
        public void close() {
            chunks.close();
            runtime.close();
        }
    }

    @Test
    void movementFlightAndHotbarSelectionUseSharedBodyAndInput() {
        spawnsGroundedAndHotbarSelectionWorks();
        physicalWalkingJumpSneakAndFlightUsePlayerBody();
    }

    void spawnsGroundedAndHotbarSelectionWorks() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            ChunkRenderer chunks = fixture.chunks;

            assertTrue(player.isOnGround());
            assertFalse(player.isFlying());
            Vec3 feet = player.feetPosition();
            BlockState support = fixture.runtime.world().getBlockState(
                    (int) Math.floor(feet.x()), (int) Math.floor(feet.y() - 0.02), (int) Math.floor(feet.z()));
            assertTrue(support.block().settings().solid(), "spawn feet must rest on a solid block");

            for (int i = 0; i < 60; i++) {
                player.update(TouchSnapshot.EMPTY, 1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertEquals(feet.y(), player.feetPosition().y(), 1.0e-6);
            assertTrue(player.isOnGround());

            assertEquals(0, player.selectedSlot());
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, 4, false, false),
                    0.016f, chunks, fixture.atlas);
            assertEquals(4, player.selectedSlot());
            SceneState scene = player.sceneState(fixture.atlas);
            assertEquals(4, scene.selectedHotbarSlot());
            assertEquals(SceneState.HOTBAR_SLOTS, scene.hotbarSlots().size());
            assertTrue(scene.hotbarSlot(0).occupied());

            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, -1, true, false),
                    0.016f, chunks, fixture.atlas);
            assertEquals(5, player.selectedSlot());

            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, 8, false, false),
                    0.016f, chunks, fixture.atlas);
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, -1, true, false),
                    0.016f, chunks, fixture.atlas);
            assertEquals(0, player.selectedSlot());
        }
    }

    void physicalWalkingJumpSneakAndFlightUsePlayerBody() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            ChunkRenderer chunks = fixture.chunks;
            prepareFlatWalkLane(fixture.runtime.world(), player.feetPosition());
            player.body().setYawDegrees(-90.0f);

            player.applyLook(0.0f, 500.0f);
            assertEquals(PlayerBody.MAX_PITCH_DEGREES, player.pitchDegrees(), 1.0e-4f);
            player.applyLook(-10.0f, 0.0f);
            assertEquals(-100.0f, player.yawDegrees(), 1.0e-4f);
            player.body().setYawDegrees(-90.0f);

            // 在出生点周围铺设受控的平坦通道，隔离世界生成地形起伏，
            // 验证沿 +X 行走保持贴地、位移、步高与速度边界。
            Vec3 beforeWalk = player.feetPosition();
            TouchSnapshot walk = new TouchSnapshot(
                    1.0f, 0.0f, 0.0f, 0.0f, false, false, false, false, -1, false, false);
            for (int i = 0; i < 60; i++) {
                player.update(walk, 1.0f / 60.0f, chunks, fixture.atlas);
            }
            Vec3 afterWalk = player.feetPosition();
            assertTrue(player.isOnGround(), "afterWalk=" + afterWalk + " velocity="
                    + player.velocity());
            assertTrue(afterWalk.x() > beforeWalk.x() + 2.0, "expected forward walking displacement");
            assertEquals(beforeWalk.z(), afterWalk.z(), 1.0e-4);
            // 行走时最多可腾出一步高度（0.6），并且绝不会跌倒在地形中。
            assertTrue(afterWalk.y() >= beforeWalk.y() - 1.0e-4);
            assertTrue(afterWalk.y() <= beforeWalk.y() + PlayerBody.STEP_HEIGHT + 1.0e-4);
            assertTrue(Math.hypot(afterWalk.x() - beforeWalk.x(), afterWalk.z() - beforeWalk.z())
                    <= PlayerBody.WALK_SPEED + 0.5);

            // 在测试纯粹的垂直跳跃之前，让水平动量稳定下来。
            for (int i = 0; i < 120; i++) {
                player.update(TouchSnapshot.EMPTY, 1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertTrue(player.isOnGround());

            // 跳跃离开地面并返回地面。
            double groundY = player.feetPosition().y();
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, true, false, false, false, -1, false, false),
                    1.0f / 60.0f, chunks, fixture.atlas);
            assertFalse(player.isOnGround());
            assertTrue(player.feetPosition().y() > groundY);
            TouchSnapshot idle = TouchSnapshot.EMPTY;
            for (int i = 0; i < 180 && !player.isOnGround(); i++) {
                player.update(idle, 1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertTrue(player.isOnGround());
            assertEquals(groundY, player.feetPosition().y(), 0.05);

            // 步行地图上的 DOWN 可以潜行并减慢移动速度。
            Vec3 beforeSneak = player.feetPosition();
            TouchSnapshot sneak = new TouchSnapshot(
                    1.0f, 0.0f, 0.0f, 0.0f, false, true, false, false, -1, false, false);
            for (int i = 0; i < 30; i++) {
                player.update(sneak, 1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertTrue(player.body().isSneaking());
            double sneakDistance = Math.abs(player.feetPosition().z() - beforeSneak.z());
            assertTrue(sneakDistance < PlayerBody.WALK_SPEED * 0.5, "sneaking must be slower than walking");

            // FLY 切换自由飞行；UP/DOWN 垂直上升/下降，无行走重力。
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, -1, false, true),
                    1.0f / 60.0f, chunks, fixture.atlas);
            assertTrue(player.isFlying());
            Vec3 flightStart = player.feetPosition();
            for (int i = 0; i < 30; i++) {
                player.update(new TouchSnapshot(
                        0, 0, 0, 0, true, false, false, false, -1, false, false),
                        1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertEquals(flightStart.x(), player.feetPosition().x(), 1.0e-6);
            assertEquals(flightStart.z(), player.feetPosition().z(), 1.0e-6);
            assertEquals(flightStart.y() + PlayerBody.FLY_SPEED * 0.5, player.feetPosition().y(), 1.0e-4);
            Vec3 high = player.feetPosition();
            for (int i = 0; i < 15; i++) {
                player.update(new TouchSnapshot(
                        0, 0, 0, 0, false, true, false, false, -1, false, false),
                        1.0f / 60.0f, chunks, fixture.atlas);
            }
            assertEquals(high.y() - PlayerBody.FLY_SPEED * 0.25, player.feetPosition().y(), 1.0e-4);
            assertFalse(player.body().isSneaking(), "DOWN is descend while flying");
        }
    }

    @Test
    void actionsFluidSurvivalAndHudUseSharedEngineState() {
        breakAndPlaceUseEngineActions();
        sharedFluidPhysicsSwimsDrownsAndUpdatesHud();
        hudStateUsesRealPlayerStatusAndInventory();
    }

    void breakAndPlaceUseEngineActions() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            ChunkRenderer chunks = fixture.chunks;

            // 几乎垂直向下看，因此生成地形就在触手可及的范围内。
            player.applyLook(0.0f, -200.0f);
            AndroidPlayer.RayHit hit = player.raycast();
            assertTrue(hit != null, "expected spawn terrain under the camera to be reachable");
            BlockState original = hit.state();

            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, true, false, -1, false, false),
                    0.016f, chunks, fixture.atlas);
            assertEquals(1, player.breakCount());
            assertEquals(fixture.runtime.world().emptyState(), fixture.runtime.world().getBlockState(hit.block()));
            assertNotEquals(original, fixture.runtime.world().getBlockState(hit.block()));

            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, true, 0, false, false),
                    0.016f, chunks, fixture.atlas);
            assertEquals(1, player.placeCount());
            assertNotEquals(
                    fixture.runtime.world().emptyState(),
                    fixture.runtime.world().getBlockState(hit.block()));
        }
    }

    @Test
    void consumablesAndSurvivalRespawnStateRestoreDeterministically() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            ChunkRenderer chunks = fixture.chunks;
            var items = fixture.runtime.registries().registry(Registries.ITEM);
            var apple = items.getOrThrow(ResourceLocation.parse("modvoxel.farming:apple"));
            player.inventory().setStack(0, ItemStack.of(apple, 2));
            player.body().entity().setFoodLevel(10);
            player.body().entity().setSaturation(0.0f);

            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, true, 0, false, false),
                    1.0f / 60.0f, chunks, fixture.atlas);
            assertTrue(player.body().isUsingItem());
            for (int index = 0; index < 40; index++) {
                player.update(TouchSnapshot.EMPTY, 0.05f, chunks, fixture.atlas);
            }
            assertFalse(player.body().isUsingItem());
            assertEquals(1, player.inventory().getStack(0).count());
            assertEquals(14, player.body().foodLevel());
            assertEquals(2.4f, player.body().saturation(), 1.0e-5f);

            player.body().entity().setHealth(12.5);
            player.body().entity().setFoodLevel(13);
            player.body().entity().setSaturation(7.5f);
            player.body().entity().setExhaustion(2.0f);
            player.body().entity().setAirSupply(240);
            Vec3 respawn = player.feetPosition();
            player.body().setRespawnPoint(respawn);
            PlayerState captured = player.captureState(0.4f);
            assertEquals(12.5, captured.health(), 0.0);
            assertEquals(13, captured.foodLevel());
            assertEquals(7.5f, captured.saturation(), 0.0f);
            assertEquals(2.0f, captured.exhaustion(), 0.0f);
            assertEquals(240, captured.airSupply());
            assertTrue(captured.hasRespawnPoint());

            AndroidPlayer restored = new AndroidPlayer(
                    fixture.runtime.world(), fixture.runtime.events(), AndroidPlayer.HOTBAR_SIZE);
            restored.restoreState(captured);
            assertEquals(12.5, restored.body().health(), 0.0);
            assertEquals(13, restored.body().foodLevel());
            assertEquals(7.5f, restored.body().saturation(), 0.0f);
            assertEquals(2.0f, restored.body().exhaustion(), 0.0f);
            assertEquals(240, restored.body().airSupply());
            assertEquals(respawn, restored.body().respawnPoint().orElseThrow());
        }
    }

    @Test
    void statePersistenceAndSceneHudCachesSurviveMutations() {
        captureAndRestoreStatePreservesPoseSlotModeAndTime();
        cachesSceneAndHudStatesUntilCameraOrInventoryChanges();
    }

    void captureAndRestoreStatePreservesPoseSlotModeAndTime() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            ChunkRenderer chunks = fixture.chunks;
            player.applyLook(-5.0f, 10.0f);
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, 6, false, false),
                    1.0f / 60.0f, chunks, fixture.atlas);
            player.update(new TouchSnapshot(
                    0, 0, 0, 0, false, false, false, false, -1, false, true),
                    1.0f / 60.0f, chunks, fixture.atlas);
            for (int i = 0; i < 10; i++) {
                player.update(new TouchSnapshot(
                        1.0f, 0.0f, 0.0f, 0.0f, false, false, false, false, -1, false, false),
                        1.0f / 20.0f, chunks, fixture.atlas);
            }
            PlayerState captured = player.captureState(0.75f);
            assertTrue(captured.flying());
            assertEquals(6, captured.selectedSlot());
            assertEquals(0.75f, captured.timeOfDay(), 0.0f);

            AndroidPlayer restored = new AndroidPlayer(
                    fixture.runtime.world(), fixture.runtime.events(), AndroidPlayer.HOTBAR_SIZE);
            restored.restoreState(captured);
            assertEquals(captured.x(), restored.feetPosition().x(), 1.0e-6);
            assertEquals(captured.y(), restored.feetPosition().y(), 1.0e-6);
            assertEquals(captured.z(), restored.feetPosition().z(), 1.0e-6);
            assertEquals(captured.yawDegrees(), restored.yawDegrees(), 0.0f);
            assertEquals(captured.pitchDegrees(), restored.pitchDegrees(), 0.0f);
            assertEquals(6, restored.selectedSlot());
            assertTrue(restored.isFlying());

            // 恢复时超出范围的高度被夹在世界封套中。
            PlayerState high = new PlayerState(8.5, 1_000_000.0, 8.5, 0.0f, 0.0f, 0, false, 0.25f,
                    20.0, 20, 5.0f, 0.0f, 300, false, false, 0.0, 0.0, 0.0);
            restored.restoreState(high);
            assertEquals(fixture.runtime.world().maxYExclusive() + 64.0, restored.feetPosition().y(), 1.0e-6);
        }
    }

    private record LiquidChoice(Block block, Fluid fluid, ResourceLocation id) {
    }

    private static LiquidChoice findLiquid(World world, Predicate<FluidSettings> predicate) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Registry<Fluid> fluids = world.registries().registry(Registries.FLUID);
        List<ResourceLocation> ids = new ArrayList<>(blocks.locations());
        ids.sort(Comparator.naturalOrder());
        for (ResourceLocation id : ids) {
            Block block = blocks.getOrThrow(id);
            if (!block.settings().liquid()) {
                continue;
            }
            Fluid fluid = LiquidAppearance.findFluid(fluids, id);
            if (fluid != null && predicate.test(fluid.settings())) {
                return new LiquidChoice(block, fluid, id);
            }
        }
        return null;
    }

    private static BlockState sourceState(LiquidChoice choice) {
        String levelProperty = choice.fluid().settings().levelPropertyName();
        String fallingProperty = choice.fluid().settings().fallingPropertyName();
        for (BlockState state : choice.block().states()) {
            if (LiquidState.level(state, levelProperty) == 8
                    && !LiquidState.falling(state, fallingProperty)) {
                return state;
            }
        }
        return choice.block().defaultState();
    }

    private static void prepareFlatWalkLane(World world, Vec3 feet) {
        int groundY = (int) Math.floor(feet.y() - 0.02);
        int centerX = (int) Math.floor(feet.x());
        int centerZ = (int) Math.floor(feet.z());
        BlockState support = world.getBlockState(centerX, groundY, centerZ);
        if (!support.block().settings().solid()) {
            throw new AssertionError("spawn support block must be solid at "
                    + centerX + "," + groundY + "," + centerZ);
        }
        BlockState empty = world.emptyState();
        for (int x = centerX - 2; x <= centerX + 12; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.setBlockState(x, groundY, z, support);
                for (int y = groundY + 1; y <= groundY + 6; y++) {
                    world.setBlockState(x, y, z, empty);
                }
            }
        }
    }

    private static void fillBasin(World world, Vec3 feet, BlockState liquid) {
        int centerX = (int) Math.floor(feet.x());
        int centerY = (int) Math.floor(feet.y());
        int centerZ = (int) Math.floor(feet.z());
        BlockState support = world.getBlockState(centerX, centerY - 1, centerZ);
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                world.setBlockState(x, centerY - 1, z, support);
                world.setBlockState(x, centerY, z, liquid);
                world.setBlockState(x, centerY + 1, z, liquid);
                world.setBlockState(x, centerY + 2, z, world.emptyState());
                world.setBlockState(x, centerY + 3, z, world.emptyState());
            }
        }
    }

    void hudStateUsesRealPlayerStatusAndInventory() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            HudState hud = fixture.player.hudState(fixture.atlas);
            assertNotNull(hud);
            assertEquals(fixture.player.selectedSlot(), hud.selectedSlot());
            assertEquals(SceneState.HOTBAR_SLOTS, hud.hotbar().size());
            assertEquals(SceneState.HOTBAR_SLOTS, hud.durability().size());
            assertNotNull(hud.bars().health());
            assertNotNull(hud.bars().air());
            assertEquals((float) fixture.player.body().foodLevel(), hud.bars().hunger(), 1.0e-3);
            assertNotNull(hud.bars().armor());
            float expectedHealth = (float) (fixture.player.body().health()
                    * HudState.HEALTH_MAX / fixture.player.body().maxHealth());
            assertEquals(expectedHealth, hud.bars().health(), 1.0e-3);
            assertEquals((float) fixture.player.body().airSupply(), hud.bars().air(), 1.0e-3);
        }
    }

    void sharedFluidPhysicsSwimsDrownsAndUpdatesHud() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            World world = fixture.runtime.world();
            LiquidChoice drowning = findLiquid(world, settings -> settings.drowns());
            assertNotNull(drowning, "base content must register a drowning fluid");
            Vec3 spawn = fixture.player.feetPosition();
            fillBasin(world, spawn, sourceState(drowning));
            Vec3 poolCenter = new Vec3(
                    Math.floor(spawn.x()) + 0.5,
                    Math.floor(spawn.y()),
                    Math.floor(spawn.z()) + 0.5);
            fixture.player.body().teleport(poolCenter);
            assertTrue(fixture.player.body().isInFluid());
            assertTrue(fixture.player.body().isEyeSubmerged());

            int airBefore = fixture.player.body().airSupply();
            for (int index = 0; index < 25; index++) {
                fixture.player.update(TouchSnapshot.EMPTY, 1.0f / 60.0f, fixture.chunks, fixture.atlas);
            }
            assertTrue(fixture.player.body().airSupply() < airBefore,
                    "submerged eye must drain air through the shared body");
            HudState drained = fixture.player.hudState(fixture.atlas);
            assertEquals((float) fixture.player.body().airSupply(), drained.bars().air(), 1.0e-3);

            double startY = fixture.player.feetPosition().y();
            TouchSnapshot swimUp = new TouchSnapshot(
                    0.0f, 0.0f, 0.0f, 0.0f, true, false, false, false, -1, false, false);
            for (int index = 0; index < 30; index++) {
                fixture.player.update(swimUp, 1.0f / 60.0f, fixture.chunks, fixture.atlas);
            }
            assertTrue(fixture.player.feetPosition().y() > startY + 0.05,
                    "UP must swim upward while submerged");

            fixture.player.body().teleport(poolCenter);
            fixture.player.body().setAirSupply(0);
            double healthBefore = fixture.player.body().health();
            for (int index = 0; index < 62; index++) {
                fixture.player.update(TouchSnapshot.EMPTY, 1.0f / 60.0f, fixture.chunks, fixture.atlas);
            }
            assertTrue(fixture.player.body().health() < healthBefore,
                    "drowning fluid must reduce health after air runs out");
            assertTrue(fixture.player.hudState(fixture.atlas).bars().health() < HudState.HEALTH_MAX);

            LiquidChoice damaging = findLiquid(world, settings -> settings.damagePerSecond() > 0.0);
            assertNotNull(damaging, "base content must register a damaging fluid");
            fillBasin(world, spawn, sourceState(damaging));
            fixture.player.body().teleport(poolCenter);
            double damagingHealthBefore = fixture.player.body().health();
            for (int index = 0; index < 62; index++) {
                fixture.player.update(TouchSnapshot.EMPTY, 1.0f / 60.0f, fixture.chunks, fixture.atlas);
            }
            assertTrue(fixture.player.body().health() < damagingHealthBefore,
                    "damaging fluid must reduce health through the shared body");
            assertTrue(fixture.player.hudState(fixture.atlas).bars().health() < HudState.HEALTH_MAX);
        }
    }

    @Test
    void demoShowcaseAndAtlasExposeAnimatedRegisteredLiquids() {
        demoShowcaseDiscoversRegisteredLiquidsAndViews();
        atlasProvidesAnimatedGenericLiquids();
    }

    void demoShowcaseDiscoversRegisteredLiquidsAndViews() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            var layout = AndroidDemoShowcase.populate(fixture.runtime.world(), fixture.player);
            assertTrue(layout.isPresent(), "registered liquid blocks should produce a demo layout");
            AndroidDemoShowcase.DemoLayout demo = layout.get();
            assertFalse(demo.liquidIds().isEmpty());
            Registry<Block> blocks = fixture.runtime.world().registries().registry(Registries.BLOCK);
            for (ResourceLocation id : demo.liquidIds()) {
                assertTrue(blocks.contains(id), "demo liquid id must come from the block registry: " + id);
            }
            assertEquals("water", AndroidDemoShowcase.applyView(fixture.player, demo, "water"));
            assertEquals("underwater", AndroidDemoShowcase.applyView(fixture.player, demo, "underwater"));
            assertTrue(fixture.player.body().isEyeSubmerged(),
                    "underwater demo view must place the eye inside the primary liquid basin");
            if (demo.lavaAbove() != null) {
                assertEquals("lava", AndroidDemoShowcase.applyView(fixture.player, demo, "lava"));
            }
            if (demo.lavaInside() != null) {
                assertEquals("lava-inside", AndroidDemoShowcase.applyView(fixture.player, demo, "lava-inside"));
                assertTrue(fixture.player.body().isEyeSubmerged(),
                        "lava-inside demo view must place the eye inside the lava-like basin");
            }
        }
    }

    void atlasProvidesAnimatedGenericLiquids() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            World world = fixture.runtime.world();
            Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
            Registry<Fluid> fluids = world.registries().registry(Registries.FLUID);
            List<ResourceLocation> ids = new ArrayList<>(blocks.locations());
            ids.sort(Comparator.naturalOrder());
            int liquidCount = 0;
            for (ResourceLocation id : ids) {
                Block block = blocks.getOrThrow(id);
                if (!block.settings().liquid()) {
                    continue;
                }
                liquidCount++;
                Fluid fluid = LiquidAppearance.findFluid(fluids, id);
                LiquidAppearance appearance = LiquidAppearance.forBlock(block, fluid, id);
                assertNotNull(appearance);
                assertTrue(fixture.atlas.hasAnimatedLiquid(id));
                var animation = fixture.atlas.liquidAnimation(id).orElseThrow();
                assertTrue(animation.frameCount() > 1);
                assertNotNull(fixture.atlas.liquidFrame(id, 0));
                assertNotNull(fixture.atlas.liquidFrame(id, animation.frameCount() - 1));
                assertNull(fixture.atlas.liquidFrame(id, animation.frameCount()));
                assertTrue(fixture.atlas.liquidMaterialTable().find(appearance.groupId()).isPresent(),
                        "every registered liquid appearance group needs a shader material entry");
            }
            assertTrue(liquidCount > 0, "registry must contain at least one liquid block");
            assertTrue(fixture.atlas.liquidAtlas().isPresent());
            assertFalse(fixture.atlas.liquidAnimations().isEmpty());
            assertTrue(fixture.atlas.liquidMaterialTable().size() > 0);
        }
    }

    void cachesSceneAndHudStatesUntilCameraOrInventoryChanges() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            SceneState first = player.sceneState(fixture.atlas);
            assertSame(first, player.sceneState(fixture.atlas));
            HudState hud = player.hudState(fixture.atlas);
            assertSame(hud, player.hudState(fixture.atlas));

            player.applyLook(15.0f, 0.0f);
            SceneState turned = player.sceneState(fixture.atlas);
            assertNotSame(first, turned);
            assertSame(turned, player.sceneState(fixture.atlas));
            assertSame(hud, player.hudState(fixture.atlas),
                    "camera rotation must not rebuild unrelated HUD content");

            ItemStack original = player.inventory().getStack(0);
            assertFalse(original.isEmpty());
            player.inventory().setStack(0, ItemStack.EMPTY);
            SceneState changed = player.sceneState(fixture.atlas);
            assertNotSame(turned, changed);
            assertNotSame(hud, player.hudState(fixture.atlas));
            player.inventory().setStack(0, original);
        }
    }

    @Test
    void playerCanAimAtVillagerAndQueueTradeOpenRequest() {
        try (Workspace workspace = Workspace.create(); Fixture fixture = new Fixture(workspace)) {
            AndroidPlayer player = fixture.player;
            World world = fixture.runtime.world();
            var types = fixture.runtime.registries().registry(Registries.ENTITY_TYPE);
            var villagerType = types.getOrThrow(ResourceLocation.parse("modvoxel.base:villager"));
            Vec3 feet = player.feetPosition();
            var villager = world.spawnEntity(villagerType,
                    new Vec3(feet.x(), feet.y(), feet.z() - 2.0)).orElseThrow();
            player.body().setYawDegrees(0.0f);
            player.body().setPitchDegrees(-25.0f);
            player.update(new TouchSnapshot(
                    0.0f, 0.0f, 0.0f, 0.0f, false, false, false, true, -1, false, false),
                    1.0f / 60.0f, fixture.chunks, fixture.atlas);
            assertEquals(villager.id(), player.pollTradeOpenRequest());
            assertEquals(0, player.pollTradeOpenRequest(), "trade request must be consumed once");
        }
    }

    /** ChunkRenderer 仅在网格上传时触摸设备；markDirty 记录条目。 */
    private static final class NoopRenderDevice implements RenderDevice {

        @Override
        public BackendKind backendKind() {
            return BackendKind.OPENGL_ES;
        }

        @Override
        public RenderCapabilities capabilities() {
            return new RenderCapabilities(BackendKind.OPENGL_ES, "test", 256, 1, false, false);
        }

        @Override
        public RenderSurface createSurface(dev.modvoxel.render.SurfaceDescriptor descriptor) {
            throw new UnsupportedOperationException("surface not needed for input tests");
        }

        @Override
        public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
            throw new UnsupportedOperationException("mesh upload not needed for input tests");
        }

        @Override
        public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
            throw new UnsupportedOperationException("texture not needed for input tests");
        }

        @Override
        public ShaderModule compileShader(ShaderSource source) {
            throw new UnsupportedOperationException("shader not needed for input tests");
        }

        @Override
        public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
            throw new UnsupportedOperationException("pipeline not needed for input tests");
        }

        @Override
        public void close() {
        }
    }
}
