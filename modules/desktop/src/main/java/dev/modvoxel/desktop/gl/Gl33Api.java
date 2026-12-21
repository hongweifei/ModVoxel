package dev.modvoxel.desktop.gl;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** OpenGL 3.3{@link GlApi} 的核心实现。 */
final class Gl33Api implements GlApi {

    static final Gl33Api INSTANCE = new Gl33Api();

    private Gl33Api() {
    }

    @Override
    public String versionString() {
        return GL11.glGetString(GL11.GL_VERSION);
    }

    @Override
    public String rendererString() {
        return GL11.glGetString(GL11.GL_RENDERER);
    }

    @Override
    public int maxTextureSize() {
        return GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
    }

    @Override
    public void enable(int capability) {
        GL11.glEnable(capability);
    }

    @Override
    public void disable(int capability) {
        GL11.glDisable(capability);
    }

    @Override
    public void depthMask(boolean flag) {
        GL11.glDepthMask(flag);
    }

    @Override
    public void depthFunc(int function) {
        GL11.glDepthFunc(function);
    }

    @Override
    public void cullFace(int mode) {
        GL11.glCullFace(mode);
    }

    @Override
    public void frontFace(int mode) {
        GL11.glFrontFace(mode);
    }

    @Override
    public void viewport(int x, int y, int width, int height) {
        GL11.glViewport(x, y, width, height);
    }

    @Override
    public void clearColor(float red, float green, float blue, float alpha) {
        GL11.glClearColor(red, green, blue, alpha);
    }

    @Override
    public void clear(int mask) {
        GL11.glClear(mask);
    }

    @Override
    public void blendFunc(int sourceFactor, int destinationFactor) {
        GL11.glBlendFunc(sourceFactor, destinationFactor);
    }

    @Override
    public int createShader(int type) {
        return GL20.glCreateShader(type);
    }

    @Override
    public void shaderSource(int shader, String source) {
        GL20.glShaderSource(shader, source);
    }

    @Override
    public void compileShader(int shader) {
        GL20.glCompileShader(shader);
    }

    @Override
    public int getShaderi(int shader, int pname) {
        return GL20.glGetShaderi(shader, pname);
    }

    @Override
    public String getShaderInfoLog(int shader) {
        String log = GL20.glGetShaderInfoLog(shader);
        return log == null ? "" : log;
    }

    @Override
    public void deleteShader(int shader) {
        GL20.glDeleteShader(shader);
    }

    @Override
    public int createProgram() {
        return GL20.glCreateProgram();
    }

    @Override
    public void attachShader(int program, int shader) {
        GL20.glAttachShader(program, shader);
    }

    @Override
    public void linkProgram(int program) {
        GL20.glLinkProgram(program);
    }

    @Override
    public int getProgrami(int program, int pname) {
        return GL20.glGetProgrami(program, pname);
    }

    @Override
    public String getProgramInfoLog(int program) {
        String log = GL20.glGetProgramInfoLog(program);
        return log == null ? "" : log;
    }

    @Override
    public void deleteProgram(int program) {
        GL20.glDeleteProgram(program);
    }

    @Override
    public void useProgram(int program) {
        GL20.glUseProgram(program);
    }

    @Override
    public int getUniformLocation(int program, String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    @Override
    public void uniformMatrix4fv(int location, boolean transpose, float[] value) {
        GL20.glUniformMatrix4fv(location, transpose, value);
    }

    @Override
    public void uniform3f(int location, float x, float y, float z) {
        GL20.glUniform3f(location, x, y, z);
    }

    @Override
    public void uniform1i(int location, int value) {
        GL20.glUniform1i(location, value);
    }

    @Override
    public void uniform1f(int location, float value) {
        GL20.glUniform1f(location, value);
    }

    @Override
    public void uniform4fv(int location, float[] value) {
        GL20.glUniform4fv(location, value);
    }

    @Override
    public int genVertexArray() {
        return GL30.glGenVertexArrays();
    }

    @Override
    public void bindVertexArray(int vao) {
        GL30.glBindVertexArray(vao);
    }

    @Override
    public void deleteVertexArray(int vao) {
        GL30.glDeleteVertexArrays(vao);
    }

    @Override
    public int genBuffer() {
        return GL15.glGenBuffers();
    }

    @Override
    public void bindBuffer(int target, int buffer) {
        GL15.glBindBuffer(target, buffer);
    }

    @Override
    public void deleteBuffer(int buffer) {
        GL15.glDeleteBuffers(buffer);
    }

    @Override
    public void bufferDataFloat(int target, float[] data, int usage) {
        GL15.glBufferData(target, data, usage);
    }

    @Override
    public void bufferDataInt(int target, int[] data, int usage) {
        GL15.glBufferData(target, data, usage);
    }

    @Override
    public void bufferData(int target, ByteBuffer data, int usage) {
        GL15.glBufferData(target, data, usage);
    }

    @Override
    public void enableVertexAttribArray(int index) {
        GL20.glEnableVertexAttribArray(index);
    }

    @Override
    public void vertexAttribPointer(
            int index, int size, int type, boolean normalized, int strideBytes, long offsetBytes) {
        GL20.glVertexAttribPointer(index, size, type, normalized, strideBytes, offsetBytes);
    }

    @Override
    public int genTexture() {
        return GL11.glGenTextures();
    }

    @Override
    public void activeTexture(int textureUnit) {
        GL13.glActiveTexture(textureUnit);
    }

    @Override
    public void bindTexture(int target, int texture) {
        GL11.glBindTexture(target, texture);
    }

    @Override
    public void texParameteri(int target, int pname, int value) {
        GL11.glTexParameteri(target, pname, value);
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
        GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, pixels);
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
        GL11.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, pixels);
    }

    @Override
    public void generateMipmap(int target) {
        GL30.glGenerateMipmap(target);
    }

    @Override
    public void deleteTexture(int texture) {
        GL11.glDeleteTextures(texture);
    }

    @Override
    public void drawElements(int mode, int count, int type, long offsetBytes) {
        GL11.glDrawElements(mode, count, type, offsetBytes);
    }

    @Override
    public void readBuffer(int mode) {
        GL11.glReadBuffer(mode);
    }

    @Override
    public void pixelStorei(int pname, int value) {
        GL11.glPixelStorei(pname, value);
    }

    @Override
    public void readPixels(int x, int y, int width, int height, int format, int type, ByteBuffer pixels) {
        GL11.glReadPixels(x, y, width, height, format, type, pixels);
    }

    @Override
    public int getError() {
        return GL11.glGetError();
    }

    @Override
    public void finish() {
        GL11.glFinish();
    }
}
