package dev.modvoxel.client;

import dev.modvoxel.api.ResourceLocation;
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
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;

import java.util.List;

/** 用于 client-core JVM 测试的共享最小测试夹具；地形留空以供手动设置。 */
public final class TestWorld {

    public static final ResourceLocation DIMENSION_ID = ResourceLocation.of("test", "starter");

    public final GameRegistry registries;
    public final SimpleEventBus events;
    public static final BlockProperty<Integer> FLUID_LEVEL =
            BlockProperty.of("level", Integer.class, List.of(8, 7, 6, 5, 4, 3, 2, 1), 8);
    public static final BlockProperty<Boolean> FLUID_FALLING =
            BlockProperty.bool("falling", false);

    public final Block air;
    public final Block stone;
    public final Block dirt;
    public final Block water;
    public final Block lava;
    public final Item foodItem;
    public final EntityType frostbiteType;
    public final EntityType iceBallType;
    public final EntityType driftCubeType;
    public final EntityType itemStoneType;
    public final EntityType itemEntityType;

    private TestWorld(
            GameRegistry registries,
            SimpleEventBus events,
            Block air,
            Block stone,
            Block dirt,
            Block water,
            Block lava,
            Item foodItem,
            EntityType frostbiteType,
            EntityType iceBallType,
            EntityType driftCubeType,
            EntityType itemStoneType,
            EntityType itemEntityType) {
        this.registries = registries;
        this.events = events;
        this.air = air;
        this.stone = stone;
        this.dirt = dirt;
        this.water = water;
        this.lava = lava;
        this.foodItem = foodItem;
        this.frostbiteType = frostbiteType;
        this.iceBallType = iceBallType;
        this.driftCubeType = driftCubeType;
        this.itemStoneType = itemStoneType;
        this.itemEntityType = itemEntityType;
    }

    public static TestWorld create() {
        GameRegistry registries = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block dirt = new Block(BlockSettings.builder().build());
        Block water = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(FLUID_LEVEL).property(FLUID_FALLING).build());
        Block lava = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .lightEmission(15).property(FLUID_LEVEL).property(FLUID_FALLING).build());
        registries.register(Registries.BLOCK, ResourceLocation.of("test", "air"), air);
        registries.register(Registries.BLOCK, ResourceLocation.of("test", "stone"), stone);
        registries.register(Registries.BLOCK, ResourceLocation.of("test", "dirt"), dirt);
        registries.register(Registries.BLOCK, ResourceLocation.of("test", "water"), water);
        registries.register(Registries.BLOCK, ResourceLocation.of("test", "lava"), lava);
        Item food = new Item(ItemSettings.builder().food(4, 2.4f, 4).build());
        registries.register(Registries.ITEM, ResourceLocation.of("test", "food"), food);
        registries.register(Registries.FLUID, ResourceLocation.of("test", "water"),
                new Fluid(ResourceLocation.of("test", "water"), FluidSettings.builder()
                        .drowns(true).infiniteSource(true).extinguishesFire(true)
                        .levelPropertyName("level").fallingPropertyName("falling").build()));
        registries.register(Registries.FLUID, ResourceLocation.of("test", "lava"),
                new Fluid(ResourceLocation.of("test", "lava"), FluidSettings.builder()
                        .flowDistance(3).tickDelay(30).lightEmission(15)
                        .fogColor(0xD45A12).tint(0xD45A12).translucent(false)
                        .density(2.5).viscosity(3.0).drag(0.5).buoyancy(0.002).gravityFactor(0.5)
                        .swimSpeed(0.25).swimUpAcceleration(0.02).swimDownAcceleration(0.02)
                        .damagePerSecond(4.0).damageIntervalTicks(20)
                        .drowns(false).airDrainPerTick(0).ignites(true)
                        .levelPropertyName("level").fallingPropertyName("falling").build()));
        registries.register(Registries.ITEM, ResourceLocation.of("test", "stone"),
                new Item(ItemSettings.builder().placeableBlock(ResourceLocation.of("test", "stone")).build()));
        registries.register(Registries.ITEM, ResourceLocation.of("test", "item_stone"),
                new Item(ItemSettings.builder().build()));
        EntityType frostbite = new EntityType(
                new EntitySettings(24.0, 0.6, 1.95, 0.21, EntityCategory.HOSTILE));
        EntityType iceBall = new EntityType(
                new EntitySettings(1.0, 0.25, 0.25, 0.0, EntityCategory.MISC));
        EntityType driftCube = new EntityType(
                new EntitySettings(20.0, 0.8, 0.8, 0.15, EntityCategory.PASSIVE));
        EntityType itemStone = new EntityType(
                new EntitySettings(5.0, 0.3, 0.3, 0.0, EntityCategory.MISC));
        EntityType itemEntity = new EntityType(
                new EntitySettings(5.0, 0.25, 0.25, 0.0, EntityCategory.MISC));
        registries.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "frostbite"), frostbite);
        registries.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "ice_ball"), iceBall);
        registries.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "drift_cube"), driftCube);
        registries.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "item_stone"), itemStone);
        registries.register(Registries.ENTITY_TYPE, ResourceLocation.of("test", "item"), itemEntity);
        registries.register(Registries.BIOME, ResourceLocation.of("test", "biome"),
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(ResourceLocation.of("test", "dirt"))
                        .subsurfaceBlock(ResourceLocation.of("test", "stone"))
                        .build()));
        registries.register(Registries.DIMENSION, DIMENSION_ID,
                new Dimension(DimensionSettings.builder()
                        .emptyBlock(ResourceLocation.of("test", "air"))
                        .baseBlock(ResourceLocation.of("test", "stone"))
                        .fluidBlock(ResourceLocation.of("test", "air"))
                        .defaultBiome(ResourceLocation.of("test", "biome"))
                        .minY(0)
                        .height(32)
                        .seaLevel(0)
                        .build()));
        registries.freeze();
        return new TestWorld(
                registries, events, air, stone, dirt, water, lava, food,
                frostbite, iceBall, driftCube, itemStone, itemEntity);
    }

    /** 新空世界（无地形生成）；区块含有空气直至测试地点方块。 */
    public World newWorld() {
        return new World(new WorldSettings(DIMENSION_ID, 42L), registries, events, (world, chunk) -> {
        });
    }

    /** 在 {@code y} 跨 {@code x in [0, maxX]}、{@code z in [0, maxZ]} 处填充实心石材地板。 */
    public void fillFloor(World world, int y, int maxX, int maxZ) {
        for (int x = 0; x <= maxX; x++) {
            for (int z = 0; z <= maxZ; z++) {
                world.setBlockState(x, y, z, stone.defaultState());
            }
        }
    }
}
