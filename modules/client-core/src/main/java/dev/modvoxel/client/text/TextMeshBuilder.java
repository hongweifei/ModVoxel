package dev.modvoxel.client.text;

import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.Arrays;
import java.util.List;

/**
 * 以像素坐标（左上角原点，y 向下）为一种字体图集页面构建 {@code position(2)+uv(2)+color(4)} 三角形几何体。顶点在发射时转换为 NDC，并且每个四边形都会根据当前剪辑矩形进行剪辑，并按比例调整纹理坐标。实体装饰（选择、插入符号、下划线）对图集保留的白色纹理像素进行采样，以便它们可以与同一文本网格中的字形交错。
 */
public final class TextMeshBuilder {

    /** 顶点布局与文本管线共享：NDC 位置、图集 UV 和 RGBA 颜色。 */
    public static final VertexLayout LAYOUT = new VertexLayout(
            8,
            List.of(
                    new VertexAttribute("position", 2, 0),
                    new VertexAttribute("uv", 2, 2),
                    new VertexAttribute("color", 4, 4)));

    public static final MeshData EMPTY = MeshData.owned(
            LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);

    private final float width;
    private final float height;
    private float clipMinX;
    private float clipMinY;
    private float clipMaxX;
    private float clipMaxY;
    private float[] vertices = new float[8 * 32];
    private int[] indices = new int[6 * 16];
    private int vertexCount;
    private int indexCount;

    public TextMeshBuilder(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Text mesh dimensions must not be negative");
        }
        this.width = width;
        this.height = height;
        resetClip();
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    /** 将后续四边形限制为给定的像素矩形（与先前的剪辑相交，直到重置）。 */
    public void setClip(float x0, float y0, float x1, float y1) {
        clipMinX = Math.max(0.0f, Math.min(x0, x1));
        clipMinY = Math.max(0.0f, Math.min(y0, y1));
        clipMaxX = Math.min(width, Math.max(x0, x1));
        clipMaxY = Math.min(height, Math.max(y0, y1));
    }

    public void resetClip() {
        clipMinX = 0.0f;
        clipMinY = 0.0f;
        clipMaxX = width;
        clipMaxY = height;
    }

    /** 清除发出的几何图形以供重用，同时保留分配的顶点/索引容量。 */
    public void reset() {
        vertexCount = 0;
        indexCount = 0;
        resetClip();
    }

    public float clipMinX() {
        return clipMinX;
    }

    public float clipMinY() {
        return clipMinY;
    }

    public float clipMaxX() {
        return clipMaxX;
    }

    public float clipMaxY() {
        return clipMaxY;
    }

    /** 添加一个纹理字形四边形，并在裁剪下进行 UV 插值。 */
    public void addGlyph(
            float x0, float y0, float x1, float y1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a) {
        if (a <= 0.0f || x1 <= x0 || y1 <= y0 || width <= 0.0f || height <= 0.0f) {
            return;
        }
        float px0 = Math.max(clipMinX, x0);
        float py0 = Math.max(clipMinY, y0);
        float px1 = Math.min(clipMaxX, x1);
        float py1 = Math.min(clipMaxY, y1);
        if (px1 <= px0 || py1 <= py0) {
            return;
        }
        float invW = 1.0f / (x1 - x0);
        float invH = 1.0f / (y1 - y0);
        float cu0 = u0 + (u1 - u0) * ((px0 - x0) * invW);
        float cu1 = u0 + (u1 - u0) * ((px1 - x0) * invW);
        float cv0 = v0 + (v1 - v0) * ((py0 - y0) * invH);
        float cv1 = v0 + (v1 - v0) * ((py1 - y0) * invH);
        emitQuad(px0, py0, px1, py1, cu0, cv0, cu1, cv1, r, g, b, a);
    }

