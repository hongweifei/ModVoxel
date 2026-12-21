package dev.modvoxel.client.world;

import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.scene.Camera;

import java.util.List;
import java.util.Objects;

/**
 * 构建每个帧 HUD 几何体：十字准线、带有程序物品颜色四边形的九-槽位热键栏和选定的槽位高亮显示。顶点已处于标准化设备坐标中。HUD 仅读取 {@link SceneState}
 * 以及用于天空体（太阳、月亮和星星）的可选 {@link EnvironmentState}/camera 对，因此桌面和 Android 从自己的输入层渲染相同的输出。
 */
public final class HudBuilder {

    /** HUD 管线使用的顶点布局：2D NDC 位置加上 RGBA 颜色。 */
    public static final VertexLayout LAYOUT = new VertexLayout(
            6,
            List.of(
                    new VertexAttribute("position", 2, 0),
                    new VertexAttribute("color", 4, 2)));


    private HudBuilder() {
    }

    /**
     * 可重用的 HUD 帧，当所有视觉输入未更改时跳过重建，并公开构建器的支持数组以进行无分配的 GPU 上传。不是线程安全的；每个渲染线程保留一个。
     */
    public static final class Frame {
        private final HudMeshSink sink = new HudMeshSink();
        private final HudMeshSink skySink = new HudMeshSink();
        private long signature;
        private boolean hasSignature;
        private int width;
        private int height;
        private long skySignature;
        private boolean hasSkySignature;
        private int skyWidth;
        private int skyHeight;

        /**
         * 仅当状态签名更改时才重建 HUD。
         *
         * @return 重建网格时的 true；false 当缓存的几何体仍然有效时
         */
        public boolean update(
                int width,
                int height,
                SceneState state,
                EnvironmentState environment,
                Camera camera,
                UnderwaterState underwater) {
            Mat4 viewProjection = environment != null && camera != null && width > 0 && height > 0
                    ? camera.viewProjection(width / (float) height)
                    : null;
            return update(width, height, state, environment, camera, underwater, viewProjection);
        }

        /**
         * 当状态签名更改时重建 HUD，重用调用者提供的视图投影矩阵进行天空投影。
         */
        public boolean update(
                int width,
                int height,
                SceneState state,
                EnvironmentState environment,
                Camera camera,
                UnderwaterState underwater,
                Mat4 viewProjection) {
            Objects.requireNonNull(state, "state");
            UnderwaterState effectiveUnderwater = underwater == null ? UnderwaterState.NONE : underwater;
            long newSignature = HudSignatures.computeSignature(
                    width, height, state, environment, camera, effectiveUnderwater);
            if (hasSignature && signature == newSignature && this.width == width && this.height == height) {
                return false;
            }
            this.width = width;
            this.height = height;
            this.signature = newSignature;
            this.hasSignature = true;
            sink.reset(width, height);
            if (width > 0 && height > 0) {
                Mat4 skyViewProjection = viewProjection;
                if (skyViewProjection == null && environment != null && camera != null) {
                    skyViewProjection = camera.viewProjection(width / (float) height);
                }
                HudSceneMeshBuilder.buildInto(sink, width, height, state, environment, camera, effectiveUnderwater,
                        skyViewProjection);
            }
            return true;
        }

        public long signature() {
            return signature;
        }

        public int vertexCount() {
            return sink.vertexCount;
        }

        public int indexCount() {
            return sink.indexCount;
        }

        public float[] vertexDataUnsafe() {
            return sink.vertices;
        }

        public int[] indexDataUnsafe() {
            return sink.indices;
        }

        /**
         * 仅重建后世界 HUD 网格（水下色调、十字准线、热键栏），没有天体。天体几何必须在地形之前渲染。
         */
        public boolean updateHud(int width, int height, SceneState state, UnderwaterState underwater) {
            Objects.requireNonNull(state, "state");
            UnderwaterState effectiveUnderwater = underwater == null ? UnderwaterState.NONE : underwater;
            long newSignature = HudSignatures.computeHudSignature(width, height, state, effectiveUnderwater);
            if (hasSignature && signature == newSignature && this.width == width && this.height == height) {
                return false;
            }
            this.width = width;
            this.height = height;
            this.signature = newSignature;
            this.hasSignature = true;
            sink.reset(width, height);
            if (width > 0 && height > 0) {
                HudSceneMeshBuilder.buildHudInto(sink, width, height, state, effectiveUnderwater);
            }
            return true;
        }

        /**
         * 仅重建地形前的天体网格（星星、太阳和月亮）。在水下或视口没有可绘制区域时为空。
         */
        public boolean updateSky(
                int width,
                int height,
                EnvironmentState environment,
                Camera camera,
                UnderwaterState underwater,
                Mat4 viewProjection) {
            Objects.requireNonNull(environment, "environment");
            Objects.requireNonNull(camera, "camera");
            UnderwaterState effectiveUnderwater = underwater == null ? UnderwaterState.NONE : underwater;
            long newSignature = HudSignatures.computeSkySignature(width, height, environment, camera, effectiveUnderwater);
            if (hasSkySignature && skySignature == newSignature
                    && skyWidth == width && skyHeight == height) {
                return false;
            }
            skyWidth = width;
            skyHeight = height;
            skySignature = newSignature;
            hasSkySignature = true;
            skySink.reset(width, height);
            if (width > 0 && height > 0 && HudSceneMeshBuilder.skyVisible(effectiveUnderwater)) {
                Mat4 skyViewProjection = viewProjection != null
                        ? viewProjection : camera.viewProjection(width / (float) height);
                HudSkyMeshBuilder.drawSky(skySink, width, height, environment, camera, skyViewProjection);
                if (effectiveUnderwater.hideSky()) {
                    skySink.scaleAlpha(0, skySink.vertexCount, HudSceneMeshBuilder.skyAlpha(effectiveUnderwater));
                }
            }
            return true;
        }

        public long skySignature() {
            return skySignature;
        }

        public int skyVertexCount() {
            return skySink.vertexCount;
        }

        public int skyIndexCount() {
            return skySink.indexCount;
        }

        public float[] skyVertexDataUnsafe() {
            return skySink.vertices;
        }

        public int[] skyIndexDataUnsafe() {
            return skySink.indices;
        }
    }
}
