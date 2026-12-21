package dev.modvoxel.network.protocol;

import java.util.Objects;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * 用于区块有效负载的有界 zlib 压缩助手。减压会强制执行声明的未压缩长度和硬最大值，因此减压炸弹会在分配超过限制的情况下被拒绝。
 */
public final class Zlib {

    private Zlib() {
    }

    public static byte[] compress(byte[] input, int maxUncompressed) throws ProtocolException {
        Objects.requireNonNull(input, "input");
        if (input.length > maxUncompressed) {
            throw new ProtocolException(
                    "Input length " + input.length + " exceeds uncompressed limit " + maxUncompressed);
        }
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        try {
            deflater.setInput(input);
            deflater.finish();
            byte[] buffer = new byte[Math.max(64, input.length / 2 + 16)];
            byte[] output = new byte[0];
            int total = 0;
            while (!deflater.finished()) {
                int space = buffer.length;
                int written = deflater.deflate(buffer, 0, space);
                if (written == 0 && !deflater.finished()) {
                    if (deflater.needsInput()) {
                        throw new ProtocolException("Deflater needs more input before finishing");
                    }
                    throw new ProtocolException("Deflater made no progress");
                }
                if (total + written > output.length) {
                    byte[] grown = new byte[Math.max(total + written, Math.max(64, output.length * 2))];
                    System.arraycopy(output, 0, grown, 0, total);
                    output = grown;
                }
                System.arraycopy(buffer, 0, output, total, written);
                total += written;
            }
            byte[] result = new byte[total];
            System.arraycopy(output, 0, result, 0, total);
            return result;
        } finally {
            deflater.end();
        }
    }

    /**
     * 膨胀 {@code compressed}，必须恰好扩展至 {@code expectedSize} 字节，并且不得扩展超过 {@code maxUncompressed} 字节。
     */
    public static byte[] decompress(byte[] compressed, int expectedSize, int maxUncompressed)
            throws ProtocolException {
        Objects.requireNonNull(compressed, "compressed");
        if (expectedSize < 0 || expectedSize > maxUncompressed) {
            throw new ProtocolException(
                    "Declared uncompressed size " + expectedSize + " exceeds limit " + maxUncompressed);
        }
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            byte[] output = new byte[expectedSize];
            int total = 0;
            byte[] scratch = new byte[Math.min(8192, Math.max(1, expectedSize - total))];
            while (!inflater.finished()) {
                int remaining = expectedSize - total;
                if (remaining == 0) {
                    // 探测一个额外的字节以区分炸弹的精确大小输出。
                    byte[] probe = new byte[1];
                    int extra;
                    try {
                        extra = inflater.inflate(probe);
                    } catch (DataFormatException invalid) {
                        throw new ProtocolException("Invalid zlib chunk data: " + invalid.getMessage(), invalid);
                    }
                    if (extra > 0) {
                        throw new ProtocolException(
                                "Decompressed data exceeds declared size " + expectedSize
                                        + " (limit " + maxUncompressed + ")");
                    }
                    if (inflater.finished()) {
                        break;
                    }
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        throw new ProtocolException("Truncated zlib chunk data");
                    }
                    throw new ProtocolException("Zlib inflater made no progress");
                }
                int chunk = Math.min(scratch.length, remaining);
                int produced;
                try {
                    produced = inflater.inflate(output, total, chunk);
                } catch (DataFormatException invalid) {
                    throw new ProtocolException("Invalid zlib chunk data: " + invalid.getMessage(), invalid);
                }
                if (produced == 0) {
                    if (inflater.finished()) {
                        break;
                    }
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        throw new ProtocolException(
                                "Truncated zlib chunk data: inflated " + total + " of " + expectedSize + " bytes");
                    }
                    throw new ProtocolException("Zlib inflater made no progress");
                }
                total += produced;
            }
            if (!inflater.finished()) {
                throw new ProtocolException("Truncated zlib chunk data");
            }
            if (total != expectedSize) {
                throw new ProtocolException(
                        "Decompressed length " + total + " does not match declared size " + expectedSize);
            }
            if (inflater.getRemaining() != 0) {
                throw new ProtocolException(
                        "Zlib payload has " + inflater.getRemaining() + " trailing compressed byte(s)");
            }
            return output;
        } finally {
            inflater.end();
        }
    }
}
