package dev.modvoxel.android.mods;

import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModMetadata;
import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.api.version.VersionConstraint;
import dev.modvoxel.loader.ModClassHandle;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.loader.PreloadedModSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 描述符和模组的加载源直接编译到 Android APK 中。
 *
 * <p>所有捆绑内容模组都打包为普通 Android 依赖项，因此加载器使用应用程序类加载器将它们作为预加载源接收，无需扫描 jar 文件目录（ART
 * 无法将其解释为类字节码）。来源按依赖性顺序列出；描述符镜像每个模块的 {@code modvoxel.mod.json}。</p>
 */
public final class BundledMods {

    /** 内置基础内容模组的模组 id。 */
    public static final String BASE_MOD_ID = "modvoxel.base";
    /** 内置基础内容模组的入口点。 */
    public static final String BASE_ENTRYPOINT = "dev.modvoxel.mods.base.BaseMod";

    private static final String VERSION = RuntimeVersion.text();

    private static final ModDescriptor BASE = descriptor(
            BASE_MOD_ID, "ModVoxel Base Content",
            "Original starter content registered entirely through the public ModVoxel API.",
            BASE_ENTRYPOINT);
    private static final ModDescriptor COLOR = descriptor(
            "modvoxel.color", "ModVoxel Colour Families",
            "Original sixteen-colour wool, carpet, concrete, terracotta, glass, candle, banner, bed and shulker content.",
            "dev.modvoxel.mods.color.ColorMod",
            "modvoxel.base");
    private static final ModDescriptor COPPER = descriptor(
            "modvoxel.copper", "ModVoxel Copper Family",
            "Original copper oxidation stages and waxed decorative family.",
            "dev.modvoxel.mods.copper.CopperMod",
            "modvoxel.base");
    private static final ModDescriptor DEEP_FREEZE = descriptor(
            "modvoxel.deepfreeze", "ModVoxel Deep Freeze Content",
            "Original Deep Freeze content: ice families, Frostbite, freezing and jukebox playlist.",
            "dev.modvoxel.mods.deepfreeze.DeepFreezeMod",
            "modvoxel.base");
    private static final ModDescriptor STONE = descriptor(
            "modvoxel.stone", "ModVoxel Stone Families",
            "Original stone, deepslate, tuff, blackstone, basalt, sandstone, prismarine, purpur, amethyst, sculk, mineral and soil families.",
            "dev.modvoxel.mods.stone.StoneMod",
            "modvoxel.base", "modvoxel.color");
    private static final ModDescriptor TOOLS = descriptor(
            "modvoxel.tools", "ModVoxel Tools and Workstations",
            "Original tools, armour, foods, crops, plants and workstation content.",
            "dev.modvoxel.mods.tools.ToolsMod",
            "modvoxel.base", "modvoxel.color", "modvoxel.stone", "modvoxel.deepfreeze");
    private static final ModDescriptor WOOD = descriptor(
            "modvoxel.wood", "ModVoxel Wood Families",
            "Original overworld and nether wood families with recipes, loot and tags.",
            "dev.modvoxel.mods.wood.WoodMod",
            "modvoxel.base");
    private static final ModDescriptor WORLDGEN = descriptor(
            "modvoxel.worldgen", "ModVoxel Overworld Worldgen",
            "Original climate biomes, caves, ore veins, desert cacti and overworld block behaviours.",
            "dev.modvoxel.mods.worldgen.WorldGenMod",
            "modvoxel.base", "modvoxel.deepfreeze", "modvoxel.color", "modvoxel.stone",
            "modvoxel.wood", "modvoxel.copper", "modvoxel.tools");

    private static final List<ModDescriptor> BUNDLED = List.of(
            BASE, COLOR, COPPER, DEEP_FREEZE, STONE, TOOLS, WOOD, WORLDGEN);

    private BundledMods() {
    }

    /**
     * 描述符匹配 {@code mods/base/src/main/resources/modvoxel.mod.json}。
     */
    public static ModDescriptor baseDescriptor() {
        return BASE;
    }

    /** 描述符对于每个按依赖顺序捆绑的模组。 */
    public static List<ModDescriptor> descriptors() {
        return BUNDLED;
    }

    /** 模组 id 由捆绑的预加载源提供。 */
    public static List<String> reservedModIds() {
        List<String> ids = new ArrayList<>(BUNDLED.size());
        for (ModDescriptor descriptor : BUNDLED) {
            ids.add(descriptor.id());
        }
        return List.copyOf(ids);
    }

    /**
     * 返回捆绑在 APK 中的预加载模组源，解析来自 {@code hostClassLoader} 的类。
     */
    public static List<ModSource> sources(ClassLoader hostClassLoader) {
        Objects.requireNonNull(hostClassLoader, "hostClassLoader");
        List<ModSource> sources = new ArrayList<>(BUNDLED.size());
        for (ModDescriptor descriptor : BUNDLED) {
            sources.add(androidSafePreloaded(descriptor, hostClassLoader));
        }
        return List.copyOf(sources);
    }

    private static ModDescriptor descriptor(
            String id, String name, String description, String entrypoint, String... dependencies) {
        List<ModDependency> required = new ArrayList<>(dependencies.length);
        for (String dependency : dependencies) {
            required.add(new ModDependency(dependency, VersionConstraint.any()));
        }
        return ModDescriptor.of(
                new ModMetadata(id, name, SemanticVersion.parse(VERSION), description),
                List.of(entrypoint),
                List.copyOf(required),
                List.of());
    }

    /**
     * PreloadedModSource.origin（）调用 ClassLoader.getName（），Android 启动 ClassLoader 在 API35 上没有实现；这个瘦适配器保留了 PreloadedModSource 的类处理，同时提供适用于 Android 的原始字符串。
     */
    private static ModSource androidSafePreloaded(ModDescriptor descriptor, ClassLoader hostClassLoader) {
        PreloadedModSource delegate = new PreloadedModSource(descriptor, hostClassLoader);
        return new ModSource() {
            @Override
            public ModDescriptor descriptor() {
                return delegate.descriptor();
            }

            @Override
            public String origin() {
                return "preloaded:" + delegate.descriptor().id() + " (android app class loader)";
            }

            @Override
            public ModClassHandle openClassHandle(ClassLoader sharedClassLoader) {
                return delegate.openClassHandle(sharedClassLoader);
            }
        };
    }
}
