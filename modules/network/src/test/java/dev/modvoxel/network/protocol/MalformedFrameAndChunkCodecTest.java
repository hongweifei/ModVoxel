package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MalformedFrameAndChunkCodecTest extends ProtocolCodecTestBase {
    @Test
    void frameStreamCompressionAndChunkValidation() throws Exception {
        frameDecodingRejectsMalformedTruncatedOversizedAndTrailingData();
        streamFramesRoundTripAndReportCleanEof();
        zlibRoundTripsAndRejectsBombsAndMalformedStreams();
        chunkPacketRejectsBombsBadSectionsAndUnsupportedCompression();
    }

    private void frameDecodingRejectsMalformedTruncatedOversizedAndTrailingData() throws Exception {
        byte[] valid = PacketCodec.encodeFrame(new Packet.StatusRequest());
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(new byte[0]));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(new byte[] {0, 0, 0}));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(new byte[] {0, 0, 0, 0}));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF}));

        // 在分配主体之前，过大的声明长度必须失败。
        byte[] oversizedHeader = new byte[4];
        int tooBig = Protocol.MAX_FRAME_SIZE + 1;
        oversizedHeader[0] = (byte) (tooBig >>> 24);
        oversizedHeader[1] = (byte) (tooBig >>> 16);
        oversizedHeader[2] = (byte) (tooBig >>> 8);
        oversizedHeader[3] = (byte) tooBig;
        ProtocolException oversized = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(oversizedHeader));
        assertTrue(oversized.getMessage().contains("exceeds maximum"));
        assertThrows(ProtocolException.class, () -> PacketCodec.readFrame(
                new DataInputStream(new ByteArrayInputStream(oversizedHeader))));

        byte[] truncatedBody = new byte[4 + valid.length - 5];
        System.arraycopy(valid, 0, truncatedBody, 0, truncatedBody.length);
        ProtocolException truncated = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(truncatedBody));
        assertTrue(truncated.getMessage().contains("Truncated frame body"));
        assertThrows(ProtocolException.class, () -> PacketCodec.readFrame(
                new DataInputStream(new ByteArrayInputStream(truncatedBody))));

        byte[] trailing = new byte[valid.length + 1];
        System.arraycopy(valid, 0, trailing, 0, valid.length);
        ProtocolException trailingFailure = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(trailing));
        assertTrue(trailingFailure.getMessage().contains("trailing"));

        // 未知数据包 id 和负载尾随字节。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> writer.writeVarInt(0x7F))));
        ProtocolException payloadTrailing = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.STATUS_REQUEST);
                    writer.writeByte(0);
                })));
        assertTrue(payloadTrailing.getMessage().contains("trailing"));

        // 从流中截断的标头。
        ProtocolException shortHeader = assertThrows(ProtocolException.class, () -> PacketCodec.readFrame(
                new DataInputStream(new ByteArrayInputStream(new byte[] {0, 0}))));
        assertTrue(shortHeader.getMessage().contains("Truncated frame header"));

        // 你好中的坏魔法。
        ProtocolException badMagic = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.HELLO);
                    writer.writeInt(0xDEADBEEF);
                    writer.writeVarInt(Protocol.VERSION);
                    writer.writeString("alice", 64);
                    writer.writeString(FINGERPRINT, 64);
                })));
        assertTrue(badMagic.getMessage().contains("magic"));

        // 线上的非有限运动。
        ProtocolException nonFinite = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.CLIENT_MOVE);
                    writer.writeDouble(Double.NaN);
                    writer.writeDouble(0);
                    writer.writeDouble(0);
                    writer.writeFloat(0);
                    writer.writeFloat(0);
                })));
        assertTrue(nonFinite.getMessage().contains("finite"));

        // 无效的 varint 数据包 id。
        ProtocolException badVarInt = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    for (int index = 0; index < 5; index++) {
                        writer.writeByte(0x80);
                    }
                })));
        assertTrue(badVarInt.getMessage().contains("VarInt"));

        // 区块请求超出协议坐标限制。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CHUNK_REQUEST);
            writer.writeInt(Protocol.MAX_CHUNK_COORDINATE + 1);
            writer.writeInt(0);
        })));
    }

    private void streamFramesRoundTripAndReportCleanEof() throws Exception {
        Packet first = new Packet.ChatSend("one");
        Packet second = new Packet.KeepaliveResponse(99L);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(buffer);
        PacketCodec.writeFrame(output, first);
        PacketCodec.writeFrame(output, second);
        output.flush();
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(buffer.toByteArray()));
        assertEquals(first, PacketCodec.readFrame(input));
        assertEquals(second, PacketCodec.readFrame(input));
        assertNull(PacketCodec.readFrame(input));

        // 流中截断的身体。
        byte[] frame = PacketCodec.encodeFrame(new Packet.ChatSend("two"));
        byte[] cut = new byte[frame.length - 1];
        System.arraycopy(frame, 0, cut, 0, cut.length);
        ProtocolException truncated = assertThrows(ProtocolException.class,
                () -> PacketCodec.readFrame(new DataInputStream(new ByteArrayInputStream(cut))));
        assertTrue(truncated.getMessage().contains("Truncated frame body"));
    }

    // ---------------------------------------------------------------- 区块压缩限制

    private void zlibRoundTripsAndRejectsBombsAndMalformedStreams() throws Exception {
        byte[] source = new byte[20_000];
        for (int index = 0; index < source.length; index++) {
            source[index] = (byte) (index * 31);
        }
        byte[] compressed = Zlib.compress(source, Protocol.MAX_CHUNK_UNCOMPRESSED);
        assertArrayEquals(source, Zlib.decompress(compressed, source.length, Protocol.MAX_CHUNK_UNCOMPRESSED));

        byte[] zeros = new byte[50_000];
        byte[] zeroCompressed = Zlib.compress(zeros, Protocol.MAX_CHUNK_UNCOMPRESSED);
        ProtocolException bombDeclared = assertThrows(ProtocolException.class,
                () -> Zlib.decompress(zeroCompressed, 100, Protocol.MAX_CHUNK_UNCOMPRESSED));
        assertTrue(bombDeclared.getMessage().contains("exceeds declared size")
                || bombDeclared.getMessage().contains("does not match"));
        ProtocolException bombLimit = assertThrows(ProtocolException.class,
                () -> Zlib.decompress(zeroCompressed, Protocol.MAX_CHUNK_UNCOMPRESSED + 1, Protocol.MAX_CHUNK_UNCOMPRESSED));
        assertTrue(bombLimit.getMessage().contains("limit"));
        ProtocolException truncated = assertThrows(ProtocolException.class,
                () -> Zlib.decompress(new byte[] {0x78, 0x01, 0x00}, 100, Protocol.MAX_CHUNK_UNCOMPRESSED));
        assertTrue(truncated.getMessage().contains("zlib"));
        byte[] trailing = new byte[zeroCompressed.length + 1];
        System.arraycopy(zeroCompressed, 0, trailing, 0, zeroCompressed.length);
        trailing[trailing.length - 1] = 7;
        ProtocolException trailingFailure = assertThrows(ProtocolException.class,
                () -> Zlib.decompress(trailing, zeros.length, Protocol.MAX_CHUNK_UNCOMPRESSED));
        assertTrue(trailingFailure.getMessage().contains("trailing"));
    }

    private void chunkPacketRejectsBombsBadSectionsAndUnsupportedCompression() throws Exception {
        // 减压炸弹：微小的水流膨胀远远超过其宣称的长度。
        byte[] zeros = new byte[100_000];
        byte[] compressedZeros = Zlib.compress(zeros, Protocol.MAX_CHUNK_UNCOMPRESSED);
        byte[] bombFrame = chunkFrame(0, 0, -64, 1, 128, compressedZeros);
        ProtocolException bomb = assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(bombFrame));
        assertTrue(bomb.getMessage().contains("exceeds declared size") || bomb.getMessage().contains("does not match"));

        // 声明的未压缩长度高于硬 4 MiB 限制，在充气前将被拒绝。
        byte[] oversizedFrame = chunkFrame(0, 0, -64, 1, Protocol.MAX_CHUNK_UNCOMPRESSED + 1, new byte[0]);
        ProtocolException oversized = assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(oversizedFrame));
        assertTrue(oversized.getMessage().contains("uncompressed length"));

        // 不支持的压缩方法。
        byte[] badMethod = chunkFrame(0, 0, -64, 0, 1, new byte[0]);
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(badMethod));

        // 格式错误的未压缩部分数据：调色板大小为零。
        PacketWriter invalidRaw = new PacketWriter();
        invalidRaw.writeVarInt(1);
        invalidRaw.writeVarInt(0);
        byte[] invalidFrame = chunkFrame(0, 0, -64, 1, invalidRaw.size(),
                Zlib.compress(invalidRaw.toByteArray(), Protocol.MAX_CHUNK_UNCOMPRESSED));
        ProtocolException paletteFailure = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(invalidFrame));
        assertTrue(paletteFailure.getMessage().contains("palette size"));

        // 打包字数必须与位宽匹配。
        PacketWriter wrongWords = new PacketWriter();
        wrongWords.writeVarInt(1);
        wrongWords.writeVarInt(1);
        wrongWords.writeResourceLocation(AIR);
        wrongWords.writeVarInt(0);
        wrongWords.writeByte(1);
        wrongWords.writeVarInt(1);
        wrongWords.writeLong(0);
        byte[] wrongWordsFrame = chunkFrame(0, 0, -64, 1, wrongWords.size(),
                Zlib.compress(wrongWords.toByteArray(), Protocol.MAX_CHUNK_UNCOMPRESSED));
        ProtocolException wordFailure = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(wrongWordsFrame));
        assertTrue(wordFailure.getMessage().contains("word count"));

        // 有效节列表后面的尾随字节。
        PacketWriter trailingRaw = new PacketWriter();
        trailingRaw.writeVarInt(1);
        trailingRaw.writeVarInt(1);
        trailingRaw.writeResourceLocation(AIR);
        trailingRaw.writeVarInt(0);
        trailingRaw.writeByte(1);
        int words = Packet.ChunkData.SectionData.wordCount(1);
        trailingRaw.writeVarInt(words);
        for (int index = 0; index < words; index++) {
            trailingRaw.writeLong(0);
        }
        trailingRaw.writeByte(0x55);
        byte[] trailingFrame = chunkFrame(0, 0, -64, 1, trailingRaw.size(),
                Zlib.compress(trailingRaw.toByteArray(), Protocol.MAX_CHUNK_UNCOMPRESSED));
        ProtocolException trailingFailure = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(trailingFrame));
        assertTrue(trailingFailure.getMessage().contains("trailing"));
    }


}
