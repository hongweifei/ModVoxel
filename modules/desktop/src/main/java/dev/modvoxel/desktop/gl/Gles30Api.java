package dev.modvoxel.desktop.gl;

import org.lwjgl.opengles.GLES20;
import org.lwjgl.opengles.GLES30;

import java.nio.ByteBuffer;

/** OpenGL ES 3.0 实施 {@link GlApi}。 */
final class Gles30Api implements GlApi {

    static final Gles30Api INSTANCE = new Gles30Api();

    private Gles30Api() {
    }

    @Override
    public String versionString() {
        return GLES20.glGetString(GLES20.GL_VERSION);
    }

    @Override
    public String rendererString() {
        return GLES20.glGetString(GLES20.GL_RENDERER);
    }

    @Override
    public int maxTextureSize() {
        return GLES20.glGetInteger(GLES20.GL_MAX_TEXTURE_SIZE);
    }

    @Override
    public void enable(int capability) {
        GLES20.glEnable(capability);
    }

    @Override
    public void disable(int capability) {
        GLES20.glDisable(capability);
    }

    @Override
    public void depthMask(boolean flag) {
        GLES20.glDepthMask(flag);
    }

    @Override
    public void depthFunc(int function) {
        GLES20.glDepthFunc(function);
    }

    @Override
    public void cullFace(int mode) {
        GLES20.glCullFace(mode);
    }

    @Override
    public void frontFace(int mode) {
        GLES20.glFrontFace(mode);
    }

    @Override
    public void viewport(int x, int y, int width, int height) {
        GLES20.glViewport(x, y, width, height);
    }

    @Override
    public void clearColor(float red, float green, float blue, float alpha) {
        GLES20.glClearColor(red, green, blue, alpha);
    }

    @Override
    public void clear(int mask) {
        GLES20.glClear(mask);
    }

    @Override
    public void blendFunc(int sourceFactor, int destinationFactor) {
        GLES20.glBlendFunc(sourceFactor, destinationFactor);
    }

    @Override
    public int createShader(int type) {
        return GLES20.glCreateShader(type);
    }

    @Override
    public void shaderSource(int shader, String source) {
        GLES20.glShaderSource(shader, source);
    }

    @Override
    public void compileShader(int shader) {
        GLES20.glCompileShader(shader);
    }

    @Override
    public int getShaderi(int shader, int pname) {
        return GLES20.glGetShaderi(shader, pname);
    }

    @Override
    public String getShaderInfoLog(int shader) {
        String log = GLES20.glGetShaderInfoLog(shader);
        return log == null ? "" : log;
    }

    @Override
    public void deleteShader(int shader) {
        GLES20.glDeleteShader(shader);
    }

    @Override
    public int createProgram() {
        return GLES20.glCreateProgram();
    }

    @Override
    public void attachShader(int program, int shader) {
        GLES20.glAttachShader(program, shader);
    }

    @Override
    public void linkProgram(int program) {
        GLES20.glLinkProgram(program);
    }

    @Override
    public int getProgrami(int program, int pname) {
        return GLES20.glGetProgrami(program, pname);
    }

    @Override
    public String getProgramInfoLog(int program) {
        String log = GLES20.glGetProgramInfoLog(program);
        return log == null ? "" : log;
    }

    @Override
    public void deleteProgram(int program) {
        GLES20.glDeleteProgram(program);
    }

    @Override
    public void useProgram(int program) {
        GLES20.glUseProgram(program);
    }

    @Override
    public int getUniformLocation(int program, String name) {
        return GLES20.glGetUniformLocation(program, name);
    }

    @Override
    public void uniformMatrix4fv(int location, boolean transpose, float[] value) {
        GLES20.glUniformMatrix4fv(location, transpose, value);
    }

    @Override
    public void uniform3f(int location, float x, float y, float z) {
        GLES20.glUniform3f(location, x, y, z);
    }

    @Override
    public void uniform1i(int location, int value) {
        GLES20.glUniform1i(location, value);
    }

    @Override
    public void uniform1f(int location, float value) {
        GLES20.glUniform1f(location, value);
    }

    @Override
    public void uniform4fv(int location, float[] value) {
        GLES20.glUniform4fv(location, value);
    }

    @Override
    public int genVertexArray() {
        return GLES30.glGenVertexArrays();
    }

    @Override
    public void bindVertexArray(int vao) {
        GLES30.glBindVertexArray(vao);
    }

    @Override
    public void deleteVertexArray(int vao) {
        GLES30.glDeleteVertexArrays(vao);
    }

    @Override
    public int genBuffer() {
        return GLES20.glGenBuffers();
    }

    @Override
    public void bindBuffer(int target, int buffer) {
        GLES20.glBindBuffer(target, buffer);
    }

    @Override
    public void deleteBuffer(int buffer) {
        GLES20.glDeleteBuffers(buffer);
    }

    @Override
    public void bufferDataFloat(int target, float[] data, int usage) {
        GLES20.glBufferData(target, data, usage);
    }

    @Override
    public void bufferData(int target, ByteBuffer data, int usage) {
        GLES20.glBufferData(target, data, usage);
    }

    @Override
    public void bufferDataInt(int target, int[] data, int usage) {
        GLES20.glBufferData(target, data, usage);
    }

    @Override
    public void enableVertexAttribArray(int index) {
        GLES20.glEnableVertexAttribArray(index);
    }

    @Override
    public void vertexAttribPointer(
            int index, int size, int type, boolean normalized, int strideBytes, long offsetBytes) {
        GLES20.glVertexAttribPointer(index, size, type, normalized, strideBytes, offsetBytes);
    }

    @Override
    public int genTexture() {
        return GLES20.glGenTextures();
    }

    @Override
    public void activeTexture(int textureUnit) {
        GLES20.glActiveTexture(textureUnit);
    }

    @Override
    public void bindTexture(int target, int texture) {
        GLES20.glBindTexture(target, texture);
    }

    @Override
    public void texParameteri(int target, int pname, int value) {
        GLES20.glTexParameteri(target, pname, value);
    }

    @Override
    public void texImage2D(
            int target,
            int level,
            int internalFormat,
            int width,
            int height,
            int border,
            int format,
            int type,
            ByteBuffer pixels) {
        GLES20.glTexImage2D(target, level, internalFormat, width, height, border, format, type, pixels);
    }

    @Override
    public void texSubImage2D(
            int target,
            int level,
            int xOffset,
            int yOffset,
            int width,
            int height,
            int format,
            int type,
            ByteBuffer pixels) {
        GLES20.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, pixels);
    }

    @Override
    public void generateMipmap(int target) {
        GLES20.glGenerateMipmap(target);
    }

    @Override
    public void deleteTexture(int texture) {
        GLES20.glDeleteTextures(texture);
    }

    @Override
    public void drawElements(int mode, int count, int type, long offsetBytes) {
        GLES20.glDrawElements(mode, count, type, offsetBytes);
    }

    @Override
    public void readBuffer(int mode) {
        GLES30.glReadBuffer(mode);
    }

    @Override
    public void pixelStorei(int pname, int value) {
        GLES20.glPixelStorei(pname, value);
    }

    @Override
    public void readPixels(int x, int y, int width, int height, int format, int type, ByteBuffer pixels) {
        GLES20.glReadPixels(x, y, width, height, format, type, pixels);
    }

    @Override
    public int getError() {
        return GLES20.glGetError();
    }

    @Override
    public void finish() {
        GLES20.glFinish();
    }
}
