package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.internal.paint.UiPainterShapes;
import dev.modvoxel.client.ui.internal.paint.UiPolygonClipper;

import java.util.List;
import java.util.Objects;

/**
 * 有状态画家将虚拟单元 UI 基元映射到像素空间 {@link UiCanvas} 加上 Unicode{@link TextRenderer}。所有坐标都是从 {@link UiViewport} 开始的虚拟单位；画家捕捉物理像素，因此边框和字形在每个 DPI 比例下都保持清晰。
 *
 * <p>画家携带每帧交互状态（悬停/按下/聚焦节点，指针，动画时钟，减少运动）和用于界面输入过渡的可选内容转换（均匀缩放+淡入淡出+围绕画布中心滑动）。剪辑状态作为虚拟矩形堆栈进行维护，与内容一起转换。</p>
 */
public final class UiPainter {

    private UiCanvas canvas;
    private TextRenderer text;
    private UiTheme theme;
    private UiViewport viewport;
    private UiStrings strings;
    private UiNode hoveredNode;
    private UiNode pressedNode;
    private UiNode focusedNode;
    private float pointerX;
    private float pointerY;
    private float timeSeconds;
    private boolean reducedMotion;

    private float contentScale = 1.0f;
    private float contentAlpha = 1.0f;
    private float contentOffsetY = 0.0f;
    private boolean textSuppressed;

    private float[] clipStack = new float[16 * 4];
    private int clipDepth;
    private UiRect currentClip;

    private static final int ROLE_COUNT = UiTextRole.values().length;
    private TextStyle[] measureStyles = new TextStyle[ROLE_COUNT];
    private float measureStylesScale = Float.NaN;
    private UiTheme measureStylesTheme;
    private final TextStyle[] cachedStyles = new TextStyle[ROLE_COUNT];
    private final int[] cachedStyleRgb = new int[ROLE_COUNT];
    private final float[] cachedStyleAlpha = new float[ROLE_COUNT];
    private final float[] cachedStyleScale = new float[ROLE_COUNT];
    private UiTheme cachedStylesTheme;

    public UiPainter(
            UiCanvas canvas,
            TextRenderer text,
            UiTheme theme,
            UiViewport viewport,
            UiStrings strings) {
        this(canvas, text, theme, viewport, strings, null, null, null, -1.0f, -1.0f, 0.0f, false);
    }

    public UiPainter(
            UiCanvas canvas,
            TextRenderer text,
            UiTheme theme,
            UiViewport viewport,
            UiStrings strings,
            UiNode hoveredNode,
            UiNode pressedNode,
            UiNode focusedNode,
            float pointerX,
            float pointerY,
            float timeSeconds,
            boolean reducedMotion) {
        reset(canvas, text, theme, viewport, strings, hoveredNode, pressedNode, focusedNode,
                pointerX, pointerY, timeSeconds, reducedMotion);
    }

    /** 为另一个帧重新绑定此画家，保留其剪辑堆栈分配。 */
    public void reset(
            UiCanvas canvas,
            TextRenderer text,
            UiTheme theme,
            UiViewport viewport,
            UiStrings strings,
            UiNode hoveredNode,
            UiNode pressedNode,
            UiNode focusedNode,
            float pointerX,
            float pointerY,
            float timeSeconds,
            boolean reducedMotion) {
        this.canvas = Objects.requireNonNull(canvas, "canvas");
        this.text = text;
        UiTheme newTheme = Objects.requireNonNull(theme, "theme");
        if (this.theme != newTheme) {
            java.util.Arrays.fill(cachedStyles, null);
            measureStylesScale = Float.NaN;
            this.theme = newTheme;
        }
        this.viewport = Objects.requireNonNull(viewport, "viewport");
        this.strings = strings == null ? UiStrings.english() : strings;
        this.hoveredNode = hoveredNode;
        this.pressedNode = pressedNode;
        this.focusedNode = focusedNode;
        this.pointerX = pointerX;
        this.pointerY = pointerY;
        this.timeSeconds = timeSeconds;
        this.reducedMotion = reducedMotion;
        this.contentScale = 1.0f;
        this.contentAlpha = 1.0f;
        this.contentOffsetY = 0.0f;
        this.textSuppressed = false;
        this.clipDepth = 0;
        this.currentClip = viewport.canvas();
        applyCanvasClip();
    }

    public UiCanvas canvas() {
        return canvas;
    }

    public TextRenderer textRenderer() {
        return text;
    }

    public UiTheme theme() {
        return theme;
    }

