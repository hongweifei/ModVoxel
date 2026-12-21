package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 像素空间 2D 叠加构建器发出与 HUD 相同的 {@code position(2)+rgba(4)} 顶点布局，因此平台 FrameSessions 可以通过现有的 HUD 管线进行绘制。支持剪辑。
 */
public final class UiCanvas {

    /** 顶点布局与 HUD 共享：2D NDC 位置加上 RGBA 颜色。 */
    public static final VertexLayout LAYOUT = new VertexLayout(
            6,
            List.of(
                    new VertexAttribute("position", 2, 0),
                    new VertexAttribute("color", 4, 2)));

    /** 与 UI 帧共享空的网格，没有任何可绘制的内容。 */
    public static final MeshData EMPTY = MeshData.owned(
            LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);

    private final float width;
    private final float height;
    private float clipMinX;
    private float clipMinY;
    private float clipMaxX;
    private float clipMaxY;
    private float[] textOcclusions = new float[0];
    private int textOcclusionCount;
    private float[] vertices = new float[6 * 6 * 32];
    private int[] indices = new int[6 * 16];
    private int vertexCount;
    private int indexCount;
    private TextMeshBuilder[] textBuilders = new TextMeshBuilder[0];
    private float[] circleX = new float[0];
    private float[] circleY = new float[0];
    private float[] circleClipX = new float[0];
    private float[] circleClipY = new float[0];
    private float[] pathOuterX = new float[0];
    private float[] pathOuterY = new float[0];
    private float[] pathInnerX = new float[0];
    private float[] pathInnerY = new float[0];
    private float[] quadX = new float[4];
    private float[] quadY = new float[4];
    private float[] convexInX = new float[0];
    private float[] convexInY = new float[0];
    private float[] convexOutX = new float[0];
    private float[] convexOutY = new float[0];

    public UiCanvas(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Canvas dimensions must not be negative");
        }
        this.width = width;
        this.height = height;
        this.clipMinX = 0.0f;
        this.clipMinY = 0.0f;
        this.clipMaxX = width;
        this.clipMaxY = height;
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    /** 将后续绘制限制为当前剪辑和提供的矩形的交集。 */
    public void pushClip(float x0, float y0, float x1, float y1) {
        clipMinX = Math.max(clipMinX, Math.min(x0, x1));
        clipMinY = Math.max(clipMinY, Math.min(y0, y1));
        clipMaxX = Math.min(clipMaxX, Math.max(x0, x1));
        clipMaxY = Math.min(clipMaxY, Math.max(y0, y1));
    }

    /** 恢复整个画布剪辑。 */
    public void resetClip() {
        clipMinX = 0.0f;
        clipMinY = 0.0f;
        clipMaxX = width;
        clipMaxY = height;
    }