    /**
     * 添加从图集（页面像素 0,0 处保留的白色纹素）采样 {@code (whiteU, whiteV)} 的实心矩形。用于选择突出显示、插入符和下划线。
     */
    public void addSolid(
            float x0, float y0, float x1, float y1,
            float whiteU, float whiteV,
            float r, float g, float b, float a) {
        if (a <= 0.0f || x1 <= x0 || y1 <= y0 || width <= 0.0f || height <= 0.0f) {
            return;
        }
        float px0 = Math.max(clipMinX, Math.min(x0, x1));
        float px1 = Math.min(clipMaxX, Math.max(x0, x1));
        float py0 = Math.max(clipMinY, Math.min(y0, y1));
        float py1 = Math.min(clipMaxY, Math.max(y0, y1));
        if (px1 <= px0 || py1 <= py0) {
            return;
        }
        emitQuad(px0, py0, px1, py1, whiteU, whiteV, whiteU, whiteV, r, g, b, a);
    }

    /** 文本范围下方的水平下划线。 */
    public void addUnderline(
            float x, float y, float lineWidth, float thickness,
            float whiteU, float whiteV,
            float r, float g, float b, float a) {
        float t = Math.max(1.0f, thickness);
        float w = Math.max(1.0f, lineWidth);
        addSolid(x, y, x + w, y + t, whiteU, whiteV, r, g, b, a);
    }

    /** {@code x} 处的垂直插入插入符覆盖 {@code [y0, y1)}。 */
    public void addCaret(
            float x, float y0, float y1, float thickness,
            float whiteU, float whiteV,
            float r, float g, float b, float a) {
        float t = Math.max(1.0f, thickness);
        addSolid(x, y0, x + t, y1, whiteU, whiteV, r, g, b, a);
    }

    private void emitQuad(
            float px0, float py0, float px1, float py1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a) {
        float ndcX0 = px0 / width * 2.0f - 1.0f;
        float ndcX1 = px1 / width * 2.0f - 1.0f;
        float ndcY0 = 1.0f - py0 / height * 2.0f;
        float ndcY1 = 1.0f - py1 / height * 2.0f;
        ensureVertices(4);
        ensureIndices(6);
        int base = vertexCount;
        putVertex(ndcX0, ndcY0, u0, v0, r, g, b, a);
        putVertex(ndcX0, ndcY1, u0, v1, r, g, b, a);
        putVertex(ndcX1, ndcY1, u1, v1, r, g, b, a);
        putVertex(ndcX1, ndcY0, u1, v0, r, g, b, a);
        indices[indexCount++] = base;
        indices[indexCount++] = base + 1;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base + 3;
    }

    private void putVertex(
            float x, float y, float u, float v, float r, float g, float b, float a) {
        int offset = vertexCount * 8;
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = u;
        vertices[offset + 3] = v;
        vertices[offset + 4] = r;
        vertices[offset + 5] = g;
        vertices[offset + 6] = b;
        vertices[offset + 7] = a;
        vertexCount++;
    }

    private void ensureVertices(int extra) {
        int needed = (vertexCount + extra) * 8;
        if (needed > vertices.length) {
            vertices = Arrays.copyOf(vertices, Math.max(needed, vertices.length * 2));
        }
    }

    private void ensureIndices(int extra) {
        int needed = indexCount + extra;
        if (needed > indices.length) {
            indices = Arrays.copyOf(indices, Math.max(needed, indices.length * 2));
        }
    }

    public int vertexCount() {
        return vertexCount;
    }

    public int indexCount() {
        return indexCount;
    }

    /** 只读支持顶点数组；只有前 {@code vertexCount() * 8} 花车是活动的。 */
    public float[] vertexDataUnsafe() {
        return vertices;
    }

    /** 只读后备索引数组；仅前 {@code indexCount()} 条目处于活动状态。 */
    public int[] indexDataUnsafe() {
        return indices;
    }

    /** {@link #LAYOUT} 中的网格快照不可变。 */
    public MeshData toMeshData() {
        if (indexCount == 0) {
            return EMPTY;
        }
        return MeshData.owned(
                LAYOUT,
                Arrays.copyOf(vertices, vertexCount * 8),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }
}
