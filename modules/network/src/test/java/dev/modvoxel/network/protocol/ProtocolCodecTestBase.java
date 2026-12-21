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

abstract class ProtocolCodecTestBase {
    static final ResourceLocation AIR = ResourceLocation.parse("modvoxel.base:air");
    static final ResourceLocation STONE = ResourceLocation.parse("modvoxel.stone:stone");
    static final ResourceLocation TORCH = ResourceLocation.parse("modvoxel.workstations:torch");
    static final ResourceLocation STICK = ResourceLocation.parse("modvoxel.base:stick");
    static final String FINGERPRINT = "0123456789abcdef".repeat(4);
    static byte[] encodedString(String value) throws ProtocolException {
        PacketWriter writer = new PacketWriter();
        writer.writeString(value, 64);
        return writer.toByteArray();
    }
    static byte[] frameWithBody(WriterAction action) throws IOException {
        PacketWriter body = new PacketWriter();
        action.write(body);
        return prefix(body.toByteArray());
    }

    static byte[] chunkFrame(
            int chunkX,
            int chunkZ,
            int minY,
            int method,
            int declaredUncompressed,
            byte[] compressed) throws IOException {
        PacketWriter body = new PacketWriter();
        body.writeVarInt(PacketIds.CHUNK_DATA);
        body.writeInt(chunkX);
        body.writeInt(chunkZ);
        body.writeInt(minY);
        body.writeByte(method);
        body.writeVarInt(declaredUncompressed);
        body.writeVarInt(compressed.length);
        body.writeBytes(compressed);
        return prefix(body.toByteArray());
    }

    static byte[] prefix(byte[] body) {
        byte[] frame = new byte[4 + body.length];
        frame[0] = (byte) (body.length >>> 24);
        frame[1] = (byte) (body.length >>> 16);
        frame[2] = (byte) (body.length >>> 8);
        frame[3] = (byte) body.length;
        System.arraycopy(body, 0, frame, 4, body.length);
        return frame;
    }

    @FunctionalInterface
    interface WriterAction {
        void write(PacketWriter writer) throws IOException;
    }
}
