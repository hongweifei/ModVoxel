package dev.modvoxel.client.render;

import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.List;

/**
 * 构建投影到 NDC 的经过深度测试的目标选择轮廓。粒子渲染位于 {@link ParticleMeshBuilder} 中，它通过地形半透明管线生成图集纹理世界空间四边形。
 */
public final class OverlayMeshBuilder {

    /** 叠加顶点布局：3D NDC 位置加上 RGBA 颜色（步长 7 浮动）。 */
    public static final VertexLayout LAYOUT = new VertexLayout(
            7,
            List.of(
                    new VertexAttribute("position", 3, 0),
                    new VertexAttribute("color", 4, 3)));

    private static final int FLOATS = 7;
    private static final int[] EDGES = {
            0, 1, 1, 2, 2, 3, 3, 0,
            4, 5, 5, 6, 6, 7, 7, 4,
            0, 4, 1, 5, 2, 6, 3, 7
    };
    private final float[] vertices = new float[FLOATS * 256];
    private final int[] indices = new int[128 * 6];
    private final double[] corners = new double[24];
    private final double[] projected = new double[24];
    private int vertexCount;
    private int indexCount;

    /**
     * 将选择几何体重建到可重用的支持阵列中而不进行分配。当调用者已经为帧计算出一个缓存的视图投影矩阵时，传递一个缓存的视图投影矩阵。
     */
    public void update(
            int width,
            int height,
            Mat4 viewProjection,
            SceneOverlay.TargetOverlay target) {
        vertexCount = 0;
        indexCount = 0;
        if (width <= 0 || height <= 0 || viewProjection == null) {
            return;
        }
        if (target != null && !target.shape().empty() && !target.shape().boxes().isEmpty()) {
            appendSelection(width, height, viewProjection, target);
        }
    }

    public int vertexCount() {
        return vertexCount;
    }

    public int indexCount() {
        return indexCount;
    }

    public float[] vertexDataUnsafe() {
        return vertices;
    }

    public int[] indexDataUnsafe() {
        return indices;
    }

