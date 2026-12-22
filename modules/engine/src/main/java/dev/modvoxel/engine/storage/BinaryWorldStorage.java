package dev.modvoxel.engine.storage;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.nio.file.Path;

/**
 * 二进制世界格式的原始实现（“MVXW”，当前格式版本 4）。
 *
 * <p>所有整数均为大端（DataInput/DataOutput）。字符串为 {@code writeUTF} UTF-8。区块按（chunkX，chunkZ）排序，实体按 id 排序，方块实体按（x，y，z）排序，世界持久数据按键排序，物品堆栈携带规范化数据组件负载，因此等于世界字节相同地序列化。保存文件写入版本 4，加载只接受版本 4，并包含游戏规则、昼夜时间与天气状态、世界持久数据（袭击等引擎/内容状态），并严格验证每个引用的方块、物品、组件、实体类型、效果、方块实体类型、变体、范围、重复键/槽位/id、标签和尾随字节。任何违规都会抛出 {@link WorldStorageException}。</p>
 *
 * <p>这个类是公共存储门面；确定性编码和严格解码存在于包私有的 {@link BinaryWorldWriter}、{@link BinaryWorldReader}、{@link DataTagCodec} 和 {@link BinaryWorldFormat} 合作者中。</p>
 */
public final class BinaryWorldStorage implements WorldStorage {

    public static final int MAGIC = BinaryWorldFormat.MAGIC;
    public static final int FORMAT_VERSION = BinaryWorldFormat.FORMAT_VERSION;

    @Override
    public void save(World world, Path file) {
        BinaryWorldWriter.save(world, file);
    }

    @Override
    public World load(
            Path file,
            RegistryAccess registries,
            EventBus events,
            WorldGenerationPipeline pipeline) {
        return BinaryWorldReader.load(file, registries, events, pipeline);
    }
}
