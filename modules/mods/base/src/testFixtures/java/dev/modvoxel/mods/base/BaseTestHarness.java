package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogs;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.mods.color.ColorMod;
import dev.modvoxel.mods.copper.CopperMod;
import dev.modvoxel.mods.deepfreeze.DeepFreezeMod;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.stone.StoneMod;
import dev.modvoxel.mods.deepslate.DeepslateMod;
import dev.modvoxel.mods.tuff.TuffMod;
import dev.modvoxel.mods.dripstone.DripstoneMod;
import dev.modvoxel.mods.nether_stone.NetherStoneMod;
import dev.modvoxel.mods.sandstone.SandstoneMod;
import dev.modvoxel.mods.ocean_blocks.OceanBlocksMod;
import dev.modvoxel.mods.end_blocks.EndBlocksMod;
import dev.modvoxel.mods.amethyst.AmethystMod;
import dev.modvoxel.mods.sculk.SculkMod;
import dev.modvoxel.mods.earth.EarthMod;
import dev.modvoxel.mods.minerals.MineralsMod;
import dev.modvoxel.mods.equipment.EquipmentMod;
import dev.modvoxel.mods.farming.FarmingMod;
import dev.modvoxel.mods.flora.FloraMod;
import dev.modvoxel.mods.workstations.WorkstationsMod;
import dev.modvoxel.mods.biomes.BiomesMod;
import dev.modvoxel.mods.wood.WoodMod;

/**
 * 共享集成测试夹具，通过其公共 {@link ModContext} 契约按依赖顺序初始化每个捆绑内容模组，冻结注册表并在没有加载程序的情况下构建世界。通过基础模块的 {@code testFixtures} 变体发布，因此拥有模组可以运行其行为测试，而无需重复初始化逻辑。
 */
public final class BaseTestHarness {

    public static final ResourceLocation STARTER_DIMENSION =
            ResourceLocation.of(BaseMod.NAMESPACE, "starter");

    public final GameRegistry registries = new GameRegistry();
    public final SimpleEventBus events = new SimpleEventBus();
    public final ResourceManager resources =
            new ClasspathResourceManager("modvoxel-base-tests", BaseTestHarness.class.getClassLoader());
    public final RecipeManager recipes;
    public final World world;

    private BaseTestHarness(long seed) {
        initialize("modvoxel.base", new BaseMod());
        initialize("modvoxel.wood", new WoodMod());
        initialize("modvoxel.earth", new EarthMod());
        initialize("modvoxel.stone", new StoneMod());
        initialize("modvoxel.deepslate", new DeepslateMod());
        initialize("modvoxel.tuff", new TuffMod());
        initialize("modvoxel.dripstone", new DripstoneMod());
        initialize("modvoxel.minerals", new MineralsMod());
        initialize("modvoxel.copper", new CopperMod());
        initialize("modvoxel.nether_stone", new NetherStoneMod());
        initialize("modvoxel.sandstone", new SandstoneMod());
        initialize("modvoxel.ocean_blocks", new OceanBlocksMod());
        initialize("modvoxel.end_blocks", new EndBlocksMod());
        initialize("modvoxel.sculk", new SculkMod());
        initialize("modvoxel.workstations", new WorkstationsMod());
        initialize("modvoxel.color", new ColorMod());
        initialize("modvoxel.amethyst", new AmethystMod());
        initialize("modvoxel.deepfreeze", new DeepFreezeMod());
        initialize("modvoxel.biomes", new BiomesMod());
        initialize("modvoxel.flora", new FloraMod());
        initialize("modvoxel.equipment", new EquipmentMod());
        initialize("modvoxel.farming", new FarmingMod());
        registries.freeze();
        this.recipes = new RecipeManager(registries);
        this.world = newWorld(seed);
    }

    private void initialize(String modId, ModInitializer initializer) {
        ModContext context = new ModContext() {
            @Override
            public String modId() {
                return modId;
            }

            @Override
            public SemanticVersion modVersion() {
                return SemanticVersion.of(0, 1, 0);
            }

            @Override
            public RegistryAccess registries() {
                return registries;
            }

            @Override
            public SimpleEventBus events() {
                return events;
            }

            @Override
            public ModLog logger() {
                return ModLogs.stderr(modId + ".tests");
            }

            @Override
            public ResourceManager resources() {
                return resources;
            }
        };
        try {
            initializer.onInitialize(context);
        } catch (Exception failure) {
            throw new IllegalStateException("Failed to initialize " + modId + " for tests", failure);
        }
    }

    public static BaseTestHarness boot() {
        return new BaseTestHarness(42L);
    }

    public World newWorld(long seed) {
        DefaultWorldPipeline pipeline = new DefaultWorldPipeline(events);
        return new World(new WorldSettings(STARTER_DIMENSION, seed), registries, events, pipeline);
    }

    public <T> T get(RegistryType<T> type, RegistryKey<T> key) {
        return registries.registry(type).getOrThrow(key.location());
    }

    public ResourceLocation id(String path) {
        return ContentIds.locateOrOwn(registries, ContentIds.NAMESPACE, path);
    }

    public Block block(String path) {
        return registries.registry(Registries.BLOCK).getOrThrow(locate(registries.registry(Registries.BLOCK), path));
    }

    public Item item(String path) {
        return registries.registry(Registries.ITEM).getOrThrow(locate(registries.registry(Registries.ITEM), path));
    }

    public boolean hasBlock(String path) {
        return locateOrNull(registries.registry(Registries.BLOCK), path) != null;
    }

    public boolean hasItem(String path) {
        return locateOrNull(registries.registry(Registries.ITEM), path) != null;
    }

    private static ResourceLocation locate(Registry<?> registry, String path) {
        ResourceLocation location = locateOrNull(registry, path);
        if (location == null) {
            throw new IllegalStateException("No entry for path '" + path + "' in registry " + registry.type().id());
        }
        return location;
    }

    private static ResourceLocation locateOrNull(Registry<?> registry, String path) {
        ResourceLocation own = ResourceLocation.of(ContentIds.NAMESPACE, path);
        if (registry.contains(own)) {
            return own;
        }
        for (String namespace : ContentIds.CONTENT_NAMESPACES) {
            ResourceLocation candidate = ResourceLocation.of(namespace, path);
            if (registry.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static void tick(World world, int count) {
        for (int index = 0; index < count; index++) {
            world.tick(world.currentTick() + 1);
        }
    }

    public static void advanceTo(World world, long targetTick) {
        long current = world.currentTick();
        while (current < targetTick) {
            world.tick(++current);
        }
    }
}
