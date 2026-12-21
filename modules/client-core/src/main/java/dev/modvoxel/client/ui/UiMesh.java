package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.render.mesh.MeshData;

import java.util.List;

/**
 * 复合 UI 覆盖网格：通过 HUD 管线绘制的实体几何图形加上随后通过文本管线绘制的每个字体图集页面一个纹理文本网格。
 */
public record UiMesh(MeshData solid, List<TextPage> textPages) {

    /** 一种字体图集页面的纹理几何图形。 */
    public record TextPage(int page, MeshData mesh) {
        public TextPage {
            if (page < 0) {
                throw new IllegalArgumentException("Text atlas page must not be negative");
            }
            java.util.Objects.requireNonNull(mesh, "mesh");
        }
    }

    public static final UiMesh EMPTY = new UiMesh(UiCanvas.EMPTY, List.of());

    public UiMesh {
        textPages = textPages == null ? List.of() : List.copyOf(textPages);
    }

    public boolean isEmpty() {
        return (solid == null || solid.indexCount() == 0) && textPages.isEmpty();
    }

    public static UiMesh of(UiCanvas canvas) {
        return new UiMesh(canvas.toMeshData(), canvas.toTextPages());
    }

    /** 文本管线布局中空文本网格模板。 */
    public static MeshData emptyTextMesh() {
        return new MeshData(TextMeshBuilder.LAYOUT, new float[0], new int[0],
                dev.modvoxel.render.mesh.PrimitiveTopology.TRIANGLES);
    }
}
