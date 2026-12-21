package dev.modvoxel.engine.storage;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldGroup;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 多维度世界组存储。世界组目录包含一个严格版本化的 {@code group.mvxw} 清单，
 * 清单按维度 id 排序并指向每个维度的独立 MVXW 世界文件。
 *
 * <p>每个维度世界继续使用 {@link BinaryWorldStorage} 的严格二进制格式；清单本身使用独立
 * 魔数 {@code MVXG} 和格式版本 1，不接受其他版本、重复维度、缺失文件或尾部数据。</p>
 */
public final class WorldGroupStorage {

    public static final int GROUP_MAGIC = 0x4D565847;
    public static final int GROUP_FORMAT_VERSION = 1;
    public static final String MANIFEST_FILE = "group.mvxw";
    private static final int MAX_DIMENSIONS = 64;

    /** 保存世界组中所有已创建维度及其区块、方块实体和实体。 */
    public void save(WorldGroup group, Path directory) {
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(directory, "directory");
        try {
            Files.createDirectories(directory);
        } catch (IOException failure) {
            throw new WorldStorageException("Failed to create world group directory " + directory, failure);
        }
        Map<ResourceLocation, World> worlds = group.worlds();
        List<ResourceLocation> dimensions = new ArrayList<>(worlds.keySet());
        dimensions.sort(Comparator.comparing(ResourceLocation::toString));
        if (dimensions.isEmpty()) {
            throw new WorldStorageException("Cannot save an empty world group");
        }
        if (dimensions.size() > MAX_DIMENSIONS) {
            throw new WorldStorageException(
                    "Cannot save more than " + MAX_DIMENSIONS + " dimensions in one world group");
        }
        BinaryWorldStorage storage = new BinaryWorldStorage();
        List<String> files = new ArrayList<>(dimensions.size());
        for (int index = 0; index < dimensions.size(); index++) {
            ResourceLocation dimension = dimensions.get(index);
            String fileName = "dimension-" + index + ".mvxw";
            files.add(fileName);
            storage.save(worlds.get(dimension), directory.resolve(fileName));
        }
        Path manifest = directory.resolve(MANIFEST_FILE);
        try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(manifest)))) {
            output.writeInt(GROUP_MAGIC);
            output.writeInt(GROUP_FORMAT_VERSION);
            output.writeLong(group.seed());
            output.writeInt(dimensions.size());
            for (int index = 0; index < dimensions.size(); index++) {
                output.writeUTF(dimensions.get(index).toString());
                output.writeUTF(files.get(index));
            }
        } catch (IOException failure) {
            throw new WorldStorageException("Failed to write world group manifest " + manifest, failure);
        }
    }

    /** 读取世界组目录；所有维度在返回前完成严格加载和种子校验。 */
    public WorldGroup load(
            Path directory,
            RegistryAccess registries,
            EventBus events,
            WorldGenerationPipeline pipeline) {
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(pipeline, "pipeline");
        Path manifest = directory.resolve(MANIFEST_FILE);
        long seed;
        List<DimensionFile> entries = new ArrayList<>();
        try (DataInputStream input = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(manifest)))) {
            int magic = input.readInt();
            if (magic != GROUP_MAGIC) {
                throw new WorldStorageException(
                        "Invalid world group manifest magic 0x" + Integer.toHexString(magic) + " in "
                                + manifest.toAbsolutePath());
            }
            int version = input.readInt();
            if (version != GROUP_FORMAT_VERSION) {
                throw new WorldStorageException(
                        "Unsupported world group manifest version " + version + " in " + manifest.toAbsolutePath()
                                + "; supported version is " + GROUP_FORMAT_VERSION);
            }
            seed = input.readLong();
            int count = input.readInt();
            if (count < 1 || count > MAX_DIMENSIONS) {
                throw new WorldStorageException(
                        "Invalid dimension count " + count + " in " + manifest.toAbsolutePath());
            }
            for (int index = 0; index < count; index++) {
                ResourceLocation dimensionId = parseLocation(input.readUTF(), "dimension id", manifest);
                String fileName = input.readUTF();
                if (fileName.isBlank() || fileName.contains("/") || fileName.contains("\\")
                        || fileName.equals(".") || fileName.equals("..")) {
                    throw new WorldStorageException(
                            "Invalid dimension file name '" + fileName + "' in " + manifest.toAbsolutePath());
                }
                entries.add(new DimensionFile(dimensionId, fileName));
            }
            if (input.read() != -1) {
                throw new WorldStorageException(
                        "World group manifest " + manifest.toAbsolutePath() + " contains trailing data");
            }
        } catch (EOFException truncated) {
            throw new WorldStorageException("Unexpected end of world group manifest " + manifest, truncated);
        } catch (IOException failure) {
            throw new WorldStorageException("Failed to read world group manifest " + manifest, failure);
        }

        WorldGroup group = new WorldGroup(registries, events, pipeline, seed);
        BinaryWorldStorage storage = new BinaryWorldStorage();
        Map<ResourceLocation, World> loaded = new LinkedHashMap<>();
        for (DimensionFile entry : entries) {
            if (loaded.containsKey(entry.dimensionId())) {
                throw new WorldStorageException(
                        "Duplicate dimension " + entry.dimensionId() + " in " + manifest.toAbsolutePath());
            }
            Path worldFile = directory.resolve(entry.fileName());
            World world = storage.load(worldFile, registries, events, pipeline);
            if (!world.settings().dimensionId().equals(entry.dimensionId())) {
                throw new WorldStorageException(
                        "World file " + worldFile.toAbsolutePath() + " stores dimension "
                                + world.settings().dimensionId() + " but manifest expects " + entry.dimensionId());
            }
            if (world.seed() != seed) {
                throw new WorldStorageException(
                        "World file " + worldFile.toAbsolutePath() + " seed " + world.seed()
                                + " does not match group seed " + seed);
            }
            loaded.put(entry.dimensionId(), world);
        }
        for (World world : loaded.values()) {
            group.addWorld(world);
        }
        return group;
    }

    private static ResourceLocation parseLocation(String text, String role, Path manifest) {
        try {
            return ResourceLocation.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException(
                    "Invalid " + role + " '" + text + "' in " + manifest.toAbsolutePath(), invalid);
        }
    }

    private record DimensionFile(ResourceLocation dimensionId, String fileName) {
    }
}
