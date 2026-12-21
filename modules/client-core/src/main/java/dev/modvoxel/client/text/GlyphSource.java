package dev.modvoxel.client.text;

/**
 * 平台文本光栅化插件。实现位于平台模块中（桌面上为 AWT，Android 上为 {@code Typeface}/{@code Paint}），并且从不捆绑字体文件：它们读取运行时处已安装的系统字体，并仅将字形位图保留在内存中。
 *
 * <p>一个实现可以代表整个后备链：{@link #covers(int)} 报告链中的任何面是否可以渲染代码点，{@link #rasterize} 为集群的基本代码点选择匹配的面。{@link #id()} 必须稳定且唯一标识链，以便 {@link GlyphAtlas} 密钥不会在源之间发生冲突。</p>
 */
public interface GlyphSource {

    /** 图集键的稳定标识符，例如 {@code "awt:Microsoft YaHei"}。 */
    String id();

    /** 当该源可以光栅化给定的 Unicode 代码点时为 true。 */
    boolean covers(int codePoint);

    /** {@code pixelSize} 处主面的垂直度量。 */
    FontMetrics metrics(int pixelSize, boolean bold, boolean italic);

    /**
     * 在 {@code pixelSize} 处光栅化一个字素簇（基本代码点加上组合标记/选择器）。当集群的基本代码点不受支持时，返回 {@code null}。空白簇应返回具有正确提前量的零大小位图。
     */
    GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic);
}
