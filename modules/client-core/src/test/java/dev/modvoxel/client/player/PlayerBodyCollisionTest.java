package dev.modvoxel.client.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBodyCollisionTest {

    private static final ResourceLocation DIMENSION_ID = ResourceLocation.of("test", "player_collision");
    private static final float DT = 1.0f / 60.0f;

    private GameRegistry registry;
    private SimpleEventBus events;
    private Block stone;
    private Block slab;
    private Block ice;
    private Block ladder;
    private Block slime;
    private Block sticky;
    private Block sinking;
    private Block scaffold;
    private EntityType walker;
    private World world;

    @BeforeEach
    void setUp() {
        registry = new GameRegistry();
        events = new SimpleEventBus();
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        stone = new Block(BlockSettings.builder().build());
        slab = new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .collisionShape(VoxelShape.box(0, 0, 0, 1, 0.5, 1))
                .outlineShape(VoxelShape.box(0, 0, 0, 1, 0.5, 1)).build());
        ice = new Block(BlockSettings.builder().slipperiness(0.98).build());
        ladder = new Block(BlockSettings.builder().fullCube(false).opaque(false).climbable(true)
                .collisionShape(VoxelShape.EMPTY).outlineShape(VoxelShape.box(0, 0, 0, 1, 1, 0.0625)).build());
        slime = new Block(BlockSettings.builder().slipperiness(0.8).bounce(0.6).build());
        sticky = new Block(BlockSettings.builder().slipperiness(0.8).speedFactor(0.4).sticky(true).build());
        sinking = new Block(BlockSettings.builder().solid(false).fullCube(false).opaque(false)
                .sinking(true).speedFactor(0.4).build());
        scaffold = new Block(BlockSettings.builder().fullCube(false).opaque(false).scaffolding(true)
                .collisionShape(VoxelShape.box(0, 0.875, 0, 1, 1, 1)).build());
        register("air", air);
        register("stone", stone);
        register("slab", slab);
        register("ice", ice);
        register("ladder", ladder);
        register("slime", slime);
        register("sticky", sticky);
        register("sinking", sinking);
        register("scaffold", scaffold);
        registry.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "walker"),
                new EntityType(new EntitySettings(20.0, 0.8, 1.8, 0.1, EntityCategory.MISC)));
        registry.register(Registries.BIOME, ResourceLocation.of("test", "biome"),
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(ResourceLocation.of("test", "stone"))
                        .subsurfaceBlock(ResourceLocation.of("test", "stone")).build()));
        registry.register(Registries.DIMENSION, DIMENSION_ID,
                new Dimension(DimensionSettings.builder()
                        .emptyBlock(ResourceLocation.of("test", "air"))
                        .baseBlock(ResourceLocation.of("test", "stone"))
                        .fluidBlock(ResourceLocation.of("test", "air"))
                        .defaultBiome(ResourceLocation.of("test", "biome"))
                        .minY(0).height(64).seaLevel(0).build()));
        registry.freeze();
        walker = registry.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of("test", "walker"));
        world = new World(new WorldSettings(DIMENSION_ID, 3L), registry, events,
                (generatedWorld, chunk) -> { });
    }

    private void register(String path, Block block) {
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    private void floor(Block block, int maxX, int maxZ) {
        for (int x = 0; x <= maxX; x++) {
            for (int z = 0; z <= maxZ; z++) {
                world.setBlockState(x, 0, z, block.defaultState());
            }
        }
    }

    private static void simulate(PlayerBody body, int frames, PlayerBody.MoveInput input) {
        for (int index = 0; index < frames; index++) {
            body.update(DT, input);
        }
    }

    @Test
    void blockInteractionsDriveSteppingInertiaClimbingBouncingAndSinking() {
        walksUpSlabButNotFullBlock();
        icePreservesMomentumMoreThanStone();
        ladderClimbsWithJumpAndDescendsWithSneak();
        slimeBouncesAndHoneySlowsHorizontalMovement();
        powderSnowSinksSlowlyAndScaffoldingMovesVertically();
    }

    @Test
    void overlappingEntitiesArePushedApart() {
        playerIsPushedApartFromOverlappingEntity();
    }

    private void walksUpSlabButNotFullBlock() {
        floor(stone, 20, 10);
        for (int x = 3; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                world.setBlockState(x, 1, z, slab.defaultState());
            }
        }
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        body.setYawDegrees(-90.0f);
        simulate(body, 75, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertEquals(1.5, body.feetPosition().y(), 1.0e-3);
        assertTrue(body.feetPosition().x() > 3.0);
        assertTrue(body.isOnGround());

        for (int x = 3; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                world.setBlockState(x, 1, z, stone.defaultState());
            }
        }
        PlayerBody blocked = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        blocked.setYawDegrees(-90.0f);
        simulate(blocked, 75, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertEquals(1.0, blocked.feetPosition().y(), 1.0e-3);
        assertTrue(blocked.feetPosition().x() <= 3.0 - PlayerBody.DEFAULT_WIDTH * 0.5 + 1.0e-3);
    }

    private void icePreservesMomentumMoreThanStone() {
        World stoneWorld = newWorld();
        fillFloor(stoneWorld, stone);
        World iceWorld = newWorld();
        fillFloor(iceWorld, ice);
        PlayerBody onStone = new PlayerBody(stoneWorld, new Vec3(2.5, 1.0, 2.5));
        PlayerBody onIce = new PlayerBody(iceWorld, new Vec3(2.5, 1.0, 2.5));
        onStone.setYawDegrees(-90.0f);
        onIce.setYawDegrees(-90.0f);
        simulate(onStone, 90, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        simulate(onIce, 90, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        double stoneReleaseX = onStone.feetPosition().x();
        double iceReleaseX = onIce.feetPosition().x();
        simulate(onStone, 30, PlayerBody.MoveInput.NONE);
        simulate(onIce, 30, PlayerBody.MoveInput.NONE);
        double stoneSlide = onStone.feetPosition().x() - stoneReleaseX;
        double iceSlide = onIce.feetPosition().x() - iceReleaseX;
        assertTrue(iceSlide > stoneSlide + 0.2, "ice slide=" + iceSlide + " stone=" + stoneSlide);
        assertEquals(1.0, onIce.feetPosition().y(), 1.0e-6);
    }

    private void ladderClimbsWithJumpAndDescendsWithSneak() {
        floor(stone, 10, 10);
        for (int y = 1; y <= 6; y++) {
            world.setBlockState(3, y, 2, ladder.defaultState());
        }
        PlayerBody body = new PlayerBody(world, new Vec3(3.5, 1.0, 2.5));
        double startY = body.feetPosition().y();
        simulate(body, 45, new PlayerBody.MoveInput(0.0f, 0.0f, true, false, false, false));
        assertTrue(body.feetPosition().y() > startY + 1.0,
                "ladder climb should ascend: " + body.feetPosition().y());
        double climbed = body.feetPosition().y();
        simulate(body, 30, new PlayerBody.MoveInput(0.0f, 0.0f, false, false, false, true));
        assertTrue(body.feetPosition().y() < climbed - 0.2, "sneak should descend a ladder");
    }

    private void slimeBouncesAndHoneySlowsHorizontalMovement() {
        floor(stone, 10, 10);
        world.setBlockState(2, 1, 2, slime.defaultState());
        PlayerBody bouncer = new PlayerBody(world, new Vec3(2.5, 4.0, 2.5));
        double peak = 0.0;
        boolean sawBounce = false;
        double previousY = bouncer.feetPosition().y();
        for (int frame = 0; frame < 120; frame++) {
            bouncer.update(DT, PlayerBody.MoveInput.NONE);
            double y = bouncer.feetPosition().y();
            if (y > previousY && previousY <= 2.0) {
                sawBounce = true;
            }
            peak = Math.max(peak, y);
            previousY = y;
        }
        assertTrue(sawBounce || peak > 2.3, "slime must bounce the player; peak=" + peak);

        World stickyWorld = newWorld();
        fillFloor(stickyWorld, sticky);
        World stoneWorld = newWorld();
        fillFloor(stoneWorld, stone);
        PlayerBody onSticky = new PlayerBody(stickyWorld, new Vec3(2.5, 1.0, 2.5));
        PlayerBody onStone = new PlayerBody(stoneWorld, new Vec3(2.5, 1.0, 2.5));
        onSticky.setYawDegrees(-90.0f);
        onStone.setYawDegrees(-90.0f);
        simulate(onSticky, 40, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        simulate(onStone, 40, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        double stickyDistance = onSticky.feetPosition().x() - 2.5;
        double stoneDistance = onStone.feetPosition().x() - 2.5;
        assertTrue(stickyDistance < stoneDistance * 0.6,
                "sticky=" + stickyDistance + " stone=" + stoneDistance);
    }

    private void powderSnowSinksSlowlyAndScaffoldingMovesVertically() {
        floor(stone, 10, 10);
        for (int y = 1; y <= 6; y++) {
            for (int x = 1; x <= 3; x++) {
                for (int z = 1; z <= 3; z++) {
                    world.setBlockState(x, y, z, sinking.defaultState());
                }
            }
        }
        PlayerBody sinker = new PlayerBody(world, new Vec3(2.5, 7.0, 2.5));
        simulate(sinker, 60, PlayerBody.MoveInput.NONE);
        double fallen = 7.0 - sinker.feetPosition().y();
        assertTrue(fallen > 0.2 && fallen < 4.0, "powder snow should slow the fall, fallen=" + fallen);

        floor(stone, 10, 10);
        world.setBlockState(6, 1, 6, scaffold.defaultState());
        world.setBlockState(6, 2, 6, scaffold.defaultState());
        PlayerBody climber = new PlayerBody(world, new Vec3(6.5, 1.0, 6.5));
        simulate(climber, 30, new PlayerBody.MoveInput(0.0f, 0.0f, true, false, false, false));
        assertTrue(climber.feetPosition().y() > 1.5, "scaffolding jump ascends: " + climber.feetPosition());
        double high = climber.feetPosition().y();
        simulate(climber, 20, new PlayerBody.MoveInput(0.0f, 0.0f, false, false, false, true));
        assertTrue(climber.feetPosition().y() < high, "scaffolding sneak descends");
    }

    private void playerIsPushedApartFromOverlappingEntity() {
        floor(stone, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        Entity other = new Entity(7, walker, new Vec3(2.7, 1.0, 2.5));
        world.addEntity(other);
        body.update(DT, PlayerBody.MoveInput.NONE);
        assertFalse(body.entity().boundingBox().intersects(other.boundingBox()),
                "overlapping entities must be pushed apart");
    }

    private World newWorld() {
        return new World(new WorldSettings(DIMENSION_ID, 3L), registry, events,
                (generatedWorld, chunk) -> { });
    }

    private void fillFloor(World target, Block block) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                target.setBlockState(x, 0, z, block.defaultState());
            }
        }
    }
}
