package dev.modvoxel.client.ui;

/**
 * 版本契约面向公众模组面向 UIAPI。
 *
 * <p>模组通过 {@link UiRegistry} 与 UI 交互（界面，HUD 元素，键绑定，主题，自定义控件），{@link UiHost}（打开/关闭堆栈，toasts，主题/字符串/区域设置，输入事件），{@link UiPainter}
 * （虚拟单元立即绘图）以及此包中可重用的布局/控件类。界面 ids、HUD ids 和键绑定 id 的命名空间为 {@code ResourceLocation}；{@code modvoxel} 和 {@code minecraft} 命名空间是为内置函数保留的。</p>
 *
 * <p>当前的 UIAPI 版本是 {@code 1.0}。主要版本中的 API 添加内容是源兼容的。当面向模组的签名发生不兼容变化时，{@link #VERSION} 会被碰撞。{@link #THEME_JSON_SCHEMA} 记录了 {@link UiThemeLoader} 接受的 JSON 主题格式。</p>
 */
public final class UiApi {

    /** 当前 major.minor UI API 版本（1.0）暴露于模组并显示在“设置”>“关于诊断”中。 */
    public static final String VERSION = "1.0";

    /** {@link UiThemeLoader} 接受的主题 JSON 架构版本。 */
    public static final String THEME_JSON_SCHEMA = "modvoxel-ui-theme/1";

    private UiApi() {
    }
}
