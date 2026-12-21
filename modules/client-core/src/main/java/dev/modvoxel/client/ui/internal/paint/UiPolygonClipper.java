package dev.modvoxel.client.ui.internal.paint;

/**
 * {@code UiPainter.fillPolygon} 的 Sutherland-Hodgman 边缘裁剪基元。保持无状态并与画家的画布状态分离，因此几何规则易于重用/测试。
 */
public final class UiPolygonClipper {

    private UiPolygonClipper() {
    }

    public static int clipEdge(float[] xs, float[] ys, int count, float[] outX, float[] outY,
            float edge, boolean keepGreater) {
        if (count == 0) {
            return 0;
        }
        int written = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            boolean aIn = keepGreater ? xs[i] >= edge : xs[i] <= edge;
            boolean bIn = keepGreater ? xs[j] >= edge : xs[j] <= edge;
            if (aIn) {
                outX[written] = xs[i];
                outY[written] = ys[i];
                written++;
            }
            if (aIn != bIn) {
                float t = (edge - xs[i]) / (xs[j] - xs[i]);
                outX[written] = edge;
                outY[written] = ys[i] + t * (ys[j] - ys[i]);
                written++;
            }
        }
        return written;
    }

    public static int clipEdgeY(float[] xs, float[] ys, int count, float[] outX, float[] outY,
            float edge, boolean keepGreater) {
        if (count == 0) {
            return 0;
        }
        int written = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            boolean aIn = keepGreater ? ys[i] >= edge : ys[i] <= edge;
            boolean bIn = keepGreater ? ys[j] >= edge : ys[j] <= edge;
            if (aIn) {
                outX[written] = xs[i];
                outY[written] = ys[i];
                written++;
            }
            if (aIn != bIn) {
                float t = (edge - ys[i]) / (ys[j] - ys[i]);
                outX[written] = xs[i] + t * (xs[j] - xs[i]);
                outY[written] = edge;
                written++;
            }
        }
        return written;
    }
}