    public UiViewport viewport() {
        return viewport;
    }

    public UiStrings strings() {
        return strings;
    }

    public float pointerX() {
        return pointerX;
    }

    public float pointerY() {
        return pointerY;
    }

    public float timeSeconds() {
        return timeSeconds;
    }

    public boolean reducedMotion() {
        return reducedMotion;
    }

    public boolean isHovered(UiNode node) {
        return node != null && node == hoveredNode;
    }

    public boolean isPressed(UiNode node) {
        return node != null && node == pressedNode;
    }

    public boolean isFocused(UiNode node) {
        return node != null && node == focusedNode;
    }

    public boolean isHoveredOrFocused(UiNode node) {
        return isHovered(node) || isFocused(node);
    }

    /** 在虚拟画布中心周围应用统一的内容变换（输入过渡）。 */
    public void setContentTransform(float scale, float alpha, float offsetY) {
        this.contentScale = Math.max(0.01f, scale);
        this.contentAlpha = clampAlpha(alpha);
        this.contentOffsetY = offsetY;
        applyCanvasClip();
    }

    public float contentAlpha() {
        return contentAlpha;
    }

    /**
     * 启用后，将跳过文本绘制，而实体几何图形仍进行绘制。主机将其用于模态对话框覆盖的界面：文本管线在所有实体几何图形之后刷新，因此较低的界面文本否则会在不透明的模态面板上溢出。
     */
    public void setTextSuppressed(boolean value) {
        this.textSuppressed = value;
    }

    public boolean textSuppressed() {
        return textSuppressed;
    }

    public float contentScale() {
        return contentScale;
    }

    // ------------------------------------------------------------------ 变换助手

    private float tx(float x) {
        if (contentScale == 1.0f) {
            return x;
        }
        float center = viewport.virtualWidth() * 0.5f;
        return center + (x - center) * contentScale;
    }

    private float ty(float y) {
        if (contentScale == 1.0f) {
            return y + contentOffsetY;
        }
        float center = viewport.virtualHeight() * 0.5f;
        return center + (y - center) * contentScale + contentOffsetY;
    }

    private float physicalX(float virtualX) {
        return Math.round(tx(virtualX) * viewport.scale()) * (1.0f);
    }

    private float physicalY(float virtualY) {
        return Math.round(ty(virtualY) * viewport.scale());
    }

    // ------------------------------------------------------------------ 剪辑

    public UiRect currentClip() {
        return currentClip;
    }

    /** 将当前剪辑与 {@code rect} 相交；必须通过 {@link #popClip()} 来平衡。 */
    public void pushClip(UiRect rect) {
        Objects.requireNonNull(rect, "rect");
        if (clipDepth * 4 + 4 > clipStack.length) {
            clipStack = java.util.Arrays.copyOf(clipStack, clipStack.length * 2);
        }
        int offset = clipDepth * 4;
        clipStack[offset] = currentClip.x();
        clipStack[offset + 1] = currentClip.y();
        clipStack[offset + 2] = currentClip.width();
        clipStack[offset + 3] = currentClip.height();
        clipDepth++;
        currentClip = currentClip.intersect(rect);
        applyCanvasClip();
    }

    /** 恢复由匹配的 {@link #pushClip(UiRect)} 保存的剪辑。 */
    public void popClip() {
        if (clipDepth <= 0) {
            throw new IllegalStateException("popClip without matching pushClip");
        }
        clipDepth--;
        int offset = clipDepth * 4;
        currentClip = new UiRect(clipStack[offset], clipStack[offset + 1],
                clipStack[offset + 2], clipStack[offset + 3]);
        applyCanvasClip();
    }

    private void applyCanvasClip() {
        canvas.resetClip();
        if (currentClip.isEmpty()) {
            canvas.pushClip(0.0f, 0.0f, 0.0f, 0.0f);
            return;
        }
        canvas.pushClip(
                physicalX(currentClip.x()),
                physicalY(currentClip.y()),
                physicalX(currentClip.x1()),
                physicalY(currentClip.y1()));
    }

    /** 从后续文本绘制中排除 {@code rect} 内的文本四边形；{@code null} 清除全部遮挡。 */
    public void setTextOcclusion(UiRect rect) {
        canvas.clearTextOcclusion();
        addTextOcclusion(rect);
    }