    /**
     * 清除画布以供重用，而不释放顶点/索引容量或文本页面构建器。在此调用之后，剪辑将变为全画布，并且所有先前发出的几何体都消失了。
     */
    public void reset() {
        vertexCount = 0;
        indexCount = 0;
        resetClip();
        clearTextOcclusion();
        for (TextMeshBuilder builder : textBuilders) {
            if (builder != null) {
                builder.reset();
            }
        }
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

    /**
     * 设置一个帧缓冲区空间矩形，必须排除随后发出的文本四边形。纯文本-网格基元不受影响；{@code UiHostPainter} 使用此功能，因此不透明的弹出面板隐藏了底层界面文本，否则批处理文本管线会在实体几何图形之后绘制。
     */
    public void setTextOcclusion(float x0, float y0, float x1, float y1) {
        textOcclusionCount = 0;
        addTextOcclusion(x0, y0, x1, y1);
    }

    /** 追加一个帧缓冲区空间遮挡矩形；后续文本四边形该区域内的部分会被分割剔除。 */
    public void addTextOcclusion(float x0, float y0, float x1, float y1) {
        float minX = Math.min(x0, x1);
        float minY = Math.min(y0, y1);
        float maxX = Math.max(x0, x1);
        float maxY = Math.max(y0, y1);
        if (maxX <= minX || maxY <= minY) {
            return;
        }
        if (textOcclusionCount * 4 + 4 > textOcclusions.length) {
            textOcclusions = Arrays.copyOf(textOcclusions,
                    Math.max(16, Math.max(textOcclusionCount + 1, textOcclusions.length) * 2));
        }
        int offset = textOcclusionCount * 4;
        textOcclusions[offset] = minX;
        textOcclusions[offset + 1] = minY;
        textOcclusions[offset + 2] = maxX;
        textOcclusions[offset + 3] = maxY;
        textOcclusionCount++;
    }

    /** 移除最近追加的遮挡矩形。 */
    public void removeLastTextOcclusion() {
        if (textOcclusionCount > 0) {
            textOcclusionCount--;
        }
    }

    public void clearTextOcclusion() {
        textOcclusionCount = 0;
    }

    public boolean hasTextOcclusion() {
        return textOcclusionCount > 0;
    }

    public int textOcclusionCount() {
        return textOcclusionCount;
    }

    public float textOcclusionMinX(int index) {
        return textOcclusions[index * 4];
    }

    public float textOcclusionMinY(int index) {
        return textOcclusions[index * 4 + 1];
    }

    public float textOcclusionMaxX(int index) {
        return textOcclusions[index * 4 + 2];
    }

    public float textOcclusionMaxY(int index) {
        return textOcclusions[index * 4 + 3];
    }

    public float textOcclusionMinX() {
        return textOcclusionCount > 0 ? textOcclusions[0] : 0.0f;
    }

    public float textOcclusionMinY() {
        return textOcclusionCount > 0 ? textOcclusions[1] : 0.0f;
    }

    public float textOcclusionMaxX() {
        return textOcclusionCount > 0 ? textOcclusions[2] : 0.0f;
    }

    public float textOcclusionMaxY() {
        return textOcclusionCount > 0 ? textOcclusions[3] : 0.0f;
    }

    /**
     * 返回一个字体图集页面的文本网格构建器，并延迟创建它。构建者共享此画布的尺寸，但保留独立的剪辑状态；{@code TextRenderer} 在每次绘制之前复制画布剪辑。
     */
    public TextMeshBuilder textBuilder(int page) {
        if (page < 0) {
            throw new IllegalArgumentException("Atlas page must not be negative: " + page);
        }
        if (page >= textBuilders.length) {
            TextMeshBuilder[] grown = Arrays.copyOf(textBuilders, Math.max(page + 1, textBuilders.length * 2));
            textBuilders = grown;
        }
        TextMeshBuilder builder = textBuilders[page];
        if (builder == null) {
            builder = new TextMeshBuilder((int) Math.ceil(width), (int) Math.ceil(height));
            builder.setClip(clipMinX, clipMinY, clipMaxX, clipMaxY);
            textBuilders[page] = builder;
        }
        return builder;
    }

    /** 当至少发出一个文本四边形时为真。 */
    public boolean hasText() {
        for (TextMeshBuilder builder : textBuilders) {
            if (builder != null && builder.indexCount() > 0) {
                return true;
            }
        }
        return false;
    }

    /** 具有几何形状的页面的不可变文本网格，按图集页面索引排序。 */
    public List<MeshData> toTextMeshes() {
        List<MeshData> meshes = new ArrayList<>();
        for (TextMeshBuilder builder : textBuilders) {
            if (builder != null && builder.indexCount() > 0) {
                meshes.add(builder.toMeshData());
            }
        }
        return List.copyOf(meshes);
    }

    /** 不可变的文本页面，并保留其图集页面索引。 */
    public List<UiMesh.TextPage> toTextPages() {
        List<UiMesh.TextPage> pages = new ArrayList<>();
        for (int page = 0; page < textBuilders.length; page++) {
            TextMeshBuilder builder = textBuilders[page];
            if (builder != null && builder.indexCount() > 0) {
                pages.add(new UiMesh.TextPage(page, builder.toMeshData()));
            }
        }
        return List.copyOf(pages);
    }

    public void fillRect(float x0, float y0, float x1, float y1, int rgb, float alpha) {
        fillRect(x0, y0, x1, y1, red(rgb), green(rgb), blue(rgb), alpha);
    }

    public void fillRect(float x0, float y0, float x1, float y1,
            float r, float g, float b, float a) {
        if (width <= 0.0f || height <= 0.0f || a <= 0.0f) {
            return;
        }
        float px0 = Math.max(clipMinX, Math.min(x0, x1));
        float px1 = Math.min(clipMaxX, Math.max(x0, x1));
        float py0 = Math.max(clipMinY, Math.min(y0, y1));
        float py1 = Math.min(clipMaxY, Math.max(y0, y1));
        if (px1 <= px0 || py1 <= py0) {
            return;
        }
        float ndcX0 = px0 / width * 2.0f - 1.0f;
        float ndcX1 = px1 / width * 2.0f - 1.0f;
        float ndcY0 = 1.0f - py0 / height * 2.0f;
        float ndcY1 = 1.0f - py1 / height * 2.0f;
        ensureVertices(4);
        ensureIndices(6);
        int base = vertexCount;
        putVertex(ndcX0, ndcY0, r, g, b, a);
        putVertex(ndcX0, ndcY1, r, g, b, a);
        putVertex(ndcX1, ndcY1, r, g, b, a);
        putVertex(ndcX1, ndcY0, r, g, b, a);
        indices[indexCount++] = base;
        indices[indexCount++] = base + 1;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base + 3;
    }

    public void strokeRect(float x0, float y0, float x1, float y1, float thickness,
            int rgb, float alpha) {
        float t = Math.max(0.0f, Math.min(thickness, Math.min(Math.abs(x1 - x0), Math.abs(y1 - y0)) * 0.5f));
        if (t <= 0.0f) {
            return;
        }
        fillRect(x0, y0, x1, y0 + t, rgb, alpha);
        fillRect(x0, y1 - t, x1, y1, rgb, alpha);
        fillRect(x0, y0 + t, x0 + t, y1 - t, rgb, alpha);
        fillRect(x1 - t, y0 + t, x1, y1 - t, rgb, alpha);
    }

    public void fillTriangle(float x0, float y0, float x1, float y1, float x2, float y2,
            int rgb, float alpha) {
        if (alpha <= 0.0f) {
            return;
        }
        float r = red(rgb);
        float g = green(rgb);
        float b = blue(rgb);
        ensureVertices(3);
        ensureIndices(3);
        int base = vertexCount;
        putVertex(ndcX(x0), ndcY(y0), r, g, b, alpha);
        putVertex(ndcX(x1), ndcY(y1), r, g, b, alpha);
        putVertex(ndcX(x2), ndcY(y2), r, g, b, alpha);
        indices[indexCount++] = base;
        indices[indexCount++] = base + 1;
        indices[indexCount++] = base + 2;
    }

    public void fillCircle(float centerX, float centerY, float radius, int rgb, float alpha, int segments) {
        if (radius <= 0.0f || alpha <= 0.0f || segments < 3 || width <= 0.0f || height <= 0.0f) {
            return;
        }
        if (clipMaxX <= clipMinX || clipMaxY <= clipMinY) {
            return;
        }
        float minX = centerX - radius;
        float maxX = centerX + radius;
        float minY = centerY - radius;
        float maxY = centerY + radius;
        if (maxX <= clipMinX || minX >= clipMaxX || maxY <= clipMinY || minY >= clipMaxY) {
            return;
        }
        float r = red(rgb);
        float g = green(rgb);
        float b = blue(rgb);
        if (minX >= clipMinX && maxX <= clipMaxX && minY >= clipMinY && maxY <= clipMaxY) {
            ensureVertices(segments + 1);
            ensureIndices(segments * 3);
            int base = vertexCount;
            putVertex(ndcX(centerX), ndcY(centerY), r, g, b, alpha);
            for (int index = 0; index < segments; index++) {
                double angle = Math.PI * 2.0 * index / segments;
                putVertex(ndcX(centerX + (float) Math.cos(angle) * radius),
                        ndcY(centerY + (float) Math.sin(angle) * radius), r, g, b, alpha);
            }
            for (int index = 0; index < segments; index++) {
                indices[indexCount++] = base;
                indices[indexCount++] = base + 1 + index;
                indices[indexCount++] = base + 1 + (index + 1) % segments;
            }
            return;
        }
        ensureCircleScratch(segments);
        for (int index = 0; index < segments; index++) {
            double angle = Math.PI * 2.0 * index / segments;
            circleX[index] = centerX + (float) Math.cos(angle) * radius;
            circleY[index] = centerY + (float) Math.sin(angle) * radius;
        }
        float[] inX = circleX;
        float[] inY = circleY;
        float[] outX = circleClipX;
        float[] outY = circleClipY;
        int count = segments;
        count = clipCircleEdge(inX, inY, count, outX, outY, true, clipMinX, true);
        float[] swapX = inX; inX = outX; outX = swapX;
        float[] swapY = inY; inY = outY; outY = swapY;
        count = clipCircleEdge(inX, inY, count, outX, outY, true, clipMaxX, false);
        swapX = inX; inX = outX; outX = swapX;
        swapY = inY; inY = outY; outY = swapY;
        count = clipCircleEdge(inX, inY, count, outX, outY, false, clipMinY, true);
        swapX = inX; inX = outX; outX = swapX;
        swapY = inY; inY = outY; outY = swapY;
        count = clipCircleEdge(inX, inY, count, outX, outY, false, clipMaxY, false);
        inX = outX;
        inY = outY;
        if (count < 3) {
            return;
        }
        ensureVertices(count);
        ensureIndices((count - 2) * 3);
        int base = vertexCount;
        for (int index = 0; index < count; index++) {
            putVertex(ndcX(inX[index]), ndcY(inY[index]), r, g, b, alpha);
        }
        for (int index = 1; index + 1 < count; index++) {
            indices[indexCount++] = base;
            indices[indexCount++] = base + index;
            indices[indexCount++] = base + index + 1;
        }
    }

    /**
     * 将圆角矩形填充为一个凸多边形，因此半透明填充永远不会在角盘或侧板处进行双重复合。坐标和半径是物理像素。
     */
    public void fillRoundedRect(float x0, float y0, float x1, float y1, float radius,
            int rgb, float alpha) {
        if (alpha <= 0.0f) {
            return;
        }
        if (x0 > x1) {
            float swap = x0;
            x0 = x1;
            x1 = swap;
        }
        if (y0 > y1) {
            float swap = y0;
            y0 = y1;
            y1 = swap;
        }
        float width = x1 - x0;
        float height = y1 - y0;
        if (width <= 0.0f || height <= 0.0f) {
            return;
        }
        float r = Math.max(0.0f, Math.min(radius, Math.min(width, height) * 0.5f));
        if (r <= 0.5f) {
            fillRect(x0, y0, x1, y1, rgb, alpha);
            return;
        }
        int segments = cornerSegments(r);
        int count = 4 * (segments + 1);
        ensureRoundedPathScratch(count);
        int built = buildRoundedPath(x0, y0, x1, y1, r, segments, pathOuterX, pathOuterY);
        fillConvexClipped(pathOuterX, pathOuterY, built, rgb, alpha);
    }

    /**
     * 将圆角矩形描画为外部边界和插入内部边界之间的单个非重叠环。坐标、半径和厚度是物理像素。
     */
    public void strokeRoundedRect(float x0, float y0, float x1, float y1, float radius,
            float thickness, int rgb, float alpha) {
        if (alpha <= 0.0f || thickness <= 0.0f) {
            return;
        }
        if (x0 > x1) {
            float swap = x0;
            x0 = x1;
            x1 = swap;
        }
        if (y0 > y1) {
            float swap = y0;
            y0 = y1;
            y1 = swap;
        }
        float width = x1 - x0;
        float height = y1 - y0;
        if (width <= 0.0f || height <= 0.0f) {
            return;
        }
        float t = Math.min(thickness, Math.min(width, height) * 0.5f);
        float r = Math.max(0.0f, Math.min(radius, Math.min(width, height) * 0.5f));
        if (r <= 0.5f) {
            strokeRect(x0, y0, x1, y1, t, rgb, alpha);
            return;
        }
        int segments = cornerSegments(r);
        int count = 4 * (segments + 1);
        ensureRoundedPathScratch(count);
        int built = buildRoundedPath(x0, y0, x1, y1, r, segments, pathOuterX, pathOuterY);
        float innerRadius = Math.max(0.0f, r - t);
        int innerBuilt = buildRoundedPath(x0 + t, y0 + t, x1 - t, y1 - t, innerRadius, segments,
                pathInnerX, pathInnerY);
        if (innerBuilt != built) {
            return;
        }
        for (int index = 0; index < built; index++) {
            int next = (index + 1) % built;
            quadX[0] = pathOuterX[index];
            quadY[0] = pathOuterY[index];
            quadX[1] = pathOuterX[next];
            quadY[1] = pathOuterY[next];
            quadX[2] = pathInnerX[next];
            quadY[2] = pathInnerY[next];
            quadX[3] = pathInnerX[index];
            quadY[3] = pathInnerY[index];
            fillConvexClipped(quadX, quadY, 4, rgb, alpha);
        }
    }

    private static int cornerSegments(float radiusPx) {
        return Math.max(4, Math.min(8, (int) Math.ceil(radiusPx)));
    }

    private static int buildRoundedPath(float x0, float y0, float x1, float y1, float radius,
            int segments, float[] xs, float[] ys) {
        int index = 0;
        index = appendArc(xs, ys, index, x0 + radius, y0 + radius, radius,
                Math.PI, Math.PI * 1.5, segments);
        index = appendArc(xs, ys, index, x1 - radius, y0 + radius, radius,
                Math.PI * 1.5, Math.PI * 2.0, segments);
        index = appendArc(xs, ys, index, x1 - radius, y1 - radius, radius,
                0.0, Math.PI * 0.5, segments);
        index = appendArc(xs, ys, index, x0 + radius, y1 - radius, radius,
                Math.PI * 0.5, Math.PI, segments);
        return index;
    }

    private static int appendArc(float[] xs, float[] ys, int offset, float centerX, float centerY,
            float radius, double startAngle, double endAngle, int segments) {
        int written = offset;
        for (int step = 0; step <= segments; step++) {
            double angle = startAngle + (endAngle - startAngle) * step / segments;
            xs[written] = centerX + (float) Math.cos(angle) * radius;
            ys[written] = centerY + (float) Math.sin(angle) * radius;
            written++;
        }
        return written;
    }

    private void ensureRoundedPathScratch(int needed) {
        if (pathOuterX.length < needed) {
            int capacity = Math.max(needed, pathOuterX.length * 2);
            pathOuterX = new float[capacity];
            pathOuterY = new float[capacity];
            pathInnerX = new float[capacity];
            pathInnerY = new float[capacity];
        }
    }

    private void ensureConvexScratch(int count) {
        int needed = count * 4 + 8;
        if (convexInX.length < needed) {
            int capacity = Math.max(needed, convexInX.length * 2);
            convexInX = new float[capacity];
            convexInY = new float[capacity];
            convexOutX = new float[capacity];
            convexOutY = new float[capacity];
        }
    }

    private void fillConvexClipped(float[] sourceX, float[] sourceY, int count, int rgb, float alpha) {
        if (count < 3 || alpha <= 0.0f || clipMaxX <= clipMinX || clipMaxY <= clipMinY) {
            return;
        }
        ensureConvexScratch(count);
        System.arraycopy(sourceX, 0, convexInX, 0, count);
        System.arraycopy(sourceY, 0, convexInY, 0, count);
        float[] inX = convexInX;
        float[] inY = convexInY;
        float[] outX = convexOutX;
        float[] outY = convexOutY;
        int n = count;
        n = clipCircleEdge(inX, inY, n, outX, outY, true, clipMinX, true);
        float[] swapX = inX; inX = outX; outX = swapX;
        float[] swapY = inY; inY = outY; outY = swapY;
        n = clipCircleEdge(inX, inY, n, outX, outY, true, clipMaxX, false);
        swapX = inX; inX = outX; outX = swapX;
        swapY = inY; inY = outY; outY = swapY;
        n = clipCircleEdge(inX, inY, n, outX, outY, false, clipMinY, true);
        swapX = inX; inX = outX; outX = swapX;
        swapY = inY; inY = outY; outY = swapY;
        n = clipCircleEdge(inX, inY, n, outX, outY, false, clipMaxY, false);
        inX = outX;
        inY = outY;
        if (n < 3) {
            return;
        }
        float r = red(rgb);
        float g = green(rgb);
        float b = blue(rgb);
        ensureVertices(n);
        ensureIndices((n - 2) * 3);
        int base = vertexCount;
        for (int index = 0; index < n; index++) {
            putVertex(ndcX(inX[index]), ndcY(inY[index]), r, g, b, alpha);
        }
        for (int index = 1; index + 1 < n; index++) {
            indices[indexCount++] = base;
            indices[indexCount++] = base + index;
            indices[indexCount++] = base + index + 1;
        }
    }

    private void ensureCircleScratch(int segments) {
        int needed = segments * 4 + 8;
        if (circleX.length < needed) {
            circleX = new float[needed];
            circleY = new float[needed];
            circleClipX = new float[needed];
            circleClipY = new float[needed];
        }
    }

    private static int clipCircleEdge(float[] xs, float[] ys, int count, float[] outX, float[] outY,
            boolean clipX, float edge, boolean keepGreater) {
        if (count == 0) {
            return 0;
        }
        int written = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            float ai = clipX ? xs[i] : ys[i];
            float aj = clipX ? xs[j] : ys[j];
            boolean aIn = keepGreater ? ai >= edge : ai <= edge;
            boolean bIn = keepGreater ? aj >= edge : aj <= edge;
            if (aIn) {
                outX[written] = xs[i];
                outY[written] = ys[i];
                written++;
            }
            if (aIn != bIn) {
                float t = (edge - ai) / (aj - ai);
                outX[written] = xs[i] + t * (xs[j] - xs[i]);
                outY[written] = ys[i] + t * (ys[j] - ys[i]);
                written++;
            }
        }
        return written;
    }