    public static MeshData empty() {
        return new MeshData(LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
    }

    private void appendSelection(
            int width,
            int height,
            Mat4 viewProjection,
            SceneOverlay.TargetOverlay target) {
        VisualShape shape = target.shape();
        BlockBox envelope = shape.envelope();
        float expand = 0.004f;
        float x0 = envelope.minX() - expand;
        float y0 = envelope.minY() - expand;
        float z0 = envelope.minZ() - expand;
        float x1 = envelope.maxX() + expand;
        float y1 = envelope.maxY() + expand;
        float z1 = envelope.maxZ() + expand;
        double bx = target.position().x();
        double by = target.position().y();
        double bz = target.position().z();
        double[] c = corners;
        setCorner(c, 0, bx + x0, by + y0, bz + z0);
        setCorner(c, 1, bx + x1, by + y0, bz + z0);
        setCorner(c, 2, bx + x1, by + y0, bz + z1);
        setCorner(c, 3, bx + x0, by + y0, bz + z1);
        setCorner(c, 4, bx + x0, by + y1, bz + z0);
        setCorner(c, 5, bx + x1, by + y1, bz + z0);
        setCorner(c, 6, bx + x1, by + y1, bz + z1);
        setCorner(c, 7, bx + x0, by + y1, bz + z1);
        float thickness = Math.max(1.5f, Math.min(width, height) / 300.0f);
        for (int edge = 0; edge < EDGES.length; edge += 2) {
            int aIndex = EDGES[edge];
            int bIndex = EDGES[edge + 1];
            if (!projectPoint(viewProjection, c, aIndex, projected, aIndex)
                    || !projectPoint(viewProjection, c, bIndex, projected, bIndex)) {
                continue;
            }
            int aOffset = aIndex * 3;
            int bOffset = bIndex * 3;
            double ax = (projected[aOffset] * 0.5 + 0.5) * width;
            double ay = (1.0 - (projected[aOffset + 1] * 0.5 + 0.5)) * height;
            double bx2 = (projected[bOffset] * 0.5 + 0.5) * width;
            double by2 = (1.0 - (projected[bOffset + 1] * 0.5 + 0.5)) * height;
            double dx = bx2 - ax;
            double dy = by2 - ay;
            double length = Math.sqrt(dx * dx + dy * dy);
            if (length < 1.0e-4) {
                continue;
            }
            double nx = -dy / length;
            double ny = dx / length;
            addPixelLine(width, height, ax, ay, bx2, by2, nx, ny,
                    projected[aOffset + 2], projected[bOffset + 2], thickness + 1.4f,
                    0.03f, 0.04f, 0.05f, 0.86f);
            addPixelLine(width, height, ax, ay, bx2, by2, nx, ny,
                    projected[aOffset + 2], projected[bOffset + 2], thickness,
                    0.95f, 0.97f, 1.0f, 0.95f);
        }
    }

    private static void setCorner(double[] target, int index, double x, double y, double z) {
        int offset = index * 3;
        target[offset] = x;
        target[offset + 1] = y;
        target[offset + 2] = z;
    }

    private void addPixelLine(
            int width,
            int height,
            double ax, double ay, double bx, double by,
            double nx, double ny,
            double depthA, double depthB,
            float thickness,
            float r, float g, float b, float a) {
        double half = thickness * 0.5;
        if (vertexCount + 4 > vertices.length / FLOATS || indexCount + 6 > indices.length) {
            return;
        }
        int base = vertexCount;
        double p0x = ax + nx * half;
        double p0y = ay + ny * half;
        double p1x = bx + nx * half;
        double p1y = by + ny * half;
        double p2x = bx - nx * half;
        double p2y = by - ny * half;
        double p3x = ax - nx * half;
        double p3y = ay - ny * half;
        addNdcVertex(pixelToNdcX((float) p0x, width), pixelToNdcY((float) p0y, height),
                (float) Math.max(-1.0, Math.min(1.0, depthA)), r, g, b, a);
        addNdcVertex(pixelToNdcX((float) p1x, width), pixelToNdcY((float) p1y, height),
                (float) Math.max(-1.0, Math.min(1.0, depthB)), r, g, b, a);
        addNdcVertex(pixelToNdcX((float) p2x, width), pixelToNdcY((float) p2y, height),
                (float) Math.max(-1.0, Math.min(1.0, depthB)), r, g, b, a);
        addNdcVertex(pixelToNdcX((float) p3x, width), pixelToNdcY((float) p3y, height),
                (float) Math.max(-1.0, Math.min(1.0, depthA)), r, g, b, a);
        indices[indexCount++] = base;
        indices[indexCount++] = base + 1;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base;
        indices[indexCount++] = base + 2;
        indices[indexCount++] = base + 3;
    }

    private void addNdcVertex(float x, float y, float z, float r, float g, float b, float a) {
        int offset = vertexCount * FLOATS;
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = z;
        vertices[offset + 3] = r;
        vertices[offset + 4] = g;
        vertices[offset + 5] = b;
        vertices[offset + 6] = a;
        vertexCount++;
    }

    private static float pixelToNdcX(float x, int width) {
        return x / width * 2.0f - 1.0f;
    }

    private static float pixelToNdcY(float y, int height) {
        return 1.0f - y / height * 2.0f;
    }

    private static boolean projectPoint(
            Mat4 viewProjection, double[] points, int pointIndex, double[] out, int outIndex) {
        int source = pointIndex * 3;
        double x = points[source];
        double y = points[source + 1];
        double z = points[source + 2];
        double cx = viewProjection.get(0, 0) * x + viewProjection.get(0, 1) * y
                + viewProjection.get(0, 2) * z + viewProjection.get(0, 3);
        double cy = viewProjection.get(1, 0) * x + viewProjection.get(1, 1) * y
                + viewProjection.get(1, 2) * z + viewProjection.get(1, 3);
        double cz = viewProjection.get(2, 0) * x + viewProjection.get(2, 1) * y
                + viewProjection.get(2, 2) * z + viewProjection.get(2, 3);
        double cw = viewProjection.get(3, 0) * x + viewProjection.get(3, 1) * y
                + viewProjection.get(3, 2) * z + viewProjection.get(3, 3);
        if (cw <= 1.0e-4) {
            return false;
        }
        int target = outIndex * 3;
        out[target] = cx / cw;
        out[target + 1] = cy / cw;
        out[target + 2] = cz / cw;
        return true;
    }
}
