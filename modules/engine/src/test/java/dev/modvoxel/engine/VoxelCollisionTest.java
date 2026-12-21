package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.BlockShapeProvider;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoxelCollisionTest {

    private static final ResourceLocation DIMENSION_ID = ResourceLocation.of("test", "collision_dim");

    private GameRegistry registry;
    private SimpleEventBus events;
    private Block air;
    private Block stone;
    private Block slab;
    private Block topSlab;
    private Block post;
    private Block customOutline;
    private Block stateful;
    private Block ladder;
    private Block scaffold;
    private Block sinking;
    private Block sticky;
    private Block bounce;
    private Block ice;
    private Block slow;
    private EntityType walker;
    private EntityType arrow;
    private World world;

    private static final BlockShapeProvider STATE_HALF = state ->
            Boolean.TRUE.equals(state.values().get("upper"))
                    ? VoxelShape.box(0, 0.5, 0, 1, 1, 1)
                    : VoxelShape.box(0, 0, 0, 1, 0.5, 1);

    @BeforeEach
    void setUp() {
        registry = new GameRegistry();
        events = new SimpleEventBus();
        air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        stone = new Block(BlockSettings.builder().hardness(1.5f).build());
        slab = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(1.0f)
                .collisionShape(VoxelShape.box(0, 0, 0, 1, 0.5, 1))
                .outlineShape(VoxelShape.box(0, 0, 0, 1, 0.5, 1)).build());
        topSlab = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(1.0f)
                .collisionShape(VoxelShape.box(0, 0.5, 0, 1, 1, 1)).build());
        post = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(1.0f)
                .collisionShape(VoxelShape.builder()
                        .box(0, 0, 0, 0.1, 1, 1)
                        .box(0.9, 0, 0, 1, 1, 1)
                        .build()).build());
        customOutline = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(1.0f)
                .collisionShape(VoxelShape.box(0, 0, 0, 1, 0.25, 1))
                .outlineShape(VoxelShape.box(0, 0, 0, 1, 0.5, 1)).build());
        stateful = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(1.0f)
                .property(BlockProperty.bool("upper", false))
                .collisionShape(STATE_HALF).build());
        ladder = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(0.4f)
                .climbable(true)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(VoxelShape.box(0.9, 0, 0, 1, 1, 1)).build());
        scaffold = new Block(BlockSettings.builder().fullCube(false).opaque(false).hardness(0.5f)
                .scaffolding(true)
                .collisionShape(VoxelShape.box(0, 0.875, 0, 1, 1, 1)).build());
        sinking = new Block(BlockSettings.builder().solid(false).fullCube(false).opaque(false)
                .sinking(true).speedFactor(0.4).build());
        sticky = new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .sticky(true).speedFactor(0.4).build());
        bounce = new Block(BlockSettings.builder().bounce(0.8).build());
        ice = new Block(BlockSettings.builder().slipperiness(0.98).build());
        slow = new Block(BlockSettings.builder().speedFactor(0.4).build());

        register("air", air);
        register("stone", stone);
        register("slab", slab);
        register("top_slab", topSlab);
        register("post", post);
        register("custom_outline", customOutline);
        register("stateful", stateful);
        register("ladder", ladder);
        register("scaffold", scaffold);
        register("sinking", sinking);
        register("sticky", sticky);
        register("bounce", bounce);
        register("ice", ice);
        register("slow", slow);
        registry.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "walker"),
                new EntityType(new EntitySettings(20.0, 0.8, 1.8, 0.1, EntityCategory.MISC)));
        registry.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "arrow"),
                new EntityType(new EntitySettings(1.0, 0.25, 0.25, 0.0, EntityCategory.MISC)));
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
        arrow = registry.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of("test", "arrow"));
        world = new World(new WorldSettings(DIMENSION_ID, 9L), registry, events,
                (generatedWorld, chunk) -> { });
    }

    private void register(String path, Block block) {
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    private Entity walker(double x, double y, double z) {
        return new Entity(1, walker, new Vec3(x, y, z));
    }

    private void floor(int y, Block block, int maxX, int maxZ) {
        for (int x = 0; x <= maxX; x++) {
            for (int z = 0; z <= maxZ; z++) {
                world.setBlockState(x, y, z, block.defaultState());
            }
        }
    }

    @Test
    void shapeGeometryRaycastsAndCustomProvidersAreStrict() {
        setUp();
        voxelShapeModelValidatesUnionsAndIntersections();
        setUp();
        customShapeProviderCanDependOnStateAndSeparatesOutline();
        setUp();
        raycastUsesOutlineShapeAndSkipsAboveSlab();
        setUp();
        raycastCollisionAndOutlineDifferForCustomShape();
    }

    @Test
    void slabPostAndCeilingContactsResolveExactGeometry() {
        setUp();
        slabCollisionLandsAtHalfHeightAndLetsEntityWalkOntoAdjacentSlab();
        setUp();
        topSlabBlocksCeilingAtItsUnderside();
        setUp();
        multiBoxShapeCollidesOnlyWhereBoxesExist();
    }

    @Test
    void highSpeedSweepCornerSlidingAndLoadedChunkQueriesStayBounded() {
        setUp();
        highSpeedSweepDoesNotTunnelThroughThinWallOrFloor();
        setUp();
        horizontalCornerSlideResolvesAxesSeparately();
        setUp();
        collisionQueriesUseLoadedChunksOnlyAndDoNotGenerate();
    }

    @Test
    void physicsPropertiesEntityPushAndProjectileSweepsStayDeterministic() {
        setUp();
        physicsPropertiesReportedFromSupportingAndOverlappingBlocks();
        setUp();
        entitiesPushApartHorizontallyAndRepeatedMovesAreDeterministic();
        setUp();
        projectilesUseTheSameShapeAwareSweptCollision();
    }

    void voxelShapeModelValidatesUnionsAndIntersections() {
        assertTrue(VoxelShape.FULL_CUBE.isFullCube());
        assertTrue(VoxelShape.EMPTY.isEmpty());
        VoxelShape shape = VoxelShape.builder()
                .box(0, 0, 0, 0.5, 0.5, 0.5)
                .box(0.5, 0, 0, 1, 1, 1)
                .build();
        assertEquals(2, shape.boxCount());
        assertEquals(0.0, shape.minX(), 0.0);
        assertEquals(1.0, shape.maxX(), 0.0);
        assertTrue(shape.intersects(0.25, 0.25, 0.25, 0.75, 0.75, 0.75));
        assertFalse(shape.intersects(0.0, 0.75, 0.0, 0.25, 1.0, 0.25));
        assertEquals(shape, shape.union(VoxelShape.EMPTY));
        assertEquals(2, shape.union(VoxelShape.box(0, 0, 0, 0.5, 0.5, 0.5)).boxCount());
        assertThrows(IllegalArgumentException.class, () -> VoxelShape.box(0, 0, 0, 1.5, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> VoxelShape.box(0.5, 0, 0, 0.5, 1, 1));
    }

    void slabCollisionLandsAtHalfHeightAndLetsEntityWalkOntoAdjacentSlab() {
        world.setBlockState(2, 0, 2, slab.defaultState());
        world.setBlockState(3, 0, 2, slab.defaultState());
        Entity entity = walker(2.5, 3.0, 2.5);
        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(0.0, -5.0, 0.0));
        assertEquals(-2.5, applied.y(), 1.0e-9);
        assertEquals(0.5, entity.position().y(), 1.0e-9);
        assertTrue(entity.isOnGround());
        Vec3 horizontal = EntityPhysics.move(world, entity, new Vec3(1.0, 0.0, 0.0));
        assertEquals(1.0, horizontal.x(), 1.0e-9, "touching slab top must not block horizontal movement");
        assertEquals(0.5, entity.position().y(), 1.0e-9);
    }

    void topSlabBlocksCeilingAtItsUnderside() {
        world.setBlockState(2, 4, 2, topSlab.defaultState());
        Entity rising = walker(2.5, 1.0, 2.5);
        Vec3 applied = EntityPhysics.move(world, rising, new Vec3(0.0, 5.0, 0.0));
        assertEquals(1.7, applied.y(), 1.0e-9, "head must stop at the top slab underside 4.5");
        assertEquals(4.5, rising.boundingBox().maxY(), 1.0e-9);
        assertFalse(rising.isOnGround());
    }

    void multiBoxShapeCollidesOnlyWhereBoxesExist() {
        world.setBlockState(2, 0, 2, post.defaultState());
        Entity gap = walker(2.5, 2.0, 2.5);
        Vec3 gapApplied = EntityPhysics.move(world, gap, new Vec3(0.0, -3.0, 0.0));
        assertEquals(-3.0, gapApplied.y(), 1.0e-9, "center gap is passable");
        assertEquals(-1.0, gap.position().y(), 1.0e-9);
        Entity edge = walker(2.1, 2.0, 2.5);
        Vec3 edgeApplied = EntityPhysics.move(world, edge, new Vec3(0.0, -3.0, 0.0));
        assertEquals(-1.0, edgeApplied.y(), 1.0e-9, "left post supports the entity");
        assertEquals(1.0, edge.position().y(), 1.0e-9);
    }

    void highSpeedSweepDoesNotTunnelThroughThinWallOrFloor() {
        world.setBlockState(3, 0, 2, stone.defaultState());
        world.setBlockState(3, 1, 2, stone.defaultState());
        world.setBlockState(3, 2, 2, stone.defaultState());
        Entity entity = walker(1.5, 1.0, 2.5);
        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(100.0, 0.0, 0.0));
        assertEquals(1.1, applied.x(), 1.0e-9);
        assertEquals(3.0, entity.boundingBox().maxX(), 1.0e-9);

        world.setBlockState(2, 0, 2, stone.defaultState());
        Entity faller = walker(2.5, 80.0, 2.5);
        Vec3 vertical = EntityPhysics.move(world, faller, new Vec3(0.0, -100.0, 0.0));
        assertEquals(-79.0, vertical.y(), 1.0e-9, "substeps must not tunnel through the floor");
        assertEquals(1.0, faller.position().y(), 1.0e-9);
        assertTrue(faller.isOnGround());
    }

    void horizontalCornerSlideResolvesAxesSeparately() {
        world.setBlockState(3, 1, 2, stone.defaultState());
        Entity entity = walker(2.4, 1.0, 2.4);
        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(5.0, 0.0, 5.0));
        assertEquals(0.2, applied.x(), 1.0e-9);
        assertEquals(5.0, applied.z(), 1.0e-9);
        assertEquals(3.0, entity.boundingBox().maxX(), 1.0e-9);
    }

    void customShapeProviderCanDependOnStateAndSeparatesOutline() {
        BlockState lower = stateful.defaultState();
        BlockState upper = stateful.stateWith(java.util.Map.of("upper", true));
        assertNotNull(lower.collisionShape());
        assertEquals(lower.collisionShape(), lower.collisionShape(), "shape must be cached per state");
        assertEquals(0.5, lower.collisionShape().maxY(), 0.0);
        assertEquals(0.5, upper.collisionShape().minY(), 0.0);
        assertEquals(lower.collisionShape(), lower.outlineShape());
        assertEquals(0.25, customOutline.defaultState().collisionShape().maxY(), 0.0);
        assertEquals(0.5, customOutline.defaultState().outlineShape().maxY(), 0.0);
    }

    void raycastUsesOutlineShapeAndSkipsAboveSlab() {
        world.setBlockState(2, 0, 2, slab.defaultState());
        var low = EntityPhysics.raycastBlocks(world, new Vec3(0.5, 0.25, 2.5),
                new Vec3(1, 0, 0), 5.0, true);
        assertTrue(low.isPresent());
        assertEquals(new BlockPos(2, 0, 2), low.get().block());
        assertEquals(Direction.WEST, low.get().face());
        assertEquals(1.5, low.get().distance(), 1.0e-9);
        var high = EntityPhysics.raycastBlocks(world, new Vec3(0.5, 0.75, 2.5),
                new Vec3(1, 0, 0), 5.0, true);
        assertTrue(high.isEmpty(), "ray above a bottom slab must pass through");
        world.setBlockState(4, 0, 2, stone.defaultState());
        var wall = EntityPhysics.raycastBlocks(world, new Vec3(0.5, 0.75, 2.5),
                new Vec3(1, 0, 0), 5.0, true);
        assertTrue(wall.isPresent());
        assertEquals(new BlockPos(4, 0, 2), wall.get().block());
    }

    void raycastCollisionAndOutlineDifferForCustomShape() {
        world.setBlockState(2, 0, 2, customOutline.defaultState());
        var outlineHit = EntityPhysics.raycastBlocks(world, new Vec3(0.5, 0.4, 2.5),
                new Vec3(1, 0, 0), 4.0, true);
        assertTrue(outlineHit.isPresent());
        var collisionMiss = EntityPhysics.raycastBlocks(world, new Vec3(0.5, 0.4, 2.5),
                new Vec3(1, 0, 0), 4.0, false);
        assertTrue(collisionMiss.isEmpty());
    }

    void physicsPropertiesReportedFromSupportingAndOverlappingBlocks() {
        world.setBlockState(2, 0, 2, ice.defaultState());
        world.setBlockState(4, 0, 2, bounce.defaultState());
        world.setBlockState(6, 0, 2, slow.defaultState());
        Entity onIce = walker(2.5, 1.0, 2.5);
        assertEquals(0.98, EntityPhysics.groundSlipperiness(world, onIce), 1.0e-9);
        Entity onBounce = walker(4.5, 1.0, 2.5);
        assertEquals(0.8, EntityPhysics.bounceBelow(world, onBounce), 1.0e-9);
        Entity onSlow = walker(6.5, 1.0, 2.5);
        assertEquals(0.4, EntityPhysics.speedFactor(world, onSlow), 1.0e-9);

        world.setBlockState(8, 1, 2, ladder.defaultState());
        Entity onLadder = walker(8.5, 1.0, 2.5);
        assertTrue(EntityPhysics.isInClimbable(world, onLadder));
        world.setBlockState(8, 1, 4, scaffold.defaultState());
        assertTrue(EntityPhysics.isInScaffolding(world, walker(8.5, 1.0, 4.5)));
        world.setBlockState(8, 1, 6, sinking.defaultState());
        assertTrue(EntityPhysics.isInSinking(world, walker(8.5, 1.0, 6.5)));
        world.setBlockState(8, 1, 8, sticky.defaultState());
        assertTrue(EntityPhysics.isInSticky(world, walker(8.5, 1.0, 8.5)));
    }

    void entitiesPushApartHorizontallyAndRepeatedMovesAreDeterministic() {
        world.setBlockState(2, 0, 2, stone.defaultState());
        Entity first = walker(2.5, 1.0, 2.5);
        Entity second = new Entity(2, walker, new Vec3(2.7, 1.0, 2.5));
        world.addEntity(first);
        world.addEntity(second);
        Vec3 pushed = EntityPhysics.pushApart(world, first);
        assertTrue(pushed.x() != 0.0 || pushed.z() != 0.0);
        assertFalse(first.boundingBox().intersects(second.boundingBox()));

        World other = new World(new WorldSettings(DIMENSION_ID, 9L), registry, events,
                (generatedWorld, chunk) -> { });
        other.setBlockState(2, 0, 2, stone.defaultState());
        Entity left = walker(2.5, 1.0, 2.5);
        Entity right = walker(2.5, 1.0, 2.5);
        for (int index = 0; index < 20; index++) {
            EntityPhysics.move(world, left, new Vec3(0.15, -0.2, 0.05));
            EntityPhysics.move(other, right, new Vec3(0.15, -0.2, 0.05));
        }
        assertEquals(left.position(), right.position());
    }

    void projectilesUseTheSameShapeAwareSweptCollision() {
        world.setBlockState(2, 2, 2, slab.defaultState());
        world.setBlockState(4, 2, 2, stone.defaultState());
        boolean[] lowHit = new boolean[1];
        Projectile low = new Projectile(10, arrow, new Vec3(0.5, 2.1, 2.5), new Vec3(0.5, 0.0, 0.0),
                new ProjectileProperties(0.0, 1.0, 200), -1, (worldRef, projectile, hit) -> lowHit[0] = true);
        world.addEntity(low);
        for (int tick = 0; tick < 20 && world.entity(10).isPresent(); tick++) {
            low.tick(world, tick);
        }
        assertTrue(lowHit[0], "projectile must impact the bottom slab");
        assertEquals(1.875, low.position().x(), 1.0e-9);

        boolean[] highHit = new boolean[1];
        Projectile high = new Projectile(11, arrow, new Vec3(0.5, 2.6, 2.5), new Vec3(0.5, 0.0, 0.0),
                new ProjectileProperties(0.0, 1.0, 200), -1, (worldRef, projectile, hit) -> highHit[0] = true);
        world.addEntity(high);
        for (int tick = 0; tick < 20 && world.entity(11).isPresent(); tick++) {
            high.tick(world, tick);
        }
        assertTrue(highHit[0], "projectile must pass over the slab and impact the full block");
        assertEquals(3.875, high.position().x(), 1.0e-9);
    }

    void collisionQueriesUseLoadedChunksOnlyAndDoNotGenerate() {
        Entity far = walker(500.5, 30.0, 500.5);
        Vec3 applied = EntityPhysics.move(world, far, new Vec3(2.0, -2.0, 0.0));
        assertEquals(2.0, applied.x(), 1.0e-9);
        assertEquals(-2.0, applied.y(), 1.0e-9);
        assertEquals(0, world.loadedChunkCount());
    }
}
