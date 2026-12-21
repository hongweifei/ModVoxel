package dev.modvoxel.desktop.gl;

import java.nio.ByteBuffer;

/** 共享 GL 渲染器使用的最小 OpenGL 3.3 核心/OpenGL ES 3.0 功能集。 */
public interface GlApi {

    String versionString();

    String rendererString();

    int maxTextureSize();

    void enable(int capability);

    void disable(int capability);

    void depthMask(boolean flag);

    void depthFunc(int function);

    void cullFace(int mode);

    void frontFace(int mode);

    void viewport(int x, int y, int width, int height);

    void clearColor(float red, float green, float blue, float alpha);

    void clear(int mask);

    void blendFunc(int sourceFactor, int destinationFactor);

    int createShader(int type);

    void shaderSource(int shader, String source);

    void compileShader(int shader);

    int getShaderi(int shader, int pname);

    String getShaderInfoLog(int shader);

    void deleteShader(int shader);

    int createProgram();

    void attachShader(int program, int shader);

    void linkProgram(int program);

    int getProgrami(int program, int pname);

    String getProgramInfoLog(int program);

    void deleteProgram(int program);

    void useProgram(int program);

    int getUniformLocation(int program, String name);

    void uniformMatrix4fv(int location, boolean transpose, float[] value);

    void uniform3f(int location, float x, float y, float z);

    void uniform1i(int location, int value);

    void uniform1f(int location, float value);

    void uniform4fv(int location, float[] value);

    int genVertexArray();

    void bindVertexArray(int vao);

    void deleteVertexArray(int vao);

    int genBuffer();

    void bindBuffer(int target, int buffer);

    void deleteBuffer(int buffer);

    void bufferDataFloat(int target, float[] data, int usage);

    void bufferDataInt(int target, int[] data, int usage);

    void bufferData(int target, java.nio.ByteBuffer data, int usage);

    void enableVertexAttribArray(int index);

    void vertexAttribPointer(
            int index, int size, int type, boolean normalized, int strideBytes, long offsetBytes);

    int genTexture();

    void activeTexture(int textureUnit);

    void bindTexture(int target, int texture);

    void texParameteri(int target, int pname, int value);

    void texImage2D(
            int target,
            int level,
            int internalFormat,
            int width,
            int height,
            int border,
            int format,
            int type,
            ByteBuffer pixels);

    void texSubImage2D(
            int target,
            int level,
            int xOffset,
            int yOffset,
            int width,
            int height,
            int format,
            int type,
            ByteBuffer pixels);

    void generateMipmap(int target);

    void deleteTexture(int texture);

    void drawElements(int mode, int count, int type, long offsetBytes);

    void readBuffer(int mode);

    void pixelStorei(int pname, int value);

    void readPixels(int x, int y, int width, int height, int format, int type, ByteBuffer pixels);

    int getError();

    void finish();
}