    /** 用一组虚拟单位矩形替换当前全部文本遮挡区域。 */
    public void setTextOcclusions(List<UiRect> rects) {
        canvas.clearTextOcclusion();
        if (rects == null) {
            return;
        }
        for (int index = 0; index < rects.size(); index++) {
            addTextOcclusion(rects.get(index));
        }
    }

    /** 追加一个虚拟单位文本遮挡区域；空矩形被忽略。 */
    public void addTextOcclusion(UiRect rect) {
        if (rect == null || rect.isEmpty()) {
            return;
        }
        canvas.addTextOcclusion(
                physicalX(rect.x()), physicalY(rect.y()),
                physicalX(rect.x1()), physicalY(rect.y1()));
    }

    /** 移除最近追加的文本遮挡区域。 */
    public void removeLastTextOcclusion() {
        canvas.removeLastTextOcclusion();
    }

    /** 清除全部文本遮挡区域。 */
    public void clearTextOcclusion() {
        canvas.clearTextOcclusion();
    }

    // ------------------------------------------------------------------ 实体基元

    /** 填充虚拟矩形，捕捉到整个帧缓冲区像素。 */
    public void fill(UiRect rect, int rgb, float alpha) {
        Objects.requireNonNull(rect, "rect");
        fill(rect.x(), rect.y(), rect.width(), rect.height(), rgb, alpha);
    }

    /** 虚拟单元中的免分配矩形填充。 */
    public void fill(float x, float y, float width, float height, int rgb, float alpha) {
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (effectiveAlpha <= 0.0f || width <= 0.0f || height <= 0.0f) {
            return;
        }
        float nx0 = Math.max(currentClip.x(), x);
        float ny0 = Math.max(currentClip.y(), y);
        float nx1 = Math.min(currentClip.x1(), x + width);
        float ny1 = Math.min(currentClip.y1(), y + height);
        if (nx1 <= nx0 || ny1 <= ny0) {
            return;
        }
        float x0 = physicalX(nx0);
        float y0 = physicalY(ny0);
        float x1 = physicalX(nx1);
        float y1 = physicalY(ny1);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        canvas.fillRect(x0, y0, x1, y1, rgb & 0xFFFFFF, effectiveAlpha);
    }

    /**
     * 使用 Sutherland-Hodgman 裁剪对当前裁剪矩形填充任意多边形，然后将其三角化为扇形。用于等距图标、标志和角度 UI 强调。
     */
    public void fillPolygon(float[] points, int rgb, float alpha) {
        if (points == null || points.length < 6) {
            return;
        }
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (effectiveAlpha <= 0.0f) {
            return;
        }
        int original = points.length / 2;
        int capacity = original * 4 + 8;
        float[] ax = new float[capacity];
        float[] ay = new float[capacity];
        float[] bx = new float[capacity];
        float[] by = new float[capacity];
        for (int index = 0; index < original; index++) {
            ax[index] = points[index * 2];
            ay[index] = points[index * 2 + 1];
        }
        int n = original;
        if (currentClip != null) {
            if (currentClip.width() <= 0.0f || currentClip.height() <= 0.0f) {
                return;
            }
            n = UiPolygonClipper.clipEdge(ax, ay, n, bx, by, currentClip.x(), true);
            System.arraycopy(bx, 0, ax, 0, n);
            System.arraycopy(by, 0, ay, 0, n);
            n = UiPolygonClipper.clipEdge(ax, ay, n, bx, by, currentClip.x1(), false);
            System.arraycopy(bx, 0, ax, 0, n);
            System.arraycopy(by, 0, ay, 0, n);
            n = UiPolygonClipper.clipEdgeY(ax, ay, n, bx, by, currentClip.y(), true);
            System.arraycopy(bx, 0, ax, 0, n);
            System.arraycopy(by, 0, ay, 0, n);
            n = UiPolygonClipper.clipEdgeY(ax, ay, n, bx, by, currentClip.y1(), false);
            System.arraycopy(bx, 0, ax, 0, n);
            System.arraycopy(by, 0, ay, 0, n);
        }
        if (n < 3) {
            return;
        }
        float[] px = new float[n];
        float[] py = new float[n];
        for (int index = 0; index < n; index++) {
            px[index] = physicalX(ax[index]);
            py[index] = physicalY(ay[index]);
        }
        for (int index = 1; index + 1 < n; index++) {
            canvas.fillTriangle(px[0], py[0], px[index], py[index], px[index + 1], py[index + 1],
                    rgb, effectiveAlpha);
        }
    }

