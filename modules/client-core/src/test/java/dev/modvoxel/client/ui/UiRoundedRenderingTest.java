package dev.modvoxel.client.ui;

import dev.modvoxel.render.mesh.MeshData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiRoundedRenderingTest {

    @Test
    void roundedFillAndStrokeStayInsideBoundsAcrossThemesAndScales() {
        roundedFillHasSingleCoverageAtCornersAcrossThemesAndScales();
        roundedStrokeStaysInsideBoundsAndCoversCornerArcs();
    }

    @Test
    void roundedShapesClipAndListRowsAvoidDoubleBlend() {
        roundedShapesClipToActiveClipRect();
        selectedListRowRoundedFillDoesNotDoubleBlendCorners();
    }

    private void roundedFillHasSingleCoverageAtCornersAcrossThemesAndScales() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                int fbWidth = Math.round(240.0f * scale);
                int fbHeight = Math.round(100.0f * scale);
                UiViewport viewport = UiViewport.of(fbWidth, fbHeight, scale);
                UiCanvas canvas = new UiCanvas(fbWidth, fbHeight);
                UiPainter painter = new UiPainter(canvas, null, theme, viewport, UiStrings.english());
                float x = 10.0f;
                float y = 12.0f;
                float width = 200.0f;
                float height = 48.0f;
                float radius = 12.0f;
                painter.fillRound(new UiRect(x, y, width, height), radius,
                        theme.palette().surfaceRaised(), 0.5f);
                List<Triangle> triangles = triangles(canvas);
                float x0 = Math.round(x * scale);
                float y0 = Math.round(y * scale);
                float x1 = Math.round((x + width) * scale);
                float y1 = Math.round((y + height) * scale);
                assertVerticesWithin(triangles, x0, y0, x1, y1, 0.05f, "fill " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + 16.3f) * scale, (y + 8.6f) * scale, 1,
                        "top-left corner overlap " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + width - 16.3f) * scale, (y + 8.6f) * scale, 1,
                        "top-right corner overlap " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + 16.3f) * scale, (y + height - 8.6f) * scale, 1,
                        "bottom-left corner overlap " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + width - 16.3f) * scale,
                        (y + height - 8.6f) * scale, 1,
                        "bottom-right corner overlap " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + width * 0.503f) * scale, (y + height * 0.507f) * scale, 1,
                        "fill center " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x + 1.5f) * scale, (y + 1.5f) * scale, 0,
                        "outside rounded corner " + theme.id() + "@" + scale);
            }
        }
    }

    private void roundedStrokeStaysInsideBoundsAndCoversCornerArcs() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                int fbWidth = Math.round(240.0f * scale);
                int fbHeight = Math.round(100.0f * scale);
                UiViewport viewport = UiViewport.of(fbWidth, fbHeight, scale);
                UiCanvas canvas = new UiCanvas(fbWidth, fbHeight);
                UiPainter painter = new UiPainter(canvas, null, theme, viewport, UiStrings.english());
                float x = 10.0f;
                float y = 12.0f;
                float width = 200.0f;
                float height = 48.0f;
                float radius = 12.0f;
                float thickness = 2.0f;
                painter.strokeRound(new UiRect(x, y, width, height), radius, thickness,
                        theme.palette().borderStrong(), 0.8f);
                List<Triangle> triangles = triangles(canvas);
                float x0 = Math.round(x * scale);
                float y0 = Math.round(y * scale);
                float x1 = Math.round((x + width) * scale);
                float y1 = Math.round((y + height) * scale);
                assertVerticesWithin(triangles, x0, y0, x1, y1, 0.05f, "stroke " + theme.id() + "@" + scale);

                float radiusPx = radius * scale;
                float thicknessPx = Math.max(1.0f, Math.round(thickness * scale));
                float centerX = x0 + radiusPx;
                float centerY = y0 + radiusPx;
                double angle = Math.PI * 1.25 + (Math.PI * 0.5 / 8.0) * 0.43;
                double midRadius = radiusPx - thicknessPx * 0.5;
                float cornerX = (float) (centerX + Math.cos(angle) * midRadius);
                float cornerY = (float) (centerY + Math.sin(angle) * midRadius);
                assertCoverage(triangles, cornerX, cornerY, 1,
                        "corner arc band " + theme.id() + "@" + scale);
                float holeX = (float) (centerX + Math.cos(angle) * Math.max(0.0f, radiusPx - thicknessPx - 1.0f));
                float holeY = (float) (centerY + Math.sin(angle) * Math.max(0.0f, radiusPx - thicknessPx - 1.0f));
                assertCoverage(triangles, holeX, holeY, 0,
                        "corner inner hole " + theme.id() + "@" + scale);
                assertCoverage(triangles, (x0 + x1) * 0.5f, y0 + thicknessPx * 0.5f, 1,
                        "top border band " + theme.id() + "@" + scale);
            }
        }
    }

    private void roundedShapesClipToActiveClipRect() {
        UiViewport viewport = UiViewport.of(300, 150, 1.5f);
        UiCanvas canvas = new UiCanvas(300, 150);
        UiPainter painter = new UiPainter(canvas, null, UiTheme.LIGHT, viewport, UiStrings.english());
        UiRect clip = new UiRect(40.0f, 28.0f, 90.0f, 42.0f);
        painter.pushClip(clip);
        painter.fillRound(new UiRect(10.0f, 12.0f, 200.0f, 48.0f), 12.0f, UiTheme.LIGHT.palette().surfaceRaised(), 1.0f);
        painter.strokeRound(new UiRect(10.0f, 12.0f, 200.0f, 48.0f), 12.0f, 2.0f,
                UiTheme.LIGHT.palette().borderStrong(), 1.0f);
        painter.popClip();

        List<Triangle> triangles = triangles(canvas);
        float clipX0 = Math.round(clip.x() * viewport.scale());
        float clipY0 = Math.round(clip.y() * viewport.scale());
        float clipX1 = Math.round(clip.x1() * viewport.scale());
        float clipY1 = Math.round(clip.y1() * viewport.scale());
        assertVerticesWithin(triangles, clipX0, clipY0, clipX1, clipY1, 0.05f, "clipped rounded shapes");
        assertTrue(triangles.size() > 2, "clipped rounded geometry remains visible");
        assertCoverage(triangles, (clip.x() + clip.width() * 0.503f) * viewport.scale(),
                (clip.y() + clip.height() * 0.51f) * viewport.scale(), 1,
                "fill is clipped to the active clip rect");
        assertCoverage(triangles, (clip.x() + clip.width() * 0.503f) * viewport.scale(),
                59.0f * viewport.scale(), 2,
                "fill and border overlap once each in clipped region");
        assertCoverage(triangles, (clip.x() - 1.0f) * viewport.scale(),
                (clip.y() + clip.height() * 0.51f) * viewport.scale(), 0,
                "geometry outside the clip rect is removed");
    }

    private void selectedListRowRoundedFillDoesNotDoubleBlendCorners() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                int fbWidth = Math.round(360.0f * scale);
                int fbHeight = Math.round(180.0f * scale);
                UiHost host = new UiHost(theme, UiViewport.of(fbWidth, fbHeight, scale), UiStrings.english());
                host.setReducedMotion(true);
                host.setTextRenderer(renderer());
                UiListRow row = new UiListRow("屏幕", "", "", "", null).selected(true);
                row.id("row").width(300.0f).height(48.0f);
                UiStack root = new UiStack();
                root.add(row);
                host.pushImmediate(new TestScreen("row.screen", () -> root));
                UiCanvas canvas = new UiCanvas(fbWidth, fbHeight);
                host.draw(canvas, host.textRenderer());
                List<Triangle> rowFill = trianglesOfColor(canvas,
                        theme.palette().selection(), 0.85f);
                UiRect bounds = row.bounds();
                float x = bounds.x() * scale;
                float y = bounds.y() * scale;
                float radius = theme.radii().sm() * scale;
                float sampleX = x + radius * 1.45f;
                float sampleY = y + radius * 0.45f;
                assertCoverage(rowFill, sampleX, sampleY, 1,
                        "list row corner fill " + theme.id() + "@" + scale);
            }
        }
    }

    private record Triangle(float[] xs, float[] ys) {
    }

    private static List<Triangle> triangles(UiCanvas canvas) {
        return triangles(canvas.toMeshData(), canvas.width(), canvas.height());
    }

    private static List<Triangle> triangles(MeshData mesh, float canvasWidth, float canvasHeight) {
        float[] vertices = mesh.vertexDataUnsafe();
        int[] indices = mesh.indexDataUnsafe();
        int stride = mesh.layout().floatsPerVertex();
        List<Triangle> result = new ArrayList<>();
        for (int index = 0; index < indices.length; index += 3) {
            float[] xs = new float[3];
            float[] ys = new float[3];
            for (int corner = 0; corner < 3; corner++) {
                int vertex = indices[index + corner] * stride;
                xs[corner] = (vertices[vertex] + 1.0f) * 0.5f * canvasWidth;
                ys[corner] = (1.0f - vertices[vertex + 1]) * 0.5f * canvasHeight;
            }
            result.add(new Triangle(xs, ys));
        }
        return result;
    }

    private static List<Triangle> trianglesOfColor(UiCanvas canvas, int rgb, float alpha) {
        MeshData mesh = canvas.toMeshData();
        float[] vertices = mesh.vertexDataUnsafe();
        int[] indices = mesh.indexDataUnsafe();
        int stride = mesh.layout().floatsPerVertex();
        float r = ((rgb >>> 16) & 0xFF) / 255.0f;
        float g = ((rgb >>> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        List<Triangle> result = new ArrayList<>();
        for (int index = 0; index < indices.length; index += 3) {
            boolean matches = true;
            float[] xs = new float[3];
            float[] ys = new float[3];
            for (int corner = 0; corner < 3; corner++) {
                int vertex = indices[index + corner] * stride;
                xs[corner] = (vertices[vertex] + 1.0f) * 0.5f * canvas.width();
                ys[corner] = (1.0f - vertices[vertex + 1]) * 0.5f * canvas.height();
                if (Math.abs(vertices[vertex + 2] - r) > 0.003f
                        || Math.abs(vertices[vertex + 3] - g) > 0.003f
                        || Math.abs(vertices[vertex + 4] - b) > 0.003f
                        || Math.abs(vertices[vertex + 5] - alpha) > 0.003f) {
                    matches = false;
                }
            }
            if (matches) {
                result.add(new Triangle(xs, ys));
            }
        }
        return result;
    }

    private static void assertVerticesWithin(List<Triangle> triangles, float x0, float y0, float x1, float y1,
            float tolerance, String label) {
        assertTrue(!triangles.isEmpty(), label + " emitted no geometry");
        for (Triangle triangle : triangles) {
            for (int corner = 0; corner < 3; corner++) {
                assertTrue(triangle.xs()[corner] >= x0 - tolerance && triangle.xs()[corner] <= x1 + tolerance
                                && triangle.ys()[corner] >= y0 - tolerance && triangle.ys()[corner] <= y1 + tolerance,
                        label + " vertex outside bounds: " + triangle.xs()[corner] + "," + triangle.ys()[corner]);
            }
        }
    }

    private static void assertCoverage(List<Triangle> triangles, float px, float py, int expected, String label) {
        assertEquals(expected, coverage(triangles, px, py), label + " at " + px + "," + py);
    }

    private static int coverage(List<Triangle> triangles, float px, float py) {
        int covered = 0;
        for (Triangle triangle : triangles) {
            if (contains(triangle, px, py)) {
                covered++;
            }
        }
        return covered;
    }

    private static boolean contains(Triangle triangle, float px, float py) {
        float[] xs = triangle.xs();
        float[] ys = triangle.ys();
        double d1 = cross(xs[0], ys[0], xs[1], ys[1], px, py);
        double d2 = cross(xs[1], ys[1], xs[2], ys[2], px, py);
        double d3 = cross(xs[2], ys[2], xs[0], ys[0], px, py);
        boolean negative = d1 < -1.0e-4 || d2 < -1.0e-4 || d3 < -1.0e-4;
        boolean positive = d1 > 1.0e-4 || d2 > 1.0e-4 || d3 > 1.0e-4;
        return !(negative && positive);
    }

    private static double cross(float ax, float ay, float bx, float by, float px, float py) {
        return (bx - ax) * (double) (py - ay) - (by - ay) * (double) (px - ax);
    }
}
