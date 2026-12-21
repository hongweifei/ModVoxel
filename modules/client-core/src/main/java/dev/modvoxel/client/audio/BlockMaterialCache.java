package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.engine.world.World;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 每个接收端身份缓存通过注册表-id 关键字/属性分类将实时方块实例映射到其语义 {@link MaterialKind}。拥有游戏线程；命中不执行分配。
 */
final class BlockMaterialCache {

    private final World world;
    private final Map<Block, MaterialKind> cache = new IdentityHashMap<>();

    BlockMaterialCache(World world) {
        this.world = world;
    }

    MaterialKind materialOf(BlockState state) {
        if (state == null) {
            return MaterialKind.STONE;
        }
        Block block = state.block();
        MaterialKind cached = cache.get(block);
        if (cached != null) {
            return cached;
        }
        boolean liquid = block.settings().liquid();
        MaterialKind material;
        if (world != null) {
            Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
            ResourceLocation id = blocks.keyOf(block).map(key -> key.location()).orElse(null);
            material = id != null ? MaterialKind.classify(id.path(), liquid) : MaterialKind.classify("", liquid);
        } else {
            material = MaterialKind.classify("", liquid);
        }
        cache.put(block, material);
        return material;
    }
}
