package dev.modvoxel.android.mods;

import android.content.Context;
import android.util.Log;

import dalvik.system.DexClassLoader;

import dev.modvoxel.android.log.AndroidModLogFactory;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.loader.ModClassHandle;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.loader.PreloadedModSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 准备有序的 Android 模组源列表：首先是所有捆绑内容模组（按依赖顺序），然​​后是按确定性名称顺序在 {@code filesDir/mods} 中发现的运行时预索引包。包经过验证，提取到 {@code codeCacheDir/mods/<sanitized-id>-<fingerprint>} 中，并由每个包
 * {@link DexClassLoader} 加载，其父级是主机应用程序类加载器。
 */
public final class AndroidMods {

    private static final String TAG = AndroidModLogFactory.TAG;

    private AndroidMods() {
    }

    /**
     * 扫描、验证和具体化运行时模组包并返回所有负载源。
     *
     * @throws AndroidModLoadException 如果包格式错误、重复 ID 或无法
     * 提取/验证
     */
    public static List<ModSource> sources(Context context, ClassLoader hostClassLoader) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(hostClassLoader, "hostClassLoader");
        BundledMods bundledMods = BundledMods.load(context.getAssets());
        List<ModSource> bundled = bundledMods.sources(hostClassLoader);
        List<ModSource> sources = new ArrayList<>(bundled);
        Path modsDirectory = new File(context.getFilesDir(), "mods").toPath();
        Path cacheRoot = new File(context.getCodeCacheDir(), "mods").toPath();
        Path optimizedRoot = new File(context.getCodeCacheDir(), "mods-opt").toPath();

        List<InspectedModPackage> packages;
        try {
            packages = new AndroidModPackageScanner().scan(modsDirectory, bundledMods.reservedModIds());
        } catch (AndroidModLoadException failure) {
            Log.e(TAG, "Runtime mod package validation failed: " + failure.getMessage(), failure);
            throw failure;
        }
        if (packages.isEmpty()) {
            Log.i(TAG, "Runtime mod packages discovered: 0 in " + modsDirectory + " (bundled mods only)");
        } else {
            Log.i(TAG, "Runtime mod packages discovered: " + packages.size() + " in " + modsDirectory);
            for (InspectedModPackage pkg : packages) {
                Log.i(TAG, "Discovered runtime mod package: name=" + pkg.packageName()
                        + " id=" + pkg.descriptor().id()
                        + " version=" + pkg.descriptor().version()
                        + " archive=" + pkg.archive()
                        + " dexFiles=" + pkg.dexFiles().size()
                        + " fingerprint=" + pkg.fingerprint().substring(0, 12)
                        + " source=" + pkg.sourcePath());
            }
        }

        for (InspectedModPackage pkg : packages) {
            Path dexDirectory;
            try {
                dexDirectory = ModPackageCache.install(pkg, cacheRoot);
            } catch (IOException failure) {
                throw new AndroidModLoadException(
                        "Failed to extract mod package '" + pkg.packageName() + "' ("
                                + pkg.sourcePath() + "): " + describe(failure),
                        failure);
            } catch (AndroidModLoadException failure) {
                Log.e(TAG, "Failed to install runtime mod package: " + failure.getMessage(), failure);
                throw failure;
            }
            String cacheName = dexDirectory.getFileName().toString();
            Path optimizedDirectory = optimizedRoot.resolve(cacheName);
            try {
                Files.createDirectories(optimizedDirectory);
                ModPackageCache.deleteStaleVersions(optimizedRoot, pkg.descriptor().id(), cacheName);
            } catch (IOException failure) {
                throw new AndroidModLoadException(
                        "Failed to prepare optimized dex directory for mod package '"
                                + pkg.packageName() + "' (" + pkg.sourcePath() + "): " + describe(failure),
                        failure);
            }
            sources.add(new DexModSource(pkg, dexDirectory, optimizedDirectory, hostClassLoader));
            Log.i(TAG, "Prepared runtime mod: id=" + pkg.descriptor().id()
                    + " version=" + pkg.descriptor().version()
                    + " package=" + pkg.packageName()
                    + " dexDir=" + dexDirectory
                    + " optimizedDir=" + optimizedDirectory);
        }
        Log.i(TAG, "Total mod sources: " + sources.size()
                + " (bundled=" + bundled.size() + ", runtime=" + packages.size() + ")");
        return List.copyOf(sources);
    }

    private static String describe(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.trim().isEmpty()
                ? failure.getClass().getSimpleName()
                : message;
    }

    /**
     * 模组源，其入口点从提取的 DEX 缓存目录解析。每次加载尝试都会打开一个新的 {@link DexClassLoader}，因此在运行时存在期间，加载器的类句柄生命周期始终具有有效的类加载器。
     */
    private static final class DexModSource implements ModSource {

        private final InspectedModPackage pkg;
        private final Path dexDirectory;
        private final Path optimizedDirectory;
        private final ClassLoader hostClassLoader;

        private DexModSource(
                InspectedModPackage pkg,
                Path dexDirectory,
                Path optimizedDirectory,
                ClassLoader hostClassLoader) {
            this.pkg = Objects.requireNonNull(pkg, "pkg");
            this.dexDirectory = Objects.requireNonNull(dexDirectory, "dexDirectory");
            this.optimizedDirectory = Objects.requireNonNull(optimizedDirectory, "optimizedDirectory");
            this.hostClassLoader = Objects.requireNonNull(hostClassLoader, "hostClassLoader");
        }

        @Override
        public ModDescriptor descriptor() {
            return pkg.descriptor();
        }

        @Override
        public String origin() {
            return "mvmod:" + pkg.packageName()
                    + " (" + pkg.descriptor().id() + " " + pkg.descriptor().version()
                    + ", sha256=" + pkg.fingerprint().substring(0, 12) + ")";
        }

        @Override
        public ModClassHandle openClassHandle(ClassLoader sharedClassLoader) {
            Objects.requireNonNull(sharedClassLoader, "sharedClassLoader");
            DexClassLoader loader;
            try {
                StringBuilder dexPath = new StringBuilder();
                for (DexFileInfo dex : pkg.dexFiles()) {
                    if (dexPath.length() > 0) {
                        dexPath.append(File.pathSeparator);
                    }
                    dexPath.append(dexDirectory.resolve(dex.name()).toAbsolutePath());
                }
                loader = new DexClassLoader(
                        dexPath.toString(),
                        optimizedDirectory.toAbsolutePath().toString(),
                        null,
                        hostClassLoader);
            } catch (RuntimeException | LinkageError failure) {
                throw new AndroidModLoadException(
                        "Failed to create DexClassLoader for mod '" + pkg.descriptor().id()
                                + "' package '" + pkg.packageName() + "' ("
                                + pkg.sourcePath() + "): " + describe(failure),
                        failure);
            }
            return new PreloadedModSource(pkg.descriptor(), loader).openClassHandle(sharedClassLoader);
        }
    }
}
