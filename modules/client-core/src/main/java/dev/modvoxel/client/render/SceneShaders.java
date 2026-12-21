package dev.modvoxel.client.render;

import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.util.Objects;

/**
 * {@link SceneRenderer} 使用的平台提供的着色器阶段。每个平台/后端编译或加载自己的着色器语言，并在这里传递四个源；client-core 本身不包含 GLSL 编译器或 LWJGL 依赖项。
 *
 * <p>可重用的 OpenGL ES 3.0 GLSL ES 300 着色器作为本模块中的类路径资源提供；{@link #glesFromClasspath()} 通过 {@link ShaderResourceLoader} 将它们加载到准备编译的实例中。</p>
 *
 * @param terrainVertex 地形顶点舞台源
 * @param terrainFragment 地形片段舞台源
 * @param hudVertex HUD 顶点舞台源
 * @param hudFragment HUD 片段阶段源码
 */
public record SceneShaders(
        ShaderSource terrainVertex,
        ShaderSource terrainFragment,
        ShaderSource hudVertex,
        ShaderSource hudFragment,
        ShaderSource overlayVertex,
        ShaderSource overlayFragment,
        ShaderSource textVertex,
        ShaderSource textFragment) {

    /** GLES 3.0 地形顶点着色器的类路径资源。 */
    public static final String GLES_TERRAIN_VERTEX = ShaderResourceLoader.GLES_TERRAIN_VERTEX;
    /** GLES 3.0 地形片段着色器的类路径资源。 */
    public static final String GLES_TERRAIN_FRAGMENT = ShaderResourceLoader.GLES_TERRAIN_FRAGMENT;
    /** GLES 3.0 HUD 顶点着色器的类路径资源。 */
    public static final String GLES_HUD_VERTEX = ShaderResourceLoader.GLES_HUD_VERTEX;
    /** GLES 3.0 HUD 片段着色器的类路径资源。 */
    public static final String GLES_HUD_FRAGMENT = ShaderResourceLoader.GLES_HUD_FRAGMENT;
    /** GLES 3.0 覆盖顶点着色器的类路径资源（选择/粒子）。 */
    public static final String GLES_OVERLAY_VERTEX = ShaderResourceLoader.GLES_OVERLAY_VERTEX;
    /** GLES 3.0 覆盖片段着色器的类路径资源。 */
    public static final String GLES_OVERLAY_FRAGMENT = ShaderResourceLoader.GLES_OVERLAY_FRAGMENT;
    /** GLES 3.0 纹理 Unicode 文本着色器的类路径资源。 */
    public static final String GLES_TEXT_VERTEX = ShaderResourceLoader.GLES_TEXT_VERTEX;
    public static final String GLES_TEXT_FRAGMENT = ShaderResourceLoader.GLES_TEXT_FRAGMENT;

    /** 适用于没有可选覆盖管线的平台的源兼容构造函数。 */
    public SceneShaders(
            ShaderSource terrainVertex,
            ShaderSource terrainFragment,
            ShaderSource hudVertex,
            ShaderSource hudFragment) {
        this(terrainVertex, terrainFragment, hudVertex, hudFragment, null, null, null, null);
    }

    /** 适用于没有纹理文本着色器的平台的源兼容构造函数。 */
    public SceneShaders(
            ShaderSource terrainVertex,
            ShaderSource terrainFragment,
            ShaderSource hudVertex,
            ShaderSource hudFragment,
            ShaderSource overlayVertex,
            ShaderSource overlayFragment) {
        this(terrainVertex, terrainFragment, hudVertex, hudFragment,
                overlayVertex, overlayFragment, null, null);
    }

    public SceneShaders {
        Objects.requireNonNull(terrainVertex, "terrainVertex");
        Objects.requireNonNull(terrainFragment, "terrainFragment");
        Objects.requireNonNull(hudVertex, "hudVertex");
        Objects.requireNonNull(hudFragment, "hudFragment");
        requireStage(terrainVertex, ShaderStage.VERTEX, "terrainVertex");
        requireStage(terrainFragment, ShaderStage.FRAGMENT, "terrainFragment");
        requireStage(hudVertex, ShaderStage.VERTEX, "hudVertex");
        requireStage(hudFragment, ShaderStage.FRAGMENT, "hudFragment");
        if ((overlayVertex == null) != (overlayFragment == null)) {
            throw new IllegalArgumentException("Overlay shaders must supply both vertex and fragment stages");
        }
        if (overlayVertex != null) {
            requireStage(overlayVertex, ShaderStage.VERTEX, "overlayVertex");
            requireStage(overlayFragment, ShaderStage.FRAGMENT, "overlayFragment");
        }
        if ((textVertex == null) != (textFragment == null)) {
            throw new IllegalArgumentException("Text shaders must supply both vertex and fragment stages");
        }
        if (textVertex != null) {
            requireStage(textVertex, ShaderStage.VERTEX, "textVertex");
            requireStage(textFragment, ShaderStage.FRAGMENT, "textFragment");
        }
    }

    /** 当深度测试覆盖着色器（选择轮廓/粒子）可用时为真。 */
    public boolean hasOverlayShaders() {
        return overlayVertex != null && overlayFragment != null;
    }

    /** 当纹理 Unicode 文本着色器可用时为 true。 */
    public boolean hasTextShaders() {
        return textVertex != null && textFragment != null;
    }

    private static void requireStage(ShaderSource source, ShaderStage expected, String name) {
        if (source.stage() != expected) {
            throw new IllegalArgumentException(
                    name + " must be a " + expected + " shader, got " + source.stage());
        }
    }

    /** 从该模块的类路径资源加载捆绑的 GLSL ES 300 着色器。 */
    public static SceneShaders glesFromClasspath() {
        return ShaderResourceLoader.glesSceneShaders();
    }

    /** 通过共享的 {@link ShaderResourceLoader} 加载 UTF-8 类路径资源。 */
    public static String loadText(String resource) {
        return ShaderResourceLoader.loadText(resource);
    }
}
