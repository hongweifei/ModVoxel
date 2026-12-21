package dev.modvoxel.client.world;

import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;

/** 可增长 HUD 顶点/索引水槽；顶点是 2D NDC 位置加上 RGBA 颜色。 */
final class HudMeshSink {
        float width;
        float height;
        float[] vertices = new float[6 * 6 * 512];
        int[] indices = new int[6 * 256];
        int vertexCount;
        int indexCount;

        HudMeshSink() {
        }

        void reset(int width, int height) {
            this.width = width;
            this.height = height;
            this.vertexCount = 0;
            this.indexCount = 0;
        }

        void rectPixels(
                float x0, float y0, float x1, float y1,
                float r, float g, float b, float a) {
            float ndcX0 = x0 / width * 2.0f - 1.0f;
            float ndcX1 = x1 / width * 2.0f - 1.0f;
            float ndcY0 = 1.0f - y0 / height * 2.0f;
            float ndcY1 = 1.0f - y1 / height * 2.0f;
            putQuad(ndcX0, ndcY0, ndcX0, ndcY1, ndcX1, ndcY1, ndcX1, ndcY0, r, g, b, a);
        }

        /** 直接以裁剪空间坐标写入严格覆盖整个视口 [-1, 1] 的矩形，不依赖像素尺寸。 */
        void fullScreen(float r, float g, float b, float a) {
            putQuad(-1.0f, 1.0f, -1.0f, -1.0f, 1.0f, -1.0f, 1.0f, 1.0f, r, g, b, a);
        }

        private void putQuad(
                float x0, float y0, float x1, float y1,
                float x2, float y2, float x3, float y3,
                float r, float g, float b, float a) {
            int needed = (vertexCount + 4) * 6;
            if (needed > vertices.length) {
                vertices = java.util.Arrays.copyOf(vertices, Math.max(needed, vertices.length * 2));
            }
            putVertex(x0, y0, r, g, b, a);
            putVertex(x1, y1, r, g, b, a);
            putVertex(x2, y2, r, g, b, a);
            putVertex(x3, y3, r, g, b, a);
            int base = vertexCount - 4;
            ensureIndices(6);
            indices[indexCount++] = base;
            indices[indexCount++] = base + 1;
            indices[indexCount++] = base + 2;
            indices[indexCount++] = base;
            indices[indexCount++] = base + 2;
            indices[indexCount++] = base + 3;
        }

        /** 将给定顶点区间内的 alpha 乘以系数，用于天空淡入淡出而不产生逐帧跳变。 */
        void scaleAlpha(int startVertex, int endVertex, float factor) {
            float clamped = Math.max(0.0f, Math.min(1.0f, factor));
            int start = Math.max(0, Math.min(startVertex, vertexCount));
            int end = Math.max(start, Math.min(endVertex, vertexCount));
            for (int vertex = start; vertex < end; vertex++) {
                vertices[vertex * 6 + 5] *= clamped;
            }
        }

        void discPixels(
                float centerX, float centerY, float radiusPixels,
                float r, float g, float b, float a, int segments) {
            int needed = (vertexCount + segments + 1) * 6;
            if (needed > vertices.length) {
                vertices = java.util.Arrays.copyOf(vertices, Math.max(needed, vertices.length * 2));
            }
            int base = vertexCount;
            putPixelVertex(centerX, centerY, r, g, b, a);
            for (int index = 0; index < segments; index++) {
                double angle = 2.0 * Math.PI * index / segments;
                float px = centerX + (float) Math.cos(angle) * radiusPixels;
                float py = centerY + (float) Math.sin(angle) * radiusPixels;
                putPixelVertex(px, py, r, g, b, a);
            }
            ensureIndices(segments * 3);
            for (int index = 0; index < segments; index++) {
                indices[indexCount++] = base;
                indices[indexCount++] = base + 1 + index;
                indices[indexCount++] = base + 1 + ((index + 1) % segments);
            }
        }

        void putPixelVertex(float px, float py, float r, float g, float b, float a) {
            float ndcX = px / width * 2.0f - 1.0f;
            float ndcY = 1.0f - py / height * 2.0f;
            putVertex(ndcX, ndcY, r, g, b, a);
        }

        void putVertex(float x, float y, float r, float g, float b, float a) {
            int offset = vertexCount * 6;
            vertices[offset] = x;
            vertices[offset + 1] = y;
            vertices[offset + 2] = r;
            vertices[offset + 3] = g;
            vertices[offset + 4] = b;
            vertices[offset + 5] = a;
            vertexCount++;
        }

        void ensureIndices(int extra) {
            if (indexCount + extra > indices.length) {
                indices = java.util.Arrays.copyOf(indices, Math.max(indexCount + extra, indices.length * 2));
            }
        }

        MeshData toMeshData() {
            return MeshData.owned(
                    HudBuilder.LAYOUT,
                    java.util.Arrays.copyOf(vertices, vertexCount * 6),
                    java.util.Arrays.copyOf(indices, indexCount),
                    PrimitiveTopology.TRIANGLES);
        }
}
