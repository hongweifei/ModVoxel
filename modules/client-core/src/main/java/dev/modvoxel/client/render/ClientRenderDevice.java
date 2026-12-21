package dev.modvoxel.client.render;

import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.texture.Texture;

import java.nio.file.Path;

/**
 * 客户端后端中性 {@link RenderDevice} 的扩展：将共享场景绘制调用记录到获取的 {@link RenderFrame} 中。桌面 OpenGL/GLES/Vulkan 设备和 Android GLES 设备实现此接口，因此 {@link SceneRenderer} 保持平台中立。
 */
public interface ClientRenderDevice extends RenderDevice {

    /**
     * 开始记录 {@code frame} 的命令。
     *
     * @param frame 帧从表面获取
     * @param width 当前帧缓冲区宽度（以像素为单位），正数
     * @param height 当前帧缓冲区高度（以像素为单位），正值
     * @return 每个帧命令记录器；呼叫者必须出示或丢弃帧
     */
    FrameSession beginFrame(RenderFrame frame, int width, int height);

    /** 为获取的一个帧绘制命令记录器。实现不是线程安全的。 */
    interface FrameSession {
        /** 使用给定的天空颜色清除当前帧的颜色和深度。 */
        void clear(float red, float green, float blue);

        /**
         * 对雾颜色和日光照明应用环境/天空状态。
         */
        void setEnvironment(EnvironmentState environment);

        /**
         * 应用水下视图状态进行浓雾、环境缩放和着色器着色。
         */
        void setUnderwater(UnderwaterState underwater);

        /**
         * 对地形着色器应用动画液体帧条带元数据。帧从 {@code (originU, originV)} 开始水平连续，图块大小为 {@code (tileU, tileV)}。
         */
        void setWaterAnimation(
                float timeSeconds,
                float originU,
                float originV,
                float tileU,
                float tileV,
                int frameCount);

        /**
         * 将液体材料表按图集条带顺序应用于着色器制服/制服缓冲区：每流体流量比例、不透明度、发射、闪光、焦散、热闪光和特征标记。
         */
        void setLiquidMaterials(LiquidMaterialTable materials);

        /**
         * 绑定地形管线和每帧地形制服（视图投影、眼睛位置、雾范围和图集纹理）。必须在 {@link #clear} 之后调用。
         */
        void beginTerrain(
                Mat4 viewProjection,
                float eyeX,
                float eyeY,
                float eyeZ,
                float fogStart,
                float fogEnd,
                RenderPipeline opaquePipeline,
                RenderPipeline translucentPipeline,
                Texture atlas);

        /** 使用绑定的不透明管线绘制一个不透明地形网格。 */
        void drawOpaque(MeshBuffer mesh);

        /** 使用绑定的半透明管线绘制一个半透明地形网格。 */
        void drawTranslucent(MeshBuffer mesh);

        /** 绑定 HUD 管线；预计不会进行深度测试或剔除。 */
        void beginHud(RenderPipeline hudPipeline);

        /** 在 NDC 坐标中绘制由 {@code HudBuilder} 构建的 HUD 网格。 */
        void drawHud(MeshBuffer hudMesh);

        /**
         * 使用提供的管线的深度状态将辅助网格绘制到世界渲染目标中。天界称其为地形之前；经过深度测试的方块选择叠加在世界几何体之后调用它。
         */
        void drawWorldPass(
                MeshBuffer mesh,
                RenderPipeline pipeline,
                RenderPipeline translucentTerrain,
                Texture atlas,
                Mat4 viewProjection,
                float eyeX,
                float eyeY,
                float eyeZ,
                float fogStart,
                float fogEnd);

        /** 绑定纹理 Unicode 文本管线和字体图集页面（R8）以供后续绘制。 */
        void beginText(RenderPipeline textPipeline, Texture fontAtlas);

        /** 在文本管线布局中绘制由 {@code TextMeshBuilder} 构建的一个文本网格。 */
        void drawText(MeshBuffer textMesh);

        /**
         * 请求捕获当前的帧之前的内容。PNG 编码和路径处理是后端的职责；当没有请求捕获时，{@code file} 可以是 null。
         */
        void captureScreenshot(Path file);
    }
}
