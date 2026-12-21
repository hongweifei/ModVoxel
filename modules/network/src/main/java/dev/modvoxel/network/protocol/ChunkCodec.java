package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkSection;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * 使用方块注册表 id 和变体索引将引擎区块列转换为连线 {@link Packet.ChunkData} 部分并返回。
 */
public final class ChunkCodec {

    private ChunkCodec() {
    }

    /** 将一个加载的区块列编码为线区块数据包。 */
    public static Packet.ChunkData encode(ChunkColumn chunk, RegistryAccess registries, int minY)
            throws ProtocolException {
        Objects.requireNonNull(chunk, "chunk");
        Objects.requireNonNull(registries, "registries");
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        List<Packet.ChunkData.SectionData> sections = new ArrayList<>(chunk.sectionCount());
        for (int sectionIndex = 0; sectionIndex < chunk.sectionCount(); sectionIndex++) {
            ChunkSection section = chunk.section(sectionIndex);
            List<BlockState> palette = section.palette();
            List<WireBlockState> wirePalette = new ArrayList<>(palette.size());
            for (BlockState state : palette) {
                RegistryKey<Block> key;
                try {
                    key = blocks.keyOfOrThrow(state.block());
                } catch (NoSuchElementException unregistered) {
                    throw new ProtocolException(
                            "Cannot encode unregistered block state " + state + " in chunk ("
                                    + chunk.chunkX() + ", " + chunk.chunkZ() + ") section "
                                    + sectionIndex, unregistered);
                }
                wirePalette.add(new WireBlockState(key.location(), state.variantIndex()));
            }
            sections.add(new Packet.ChunkData.SectionData(
                    wirePalette, section.bitsPerEntry(), section.copyPackedData()));
        }
        return new Packet.ChunkData(chunk.chunkX(), chunk.chunkZ(), minY, sections);
    }

    /** 使用本地注册表将线路区块数据包解码为新的 {@link ChunkColumn}。 */
    public static ChunkColumn decode(Packet.ChunkData data, RegistryAccess registries) throws ProtocolException {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(registries, "registries");
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        List<ChunkSection> sections = new ArrayList<>(data.sections().size());
        BlockState defaultState = null;
        for (int sectionIndex = 0; sectionIndex < data.sections().size(); sectionIndex++) {
            Packet.ChunkData.SectionData wireSection = data.sections().get(sectionIndex);
            List<BlockState> palette = new ArrayList<>(wireSection.palette().size());
            for (WireBlockState wireState : wireSection.palette()) {
                BlockState state = resolve(blocks, wireState);
                if (defaultState == null) {
                    defaultState = state;
                }
                palette.add(state);
            }
            ChunkSection section;
            try {
                section = ChunkSection.fromPacked(
                        palette, wireSection.bitsPerEntry(), wireSection.words());
            } catch (IllegalArgumentException invalid) {
                throw new ProtocolException(
                        "Invalid packed data in chunk (" + data.chunkX() + ", " + data.chunkZ()
                                + ") section " + sectionIndex + ": " + invalid.getMessage(), invalid);
            }
            sections.add(section);
        }
        if (defaultState == null) {
            throw new ProtocolException("Chunk contains no block states");
        }
        ChunkColumn column = new ChunkColumn(
                data.chunkX(), data.chunkZ(), sections.size(), defaultState);
        for (int sectionIndex = 0; sectionIndex < sections.size(); sectionIndex++) {
            column.setSection(sectionIndex, sections.get(sectionIndex));
        }
        return column;
    }

    /** 将线路方块状态解析为本地注册表状态，拒绝未知的 ID/变体。 */
    public static BlockState resolve(Registry<Block> blocks, WireBlockState wire)
            throws ProtocolException {
        Block block = blocks.get(wire.block()).orElseThrow(
                () -> new ProtocolException("Unknown block id '" + wire.block() + "'"));
        try {
            return block.state(wire.variant());
        } catch (IndexOutOfBoundsException invalid) {
            throw new ProtocolException(
                    "Block '" + wire.block() + "' has no variant " + wire.variant()
                            + " (states: " + block.states().size() + ")", invalid);
        }
    }

    /** 将本地方块状态转换为其线表示。 */
    public static WireBlockState toWire(RegistryAccess registries, BlockState state)
            throws ProtocolException {
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(state, "state");
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        RegistryKey<Block> key;
        try {
            key = blocks.keyOfOrThrow(state.block());
        } catch (NoSuchElementException unregistered) {
            throw new ProtocolException("Block state is not registered: " + state, unregistered);
        }
        ResourceLocation location = key.location();
        return new WireBlockState(location, state.variantIndex());
    }
}
