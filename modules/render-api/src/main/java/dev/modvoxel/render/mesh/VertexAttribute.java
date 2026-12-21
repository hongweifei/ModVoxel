package dev.modvoxel.render.mesh;

import java.util.Objects;

/**
 * 一个基于浮点的顶点属性。
 *
 * @param name 属性语义，例如 {@code position}、{@code color} 或 {@code uv}
 * @param components 浮点数，以 {@code [1, 4]} 为单位
 * @param offsetFloats 从顶点开始处的浮点数偏移量
 */
public record VertexAttribute(String name, int components, int offsetFloats) {

    public VertexAttribute {
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Vertex attribute name must not be blank");
        }
        if (components < 1 || components > 4) {
            throw new IllegalArgumentException("Vertex attribute components must be in [1, 4]");
        }
        if (offsetFloats < 0) {
            throw new IllegalArgumentException("Vertex attribute offset must not be negative");
        }
    }
}