    private float ndcX(float x) {
        return x / width * 2.0f - 1.0f;
    }

    private float ndcY(float y) {
        return 1.0f - y / height * 2.0f;
    }

    public int vertexCount() {
        return vertexCount;
    }

    public int indexCount() {
        return indexCount;
    }

    /** 只读支持顶点数组；只有前 {@code vertexCount() * 6} 花车是活动的。 */
    public float[] vertexDataUnsafe() {
        return vertices;
    }

    /** 只读后备索引数组；仅前 {@code indexCount()} 条目处于活动状态。 */
    public int[] indexDataUnsafe() {
        return indices;
    }

    /** 延迟分配的文本页数槽位（包括空槽位）。 */
    public int textBuilderCount() {
        return textBuilders.length;
    }

    /** 返回 {@code page} 或 null（当该页面从未使用过时）的文本构建器。 */
    public TextMeshBuilder textBuilderOrNull(int page) {
        if (page < 0 || page >= textBuilders.length) {
            return null;
        }
        return textBuilders[page];
    }

    private void putVertex(float x, float y, float r, float g, float b, float a) {
        int offset = vertexCount * 6;
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = r;
        vertices[offset + 3] = g;
        vertices[offset + 4] = b;
        vertices[offset + 5] = a;
        vertexCount++;
    }

    private void ensureVertices(int extra) {
        int needed = (vertexCount + extra) * 6;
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

    /** {@link #LAYOUT} 中的网格快照不可变。 */
    public MeshData toMeshData() {
        return MeshData.owned(
                LAYOUT,
                Arrays.copyOf(vertices, vertexCount * 6),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }

    public static float red(int rgb) {
        return ((rgb >>> 16) & 0xFF) / 255.0f;
    }

    public static float green(int rgb) {
        return ((rgb >>> 8) & 0xFF) / 255.0f;
    }

    public static float blue(int rgb) {
        return (rgb & 0xFF) / 255.0f;
    }
}
