package dev.modvoxel.android.render;

import android.opengl.GLES20;
import android.opengl.GLES30;

import java.nio.ByteBuffer;

/** 围绕 Android 数组/偏移样式 GLES 对象 API 的小助手。 */
 final class GlesObjects {

    private static final ThreadLocal<int[]> ID_SCRATCH = ThreadLocal.withInitial(() -> new int[1]);

    private GlesObjects() {
    }

    static int genBuffer() {
        int[] ids = ID_SCRATCH.get();
        ids[0] = 0;
        GLES20.glGenBuffers(1, ids, 0);
        return ids[0];
    }

    static void deleteBuffer(int id) {
        if (id != 0) {
            int[] ids = ID_SCRATCH.get();
            ids[0] = id;
            GLES20.glDeleteBuffers(1, ids, 0);
        }
    }

    static int genTexture() {
        int[] ids = ID_SCRATCH.get();
        ids[0] = 0;
        GLES20.glGenTextures(1, ids, 0);
        return ids[0];
    }

    static void deleteTexture(int id) {
        if (id != 0) {
            int[] ids = ID_SCRATCH.get();
            ids[0] = id;
            GLES20.glDeleteTextures(1, ids, 0);
        }
    }

    static int genVertexArray() {
        int[] ids = ID_SCRATCH.get();
        ids[0] = 0;
        GLES30.glGenVertexArrays(1, ids, 0);
        return ids[0];
    }

    static void deleteVertexArray(int id) {
        if (id != 0) {
            int[] ids = ID_SCRATCH.get();
            ids[0] = id;
            GLES30.glDeleteVertexArrays(1, ids, 0);
        }
    }

    static int getInteger(int pname) {
        int[] value = new int[1];
        GLES20.glGetIntegerv(pname, value, 0);
        return value[0];
    }

    /** 分配或重用直接浮动上传缓冲区并用 {@code data} 填充。 */
    static ByteBuffer prepareFloats(ByteBuffer reusable, float[] data) {
        return prepareFloats(reusable, data, data.length);
    }

    /** 为前 {@code floatCount} 浮动分配或重复使用直接浮动上传缓冲区。 */
    static ByteBuffer prepareFloats(ByteBuffer reusable, float[] data, int floatCount) {
        int bytes = Math.multiplyExact(floatCount, Float.BYTES);
        ByteBuffer buffer = prepare(reusable, bytes);
        buffer.asFloatBuffer().put(data, 0, floatCount);
        buffer.position(0);
        buffer.limit(bytes);
        return buffer;
    }

    /** 分配或重用直接 int upload 缓冲区并用 {@code data} 填充它。 */
    static ByteBuffer prepareInts(ByteBuffer reusable, int[] data) {
        return prepareInts(reusable, data, data.length);
    }

    /** 为前 {@code intCount} 整数分配或重用直接整数上传缓冲区。 */
    static ByteBuffer prepareInts(ByteBuffer reusable, int[] data, int intCount) {
        int bytes = Math.multiplyExact(intCount, Integer.BYTES);
        ByteBuffer buffer = prepare(reusable, bytes);
        buffer.asIntBuffer().put(data, 0, intCount);
        buffer.position(0);
        buffer.limit(bytes);
        return buffer;
    }

    private static ByteBuffer prepare(ByteBuffer reusable, int bytes) {
        ByteBuffer buffer = reusable != null && reusable.capacity() >= bytes
                ? reusable
                : ByteBuffer.allocateDirect(bytes).order(java.nio.ByteOrder.nativeOrder());
        buffer.clear();
        buffer.limit(bytes);
        return buffer;
    }

    static String glErrorName(int error) {
        return switch (error) {
            case GLES20.GL_NO_ERROR -> "GL_NO_ERROR";
            case GLES20.GL_INVALID_ENUM -> "GL_INVALID_ENUM";
            case GLES20.GL_INVALID_VALUE -> "GL_INVALID_VALUE";
            case GLES20.GL_INVALID_OPERATION -> "GL_INVALID_OPERATION";
            case GLES20.GL_INVALID_FRAMEBUFFER_OPERATION -> "GL_INVALID_FRAMEBUFFER_OPERATION";
            case GLES20.GL_OUT_OF_MEMORY -> "GL_OUT_OF_MEMORY";
            default -> "0x" + Integer.toHexString(error);
        };
    }
}
