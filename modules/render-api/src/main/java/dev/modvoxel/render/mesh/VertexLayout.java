package dev.modvoxel.render.mesh;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 不可变的交错浮点数顶点布局。
 *
 * @param floatsPerVertex 跨步在花车上
 * @param attributes 有序属性；名称独特且适合跨步
 */
public record VertexLayout(int floatsPerVertex, List<VertexAttribute> attributes) {

    /** 标准体素顶点：位置（3），rgba 颜色（4），uv（2）；步幅 9 浮动。 */
    public static final VertexLayout POSITION_COLOR_UV = new VertexLayout(
            9,
            List.of(
                    new VertexAttribute("position", 3, 0),
                    new VertexAttribute("color", 4, 3),
                    new VertexAttribute("uv", 2, 7)));

    /**
     * 体素顶点打包位置（3），法线（3），图集 uv（2）和灯光数据（4：方向阴影，天空光，方块发射，alpha）；步幅 12 浮动。
     */
    public static final VertexLayout POSITION_NORMAL_UV_LIGHT = new VertexLayout(
            12,
            List.of(
                    new VertexAttribute("position", 3, 0),
                    new VertexAttribute("normal", 3, 3),
                    new VertexAttribute("uv", 2, 6),
                    new VertexAttribute("light", 4, 8)));

    public VertexLayout {
        if (floatsPerVertex < 1 || floatsPerVertex > 32) {
            throw new IllegalArgumentException("floatsPerVertex must be in [1, 32]");
        }
        Objects.requireNonNull(attributes, "attributes");
        if (attributes.isEmpty()) {
            throw new IllegalArgumentException("VertexLayout requires at least one attribute");
        }
        List<VertexAttribute> copy = new ArrayList<>(attributes.size());
        Set<String> names = new HashSet<>();
        for (VertexAttribute attribute : attributes) {
            if (attribute == null) {
                throw new IllegalArgumentException("VertexLayout attributes must not contain null");
            }
            if (!names.add(attribute.name())) {
                throw new IllegalArgumentException("Duplicate vertex attribute name '" + attribute.name() + "'");
            }
            if (attribute.offsetFloats() + attribute.components() > floatsPerVertex) {
                throw new IllegalArgumentException(
                        "Vertex attribute '" + attribute.name() + "' extends beyond stride " + floatsPerVertex);
            }
            copy.add(attribute);
        }
        attributes = List.copyOf(copy);
    }
}
