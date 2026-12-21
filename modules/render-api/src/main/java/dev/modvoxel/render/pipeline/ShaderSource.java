package dev.modvoxel.render.pipeline;

import java.util.Objects;

/**
 * 着色器一级源。源语言是后端定义的（例如 GLSL 或 SPIR-V 文本）；入口点名称让后端共享一个源布局。
 *
 * @param stage 管线阶段
 * @param entryPoint 入口点函数名称；非空白
 * @param source 着色器源文本；非空白
 */
public record ShaderSource(ShaderStage stage, String entryPoint, String source) {

    public ShaderSource {
        Objects.requireNonNull(stage, "stage");
        Objects.requireNonNull(entryPoint, "entryPoint");
        Objects.requireNonNull(source, "source");
        if (entryPoint.isBlank()) {
            throw new IllegalArgumentException("Shader entryPoint must not be blank");
        }
        if (source.isBlank()) {
            throw new IllegalArgumentException("Shader source must not be blank");
        }
    }
}
