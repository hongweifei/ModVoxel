package dev.modvoxel.network.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link Packet.ChunkData} 的连线编码：调色板部分被序列化、zlib 压缩，并且在写入和读取时均以 {@link Protocol#MAX_CHUNK_UNCOMPRESSED} 为界。
 */
final class ChunkWireCodec {

    private static final int MAX_CHUNK_SECTIONS = 64;
    private static final int MAX_PALETTE_SIZE = 4096;
    private static final int MAX_BITS_PER_ENTRY = 12;
    private static final int MIN_CHUNK_MIN_Y = -1_000_000;
    private static final int MAX_CHUNK_MIN_Y = 1_000_000;

    private ChunkWireCodec() {
    }

    static void write(PacketWriter writer, Packet.ChunkData chunk) throws ProtocolException {
        PacketWriter raw = new PacketWriter(1024);
        raw.writeVarInt(chunk.sections().size());
        for (Packet.ChunkData.SectionData section : chunk.sections()) {
            raw.writeVarInt(section.palette().size());
            for (WireBlockState state : section.palette()) {
                raw.writeBlockState(state);
            }
            raw.writeByte(section.bitsPerEntry());
            long[] words = section.words();
            raw.writeVarInt(words.length);
            for (long word : words) {
                raw.writeLong(word);
            }
        }
        byte[] uncompressed = raw.toByteArray();
        if (uncompressed.length > Protocol.MAX_CHUNK_UNCOMPRESSED) {
            throw new ProtocolException(
                    "Uncompressed chunk payload " + uncompressed.length + " exceeds limit "
                            + Protocol.MAX_CHUNK_UNCOMPRESSED);
        }
        byte[] compressed = Zlib.compress(uncompressed, Protocol.MAX_CHUNK_UNCOMPRESSED);
        writer.writeInt(chunk.chunkX());
        writer.writeInt(chunk.chunkZ());
        writer.writeInt(chunk.minY());
        writer.writeByte(1); // 兹库
        writer.writeVarInt(uncompressed.length);
        writer.writeVarInt(compressed.length);
        writer.writeBytes(compressed);
    }

    static Packet.ChunkData read(PacketReader reader) throws ProtocolException {
        int chunkX = reader.readInt();
        int chunkZ = reader.readInt();
        PayloadValidation.requireChunkCoordinate(chunkX, "chunkX");
        PayloadValidation.requireChunkCoordinate(chunkZ, "chunkZ");
        int minY = reader.readInt();
        if (minY < MIN_CHUNK_MIN_Y || minY > MAX_CHUNK_MIN_Y) {
            throw new ProtocolException("Chunk minY out of range: " + minY);
        }
        int compression = reader.readUnsignedByte();
        if (compression != 1) {
            throw new ProtocolException("Unsupported chunk compression method " + compression);
        }
        int uncompressedLength = reader.readVarInt();
        if (uncompressedLength < 0 || uncompressedLength > Protocol.MAX_CHUNK_UNCOMPRESSED) {
            throw new ProtocolException(
                    "Chunk uncompressed length " + uncompressedLength + " outside [0, "
                            + Protocol.MAX_CHUNK_UNCOMPRESSED + "]");
        }
        int compressedLength = reader.readVarInt();
        if (compressedLength < 0 || compressedLength > Protocol.MAX_FRAME_SIZE) {
            throw new ProtocolException(
                    "Chunk compressed length " + compressedLength + " outside [0, "
                            + Protocol.MAX_FRAME_SIZE + "]");
        }
        if (compressedLength > reader.remaining()) {
            throw new ProtocolException(
                    "Truncated chunk payload: declared " + compressedLength + " compressed bytes, only "
                            + reader.remaining() + " remaining");
        }
        byte[] compressed = reader.readBytes(compressedLength);
        byte[] uncompressed = Zlib.decompress(
                compressed, uncompressedLength, Protocol.MAX_CHUNK_UNCOMPRESSED);
        PacketReader raw = new PacketReader(uncompressed);
        int sectionCount = raw.readVarInt();
        if (sectionCount < 1 || sectionCount > MAX_CHUNK_SECTIONS) {
            throw new ProtocolException(
                    "Chunk section count " + sectionCount + " outside [1, " + MAX_CHUNK_SECTIONS + "]");
        }
        List<Packet.ChunkData.SectionData> sections = new ArrayList<>(sectionCount);
        for (int sectionIndex = 0; sectionIndex < sectionCount; sectionIndex++) {
            int paletteSize = raw.readVarInt();
            if (paletteSize < 1 || paletteSize > MAX_PALETTE_SIZE) {
                throw new ProtocolException(
                        "Section " + sectionIndex + " palette size " + paletteSize
                                + " outside [1, " + MAX_PALETTE_SIZE + "]");
            }
            List<WireBlockState> palette = new ArrayList<>(paletteSize);
            for (int entry = 0; entry < paletteSize; entry++) {
                palette.add(raw.readBlockState());
            }
            int bitsPerEntry = raw.readUnsignedByte();
            if (bitsPerEntry < 1 || bitsPerEntry > MAX_BITS_PER_ENTRY) {
                throw new ProtocolException(
                        "Section " + sectionIndex + " bitsPerEntry " + bitsPerEntry
                                + " outside [1, " + MAX_BITS_PER_ENTRY + "]");
            }
            if (paletteSize > (1 << bitsPerEntry)) {
                throw new ProtocolException(
                        "Section " + sectionIndex + " palette size " + paletteSize
                                + " exceeds capacity of " + bitsPerEntry + " bits per entry");
            }
            int wordCount = raw.readVarInt();
            int expectedWords = Packet.ChunkData.SectionData.wordCount(bitsPerEntry);
            if (wordCount != expectedWords) {
                throw new ProtocolException(
                        "Section " + sectionIndex + " packed word count " + wordCount
                                + " does not match expected " + expectedWords + " for "
                                + bitsPerEntry + " bits per entry");
            }
            long[] words = new long[wordCount];
            for (int wordIndex = 0; wordIndex < wordCount; wordIndex++) {
                words[wordIndex] = raw.readLong();
            }
            sections.add(new Packet.ChunkData.SectionData(palette, bitsPerEntry, words));
        }
        raw.requireFullyConsumed();
        return new Packet.ChunkData(chunkX, chunkZ, minY, sections);
    }
}