    public void fillQuad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
            int rgb, float alpha) {
        fillPolygon(new float[] {x0, y0, x1, y1, x2, y2, x3, y3}, rgb, alpha);
    }

    /** 使用确定性色带（虚拟矩形）的垂直渐变填充。 */
    public void gradient(UiRect rect, int topRgb, int bottomRgb, float topAlpha, float bottomAlpha) {
        UiPainterShapes.gradient(this, rect, topRgb, bottomRgb, topAlpha, bottomAlpha);
    }

    /** 使用确定性色带的水平渐变填充。 */
    public void gradientHorizontal(UiRect rect, int leftRgb, int rightRgb, float leftAlpha, float rightAlpha) {
        UiPainterShapes.gradientHorizontal(this, rect, leftRgb, rightRgb, leftAlpha, rightAlpha);
    }

    /** 使用平滑的向内渐变使界面边缘变暗（焦点衰减便宜，无条带）。 */
    public void vignette(UiRect rect, int rgb, float strength) {
        UiPainterShapes.vignette(this, rect, rgb, strength);
    }

    /** 使用直板加角圆盘填充圆角矩形。 */
    public void fillRound(UiRect rect, float radius, int rgb, float alpha) {
        Objects.requireNonNull(rect, "rect");
        fillRound(rect.x(), rect.y(), rect.width(), rect.height(), radius, rgb, alpha);
    }

    /** 虚拟单位中的免分配圆角矩形填充。 */
    public void fillRound(float x, float y, float width, float height, float radius, int rgb, float alpha) {
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (effectiveAlpha <= 0.0f || width <= 0.0f || height <= 0.0f) {
            return;
        }
        if (radius < 0.75f) {
            fill(x, y, width, height, rgb, alpha);
            return;
        }
        float x0 = physicalX(x);
        float y0 = physicalY(y);
        float x1 = physicalX(x + width);
        float y1 = physicalY(y + height);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        float radiusPx = radius * viewport.scale() * contentScale;
        canvas.fillRoundedRect(x0, y0, x1, y1, radiusPx, rgb & 0xFFFFFF, effectiveAlpha);
    }

    /** 在 {@code rect} 内以捕捉的像素厚度描画矩形轮廓。 */
    public void stroke(UiRect rect, float width, int rgb, float alpha) {
        Objects.requireNonNull(rect, "rect");
        UiPainterShapes.stroke(this, rect.x(), rect.y(), rect.width(), rect.height(), width, rgb, alpha);
    }

    /** 描边具有直边和虚线角弧的圆角矩形。 */
    public void strokeRound(UiRect rect, float radius, float width, int rgb, float alpha) {
        Objects.requireNonNull(rect, "rect");
        strokeRound(rect.x(), rect.y(), rect.width(), rect.height(), radius, width, rgb, alpha);
    }

    /** 以虚拟单位表示的免分配圆角矩形笔划。 */
    public void strokeRound(
            float x, float y, float rectWidth, float rectHeight,
            float radius, float strokeWidth, int rgb, float alpha) {
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (effectiveAlpha <= 0.0f || rectWidth <= 0.0f || rectHeight <= 0.0f || strokeWidth <= 0.0f) {
            return;
        }
        if (radius < 0.75f) {
            UiPainterShapes.stroke(this, x, y, rectWidth, rectHeight, strokeWidth, rgb, alpha);
            return;
        }
        float x0 = physicalX(x);
        float y0 = physicalY(y);
        float x1 = physicalX(x + rectWidth);
        float y1 = physicalY(y + rectHeight);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        float scale = viewport.scale() * contentScale;
        float thicknessPx = Math.max(1.0f, Math.round(strokeWidth * scale));
        float radiusPx = radius * scale;
        canvas.strokeRoundedRect(x0, y0, x1, y1, radiusPx, thicknessPx, rgb & 0xFFFFFF, effectiveAlpha);
    }

    /** 填满一个圆圈；半径通过内容变换和视口进行缩放。 */
    public void circle(float centerX, float centerY, float radius, int rgb, float alpha, int segments) {
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (effectiveAlpha <= 0.0f || radius <= 0.0f) {
            return;
        }
        float radiusPx = radius * viewport.scale() * contentScale;
        canvas.fillCircle(physicalX(centerX), physicalY(centerY), radiusPx, rgb, effectiveAlpha, Math.max(8, segments));
    }

    /** 在虚拟坐标中填充三角形（剪辑到活动剪辑矩形）。 */
    public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int rgb, float alpha) {
        fillPolygon(new float[] {x0, y0, x1, y1, x2, y2}, rgb, alpha);
    }

    /** 使用主题高度标记在圆形面板下方绘制阴影。 */
    public void shadow(UiRect rect, float radius) {
        UiPainterShapes.shadow(this, rect, radius);
    }

    /** 用边框标记绘制的水平发际线。 */
    public void hairline(UiRect area) {
        UiPainterShapes.hairline(this, area);
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  文本

    /** 当前视口 + 内容比例的语义角色的物理文本样式。 */
    public TextStyle style(UiTextRole role, int rgb, float alpha) {
        int index = role.ordinal();
        int maskedRgb = rgb & 0xFFFFFF;
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        float scaleFactor = viewport.scale() * contentScale;
        if (cachedStylesTheme != theme) {
            java.util.Arrays.fill(cachedStyles, null);
            cachedStylesTheme = theme;
        }
        TextStyle cached = cachedStyles[index];
        if (cached != null && cachedStyleRgb[index] == maskedRgb
                && cachedStyleAlpha[index] == effectiveAlpha && cachedStyleScale[index] == scaleFactor) {
            return cached;
        }
        TextStyle base = theme.textStyle(role);
        int physicalPx = Math.max(1, Math.round(base.pixelSize() * scaleFactor));
        TextStyle computed = new TextStyle(physicalPx, maskedRgb, effectiveAlpha,
                base.bold(), base.italic(), base.shadow(), base.scale(), base.lineGap());
        cachedStyles[index] = computed;
        cachedStyleRgb[index] = maskedRgb;
        cachedStyleAlpha[index] = effectiveAlpha;
        cachedStyleScale[index] = scaleFactor;
        return computed;
    }

    private TextStyle measureStyle(UiTextRole role) {
        float scale = viewport.scale();
        if (measureStylesTheme != theme || measureStylesScale != scale) {
            for (UiTextRole each : UiTextRole.values()) {
                TextStyle base = theme.textStyle(each);
                int physicalPx = Math.max(1, Math.round(base.pixelSize() * scale));
                measureStyles[each.ordinal()] = new TextStyle(physicalPx, base.rgb(), 1.0f,
                        base.bold(), base.italic(), false, base.scale(), base.lineGap());
            }
            measureStylesTheme = theme;
            measureStylesScale = scale;
        }
        return measureStyles[role.ordinal()];
    }

    /** 以虚拟单位测量的单线宽度（当不存在渲染器时进行回退估计）。 */
    public float measureWidth(String value, UiTextRole role) {
        if (value == null || value.isEmpty()) {
            return 0.0f;
        }
        if (text != null) {
            return text.measureWidth(value, measureStyle(role)) / viewport.scale();
        }
        return value.codePointCount(0, value.length()) * theme.textStyle(role).pixelSize() * 0.58f;
    }

    /** 以虚拟单位测量的单线高度。 */
    public float measureHeight(UiTextRole role) {
        if (text != null) {
            return text.measureHeight("Ag", measureStyle(role)) / viewport.scale();
        }
        return theme.textStyle(role).pixelSize() * 1.25f;
    }

    /** 椭圆形 {@code value} 以适合 {@code maxWidth} 虚拟单位。 */
    public String ellipsize(String value, UiTextRole role, float maxWidth) {
        if (value == null || value.isEmpty() || maxWidth <= 0.0f) {
            return "";
        }
        if (measureWidth(value, role) <= maxWidth) {
            return value;
        }
        if (text != null) {
            return text.ellipsize(value, measureStyle(role), maxWidth * viewport.scale());
        }
        int codePoints = value.codePointCount(0, value.length());
        int keep = Math.max(0, (int) (maxWidth / (theme.textStyle(role).pixelSize() * 0.58f)) - 1);
        if (keep <= 0) {
            return "\u2026";
        }
        int end = value.offsetByCodePoints(0, Math.min(codePoints, keep));
        return value.substring(0, end) + "\u2026";
    }

    /** 以虚拟单位绘制锚定在 {@code (x, y)} 的单行文本。 */
    public void text(String value, float x, float y, UiTextRole role, int rgb, float alpha, TextAlignment alignment) {
        float effectiveAlpha = clampAlpha(alpha) * contentAlpha;
        if (textSuppressed || value == null || value.isEmpty() || effectiveAlpha <= 0.0f) {
            return;
        }
        TextStyle style = style(role, rgb, alpha);
        if (text != null) {
            text.draw(canvas, value, physicalX(x), physicalY(y), style, alignment);
            return;
        }
        float width = measureWidth(value, role);
        float height = Math.max(2.0f, measureHeight(role) * 0.55f);
        float left = switch (alignment) {
            case LEFT -> x;
            case CENTER -> x - width * 0.5f;
            case RIGHT -> x - width;
        };
        fill(new UiRect(left, y + height * 0.25f, width, height), rgb, alpha * 0.35f);
    }

    /** 绘制椭圆形文本以适合 {@code maxWidth} 虚拟单位。 */
    public void textClipped(String value, float x, float y, float maxWidth, UiTextRole role, int rgb, float alpha,
            TextAlignment alignment) {
        if (maxWidth <= 0.0f) {
            return;
        }
        String fitted = ellipsize(value, role, maxWidth);
        if (fitted.isEmpty()) {
            return;
        }
        float drawX = switch (alignment) {
            case LEFT -> x;
            case CENTER -> x + maxWidth * 0.5f;
            case RIGHT -> x + maxWidth;
        };
        text(fitted, drawX, y, role, rgb, alpha, alignment);
    }

    public void textLeft(String value, float x, float centerY, UiTextRole role, int rgb, float alpha) {
        float height = measureHeight(role);
        text(value, x, centerY - height * 0.5f, role, rgb, alpha, TextAlignment.LEFT);
    }

    public void textRight(String value, float x, float centerY, UiTextRole role, int rgb, float alpha) {
        float height = measureHeight(role);
        text(value, x, centerY - height * 0.5f, role, rgb, alpha, TextAlignment.RIGHT);
    }

    public void textCenter(String value, float x, float centerY, UiTextRole role, int rgb, float alpha) {
        float height = measureHeight(role);
        text(value, x, centerY - height * 0.5f, role, rgb, alpha, TextAlignment.CENTER);
    }

    public void textInRect(String value, UiRect rect, UiTextRole role, int rgb, float alpha) {
        textCenter(value, rect.centerX(), rect.centerY(), role, rgb, alpha);
    }

    /** 在 {@code rect} 内绘制环绕的文本并剪裁到其边界。 */
    public void paragraph(String value, UiRect rect, UiTextRole role, int rgb, float alpha) {
        if (textSuppressed || value == null || value.isEmpty() || rect.width() <= 0.0f || contentAlpha <= 0.0f) {
            return;
        }
        TextStyle style = style(role, rgb, alpha);
        pushClip(rect);
        try {
            if (text != null) {
                text.drawWrapped(canvas, value,
                        Math.round(tx(rect.x()) * viewport.scale()),
                        Math.round(ty(rect.y()) * viewport.scale()),
                        rect.width() * viewport.scale() * contentScale, style, TextAlignment.LEFT);
            } else {
                float y = rect.y();
                float lineHeight = measureHeight(role);
                String[] words = value.split("\\s+");
                StringBuilder line = new StringBuilder();
                for (String word : words) {
                    String candidate = line.isEmpty() ? word : line + " " + word;
                    if (measureWidth(candidate, role) > rect.width() && !line.isEmpty()) {
                        fill(new UiRect(rect.x(), y + lineHeight * 0.3f,
                                Math.min(rect.width(), measureWidth(line.toString(), role)), lineHeight * 0.5f),
                                rgb, alpha * 0.35f);
                        y += lineHeight + theme.typography().lineGap();
                        line.setLength(0);
                        line.append(word);
                    } else {
                        line.setLength(0);
                        line.append(candidate);
                    }
                }
                if (!line.isEmpty()) {
                    fill(new UiRect(rect.x(), y + lineHeight * 0.3f,
                            Math.min(rect.width(), measureWidth(line.toString(), role)), lineHeight * 0.5f),
                            rgb, alpha * 0.35f);
                }
            }
        } finally {
            popClip();
        }
    }

    /** 当前视口比例下以虚拟单位表示的换行文本高度。 */
    public float wrappedHeight(String value, UiTextRole role, float maxWidth) {
        if (value == null || value.isEmpty() || maxWidth <= 0.0f) {
            return 0.0f;
        }
        if (text != null) {
            return text.layout(value, measureStyle(role), maxWidth * viewport.scale(), true)
                    .height() / viewport.scale();
        }
        float lineHeight = measureHeight(role) + theme.typography().lineGap();
        float width = measureWidth(value, role);
        return Math.max(1.0f, (float) Math.ceil(width / maxWidth)) * lineHeight;
    }

    public static float clampAlpha(float alpha) {
        return Math.max(0.0f, Math.min(1.0f, alpha));
    }
}
